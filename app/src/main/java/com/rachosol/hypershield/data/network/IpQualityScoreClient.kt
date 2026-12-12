package com.rachosol.hypershield.data.network

import android.content.Context
import android.util.Log
import com.rachosol.hypershield.R
import com.rachosol.hypershield.data.local.RiskLevel
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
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

/**
 * Lightweight REST client for the optional IPQualityScore Phone Validation Free Tier
 * (1,000 free lookups/month). Enforces a strict [IPQS_TIMEOUT_MS] (1,200 ms) timeout so incoming
 * call screening never delays or blocks a legitimate call on slow networks.
 */
open class IpQualityScoreClient(private val context: Context) {

  open suspend fun lookupPhone(
    normalizedE164: String,
    apiKey: String,
    timeoutMs: Long = IPQS_TIMEOUT_MS,
  ): IpqsPhoneReputation? =
    withContext(Dispatchers.IO) {
      val cleanKey = apiKey.trim()
      val cleanPhone = normalizedE164.trim()
      if (cleanKey.isEmpty() || cleanPhone.isEmpty()) return@withContext null

      try {
        withTimeout(timeoutMs) {
          val rawJson = fetchRawJson(cleanKey, cleanPhone, timeoutMs.toInt())
          parseResponseJson(cleanPhone, rawJson)
        }
      } catch (e: TimeoutCancellationException) {
        Log.w(TAG, "IPQualityScore lookup timed out after ${timeoutMs}ms")
        null
      } catch (e: CancellationException) {
        throw e
      } catch (t: Throwable) {
        Log.w(TAG, "IPQualityScore lookup failed: ${t.javaClass.simpleName}")
        null
      }
    }

  internal fun buildEndpointUrl(apiKey: String, normalizedE164: String): String {
    val encodedKey = URLEncoder.encode(apiKey.trim(), "UTF-8")
    val encodedPhone = URLEncoder.encode(normalizedE164.trim(), "UTF-8")
    return "$IPQS_API_BASE_URL/$encodedKey/$encodedPhone"
  }

  private fun fetchRawJson(apiKey: String, normalizedE164: String, timeoutMs: Int): String {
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
      if (statusCode !in 200..299) {
        throw IllegalStateException("IPQualityScore HTTP $statusCode")
      }
      body
    } finally {
      connection.disconnect()
    }
  }

  internal fun parseResponseJson(normalizedE164: String, rawJson: String): IpqsPhoneReputation? {
    if (rawJson.isBlank()) return null
    val obj = JSONObject(rawJson)
    if (!obj.optBoolean("success", false)) {
      return null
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

    val fullReason =
      if (!carrier.isNullOrBlank()) "$reason ($carrier)" else reason

    return IpqsPhoneReputation(
      normalizedE164 = normalizedE164,
      fraudScore = fraudScore,
      isVoip = isVoip,
      carrier = carrier,
      riskLevel = riskLevel,
      reason = fullReason,
    )
  }

  companion object {
    private const val TAG = "IpqsClient"
    const val IPQS_TIMEOUT_MS = 1_200L
    const val CACHE_TTL_30_DAYS_MS = 30L * 24L * 60L * 60L * 1_000L
    const val HIGH_RISK_SCORE_THRESHOLD = 85
    const val CAUTION_SCORE_THRESHOLD = 70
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
