package com.rachosol.hypershield.ai

import android.content.Context
import android.util.Log
import com.rachosol.hypershield.R
import com.rachosol.hypershield.data.local.RiskLevel
import java.text.Normalizer
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class SmsPreFilterResult(
  val shouldAnalyze: Boolean,
  val hasSuspiciousUrl: Boolean,
  val matchedKeywords: List<String>,
)

data class SmsSmishingVerdict(
  val isSmishing: Boolean,
  val riskLevel: RiskLevel,
  val brandImpersonated: String?,
  val reason: String,
  val fromAi: Boolean,
)

/**
 * Two-stage Anti-Smishing SMS analyzer with $0/month cost:
 * 1. Instant local pre-filter (zero network / AI usage) checking suspicious URLs, shorteners,
 *    risky TLDs, and common Colombia / LatAm / global smishing lures.
 * 2. Background analysis with the user's optional free Gemini API key (`gemini-3.5-flash-lite`)
 *    requesting strict JSON (`is_smishing`, `risk_level`, `brand_impersonated`, `reason`).
 */
open class SmsSmishingAnalyzer(
  private val context: Context,
  private val geminiClassifier: GeminiCallRiskClassifier,
) {

  open suspend fun analyzeIncomingSms(
    sender: String,
    body: String,
    geminiApiKey: String,
  ): SmsSmishingVerdict? =
    withContext(Dispatchers.IO) {
      val preFilter = runLocalPreFilter(body)
      if (!preFilter.shouldAnalyze) {
        return@withContext null
      }

      val cleanKey = geminiApiKey.trim()
      if (cleanKey.isNotEmpty()) {
        val aiVerdict =
          try {
            withTimeout(SMS_AI_TIMEOUT_MS) {
              val rawResponse =
                geminiClassifier.callGeminiWithFallback(
                  apiKey = cleanKey,
                  prompt = buildSmishingPrompt(sender, body),
                  perAttemptTimeoutMs = SMS_AI_PER_ATTEMPT_TIMEOUT_MS,
                  systemInstructionText = SMS_SYSTEM_INSTRUCTION,
                )
              parseSmishingJson(rawResponse, fromAi = true)
            }
          } catch (e: TimeoutCancellationException) {
            Log.w(TAG, "Gemini SMS smishing analysis timed out after ${SMS_AI_TIMEOUT_MS}ms")
            null
          } catch (e: CancellationException) {
            throw e
          } catch (t: Throwable) {
            Log.w(TAG, "Gemini SMS smishing analysis failed: ${t.javaClass.simpleName}")
            null
          }
        if (aiVerdict != null) {
          return@withContext aiVerdict
        }
      }

      // Offline fallback: flag only when BOTH a suspicious link AND a known lure keyword match
      if (preFilter.hasSuspiciousUrl && preFilter.matchedKeywords.isNotEmpty()) {
        val lureSummary = preFilter.matchedKeywords.take(2).joinToString(", ")
        return@withContext SmsSmishingVerdict(
          isSmishing = true,
          riskLevel = RiskLevel.CAUTION,
          brandImpersonated = detectLikelyBrand(body),
          reason = context.getString(R.string.sms_smishing_local_reason, lureSummary),
          fromAi = false,
        )
      }

      null
    }

  internal fun parseSmishingJson(rawJson: String, fromAi: Boolean): SmsSmishingVerdict {
    val cleaned =
      rawJson
        .trim()
        .removePrefix("```json")
        .removePrefix("```")
        .removeSuffix("```")
        .trim()
    require(cleaned.isNotBlank()) { "Empty smishing JSON response" }

    val obj = JSONObject(cleaned)
    val isSmishing = obj.optBoolean("is_smishing", false)
    val riskRaw = obj.optString("risk_level", if (isSmishing) "HIGH" else "LOW").uppercase(Locale.ROOT)
    val riskLevel =
      when (riskRaw) {
        "HIGH" -> RiskLevel.HIGH
        "MEDIUM", "CAUTION" -> RiskLevel.CAUTION
        else -> if (isSmishing) RiskLevel.CAUTION else RiskLevel.SAFE
      }
    val brand =
      obj.optString("brand_impersonated", "").trim().takeIf {
        it.isNotBlank() &&
          !it.equals("none", ignoreCase = true) &&
          !it.equals("null", ignoreCase = true) &&
          !it.equals("n/a", ignoreCase = true)
      }
    val reason =
      obj.optString("reason", "").trim().ifBlank {
        context.getString(R.string.sms_smishing_default_reason)
      }

    return SmsSmishingVerdict(
      isSmishing = isSmishing,
      riskLevel = riskLevel,
      brandImpersonated = brand,
      reason = reason,
      fromAi = fromAi,
    )
  }

  private fun buildSmishingPrompt(sender: String, body: String): String {
    val lang = context.resources.configuration.locales[0]?.language ?: "es"
    return buildString {
      appendLine("Locale language code: $lang")
      appendLine("SMS sender: $sender")
      appendLine("SMS text: ${body.take(800)}")
      appendLine(
        "Determine if this SMS is smishing/phishing/scam. Return ONLY JSON with keys: is_smishing (boolean), risk_level (LOW, MEDIUM, or HIGH), brand_impersonated (string or empty), reason (short 1-sentence explanation in the locale language)."
      )
    }
  }

  companion object {
    private const val TAG = "SmsSmishingAnalyzer"
    const val SMS_AI_TIMEOUT_MS = 6_000L
    private const val SMS_AI_PER_ATTEMPT_TIMEOUT_MS = 3_500
    internal const val SMS_SYSTEM_INSTRUCTION =
      "You are an anti-smishing SMS security analyst specializing in Latin America (especially Colombia) and global phishing scams. Return valid JSON ONLY with keys: is_smishing (boolean), risk_level (LOW, MEDIUM, or HIGH), brand_impersonated (string or empty), and reason (1 concise sentence in the user's locale language)."

    private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val URL_OR_RISKY_DOMAIN_REGEX =
      Regex(
        """(https?://|www\.|\b(?:bit\.ly|tinyurl\.com|t\.co|cutt\.ly|rb\.gy|shorturl\.at|is\.gd|ow\.ly|s\.id|wa\.me)/\S*|\b[a-z0-9-]+\.(?:top|xyz|click|shop|online|site|vip|icu|buzz|info|co)(?:/\S*|\b))""",
        RegexOption.IGNORE_CASE,
      )

    private val SMISHING_KEYWORDS =
      listOf(
        "paquete retenido",
        "paquete pendiente",
        "entrega fallida",
        "4-72",
        "472",
        "servientrega",
        "coordinadora",
        "interrapidisimo",
        "dian",
        "embargo",
        "nequi",
        "daviplata",
        "bancolombia",
        "davivienda",
        "bbva",
        "scotiabank",
        "cuenta suspendida",
        "cuenta bloqueada",
        "acceso bloqueado",
        "comparendo",
        "simit",
        "fotomulta",
        "multa pendiente",
        "bono",
        "subsidio",
        "renta ciudadana",
        "ingreso solidario",
        "actualiza tus datos",
        "verifica tu cuenta",
        "premio",
        "ganaste",
        "parcel held",
        "account suspended",
        "customs fee",
      )

    private val KNOWN_BRANDS =
      listOf(
        "4-72" to "4-72",
        "472" to "4-72",
        "dian" to "DIAN",
        "nequi" to "Nequi",
        "daviplata" to "Daviplata",
        "bancolombia" to "Bancolombia",
        "davivienda" to "Davivienda",
        "servientrega" to "Servientrega",
        "simit" to "SIMIT",
        "bbva" to "BBVA",
      )

    internal fun normalizeText(input: String): String =
      DIACRITICS_REGEX.replace(Normalizer.normalize(input, Normalizer.Form.NFD), "")
        .lowercase(Locale.ROOT)

    fun runLocalPreFilter(body: String): SmsPreFilterResult {
      val trimmed = body.trim()
      if (trimmed.isEmpty()) {
        return SmsPreFilterResult(
          shouldAnalyze = false,
          hasSuspiciousUrl = false,
          matchedKeywords = emptyList(),
        )
      }
      val normalized = normalizeText(trimmed)
      val hasUrl = URL_OR_RISKY_DOMAIN_REGEX.containsMatchIn(normalized)
      val matchedKeywords = SMISHING_KEYWORDS.filter { normalized.contains(it) }
      return SmsPreFilterResult(
        shouldAnalyze = hasUrl || matchedKeywords.isNotEmpty(),
        hasSuspiciousUrl = hasUrl,
        matchedKeywords = matchedKeywords,
      )
    }

    internal fun detectLikelyBrand(body: String): String? {
      val normalized = normalizeText(body)
      return KNOWN_BRANDS.firstOrNull { (token, _) -> normalized.contains(token) }?.second
    }
  }
}
