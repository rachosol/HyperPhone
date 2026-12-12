package com.rachosol.hypershield.ai

import android.content.Context
import android.util.Log
import com.rachosol.hypershield.R
import com.rachosol.hypershield.data.local.RiskLevel
import com.rachosol.hypershield.data.local.StirShakenStatus
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

data class IncomingCallMetadata(
  val phoneNumber: String,
  val countryRegion: String,
  val hourOfDay: Int,
  val recentCallCount24h: Int,
  val cnapDisplayName: String?,
  val stirShakenStatus: StirShakenStatus,
)

data class AiRiskClassification(
  val riskLevel: RiskLevel,
  val reason: String,
  val category: String,
  val fromAi: Boolean,
)

class NoGeminiApiKeyException : Exception("No Gemini API key configured")

class GeminiCallRiskClassifier(private val context: Context) {

  /**
   * Evaluates unknown caller metadata with Gemini within [SCREENING_AI_TIMEOUT_MS] (1500 ms) when
   * the user has configured an optional Google AI Studio API key.
   *
   * When [customApiKey] is blank, returns `null` immediately with zero network traffic so
   * HyperShield runs 100% free and offline via the local rule/heuristic engine.
   */
  suspend fun classifyForCallScreening(
    metadata: IncomingCallMetadata,
    customApiKey: String = "",
  ): AiRiskClassification? =
    withContext(Dispatchers.IO) {
      val trimmedKey = customApiKey.trim()
      if (trimmedKey.isEmpty()) {
        return@withContext null
      }
      try {
        withTimeout(SCREENING_AI_TIMEOUT_MS) {
          val responseText =
            callGeminiWithFallback(
              apiKey = trimmedKey,
              prompt = buildPrompt(metadata),
              perAttemptTimeoutMs = SCREENING_AI_TIMEOUT_MS.toInt(),
            )
          parseJsonResult(responseText, fromAi = true)
        }
      } catch (e: TimeoutCancellationException) {
        Log.w(TAG, "Gemini screening timed out at ${SCREENING_AI_TIMEOUT_MS}ms")
        null
      } catch (e: CancellationException) {
        throw e
      } catch (t: Throwable) {
        Log.w(TAG, "Gemini call screening classification failed: ${t.javaClass.simpleName}")
        null
      }
    }

  /**
   * Evaluates metadata for the interactive Call Screening Simulator UI on Dispatchers.IO with a
   * bounded diagnostic timeout, catching all network/API/runtime failures so the caller always
   * falls back cleanly to the local heuristic engine without ever throwing or closing the modal.
   */
  suspend fun evaluateForDiagnostics(
    metadata: IncomingCallMetadata,
    customApiKey: String = "",
  ): Result<AiRiskClassification> =
    withContext(Dispatchers.IO) {
      val trimmedKey = customApiKey.trim()
      if (trimmedKey.isEmpty()) {
        return@withContext Result.failure(NoGeminiApiKeyException())
      }
      try {
        val result =
          withTimeout(DIAGNOSTIC_AI_TIMEOUT_MS) {
            val responseText =
              callGeminiWithFallback(
                apiKey = trimmedKey,
                prompt = buildPrompt(metadata),
                perAttemptTimeoutMs = DIAGNOSTIC_PER_ATTEMPT_TIMEOUT_MS,
              )
            parseJsonResult(responseText, fromAi = true)
          }
        Result.success(result)
      } catch (e: TimeoutCancellationException) {
        Log.w(TAG, "Gemini diagnostic evaluation timed out after ${DIAGNOSTIC_AI_TIMEOUT_MS}ms")
        Result.failure(e)
      } catch (e: CancellationException) {
        throw e
      } catch (t: Throwable) {
        Log.w(TAG, "Gemini diagnostic evaluation failed: ${t.javaClass.simpleName}")
        Result.failure(
          if (t is Exception) t else RuntimeException(t.message ?: t.javaClass.simpleName, t)
        )
      }
    }

  internal fun callGeminiWithFallback(
    apiKey: String,
    prompt: String,
    perAttemptTimeoutMs: Int = SCREENING_AI_TIMEOUT_MS.toInt(),
    systemInstructionText: String = DEFAULT_CALL_SYSTEM_INSTRUCTION,
  ): String {
    var lastError: GeminiApiHttpException? = null
    for (spec in SCREENING_MODEL_CANDIDATES) {
      try {
        return callGeminiRestApi(
          apiKey = apiKey,
          prompt = prompt,
          modelSpec = spec,
          timeoutMs = perAttemptTimeoutMs,
          systemInstructionText = systemInstructionText,
        )
      } catch (e: GeminiApiHttpException) {
        lastError = e
        if (!e.isRetryableAcrossModels) {
          throw e
        }
        Log.w(TAG, "Model ${spec.modelId} returned HTTP ${e.statusCode}; trying fallback model")
      }
    }
    throw (lastError ?: IllegalStateException("No Gemini model available"))
  }

  internal fun callGeminiRestApi(
    apiKey: String,
    prompt: String,
    modelSpec: GeminiModelSpec = SCREENING_MODEL_CANDIDATES.first(),
    timeoutMs: Int = SCREENING_AI_TIMEOUT_MS.toInt(),
    systemInstructionText: String = DEFAULT_CALL_SYSTEM_INSTRUCTION,
  ): String {
    val endpoint = "$GEMINI_API_BASE_URL/${modelSpec.modelId}:generateContent"
    val connection = (URL(endpoint).openConnection() as HttpURLConnection)
    return try {
      connection.requestMethod = "POST"
      connection.connectTimeout = timeoutMs
      connection.readTimeout = timeoutMs
      connection.doOutput = true
      connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
      connection.setRequestProperty("x-goog-api-key", apiKey)

      val payload =
        buildRestRequestBody(
          prompt = prompt,
          thinkingLevel = modelSpec.thinkingLevel,
          systemInstructionText = systemInstructionText,
        )
      OutputStreamWriter(connection.outputStream, StandardCharsets.UTF_8).use { writer ->
        writer.write(payload)
        writer.flush()
      }

      val statusCode = connection.responseCode
      val stream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
      val rawBody =
        if (stream != null) {
          BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use { it.readText() }
        } else {
          ""
        }

      if (statusCode !in 200..299) {
        val errorMsg =
          runCatching { JSONObject(rawBody).optJSONObject("error")?.optString("message") }
            .getOrNull()
            ?.takeIf { it.isNotBlank() } ?: "HTTP $statusCode"
        throw GeminiApiHttpException(statusCode = statusCode, detail = errorMsg)
      }

      extractTextFromRestResponse(rawBody)
    } finally {
      connection.disconnect()
    }
  }

  internal fun buildRestRequestBody(
    prompt: String,
    thinkingLevel: String = "minimal",
    systemInstructionText: String = DEFAULT_CALL_SYSTEM_INSTRUCTION,
  ): String {
    val systemPart = JSONObject().put("text", systemInstructionText)
    val systemInstruction = JSONObject().put("parts", JSONArray().put(systemPart))
    val userContent =
      JSONObject()
        .put("role", "user")
        .put("parts", JSONArray().put(JSONObject().put("text", prompt)))
    val thinkingConfig = JSONObject().put("thinkingLevel", thinkingLevel)
    val generationConfig =
      JSONObject()
        .put("responseMimeType", "application/json")
        .put("maxOutputTokens", 1024)
        .put("temperature", 0.1)
        .put("thinkingConfig", thinkingConfig)

    return JSONObject()
      .put("systemInstruction", systemInstruction)
      .put("contents", JSONArray().put(userContent))
      .put("generationConfig", generationConfig)
      .toString()
  }

  internal fun extractTextFromRestResponse(rawBody: String): String {
    val root = JSONObject(rawBody)
    val candidates = root.optJSONArray("candidates")
    val firstCandidate = candidates?.optJSONObject(0)
    val parts = firstCandidate?.optJSONObject("content")?.optJSONArray("parts")
    val sb = StringBuilder()
    if (parts != null) {
      for (i in 0 until parts.length()) {
        val part = parts.optJSONObject(i) ?: continue
        if (part.optBoolean("thought", false)) continue
        val partText = part.optString("text").orEmpty()
        if (partText.isNotEmpty()) sb.append(partText)
      }
    }
    return sb.toString().trim()
  }

  internal fun parseJsonResult(jsonString: String, fromAi: Boolean): AiRiskClassification {
    val cleaned =
      jsonString
        .trim()
        .removePrefix("```json")
        .removePrefix("```")
        .removeSuffix("```")
        .trim()
    require(cleaned.isNotBlank()) { "Model returned an empty response." }
    val obj = JSONObject(cleaned)
    val level =
      when (obj.optString("riskLevel", "MEDIUM").uppercase(Locale.ROOT)) {
        "HIGH" -> RiskLevel.HIGH
        "LOW" -> RiskLevel.SAFE
        else -> RiskLevel.CAUTION
      }
    val category = obj.optString("category", context.getString(R.string.cat_unclassified))
    val reason =
      obj.optString("reason").ifBlank {
        when (level) {
          RiskLevel.HIGH -> context.getString(R.string.ai_reason_high_default)
          RiskLevel.CAUTION -> context.getString(R.string.ai_reason_medium_default)
          RiskLevel.SAFE -> context.getString(R.string.ai_reason_low_default)
        }
      }
    return AiRiskClassification(
      riskLevel = level,
      reason = reason,
      category = category,
      fromAi = fromAi,
    )
  }

  private fun buildPrompt(metadata: IncomingCallMetadata): String {
    val lang = context.resources.configuration.locales[0]?.language ?: "es"
    return buildString {
      appendLine("Locale language code: $lang")
      appendLine("Incoming number: ${metadata.phoneNumber}")
      appendLine("Country/Region: ${metadata.countryRegion}")
      appendLine("Local hour (0-23): ${metadata.hourOfDay}")
      appendLine("Recent calls from this number (last 24h): ${metadata.recentCallCount24h}")
      appendLine("Carrier CNAP label: ${metadata.cnapDisplayName ?: "none"}")
      appendLine("STIR/SHAKEN attestation: ${metadata.stirShakenStatus.name}")
      appendLine(
        "Classify riskLevel as HIGH (likely spam/robocall/telemarketing/scam), MEDIUM (unknown suspicious or commercial), or LOW (likely legitimate)."
      )
    }
  }

  internal data class GeminiModelSpec(val modelId: String, val thinkingLevel: String)

  internal class GeminiApiHttpException(val statusCode: Int, detail: String) :
    IllegalStateException("Gemini API error ($statusCode): $detail") {
    val isRetryableAcrossModels: Boolean
      get() = statusCode == 404 || statusCode == 429 || statusCode == 503 || statusCode == 504
  }

  companion object {
    private const val TAG = "GeminiCallRisk"
    const val SCREENING_AI_TIMEOUT_MS = 1_500L
    const val DIAGNOSTIC_AI_TIMEOUT_MS = 4_500L
    private const val DIAGNOSTIC_PER_ATTEMPT_TIMEOUT_MS = 2_500
    private const val GEMINI_API_BASE_URL =
      "https://generativelanguage.googleapis.com/v1beta/models"
    internal const val DEFAULT_CALL_SYSTEM_INSTRUCTION =
      "You are a mobile call-screening risk classifier. Evaluate ONLY the call metadata and return valid JSON with keys riskLevel (LOW, MEDIUM, or HIGH), category (short label), and reason (brief 1-sentence reason in the language matching the prompt locale)."

    internal val SCREENING_MODEL_CANDIDATES: List<GeminiModelSpec> =
      listOf(
        GeminiModelSpec(modelId = "gemini-3.5-flash-lite", thinkingLevel = "minimal"),
        GeminiModelSpec(modelId = "gemini-4-hydrogen", thinkingLevel = "low"),
        GeminiModelSpec(modelId = "gemini-3.8-flash", thinkingLevel = "low"),
      )

    private val dialPrefixToIso: List<Pair<String, String>> =
      listOf(
        "+351" to "PT",
        "+34" to "ES",
        "+52" to "MX",
        "+54" to "AR",
        "+57" to "CO",
        "+56" to "CL",
        "+51" to "PE",
        "+44" to "GB",
        "+33" to "FR",
        "+49" to "DE",
        "+39" to "IT",
        "+55" to "BR",
        "+86" to "CN",
        "+81" to "JP",
        "+82" to "KR",
        "+7" to "RU",
      )

    fun inferCountryRegion(phoneNumber: String, context: Context? = null): String {
      val clean = phoneNumber.trim().replace(" ", "")
      val effectiveLocale =
        context?.resources?.configuration?.locales?.takeIf { !it.isEmpty }?.get(0)
          ?: Locale.getDefault()

      if (clean.startsWith("+1")) {
        val label =
          if (effectiveLocale.language == "en") "North America"
          else Locale.Builder().setRegion("US").build().getDisplayCountry(effectiveLocale).ifBlank { "North America" }
        return context?.getString(R.string.region_country_code_format, label, "+1")
          ?: "$label (+1)"
      }

      for ((prefix, iso) in dialPrefixToIso) {
        if (clean.startsWith(prefix)) {
          val countryName =
            Locale.Builder().setRegion(iso).build().getDisplayCountry(effectiveLocale).ifBlank { iso }
          return context?.getString(R.string.region_country_code_format, countryName, prefix)
            ?: "$countryName ($prefix)"
        }
      }

      return if (clean.startsWith("+")) {
        val code = clean.take(4)
        context?.getString(R.string.region_international_format, code)
          ?: "International ($code)"
      } else {
        context?.getString(R.string.region_local_national) ?: "Local / National"
      }
    }
  }
}
