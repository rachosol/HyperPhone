package com.rachosol.hypershield.data.network

import android.content.Context
import android.util.Log
import com.rachosol.hypershield.R
import com.rachosol.hypershield.data.local.RiskLevel
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class IpqsPhoneReputation(
  val normalizedE164: String,
  val fraudScore: Int,
  val isVoip: Boolean,
  val carrier: String?,
  val riskLevel: RiskLevel,
  val reason: String,
)

sealed interface IpqsLookupResult {
  data class Success(val reputation: IpqsPhoneReputation) : IpqsLookupResult

  data class Failure(
    val errorMessage: String,
    val httpStatusCode: Int? = null,
    val isTimeout: Boolean = false,
  ) : IpqsLookupResult
}

/**
 * Lightweight REST client for the optional IPQualityScore Phone Validation Free Tier
 * (1,000 free lookups/month).
 *
 * Uses [IPQS_CALL_SCREENING_TIMEOUT_MS] (2,500 ms) during real-time Android CallScreeningService
 * execution (within Android's 5,000 ms budget) and [IPQS_DIAGNOSTIC_TIMEOUT_MS] (5,000 ms) in the
 * Simulator, manual key testing, and background re-evaluation.
 */
open class IpQualityScoreClient(private val context: Context) {

  open suspend fun lookupPhoneDetailed(
    normalizedE164: String,
    apiKey: String,
    timeoutMs: Long = IPQS_CALL_SCREENING_TIMEOUT_MS,
  ): IpqsLookupResult =
    withContext(Dispatchers.IO) {
      val cleanKey = apiKey.trim()
      val cleanPhone = normalizedE164.trim()
      if (cleanKey.isEmpty()) {
        return@withContext IpqsLookupResult.Failure("Missing IPQualityScore API key")
      }
      if (cleanPhone.isEmpty()) {
        return@withContext IpqsLookupResult.Failure("Invalid phone number")
      }

      try {
        withTimeout(timeoutMs) {
          val (statusCode, rawBody) = fetchHttpResponse(cleanKey, cleanPhone, timeoutMs.toInt())
          if (statusCode !in 200..299) {
            val apiMessage = extractJsonMessage(rawBody)
            val errDetail =
              if (!apiMessage.isNullOrBlank()) "HTTP $statusCode: $apiMessage"
              else "HTTP $statusCode"
            IpqsLookupResult.Failure(
              errorMessage = errDetail,
              httpStatusCode = statusCode,
            )
          } else {
            parseResponseDetailed(cleanPhone, rawBody)
          }
        }
      } catch (e: TimeoutCancellationException) {
        Log.w(TAG, "IPQualityScore lookup timed out after ${timeoutMs}ms")
        IpqsLookupResult.Failure(
          errorMessage = "Timeout (${timeoutMs} ms)",
          isTimeout = true,
        )
      } catch (e: SocketTimeoutException) {
        Log.w(TAG, "IPQualityScore socket timed out after ${timeoutMs}ms")
        IpqsLookupResult.Failure(
          errorMessage = "Timeout (${timeoutMs} ms)",
          isTimeout = true,
        )
      } catch (e: CancellationException) {
        throw e
      } catch (t: Throwable) {
        Log.w(TAG, "IPQualityScore lookup failed: ${t.javaClass.simpleName}: ${t.message}")
        IpqsLookupResult.Failure(
          errorMessage =
            t.localizedMessage?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName,
        )
      }
    }

  open suspend fun lookupPhone(
    normalizedE164: String,
    apiKey: String,
    timeoutMs: Long = IPQS_CALL_SCREENING_TIMEOUT_MS,
  ): IpqsPhoneReputation? =
    (lookupPhoneDetailed(normalizedE164, apiKey, timeoutMs) as? IpqsLookupResult.Success)?.reputation

  /**
   * Builds the IPQualityScore Phone Validation URL:
   * - Strips any leading `+` and non-digit characters (e.g. `573001234567` instead of `+573001234567`).
   * - Properly URL-encodes the API key, phone digits, and query parameters.
   * - Appends `?country[]=CO` (URL-encoded as `country%5B%5D=CO`) for Colombian numbers (`57...`).
   */
  internal fun buildEndpointUrl(apiKey: String, normalizedE164: String): String {
    val encodedKey = URLEncoder.encode(apiKey.trim(), "UTF-8")
    val digitsOnly = normalizedE164.trim().removePrefix("+").filter { it.isDigit() }
    val encodedPhone = URLEncoder.encode(digitsOnly, "UTF-8")
    val base = "$IPQS_API_BASE_URL/$encodedKey/$encodedPhone"
    return if (digitsOnly.startsWith("57")) {
      val encodedParam = URLEncoder.encode("country[]", "UTF-8")
      val encodedCountry = URLEncoder.encode("CO", "UTF-8")
      "$base?$encodedParam=$encodedCountry"
    } else {
      base
    }
  }

  private fun fetchHttpResponse(
    apiKey: String,
    normalizedE164: String,
    timeoutMs: Int,
  ): Pair<Int, String> {
    val endpoint = buildEndpointUrl(apiKey, normalizedE164)
    val connection = (URL(endpoint).openConnection() as HttpURLConnection)
    return try {
      connection.requestMethod = "GET"
      connection.connectTimeout = timeoutMs
      connection.readTimeout = timeoutMs
      connection.setRequestProperty("Accept", "application/json")

      val statusCode = connection.responseCode
      val stream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
      val body =
        if (stream != null) {
          BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use { it.readText() }
        } else {
          ""
        }
      statusCode to body
    } finally {
      connection.disconnect()
    }
  }

  private fun extractJsonMessage(rawBody: String): String? {
    if (rawBody.isBlank()) return null
    return runCatching {
        val obj = JSONObject(rawBody)
        obj.optString("message", "").trim().takeIf { it.isNotBlank() }
      }
      .getOrNull()
  }

  internal fun parseResponseDetailed(
    normalizedE164: String,
    rawJson: String,
  ): IpqsLookupResult {
    if (rawJson.isBlank()) {
      return IpqsLookupResult.Failure("Empty response from IPQualityScore")
    }
    val obj =
      try {
        JSONObject(rawJson)
      } catch (e: Exception) {
        return IpqsLookupResult.Failure("Invalid JSON response: ${e.message ?: "parse error"}")
      }

    if (!obj.optBoolean("success", false)) {
      val apiMessage =
        obj.optString("message", "").trim().ifBlank {
          "IPQualityScore returned success=false"
        }
      return IpqsLookupResult.Failure(errorMessage = apiMessage)
    }

    val fraudScore = obj.optInt("fraud_score", 0).coerceIn(0, 100)
    val isVoip = obj.optBoolean("VOIP", false) || obj.optBoolean("voip", false)
    val recentAbuse = obj.optBoolean("recent_abuse", false)
    val spammer = obj.optBoolean("spammer", false)
    val risky = obj.optBoolean("risky", false)
    val carrier =
      obj.optString("carrier", "").trim().takeIf {
        it.isNotBlank() && !it.equals("N/A", ignoreCase = true)
      }

    val riskLevel =
      when {
        fraudScore >= HIGH_RISK_SCORE_THRESHOLD || spammer || recentAbuse -> RiskLevel.HIGH
        isVoip || risky || fraudScore >= CAUTION_SCORE_THRESHOLD -> RiskLevel.CAUTION
        else -> RiskLevel.SAFE
      }

    val reason =
      when (riskLevel) {
        RiskLevel.HIGH ->
          if (isVoip) {
            context.getString(R.string.verdict_ipqs_high_voip, fraudScore)
          } else {
            context.getString(R.string.verdict_ipqs_high, fraudScore)
          }
        RiskLevel.CAUTION ->
          if (isVoip) {
            context.getString(R.string.verdict_ipqs_voip, fraudScore)
          } else {
            context.getString(R.string.verdict_ipqs_caution, fraudScore)
          }
        RiskLevel.SAFE -> context.getString(R.string.verdict_ipqs_safe, fraudScore)
      }

    val fullReason = if (!carrier.isNullOrBlank()) "$reason ($carrier)" else reason

    return IpqsLookupResult.Success(
      IpqsPhoneReputation(
        normalizedE164 = normalizedE164,
        fraudScore = fraudScore,
        isVoip = isVoip,
        carrier = carrier,
        riskLevel = riskLevel,
        reason = fullReason,
      )
    )
  }

  internal fun parseResponseJson(normalizedE164: String, rawJson: String): IpqsPhoneReputation? =
    (parseResponseDetailed(normalizedE164, rawJson) as? IpqsLookupResult.Success)?.reputation

  companion object {
    private const val TAG = "IpqsClient"
    const val IPQS_CALL_SCREENING_TIMEOUT_MS = 2_500L
    const val IPQS_DIAGNOSTIC_TIMEOUT_MS = 5_000L
    const val IPQS_TIMEOUT_MS = IPQS_CALL_SCREENING_TIMEOUT_MS
    const val CACHE_TTL_30_DAYS_MS = 30L * 24L * 60L * 60L * 1_000L
    const val HIGH_RISK_SCORE_THRESHOLD = 85
    const val CAUTION_SCORE_THRESHOLD = 70
    const val DIAGNOSTIC_TEST_PHONE_CO = "+573001234567"
    private const val IPQS_API_BASE_URL = "https://www.ipqualityscore.com/api/json/phone"

    /**
     * Normalizes an arbitrary phone number into a canonical E.164 key (e.g. `+573105550144`)
     * suitable for 30-day Room caching and IPQualityScore lookup.
     */
    fun normalizeToE164(phoneNumber: String, defaultCountryCode: String = "+57"): String {
      val trimmed = phoneNumber.trim()
      if (trimmed.isEmpty()) return ""
      val compact = trimmed.replace(Regex("[\\s\\-().]"), "")
      val digits = compact.filter { it.isDigit() }
      if (digits.isEmpty()) return ""
      return when {
        compact.startsWith("+") -> "+$digits"
        compact.startsWith("00") && digits.length > 4 -> "+${digits.drop(2)}"
        digits.length == 10 && defaultCountryCode.startsWith("+") -> "$defaultCountryCode$digits"
        else -> "+$digits"
      }
    }
  }
}
