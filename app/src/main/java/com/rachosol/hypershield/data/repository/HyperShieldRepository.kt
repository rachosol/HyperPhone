package com.rachosol.hypershield.data.repository

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.util.Log
import androidx.core.content.ContextCompat
import com.rachosol.hypershield.R
import com.rachosol.hypershield.ai.GeminiCallRiskClassifier
import com.rachosol.hypershield.ai.IncomingCallMetadata
import com.rachosol.hypershield.ai.NoGeminiApiKeyException
import com.rachosol.hypershield.data.local.CallDirection
import com.rachosol.hypershield.data.local.CallLogDao
import com.rachosol.hypershield.data.local.CallLogEntity
import com.rachosol.hypershield.data.local.PhoneReputationCacheDao
import com.rachosol.hypershield.data.local.PhoneReputationCacheEntity
import com.rachosol.hypershield.data.local.ReputationStatus
import com.rachosol.hypershield.data.local.RiskLevel
import com.rachosol.hypershield.data.local.RuleAction
import com.rachosol.hypershield.data.local.RuleType
import com.rachosol.hypershield.data.local.SmartBlockRuleDao
import com.rachosol.hypershield.data.local.SmartBlockRuleEntity
import com.rachosol.hypershield.data.local.SpamReputationDao
import com.rachosol.hypershield.data.local.SpamReputationEntity
import com.rachosol.hypershield.data.local.StirShakenStatus
import com.rachosol.hypershield.data.network.IpQualityScoreClient
import com.rachosol.hypershield.data.network.IpqsLookupResult
import com.rachosol.hypershield.data.preferences.PrivacyPreferences
import com.rachosol.hypershield.data.preferences.PrivacySettings
import java.text.Normalizer
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext

data class PendingReevaluationSummary(
  val analyzedCount: Int,
  val movedToBlockedCount: Int,
)

class HyperShieldRepository(
  private val context: Context,
  private val callLogDao: CallLogDao,
  private val ruleDao: SmartBlockRuleDao,
  private val reputationDao: SpamReputationDao,
  private val privacyPreferences: PrivacyPreferences,
  private val aiClassifier: GeminiCallRiskClassifier? = null,
  private val reputationCacheDao: PhoneReputationCacheDao? = null,
  private val ipqsClient: IpQualityScoreClient? = null,
) {
  val callLogs: Flow<List<CallLogEntity>> = callLogDao.observeAllLogs()
  val blockRules: Flow<List<SmartBlockRuleEntity>> = ruleDao.observeAllRules()
  val spamReputations: Flow<List<SpamReputationEntity>> = reputationDao.observeAllReputation()
  val privacySettings: Flow<PrivacySettings> = privacyPreferences.settingsFlow
  val activeReputationCacheCount: Flow<Int> =
    reputationCacheDao?.observeValidCount(System.currentTimeMillis()) ?: flowOf(0)

  suspend fun clearReputationCache() = withContext(Dispatchers.IO) { reputationCacheDao?.clearAll() }

  /**
   * Executes a live 5-second diagnostic lookup against IPQualityScore using the provided API key.
   * Any valid response (`success = true`) is immediately cached in Room for 30 days.
   */
  suspend fun testIpqsApiKey(
    apiKey: String,
    testPhoneNumber: String = IpQualityScoreClient.DIAGNOSTIC_TEST_PHONE_CO,
  ): IpqsLookupResult =
    withContext(Dispatchers.IO) {
      val cleanKey = apiKey.trim()
      if (cleanKey.isEmpty()) {
        return@withContext IpqsLookupResult.Failure(
          context.getString(R.string.ipqs_test_key_missing)
        )
      }
      val client =
        ipqsClient
          ?: return@withContext IpqsLookupResult.Failure("IPQualityScore client unavailable")
      val e164Key = IpQualityScoreClient.normalizeToE164(testPhoneNumber)
      val outcome =
        client.lookupPhoneDetailed(
          normalizedE164 = e164Key,
          apiKey = cleanKey,
          timeoutMs = IpQualityScoreClient.IPQS_DIAGNOSTIC_TIMEOUT_MS,
        )
      if (outcome is IpqsLookupResult.Success) {
        val nowMillis = System.currentTimeMillis()
        val rep = outcome.reputation
        reputationCacheDao?.upsert(
          PhoneReputationCacheEntity(
            normalizedE164 = e164Key,
            phoneNumber = testPhoneNumber.trim(),
            fraudScore = rep.fraudScore,
            isVoip = rep.isVoip,
            carrier = rep.carrier,
            riskLevel = rep.riskLevel,
            reason = rep.reason,
            cachedAt = nowMillis,
            expiresAt = nowMillis + IpQualityScoreClient.CACHE_TTL_30_DAYS_MS,
          )
        )
      }
      outcome
    }

  /**
   * Re-evaluates pending suspicious calls (calls in Caution/Suspicious state without a manual
   * whitelist/blacklist decision) in background using 30-day Cache -> IPQualityScore (5s) ->
   * Gemini AI. Confirmed high-risk numbers (fraud_score >= 85, VoIP, or High Risk AI) are
   * automatically promoted to Blocked and added to the Blacklist.
   */
  suspend fun reevaluatePendingSuspiciousCalls(): PendingReevaluationSummary =
    withContext(Dispatchers.IO) {
      val settings = privacyPreferences.getCurrentSettings()
      val allLogs = callLogDao.getAllLogsOnce()
      val allReputations = reputationDao.getAllOnce()
      val pendingGroups = findPendingSuspiciousGroups(allLogs, allReputations)
      if (pendingGroups.isEmpty()) {
        return@withContext PendingReevaluationSummary(analyzedCount = 0, movedToBlockedCount = 0)
      }

      var analyzedCount = 0
      var movedToBlockedCount = 0
      val currentHourOfDay = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)

      for (groupLogs in pendingGroups) {
        analyzedCount++
        val representativeLog = groupLogs.first()
        val cleanNumber = representativeLog.phoneNumber.trim()
        val e164Key = IpQualityScoreClient.normalizeToE164(cleanNumber)
        val nowMillis = System.currentTimeMillis()

        var confirmedHighReason: String? = null
        var confirmedHighSource: String? = null

        // 1. Check 30-day Room cache first (0 API usage)
        val cachedEntry =
          if (e164Key.isNotEmpty()) {
            reputationCacheDao?.findValidByE164(e164Key, nowMillis)
          } else {
            null
          }

        if (cachedEntry != null) {
          if (isHighRiskIpqs(cachedEntry.fraudScore, cachedEntry.isVoip, cachedEntry.riskLevel)) {
            confirmedHighReason = cachedEntry.reason
            confirmedHighSource = "CACHE_30D"
          }
        } else if (
          e164Key.isNotEmpty() && settings.ipqsApiKey.isNotBlank() && ipqsClient != null
        ) {
          // 2. Query IPQualityScore with generous 5s diagnostic timeout & cache 30 days
          val ipqsOutcome =
            try {
              ipqsClient.lookupPhoneDetailed(
                normalizedE164 = e164Key,
                apiKey = settings.ipqsApiKey,
                timeoutMs = IpQualityScoreClient.IPQS_DIAGNOSTIC_TIMEOUT_MS,
              )
            } catch (e: Exception) {
              IpqsLookupResult.Failure(e.localizedMessage ?: e.javaClass.simpleName)
            }
          if (ipqsOutcome is IpqsLookupResult.Success) {
            val rep = ipqsOutcome.reputation
            reputationCacheDao?.upsert(
              PhoneReputationCacheEntity(
                normalizedE164 = e164Key,
                phoneNumber = cleanNumber,
                fraudScore = rep.fraudScore,
                isVoip = rep.isVoip,
                carrier = rep.carrier,
                riskLevel = rep.riskLevel,
                reason = rep.reason,
                cachedAt = nowMillis,
                expiresAt = nowMillis + IpQualityScoreClient.CACHE_TTL_30_DAYS_MS,
              )
            )
            if (isHighRiskIpqs(rep.fraudScore, rep.isVoip, rep.riskLevel)) {
              confirmedHighReason = rep.reason
              confirmedHighSource = "IPQUALITYSCORE"
            }
          }
        }

        // 3. Fallback to Gemini AI if not already confirmed high risk and Gemini is configured
        if (
          confirmedHighReason == null &&
            settings.aiScreeningEnabled &&
            aiClassifier != null &&
            settings.geminiApiKey.isNotBlank()
        ) {
          val countryRegion =
            representativeLog.countryRegion
              ?: GeminiCallRiskClassifier.inferCountryRegion(cleanNumber, context)
          val recent24hCount =
            callLogDao.countRecentCallsSince(cleanNumber, nowMillis - 24L * 3600_000L)
          val metadata =
            IncomingCallMetadata(
              phoneNumber = cleanNumber,
              countryRegion = countryRegion,
              hourOfDay = currentHourOfDay,
              recentCallCount24h = recent24hCount,
              cnapDisplayName = representativeLog.cnapLabel,
              stirShakenStatus = representativeLog.stirShakenStatus,
            )
          val aiResult =
            try {
              aiClassifier.evaluateForDiagnostics(metadata, settings.geminiApiKey).getOrNull()
            } catch (_: Exception) {
              null
            }
          if (aiResult != null && aiResult.riskLevel == RiskLevel.HIGH) {
            confirmedHighReason = "${aiResult.category}: ${aiResult.reason}"
            confirmedHighSource = "GEMINI_AI"
          }
        }

        if (confirmedHighReason != null && confirmedHighSource != null) {
          val distinctNumbers = groupLogs.map { it.phoneNumber }.distinct()
          for (rawNum in distinctNumbers) {
            callLogDao.promoteSuspiciousLogsToBlocked(
              number = rawNum,
              newDirection = CallDirection.BLOCKED,
              newRisk = RiskLevel.HIGH,
              reason = confirmedHighReason,
              source = confirmedHighSource,
            )
          }
          val normalizedKey = normalizePhone(cleanNumber).ifEmpty { cleanNumber.lowercase() }
          reputationDao.upsert(
            SpamReputationEntity(
              normalizedNumber = normalizedKey,
              phoneNumber = cleanNumber,
              status = ReputationStatus.SPAM_REPORTED,
              reason = confirmedHighReason,
              reportCount = 1,
            )
          )
          movedToBlockedCount++
        }
      }

      PendingReevaluationSummary(
        analyzedCount = analyzedCount,
        movedToBlockedCount = movedToBlockedCount,
      )
    }

  suspend fun isSenderWhitelisted(phoneNumber: String): Boolean =
    withContext(Dispatchers.IO) {
      val clean = phoneNumber.trim()
      if (clean.isEmpty()) return@withContext false
      val normalized = normalizePhone(clean)
      findMatchingReputation(clean, normalized)?.status == ReputationStatus.WHITELISTED
    }

  suspend fun persistSmsSmishingAlert(
    sender: String,
    brandImpersonated: String?,
    reason: String,
    riskLevel: RiskLevel,
    source: String,
    messagePreview: String,
    timestamp: Long = System.currentTimeMillis(),
  ): Long =
    withContext(Dispatchers.IO) {
      val cleanSender = sender.trim().ifEmpty { context.getString(R.string.hidden_number_label) }
      val direction =
        if (riskLevel == RiskLevel.HIGH) CallDirection.BLOCKED else CallDirection.SCREENED_CAUTION
      val log =
        CallLogEntity(
          phoneNumber = cleanSender,
          contactName = null,
          direction = direction,
          timestamp = timestamp,
          cnapLabel = brandImpersonated?.trim()?.takeIf { it.isNotBlank() },
          countryRegion = GeminiCallRiskClassifier.inferCountryRegion(cleanSender, context),
          classificationSource = source,
          screeningReason = reason,
          stirShakenStatus = StirShakenStatus.NOT_VERIFIED,
          riskLevel = riskLevel,
          blockReason = messagePreview.take(180),
        )
      callLogDao.insertLog(log)
    }

  suspend fun updatePrivacySettings(transform: (PrivacySettings) -> PrivacySettings) {
    privacyPreferences.updateSettings(transform)
  }

  suspend fun addSmartRule(
    label: String,
    pattern: String,
    ruleType: RuleType,
    action: RuleAction,
  ): Long =
    withContext(Dispatchers.IO) {
      ruleDao.insertRule(
        SmartBlockRuleEntity(
          label = label.trim(),
          pattern = pattern.trim(),
          ruleType = ruleType,
          action = action,
        )
      )
    }

  suspend fun toggleRuleEnabled(rule: SmartBlockRuleEntity) =
    withContext(Dispatchers.IO) { ruleDao.updateRule(rule.copy(isEnabled = !rule.isEnabled)) }

  suspend fun deleteRule(id: Long) = withContext(Dispatchers.IO) { ruleDao.deleteRuleById(id) }

  suspend fun deleteCallLog(id: Long) = withContext(Dispatchers.IO) { callLogDao.deleteLogById(id) }

  suspend fun deleteCallLogs(ids: List<Long>) =
    withContext(Dispatchers.IO) {
      if (ids.isNotEmpty()) callLogDao.deleteLogsByIds(ids)
    }

  suspend fun clearAllLogs() = withContext(Dispatchers.IO) { callLogDao.clearAllLogs() }

  suspend fun markNumberAsSafe(phoneNumber: String, note: String? = null) =
    withContext(Dispatchers.IO) {
      val clean = phoneNumber.trim()
      if (clean.isBlank()) return@withContext
      val normalized = normalizePhone(clean).ifEmpty { clean.lowercase() }
      val effectiveReason =
        note?.trim()?.takeIf { it.isNotEmpty() } ?: context.getString(R.string.reputation_marked_safe)
      reputationDao.upsert(
        SpamReputationEntity(
          normalizedNumber = normalized,
          phoneNumber = clean,
          status = ReputationStatus.WHITELISTED,
          reason = effectiveReason,
          reportCount = 1,
          updatedAt = System.currentTimeMillis(),
        )
      )
      callLogDao.updateReputationForNumber(
        number = clean,
        newDirection = CallDirection.SCREENED_ALLOWED,
        newRisk = RiskLevel.SAFE,
        reason = effectiveReason,
      )
    }

  suspend fun reportNumberAsSpam(phoneNumber: String, reason: String? = null) =
    withContext(Dispatchers.IO) {
      val clean = phoneNumber.trim()
      if (clean.isBlank()) return@withContext
      val normalized = normalizePhone(clean).ifEmpty { clean.lowercase() }
      val existing = reputationDao.findByNormalized(normalized)
      val effectiveReason =
        reason?.trim()?.takeIf { it.isNotEmpty() }
          ?: context.getString(R.string.reputation_reported_spam)
      reputationDao.upsert(
        SpamReputationEntity(
          normalizedNumber = normalized,
          phoneNumber = clean,
          status = ReputationStatus.SPAM_REPORTED,
          reason = effectiveReason,
          reportCount = (existing?.reportCount ?: 0) + 1,
          updatedAt = System.currentTimeMillis(),
        )
      )
      callLogDao.updateReputationForNumber(
        number = clean,
        newDirection = CallDirection.BLOCKED,
        newRisk = RiskLevel.HIGH,
        reason = effectiveReason,
      )
    }

  suspend fun deleteReputation(normalizedNumber: String) =
    withContext(Dispatchers.IO) { reputationDao.deleteByNormalized(normalizedNumber) }

  /**
   * Lightweight, read-only in-memory lookup against Android's ContactsProvider (`PhoneLookup`) to
   * recognize saved contacts and let them ring normally. Never writes or caches contact records.
   */
  internal fun lookupSystemContactByNumber(phoneNumber: String): KnownContact? {
    val clean = phoneNumber.trim()
    if (clean.isEmpty() || isHiddenPhoneNumber(clean)) return null
    val hasPermission =
      ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
        PackageManager.PERMISSION_GRANTED
    if (!hasPermission) return null

    return try {
      val lookupUri =
        Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(clean))
      val projection =
        arrayOf(
          ContactsContract.PhoneLookup.DISPLAY_NAME,
          ContactsContract.PhoneLookup.STARRED,
        )
      context.contentResolver.query(lookupUri, projection, null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
          val nameIdx = cursor.getColumnIndex(ContactsContract.PhoneLookup.DISPLAY_NAME)
          val starredIdx = cursor.getColumnIndex(ContactsContract.PhoneLookup.STARRED)
          val displayName = if (nameIdx >= 0) cursor.getString(nameIdx)?.trim().orEmpty() else ""
          val isStarred = if (starredIdx >= 0) cursor.getInt(starredIdx) == 1 else false
          KnownContact(
            displayName = displayName.ifEmpty { clean },
            isStarred = isStarred,
          )
        } else {
          null
        }
      }
    } catch (e: SecurityException) {
      Log.w(TAG, "READ_CONTACTS permission unavailable during PhoneLookup", e)
      null
    } catch (e: Exception) {
      Log.w(TAG, "System contact PhoneLookup failed", e)
      null
    }
  }

  /**
   * Pre-ring screening engine executed inside [com.rachosol.hypershield.service.HyperCallScreeningService].
   * Always returns a deterministic verdict within Android's 5-second budget.
   */
  suspend fun evaluateIncomingCall(
    phoneNumber: String,
    stirShakenStatus: StirShakenStatus,
    cnapDisplayName: String? = null,
    currentHourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
  ): ScreeningVerdict =
    withContext(Dispatchers.IO) {
      val settings = privacyPreferences.getCurrentSettings()
      val cleanNumber = phoneNumber.trim()
      val normalized = normalizePhone(cleanNumber)
      val countryRegion = GeminiCallRiskClassifier.inferCountryRegion(cleanNumber, context)

      // 1. Manual Whitelist / Blacklist reputation takes absolute priority
      val reputation = findMatchingReputation(cleanNumber, normalized)
      if (reputation?.status == ReputationStatus.WHITELISTED) {
        return@withContext ScreeningVerdict.Allow(
          matchedContact = lookupSystemContactByNumber(cleanNumber),
          reason = context.getString(R.string.verdict_contact_allowed),
          riskLevel = RiskLevel.SAFE,
          source = "WHITELIST",
          countryRegion = countryRegion,
          cnapLabel = cnapDisplayName,
        )
      }
      if (reputation?.status == ReputationStatus.SPAM_REPORTED) {
        return@withContext ScreeningVerdict.Block(
          reason = reputation.reason.ifBlank { context.getString(R.string.reputation_reported_spam) },
          riskLevel = RiskLevel.HIGH,
          source = "BLACKLIST",
          countryRegion = countryRegion,
          cnapLabel = cnapDisplayName,
        )
      }

      // 2. Lightweight read-only system contacts lookup (saved contacts are allowed)
      val matchedContact = lookupSystemContactByNumber(cleanNumber)
      if (matchedContact != null) {
        return@withContext ScreeningVerdict.Allow(
          matchedContact = matchedContact,
          reason = context.getString(R.string.verdict_contact_allowed),
          riskLevel = RiskLevel.SAFE,
          source = "CONTACTS",
          countryRegion = countryRegion,
          cnapLabel = cnapDisplayName,
        )
      }

      // 3. Hidden / Private / Unknown caller ID
      if (settings.blockHiddenNumbers && isHiddenPhoneNumber(cleanNumber)) {
        return@withContext ScreeningVerdict.Block(
          reason = context.getString(R.string.verdict_hidden_block),
          riskLevel = RiskLevel.HIGH,
          source = "HIDDEN_SHIELD",
          countryRegion = countryRegion,
          cnapLabel = cnapDisplayName,
        )
      }

      // 4. STIR/SHAKEN Anti-Spoofing check (explicit FAILED always elevates risk to HIGH)
      if (stirShakenStatus == StirShakenStatus.FAILED) {
        val reason = context.getString(R.string.verdict_stir_block)
        return@withContext if (settings.blockFailedStirShaken || settings.autoBlockHighRisk) {
          ScreeningVerdict.Block(
            reason = reason,
            riskLevel = RiskLevel.HIGH,
            source = "STIR_SHAKEN",
            countryRegion = countryRegion,
            cnapLabel = cnapDisplayName,
          )
        } else {
          ScreeningVerdict.WarnMedium(
            reason = reason,
            riskLevel = RiskLevel.HIGH,
            source = "STIR_SHAKEN",
            countryRegion = countryRegion,
            cnapLabel = cnapDisplayName,
          )
        }
      }

      // 5. Custom Smart Rules (Exact, Prefix, International)
      val matchedRule = findMatchingRule(cleanNumber, normalized)
      if (matchedRule != null) {
        ruleDao.incrementHitCount(matchedRule.id)
        return@withContext when (matchedRule.action) {
          RuleAction.REJECT ->
            ScreeningVerdict.Block(
              reason = context.getString(R.string.verdict_rule_block, matchedRule.label),
              riskLevel = RiskLevel.HIGH,
              source = "SMART_RULE",
              countryRegion = countryRegion,
              cnapLabel = cnapDisplayName,
            )
          RuleAction.SCREEN_CAUTION ->
            if (settings.blockSuspiciousCalls) {
              ScreeningVerdict.Block(
                reason = context.getString(R.string.verdict_rule_caution, matchedRule.label),
                riskLevel = RiskLevel.CAUTION,
                source = "SMART_RULE",
                countryRegion = countryRegion,
                cnapLabel = cnapDisplayName,
              )
            } else {
              ScreeningVerdict.WarnMedium(
                reason = context.getString(R.string.verdict_rule_caution, matchedRule.label),
                riskLevel = RiskLevel.CAUTION,
                source = "SMART_RULE",
                countryRegion = countryRegion,
                cnapLabel = cnapDisplayName,
              )
            }
          RuleAction.ALLOW ->
            ScreeningVerdict.Allow(
              matchedContact = null,
              reason = context.getString(R.string.verdict_rule_allow, matchedRule.label),
              riskLevel = RiskLevel.SAFE,
              source = "SMART_RULE",
              countryRegion = countryRegion,
              cnapLabel = cnapDisplayName,
            )
        }
      }

      // 5b. Carrier Network / Caller ID (CNAP) regulatory & warning labels (100% offline)
      val cleanCnap = cnapDisplayName?.trim()?.takeIf { it.isNotBlank() }
      val cnapRisk = classifyCarrierCnapLabel(cleanCnap)
      if (cleanCnap != null && cnapRisk != null) {
        return@withContext mapClassificationToVerdict(
          riskLevel = cnapRisk,
          reason = context.getString(R.string.verdict_carrier_label, cleanCnap),
          source = "CARRIER_CNAP",
          countryRegion = countryRegion,
          cnapDisplayName = cleanCnap,
          settings = settings,
        )
      }

      // 5c. High-risk Wangiri international prefixes (instant offline decision, 0 API usage)
      if (isWangiriInternationalPrefix(cleanNumber)) {
        return@withContext mapClassificationToVerdict(
          riskLevel = RiskLevel.HIGH,
          reason = context.getString(R.string.verdict_wangiri_intl),
          source = "WANGIRI_SHIELD",
          countryRegion = countryRegion,
          cnapDisplayName = cnapDisplayName,
          settings = settings,
        )
      }

      // 6. Smart Quiet Hours (non-contact unknown callers)
      if (
        settings.quietHoursEnabled &&
          isWithinQuietHours(
            currentHourOfDay,
            settings.quietHoursStartHour,
            settings.quietHoursEndHour,
          )
      ) {
        return@withContext ScreeningVerdict.Block(
          reason = context.getString(R.string.verdict_quiet_hours),
          riskLevel = RiskLevel.CAUTION,
          source = "QUIET_HOURS",
          countryRegion = countryRegion,
          cnapLabel = cnapDisplayName,
        )
      }

      // 7. Unknown International Prefixes
      if (settings.blockInternationalUnknown && isUnknownInternationalNumber(cleanNumber)) {
        return@withContext ScreeningVerdict.Block(
          reason = context.getString(R.string.verdict_intl_unknown),
          riskLevel = RiskLevel.HIGH,
          source = "INTERNATIONAL_SHIELD",
          countryRegion = countryRegion,
          cnapLabel = cnapDisplayName,
        )
      }

      // 7b. 30-Day Local Room Reputation Cache (0 API usage when valid entry exists)
      val e164Key = IpQualityScoreClient.normalizeToE164(cleanNumber)
      val nowMillis = System.currentTimeMillis()
      val cachedEntry =
        if (e164Key.isNotEmpty() && !isHiddenPhoneNumber(cleanNumber)) {
          reputationCacheDao?.findValidByE164(e164Key, nowMillis)
        } else {
          null
        }
      if (cachedEntry != null) {
        val effectiveRisk =
          if (isHighRiskIpqs(cachedEntry.fraudScore, cachedEntry.isVoip, cachedEntry.riskLevel)) {
            RiskLevel.HIGH
          } else {
            cachedEntry.riskLevel
          }
        return@withContext mapClassificationToVerdict(
          riskLevel = effectiveRisk,
          reason = cachedEntry.reason,
          source = "CACHE_30D",
          countryRegion = countryRegion,
          cnapDisplayName = cnapDisplayName,
          settings = settings,
        )
      }

      // 7c. Optional IPQualityScore Free Tier lookup (2,500 ms timeout; caches 30 days)
      if (
        e164Key.isNotEmpty() &&
          !isHiddenPhoneNumber(cleanNumber) &&
          settings.ipqsApiKey.isNotBlank() &&
          ipqsClient != null
      ) {
        val ipqsOutcome =
          try {
            ipqsClient.lookupPhoneDetailed(
              normalizedE164 = e164Key,
              apiKey = settings.ipqsApiKey,
              timeoutMs = IpQualityScoreClient.IPQS_CALL_SCREENING_TIMEOUT_MS,
            )
          } catch (e: Exception) {
            Log.w(TAG, "IPQualityScore lookup failed; continuing without blocking", e)
            IpqsLookupResult.Failure(e.localizedMessage ?: e.javaClass.simpleName)
          }
        when (ipqsOutcome) {
          is IpqsLookupResult.Success -> {
            val ipqsResult = ipqsOutcome.reputation
            reputationCacheDao?.upsert(
              PhoneReputationCacheEntity(
                normalizedE164 = e164Key,
                phoneNumber = cleanNumber,
                fraudScore = ipqsResult.fraudScore,
                isVoip = ipqsResult.isVoip,
                carrier = ipqsResult.carrier,
                riskLevel = ipqsResult.riskLevel,
                reason = ipqsResult.reason,
                cachedAt = nowMillis,
                expiresAt = nowMillis + IpQualityScoreClient.CACHE_TTL_30_DAYS_MS,
              )
            )
            val effectiveRisk =
              if (isHighRiskIpqs(ipqsResult.fraudScore, ipqsResult.isVoip, ipqsResult.riskLevel)) {
                RiskLevel.HIGH
              } else {
                ipqsResult.riskLevel
              }
            return@withContext mapClassificationToVerdict(
              riskLevel = effectiveRisk,
              reason = ipqsResult.reason,
              source = "IPQUALITYSCORE",
              countryRegion = countryRegion,
              cnapDisplayName = cnapDisplayName,
              settings = settings,
            )
          }
          is IpqsLookupResult.Failure -> {
            Log.w(
              TAG,
              "IPQualityScore call screening skipped (${ipqsOutcome.errorMessage}); continuing",
            )
          }
        }
      }

      val recent24hCount =
        callLogDao.countRecentCallsSince(cleanNumber, System.currentTimeMillis() - 24L * 3600_000L)
      val metadata =
        IncomingCallMetadata(
          phoneNumber = cleanNumber,
          countryRegion = countryRegion,
          hourOfDay = currentHourOfDay,
          recentCallCount24h = recent24hCount,
          cnapDisplayName = cnapDisplayName,
          stirShakenStatus = stirShakenStatus,
        )

      // 8. Optional Gemini AI risk classifier (1.5s timeout; skipped offline if API key is blank)
      if (settings.aiScreeningEnabled && aiClassifier != null && settings.geminiApiKey.isNotBlank()) {
        val aiResult =
          try {
            aiClassifier.classifyForCallScreening(metadata, settings.geminiApiKey)
          } catch (e: Exception) {
            Log.w(TAG, "Gemini classification error; using local heuristic fallback", e)
            null
          }
        if (aiResult != null) {
          return@withContext mapClassificationToVerdict(
            riskLevel = aiResult.riskLevel,
            reason = "${aiResult.category}: ${aiResult.reason}",
            source = "GEMINI_AI",
            countryRegion = countryRegion,
            cnapDisplayName = cnapDisplayName,
            settings = settings,
          )
        }
      }

      // 9. Deterministic 100% free & offline heuristic engine
      evaluateHeuristicFallback(metadata, settings)
    }

  /**
   * Persists a screening verdict into the local Filtering history database on [Dispatchers.IO].
   */
  suspend fun persistScreeningVerdict(
    phoneNumber: String,
    stirShakenStatus: StirShakenStatus,
    verdict: ScreeningVerdict,
    timestamp: Long = System.currentTimeMillis(),
  ): Long =
    withContext(Dispatchers.IO) {
      val cleanNumber =
        phoneNumber.trim().ifEmpty { context.getString(R.string.hidden_number_label) }
      val log =
        when (verdict) {
          is ScreeningVerdict.Block ->
            CallLogEntity(
              phoneNumber = cleanNumber,
              contactName = null,
              direction = CallDirection.BLOCKED,
              timestamp = timestamp,
              cnapLabel = verdict.cnapLabel,
              countryRegion = verdict.countryRegion.ifBlank { null },
              classificationSource = verdict.source,
              screeningReason = verdict.reason,
              stirShakenStatus = stirShakenStatus,
              riskLevel = verdict.riskLevel,
              blockReason = verdict.reason,
            )
          is ScreeningVerdict.WarnMedium ->
            CallLogEntity(
              phoneNumber = cleanNumber,
              contactName = null,
              direction = CallDirection.SCREENED_CAUTION,
              timestamp = timestamp,
              cnapLabel = verdict.cnapLabel,
              countryRegion = verdict.countryRegion.ifBlank { null },
              classificationSource = verdict.source,
              screeningReason = verdict.reason,
              stirShakenStatus = stirShakenStatus,
              riskLevel = verdict.riskLevel,
              blockReason = verdict.reason,
            )
          is ScreeningVerdict.Allow ->
            CallLogEntity(
              phoneNumber = cleanNumber,
              contactName = verdict.matchedContact?.displayName,
              direction = CallDirection.SCREENED_ALLOWED,
              timestamp = timestamp,
              cnapLabel = verdict.cnapLabel,
              countryRegion = verdict.countryRegion.ifBlank { null },
              classificationSource = verdict.source,
              screeningReason = verdict.reason,
              stirShakenStatus = stirShakenStatus,
              riskLevel = verdict.riskLevel,
              blockReason = null,
            )
        }
      callLogDao.insertLog(log)
    }

  /**
   * Executes the full real screening chain for the interactive Call Screening Simulator with a
   * step-by-step trace. Never throws: wraps Gemini in try/catch (1.5s timeout) and falls back
   * cleanly to the local heuristic engine when offline or without an API key.
   */
  suspend fun simulateIncomingCallEvaluation(
    phoneNumber: String,
    stirShakenStatus: StirShakenStatus,
    cnapDisplayName: String? = null,
    currentHourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
  ): ScreeningSimulationResult =
    withContext(Dispatchers.IO) {
      val settings = privacyPreferences.getCurrentSettings()
      val cleanNumber = phoneNumber.trim()
      val normalized = normalizePhone(cleanNumber)
      val countryRegion = GeminiCallRiskClassifier.inferCountryRegion(cleanNumber, context)
      val steps = mutableListOf<ScreeningTraceStep>()

      fun finish(
        verdict: ScreeningVerdict,
        geminiSummary: String? = null,
      ): ScreeningSimulationResult =
        ScreeningSimulationResult(
          phoneNumber = cleanNumber.ifBlank { context.getString(R.string.hidden_number_label) },
          cnapDisplayName = cnapDisplayName?.trim()?.takeIf { it.isNotEmpty() },
          stirShakenStatus = stirShakenStatus,
          countryRegion = countryRegion,
          steps = steps.toList(),
          geminiSummary = geminiSummary,
          verdict = verdict,
        )

      // Step 1: Whitelist & Contacts
      val reputation = findMatchingReputation(cleanNumber, normalized)
      val matchedContact = lookupSystemContactByNumber(cleanNumber)
      if (reputation?.status == ReputationStatus.WHITELISTED) {
        val verdict =
          ScreeningVerdict.Allow(
            matchedContact = matchedContact,
            reason = context.getString(R.string.verdict_contact_allowed),
            riskLevel = RiskLevel.SAFE,
            source = "WHITELIST",
            countryRegion = countryRegion,
            cnapLabel = cnapDisplayName,
          )
        steps.add(
          ScreeningTraceStep(
            stageKey = "WHITELIST",
            title = context.getString(R.string.sim_stage_whitelist),
            detail = verdict.reason,
            outcome = ScreeningStepOutcome.MATCHED_ALLOW,
          )
        )
        return@withContext finish(verdict)
      } else if (reputation?.status == ReputationStatus.SPAM_REPORTED) {
        steps.add(
          ScreeningTraceStep(
            stageKey = "WHITELIST",
            title = context.getString(R.string.sim_stage_whitelist),
            detail = context.getString(R.string.sim_detail_not_matched),
            outcome = ScreeningStepOutcome.PASSED,
          )
        )
        val verdict =
          ScreeningVerdict.Block(
            reason = reputation.reason.ifBlank { context.getString(R.string.reputation_reported_spam) },
            riskLevel = RiskLevel.HIGH,
            source = "BLACKLIST",
            countryRegion = countryRegion,
            cnapLabel = cnapDisplayName,
          )
        steps.add(
          ScreeningTraceStep(
            stageKey = "BLACKLIST",
            title = context.getString(R.string.sim_stage_blacklist),
            detail = verdict.reason,
            outcome = ScreeningStepOutcome.MATCHED_BLOCK,
          )
        )
        return@withContext finish(verdict)
      } else if (matchedContact != null) {
        val verdict =
          ScreeningVerdict.Allow(
            matchedContact = matchedContact,
            reason = context.getString(R.string.verdict_contact_allowed),
            riskLevel = RiskLevel.SAFE,
            source = "CONTACTS",
            countryRegion = countryRegion,
            cnapLabel = cnapDisplayName,
          )
        steps.add(
          ScreeningTraceStep(
            stageKey = "WHITELIST",
            title = context.getString(R.string.sim_stage_whitelist),
            detail = "${matchedContact.displayName} • ${verdict.reason}",
            outcome = ScreeningStepOutcome.MATCHED_ALLOW,
          )
        )
        return@withContext finish(verdict)
      } else {
        steps.add(
          ScreeningTraceStep(
            stageKey = "WHITELIST",
            title = context.getString(R.string.sim_stage_whitelist),
            detail = context.getString(R.string.sim_detail_not_matched),
            outcome = ScreeningStepOutcome.PASSED,
          )
        )
        steps.add(
          ScreeningTraceStep(
            stageKey = "BLACKLIST",
            title = context.getString(R.string.sim_stage_blacklist),
            detail = context.getString(R.string.sim_detail_not_matched),
            outcome = ScreeningStepOutcome.PASSED,
          )
        )
      }

      // Step 2: Hidden number check
      if (settings.blockHiddenNumbers && isHiddenPhoneNumber(cleanNumber)) {
        val verdict =
          ScreeningVerdict.Block(
            reason = context.getString(R.string.verdict_hidden_block),
            riskLevel = RiskLevel.HIGH,
            source = "HIDDEN_SHIELD",
            countryRegion = countryRegion,
            cnapLabel = cnapDisplayName,
          )
        steps.add(
          ScreeningTraceStep(
            stageKey = "HIDDEN",
            title = context.getString(R.string.sim_stage_hidden),
            detail = verdict.reason,
            outcome = ScreeningStepOutcome.MATCHED_BLOCK,
          )
        )
        return@withContext finish(verdict)
      } else {
        steps.add(
          ScreeningTraceStep(
            stageKey = "HIDDEN",
            title = context.getString(R.string.sim_stage_hidden),
            detail =
              if (settings.blockHiddenNumbers) context.getString(R.string.sim_detail_not_matched)
              else context.getString(R.string.sim_detail_disabled),
            outcome =
              if (settings.blockHiddenNumbers) ScreeningStepOutcome.PASSED
              else ScreeningStepOutcome.SKIPPED,
          )
        )
      }

      // Step 3: STIR/SHAKEN Anti-Spoofing (hide neutral NOT_VERIFIED; FAILED always elevates to HIGH)
      when (stirShakenStatus) {
        StirShakenStatus.FAILED -> {
          val reason = context.getString(R.string.verdict_stir_block)
          val verdict =
            if (settings.blockFailedStirShaken || settings.autoBlockHighRisk) {
              ScreeningVerdict.Block(
                reason = reason,
                riskLevel = RiskLevel.HIGH,
                source = "STIR_SHAKEN",
                countryRegion = countryRegion,
                cnapLabel = cnapDisplayName,
              )
            } else {
              ScreeningVerdict.WarnMedium(
                reason = reason,
                riskLevel = RiskLevel.HIGH,
                source = "STIR_SHAKEN",
                countryRegion = countryRegion,
                cnapLabel = cnapDisplayName,
              )
            }
          steps.add(
            ScreeningTraceStep(
              stageKey = "STIR_SHAKEN",
              title = context.getString(R.string.sim_stage_stir),
              detail = reason,
              outcome = outcomeForVerdict(verdict),
            )
          )
          return@withContext finish(verdict)
        }
        StirShakenStatus.PASSED -> {
          steps.add(
            ScreeningTraceStep(
              stageKey = "STIR_SHAKEN",
              title = context.getString(R.string.sim_stage_stir),
              detail = context.getString(R.string.stir_badge_passed),
              outcome = ScreeningStepOutcome.PASSED,
            )
          )
        }
        StirShakenStatus.NOT_VERIFIED -> Unit
      }

      // Step 4: Custom Smart Rules
      val matchedRule = findMatchingRule(cleanNumber, normalized)
      if (matchedRule != null) {
        val verdict =
          when (matchedRule.action) {
            RuleAction.REJECT ->
              ScreeningVerdict.Block(
                reason = context.getString(R.string.verdict_rule_block, matchedRule.label),
                riskLevel = RiskLevel.HIGH,
                source = "SMART_RULE",
                countryRegion = countryRegion,
                cnapLabel = cnapDisplayName,
              )
            RuleAction.SCREEN_CAUTION ->
              if (settings.blockSuspiciousCalls) {
                ScreeningVerdict.Block(
                  reason = context.getString(R.string.verdict_rule_caution, matchedRule.label),
                  riskLevel = RiskLevel.CAUTION,
                  source = "SMART_RULE",
                  countryRegion = countryRegion,
                  cnapLabel = cnapDisplayName,
                )
              } else {
                ScreeningVerdict.WarnMedium(
                  reason = context.getString(R.string.verdict_rule_caution, matchedRule.label),
                  riskLevel = RiskLevel.CAUTION,
                  source = "SMART_RULE",
                  countryRegion = countryRegion,
                  cnapLabel = cnapDisplayName,
                )
              }
            RuleAction.ALLOW ->
              ScreeningVerdict.Allow(
                matchedContact = null,
                reason = context.getString(R.string.verdict_rule_allow, matchedRule.label),
                riskLevel = RiskLevel.SAFE,
                source = "SMART_RULE",
                countryRegion = countryRegion,
                cnapLabel = cnapDisplayName,
              )
          }
        steps.add(
          ScreeningTraceStep(
            stageKey = "SMART_RULES",
            title = context.getString(R.string.sim_stage_rules),
            detail = "${matchedRule.label} (${matchedRule.pattern})",
            outcome = outcomeForVerdict(verdict),
          )
        )
        return@withContext finish(verdict)
      } else {
        steps.add(
          ScreeningTraceStep(
            stageKey = "SMART_RULES",
            title = context.getString(R.string.sim_stage_rules),
            detail = context.getString(R.string.sim_detail_not_matched),
            outcome = ScreeningStepOutcome.PASSED,
          )
        )
      }

      // Step 4b: Carrier Network / Caller ID (CNAP) regulatory labels
      val cleanCnap = cnapDisplayName?.trim()?.takeIf { it.isNotBlank() }
      val cnapRisk = classifyCarrierCnapLabel(cleanCnap)
      if (cleanCnap != null && cnapRisk != null) {
        val cnapReason = context.getString(R.string.verdict_carrier_label, cleanCnap)
        val verdict =
          mapClassificationToVerdict(
            riskLevel = cnapRisk,
            reason = cnapReason,
            source = "CARRIER_CNAP",
            countryRegion = countryRegion,
            cnapDisplayName = cleanCnap,
            settings = settings,
          )
        steps.add(
          ScreeningTraceStep(
            stageKey = "CARRIER_CNAP",
            title = context.getString(R.string.sim_stage_carrier_cnap),
            detail = cnapReason,
            outcome = outcomeForVerdict(verdict),
          )
        )
        return@withContext finish(verdict)
      } else if (cleanCnap != null) {
        steps.add(
          ScreeningTraceStep(
            stageKey = "CARRIER_CNAP",
            title = context.getString(R.string.sim_stage_carrier_cnap),
            detail = "$cleanCnap • ${context.getString(R.string.sim_detail_not_matched)}",
            outcome = ScreeningStepOutcome.PASSED,
          )
        )
      }

      // Step 5: Smart Quiet Hours
      if (
        settings.quietHoursEnabled &&
          isWithinQuietHours(
            currentHourOfDay,
            settings.quietHoursStartHour,
            settings.quietHoursEndHour,
          )
      ) {
        val verdict =
          ScreeningVerdict.Block(
            reason = context.getString(R.string.verdict_quiet_hours),
            riskLevel = RiskLevel.CAUTION,
            source = "QUIET_HOURS",
            countryRegion = countryRegion,
            cnapLabel = cnapDisplayName,
          )
        steps.add(
          ScreeningTraceStep(
            stageKey = "QUIET_HOURS",
            title = context.getString(R.string.sim_stage_quiet_hours),
            detail = verdict.reason,
            outcome = ScreeningStepOutcome.MATCHED_BLOCK,
          )
        )
        return@withContext finish(verdict)
      } else {
        steps.add(
          ScreeningTraceStep(
            stageKey = "QUIET_HOURS",
            title = context.getString(R.string.sim_stage_quiet_hours),
            detail =
              if (settings.quietHoursEnabled) context.getString(R.string.sim_detail_quiet_outside)
              else context.getString(R.string.sim_detail_disabled),
            outcome =
              if (settings.quietHoursEnabled) ScreeningStepOutcome.PASSED
              else ScreeningStepOutcome.SKIPPED,
          )
        )
      }

      // Step 6: Unknown International Prefixes
      if (settings.blockInternationalUnknown && isUnknownInternationalNumber(cleanNumber)) {
        val verdict =
          ScreeningVerdict.Block(
            reason = context.getString(R.string.verdict_intl_unknown),
            riskLevel = RiskLevel.HIGH,
            source = "INTERNATIONAL_SHIELD",
            countryRegion = countryRegion,
            cnapLabel = cnapDisplayName,
          )
        steps.add(
          ScreeningTraceStep(
            stageKey = "INTERNATIONAL",
            title = context.getString(R.string.sim_stage_international),
            detail = verdict.reason,
            outcome = ScreeningStepOutcome.MATCHED_BLOCK,
          )
        )
        return@withContext finish(verdict)
      } else {
        steps.add(
          ScreeningTraceStep(
            stageKey = "INTERNATIONAL",
            title = context.getString(R.string.sim_stage_international),
            detail =
              if (settings.blockInternationalUnknown)
                context.getString(R.string.sim_detail_not_matched)
              else context.getString(R.string.sim_detail_disabled),
            outcome =
              if (settings.blockInternationalUnknown) ScreeningStepOutcome.PASSED
              else ScreeningStepOutcome.SKIPPED,
          )
        )
      }

      // Step 6b: High-risk Wangiri international prefixes
      if (isWangiriInternationalPrefix(cleanNumber)) {
        val wangiriReason = context.getString(R.string.verdict_wangiri_intl)
        val verdict =
          mapClassificationToVerdict(
            riskLevel = RiskLevel.HIGH,
            reason = wangiriReason,
            source = "WANGIRI_SHIELD",
            countryRegion = countryRegion,
            cnapDisplayName = cnapDisplayName,
            settings = settings,
          )
        steps.add(
          ScreeningTraceStep(
            stageKey = "WANGIRI_SHIELD",
            title = context.getString(R.string.sim_stage_international),
            detail = wangiriReason,
            outcome = outcomeForVerdict(verdict),
          )
        )
        return@withContext finish(verdict)
      }

      // Step 6c: 30-Day Local Room Reputation Cache (0 API usage)
      val e164Key = IpQualityScoreClient.normalizeToE164(cleanNumber)
      val nowMillis = System.currentTimeMillis()
      val cachedEntry =
        if (e164Key.isNotEmpty() && !isHiddenPhoneNumber(cleanNumber)) {
          reputationCacheDao?.findValidByE164(e164Key, nowMillis)
        } else {
          null
        }
      if (cachedEntry != null) {
        val effectiveRisk =
          if (isHighRiskIpqs(cachedEntry.fraudScore, cachedEntry.isVoip, cachedEntry.riskLevel)) {
            RiskLevel.HIGH
          } else {
            cachedEntry.riskLevel
          }
        val verdict =
          mapClassificationToVerdict(
            riskLevel = effectiveRisk,
            reason = cachedEntry.reason,
            source = "CACHE_30D",
            countryRegion = countryRegion,
            cnapDisplayName = cnapDisplayName,
            settings = settings,
          )
        steps.add(
          ScreeningTraceStep(
            stageKey = "CACHE_30D",
            title = context.getString(R.string.sim_stage_cache_30d),
            detail = cachedEntry.reason,
            outcome = outcomeForVerdict(verdict),
          )
        )
        return@withContext finish(verdict)
      }

      // Step 6d: Optional IPQualityScore Free Tier lookup (5,000 ms diagnostic timeout)
      if (
        e164Key.isNotEmpty() &&
          !isHiddenPhoneNumber(cleanNumber) &&
          settings.ipqsApiKey.isNotBlank() &&
          ipqsClient != null
      ) {
        val ipqsOutcome =
          try {
            ipqsClient.lookupPhoneDetailed(
              normalizedE164 = e164Key,
              apiKey = settings.ipqsApiKey,
              timeoutMs = IpQualityScoreClient.IPQS_DIAGNOSTIC_TIMEOUT_MS,
            )
          } catch (e: Exception) {
            IpqsLookupResult.Failure(e.localizedMessage ?: e.javaClass.simpleName)
          }
        when (ipqsOutcome) {
          is IpqsLookupResult.Success -> {
            val ipqsResult = ipqsOutcome.reputation
            reputationCacheDao?.upsert(
              PhoneReputationCacheEntity(
                normalizedE164 = e164Key,
                phoneNumber = cleanNumber,
                fraudScore = ipqsResult.fraudScore,
                isVoip = ipqsResult.isVoip,
                carrier = ipqsResult.carrier,
                riskLevel = ipqsResult.riskLevel,
                reason = ipqsResult.reason,
                cachedAt = nowMillis,
                expiresAt = nowMillis + IpQualityScoreClient.CACHE_TTL_30_DAYS_MS,
              )
            )
            val effectiveRisk =
              if (isHighRiskIpqs(ipqsResult.fraudScore, ipqsResult.isVoip, ipqsResult.riskLevel)) {
                RiskLevel.HIGH
              } else {
                ipqsResult.riskLevel
              }
            val verdict =
              mapClassificationToVerdict(
                riskLevel = effectiveRisk,
                reason = ipqsResult.reason,
                source = "IPQUALITYSCORE",
                countryRegion = countryRegion,
                cnapDisplayName = cnapDisplayName,
                settings = settings,
              )
            steps.add(
              ScreeningTraceStep(
                stageKey = "IPQUALITYSCORE",
                title = context.getString(R.string.sim_stage_ipqs),
                detail = ipqsResult.reason,
                outcome = outcomeForVerdict(verdict),
              )
            )
            return@withContext finish(verdict)
          }
          is IpqsLookupResult.Failure -> {
            steps.add(
              ScreeningTraceStep(
                stageKey = "IPQUALITYSCORE",
                title = context.getString(R.string.sim_stage_ipqs),
                detail = context.getString(R.string.sim_detail_ipqs_error, ipqsOutcome.errorMessage),
                outcome = ScreeningStepOutcome.ERROR,
              )
            )
          }
        }
      } else {
        steps.add(
          ScreeningTraceStep(
            stageKey = "IPQUALITYSCORE",
            title = context.getString(R.string.sim_stage_ipqs),
            detail = context.getString(R.string.sim_detail_ipqs_no_key),
            outcome = ScreeningStepOutcome.SKIPPED,
          )
        )
      }

      val recent24hCount =
        callLogDao.countRecentCallsSince(cleanNumber, System.currentTimeMillis() - 24L * 3600_000L)
      val metadata =
        IncomingCallMetadata(
          phoneNumber = cleanNumber,
          countryRegion = countryRegion,
          hourOfDay = currentHourOfDay,
          recentCallCount24h = recent24hCount,
          cnapDisplayName = cnapDisplayName,
          stirShakenStatus = stirShakenStatus,
        )

      // Step 7: Optional Gemini AI (wrapped in try/catch, 1.5s timeout -> offline fallback)
      var geminiFallbackSummary: String? = null
      if (settings.aiScreeningEnabled && aiClassifier != null) {
        if (settings.geminiApiKey.isBlank()) {
          val offlineMsg = context.getString(R.string.sim_detail_gemini_no_key_offline)
          geminiFallbackSummary = offlineMsg
          steps.add(
            ScreeningTraceStep(
              stageKey = "GEMINI_AI",
              title = context.getString(R.string.sim_stage_gemini),
              detail = offlineMsg,
              outcome = ScreeningStepOutcome.SKIPPED,
            )
          )
        } else {
          val aiAttempt =
            try {
              aiClassifier.evaluateForDiagnostics(metadata, settings.geminiApiKey)
            } catch (e: Exception) {
              Result.failure(e)
            }
          val aiResult = aiAttempt.getOrNull()
          if (aiResult != null) {
            val verdict =
              mapClassificationToVerdict(
                riskLevel = aiResult.riskLevel,
                reason = "${aiResult.category}: ${aiResult.reason}",
                source = "GEMINI_AI",
                countryRegion = countryRegion,
                cnapDisplayName = cnapDisplayName,
                settings = settings,
              )
            val summary = "${aiResult.category} • ${aiResult.reason}"
            steps.add(
              ScreeningTraceStep(
                stageKey = "GEMINI_AI",
                title = context.getString(R.string.sim_stage_gemini),
                detail = summary,
                outcome = outcomeForVerdict(verdict),
              )
            )
            return@withContext finish(verdict, geminiSummary = summary)
          } else {
            val failure = aiAttempt.exceptionOrNull()
            val detail =
              when (failure) {
                is NoGeminiApiKeyException ->
                  context.getString(R.string.sim_detail_gemini_no_key_offline)
                is TimeoutCancellationException ->
                  context.getString(R.string.sim_detail_gemini_timeout)
                else ->
                  context.getString(
                    R.string.sim_detail_gemini_fallback,
                    failure?.localizedMessage?.take(160)
                      ?: context.getString(R.string.ai_error_generic),
                  )
              }
            geminiFallbackSummary = detail
            steps.add(
              ScreeningTraceStep(
                stageKey = "GEMINI_AI",
                title = context.getString(R.string.sim_stage_gemini),
                detail = detail,
                outcome =
                  if (failure is NoGeminiApiKeyException) ScreeningStepOutcome.SKIPPED
                  else ScreeningStepOutcome.ERROR,
              )
            )
          }
        }
      } else {
        steps.add(
          ScreeningTraceStep(
            stageKey = "GEMINI_AI",
            title = context.getString(R.string.sim_stage_gemini),
            detail = context.getString(R.string.sim_detail_gemini_disabled),
            outcome = ScreeningStepOutcome.SKIPPED,
          )
        )
      }

      // Step 9: Deterministic Local Heuristic Fallback
      val fallbackVerdict = evaluateHeuristicFallback(metadata, settings)
      val fallbackDetail =
        when (fallbackVerdict) {
          is ScreeningVerdict.Allow -> fallbackVerdict.reason
          is ScreeningVerdict.WarnMedium -> fallbackVerdict.reason
          is ScreeningVerdict.Block -> fallbackVerdict.reason
        }
      steps.add(
        ScreeningTraceStep(
          stageKey = "LOCAL_HEURISTIC",
          title = context.getString(R.string.sim_stage_heuristic),
          detail = fallbackDetail,
          outcome = outcomeForVerdict(fallbackVerdict),
        )
      )
      finish(fallbackVerdict, geminiSummary = geminiFallbackSummary)
    }

  private suspend fun findMatchingReputation(
    cleanNumber: String,
    normalized: String,
  ): SpamReputationEntity? {
    val directKey = normalized.ifEmpty { cleanNumber.lowercase() }
    reputationDao.findByNormalized(directKey)?.let { return it }
    val national = stripCommonCountryCode(normalized)
    if (national != null) {
      reputationDao.findByNormalized(national)?.let { return it }
    }
    if (normalized.length >= 7) {
      val tail = normalized.takeLast(9)
      val all = reputationDao.getAllOnce()
      return all.firstOrNull { entry ->
        val entryDigits = normalizePhone(entry.phoneNumber)
        entryDigits.isNotEmpty() &&
          (entryDigits == normalized ||
            entryDigits.endsWith(tail) ||
            normalized.endsWith(entryDigits))
      }
    }
    return null
  }

  private suspend fun findMatchingRule(
    cleanNumber: String,
    normalized: String,
  ): SmartBlockRuleEntity? {
    val rules = ruleDao.getEnabledRulesOnce()
    val compact = cleanNumber.replace(" ", "")
    val nationalDigits = stripCommonCountryCode(normalized)
    return rules.firstOrNull { rule ->
      val rawPattern = rule.pattern.trim().replace(" ", "")
      val patternDigits = normalizePhone(rawPattern)
      when (rule.ruleType) {
        RuleType.EXACT ->
          compact.equals(rawPattern, ignoreCase = true) ||
            (patternDigits.isNotEmpty() &&
              (normalized == patternDigits ||
                (nationalDigits != null && nationalDigits == patternDigits)))
        RuleType.PREFIX ->
          compact.startsWith(rawPattern, ignoreCase = true) ||
            (patternDigits.isNotEmpty() &&
              (normalized.startsWith(patternDigits) ||
                (nationalDigits != null && nationalDigits.startsWith(patternDigits))))
        RuleType.INTERNATIONAL -> {
          val normalizedCompactPlus =
            if (compact.startsWith("00")) "+${compact.drop(2)}" else compact
          val normalizedPatternPlus =
            if (rawPattern.startsWith("00")) "+${rawPattern.drop(2)}"
            else if (rawPattern.startsWith("+")) rawPattern
            else "+$patternDigits"
          normalizedCompactPlus.startsWith(normalizedPatternPlus) ||
            (patternDigits.isNotEmpty() && normalized.startsWith(patternDigits))
        }
      }
    }
  }

  private fun isHiddenPhoneNumber(cleanNumber: String): Boolean {
    val lower = cleanNumber.lowercase()
    return cleanNumber.isBlank() ||
      lower == "unknown" ||
      lower == "private" ||
      lower == "restricted" ||
      lower == "oculto" ||
      lower == "desconocido" ||
      lower == "privado" ||
      lower == "anonymous" ||
      cleanNumber == "-1" ||
      cleanNumber == "-2"
  }

  private fun outcomeForVerdict(verdict: ScreeningVerdict): ScreeningStepOutcome =
    when (verdict) {
      is ScreeningVerdict.Block -> ScreeningStepOutcome.MATCHED_BLOCK
      is ScreeningVerdict.WarnMedium -> ScreeningStepOutcome.MATCHED_CAUTION
      is ScreeningVerdict.Allow -> ScreeningStepOutcome.MATCHED_ALLOW
    }

  private fun isUnknownInternationalNumber(cleanNumber: String): Boolean {
    val compact = cleanNumber.replace(" ", "")
    if (!compact.startsWith("+") && !compact.startsWith("00")) return false
    val normalizedPlus = if (compact.startsWith("00")) "+${compact.drop(2)}" else compact
    return !normalizedPlus.startsWith("+34") && !normalizedPlus.startsWith("+1")
  }

  private fun mapClassificationToVerdict(
    riskLevel: RiskLevel,
    reason: String,
    source: String,
    countryRegion: String,
    cnapDisplayName: String?,
    settings: PrivacySettings,
  ): ScreeningVerdict {
    return when (riskLevel) {
      RiskLevel.HIGH ->
        if (settings.autoBlockHighRisk) {
          ScreeningVerdict.Block(
            reason = reason,
            riskLevel = RiskLevel.HIGH,
            source = source,
            countryRegion = countryRegion,
            cnapLabel = cnapDisplayName,
          )
        } else {
          ScreeningVerdict.WarnMedium(
            reason = reason,
            riskLevel = RiskLevel.CAUTION,
            source = source,
            countryRegion = countryRegion,
            cnapLabel = cnapDisplayName,
          )
        }
      RiskLevel.CAUTION ->
        when {
          settings.blockSuspiciousCalls ->
            ScreeningVerdict.Block(
              reason = reason,
              riskLevel = RiskLevel.CAUTION,
              source = source,
              countryRegion = countryRegion,
              cnapLabel = cnapDisplayName,
            )
          settings.warnMediumRisk ->
            ScreeningVerdict.WarnMedium(
              reason = reason,
              riskLevel = RiskLevel.CAUTION,
              source = source,
              countryRegion = countryRegion,
              cnapLabel = cnapDisplayName,
            )
          else ->
            ScreeningVerdict.Allow(
              matchedContact = null,
              reason = reason,
              riskLevel = RiskLevel.SAFE,
              source = source,
              countryRegion = countryRegion,
              cnapLabel = cnapDisplayName,
            )
        }
      RiskLevel.SAFE ->
        ScreeningVerdict.Allow(
          matchedContact = null,
          reason = reason,
          riskLevel = RiskLevel.SAFE,
          source = source,
          countryRegion = countryRegion,
          cnapLabel = cnapDisplayName,
        )
    }
  }

  private fun evaluateHeuristicFallback(
    metadata: IncomingCallMetadata,
    settings: PrivacySettings,
  ): ScreeningVerdict {
    val compactPhone = metadata.phoneNumber.trim().replace(" ", "")
    val normalized = normalizePhone(compactPhone)
    val nationalDigits = stripCommonCountryCode(normalized)
    val cnapLower = metadata.cnapDisplayName.orEmpty().lowercase()
    val suspiciousCnap =
      listOf(
          "spam",
          "telemarket",
          "oferta",
          "promo",
          "survey",
          "encuesta",
          "ventas",
          "scam",
          "fibra",
          "telecom",
          "comercial",
          "seguro",
          "prestamo",
          "préstamo",
          "cobro",
          "marketing",
        )
        .any { cnapLower.contains(it) }
    val highRiskTollPrefixes = listOf("803", "806", "807", "905")
    val suspiciousCommercialPrefixes = listOf("900", "901", "902", "800")

    val matchesHighRiskPrefix =
      highRiskTollPrefixes.any { prefix ->
        normalized.startsWith(prefix) || (nationalDigits != null && nationalDigits.startsWith(prefix))
      }
    val matchesCommercialPrefix =
      suspiciousCommercialPrefixes.any { prefix ->
        compactPhone.startsWith(prefix) ||
          normalized.startsWith(prefix) ||
          (nationalDigits != null && nationalDigits.startsWith(prefix))
      }
    val unknownIntl = isUnknownInternationalNumber(compactPhone)

    return when {
      matchesHighRiskPrefix || metadata.recentCallCount24h >= 5 ->
        mapClassificationToVerdict(
          riskLevel = RiskLevel.HIGH,
          reason = context.getString(R.string.verdict_spam_pattern),
          source = "LOCAL_REPUTATION",
          countryRegion = metadata.countryRegion,
          cnapDisplayName = metadata.cnapDisplayName,
          settings = settings,
        )
      settings.blockInternationalUnknown && unknownIntl ->
        ScreeningVerdict.Block(
          reason = context.getString(R.string.verdict_intl_unknown),
          riskLevel = RiskLevel.HIGH,
          source = "INTERNATIONAL_SHIELD",
          countryRegion = metadata.countryRegion,
          cnapLabel = metadata.cnapDisplayName,
        )
      unknownIntl ||
        suspiciousCnap ||
        matchesCommercialPrefix ||
        (metadata.stirShakenStatus == StirShakenStatus.NOT_VERIFIED &&
          (settings.warnMediumRisk || settings.blockSuspiciousCalls)) ->
        mapClassificationToVerdict(
          riskLevel = RiskLevel.CAUTION,
          reason =
            if (unknownIntl) context.getString(R.string.verdict_intl_unknown)
            else context.getString(R.string.verdict_medium_suspicious),
          source = "LOCAL_HEURISTIC",
          countryRegion = metadata.countryRegion,
          cnapDisplayName = metadata.cnapDisplayName,
          settings = settings,
        )
      else ->
        ScreeningVerdict.Allow(
          matchedContact = null,
          reason = context.getString(R.string.ai_reason_low_default),
          riskLevel = RiskLevel.SAFE,
          source = "LOCAL_HEURISTIC",
          countryRegion = metadata.countryRegion,
          cnapLabel = metadata.cnapDisplayName,
        )
    }
  }

  private fun isWithinQuietHours(hour: Int, start: Int, end: Int): Boolean {
    return if (start <= end) {
      hour in start until end
    } else {
      hour >= start || hour < end
    }
  }

  companion object {
    private const val TAG = "HyperShieldRepo"

    private val COMMON_COUNTRY_CODES =
      listOf(
        "351",
        "353",
        "358",
        "372",
        "380",
        "420",
        "593",
        "598",
        "34",
        "33",
        "39",
        "44",
        "49",
        "31",
        "32",
        "41",
        "43",
        "46",
        "47",
        "48",
        "51",
        "52",
        "54",
        "55",
        "56",
        "57",
        "58",
        "61",
        "81",
        "82",
        "86",
        "91",
        "1",
        "7",
      )

    private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")

    private val CARRIER_CNAP_HIGH_RISK_KEYWORDS =
      listOf(
        "alerta de llamada sospechosa",
        "llamada sospechosa",
        "posible fraude",
        "fraude",
        "estafa",
        "suplantacion",
        "peligro",
        "alto riesgo",
        "phishing",
        "extorsion",
        "spam probable",
        "posible spam",
        "llamada spam",
        "suspected spam",
        "potential spam",
        "spam likely",
        "spam risk",
        "scam likely",
        "possible fraud",
        "fraud",
        "scam",
        "robocall",
        "nuisance",
        "spam",
        "golpe",
        "arnaque",
        "betrug",
        "truffa",
      )

    private val CARRIER_CNAP_CAUTION_KEYWORDS =
      listOf(
        "llamada con fines publicitarios",
        "fines publicitarios",
        "publicidad",
        "publicitario",
        "telemercadeo",
        "telemarketing",
        "telemarketer",
        "comercial",
        "llamada comercial",
        "advertising",
        "advertisement",
        "commercial",
        "ventas",
        "sales",
        "oferta",
        "promo",
        "promocion",
        "promotional",
        "encuesta",
        "survey",
        "cobranza",
        "cobro",
        "debt collection",
        "seguro",
        "prestamo",
        "fibra",
        "marketing",
        "telecom",
      )

    private val WANGIRI_PREFIXES =
      listOf(
        "+216",
        "+224",
        "+231",
        "+252",
        "+257",
        "+269",
        "+371",
        "+375",
        "+675",
        "+881",
        "+882",
      )

    internal fun isWangiriInternationalPrefix(phoneNumber: String): Boolean {
      val compact = phoneNumber.trim().replace(Regex("[\\s\\-().]"), "")
      val normalizedPlus = if (compact.startsWith("00")) "+${compact.drop(2)}" else compact
      return WANGIRI_PREFIXES.any { normalizedPlus.startsWith(it) }
    }

    internal fun classifyCarrierCnapLabel(cnapDisplayName: String?): RiskLevel? {
      val raw = cnapDisplayName?.trim()?.takeIf { it.isNotBlank() } ?: return null
      val normalized =
        DIACRITICS_REGEX.replace(Normalizer.normalize(raw, Normalizer.Form.NFD), "")
          .lowercase(Locale.ROOT)
      if (CARRIER_CNAP_HIGH_RISK_KEYWORDS.any { normalized.contains(it) }) {
        return RiskLevel.HIGH
      }
      if (CARRIER_CNAP_CAUTION_KEYWORDS.any { normalized.contains(it) }) {
        return RiskLevel.CAUTION
      }
      return null
    }

    fun normalizePhone(phone: String): String {
      return phone.filter { it.isDigit() }
    }

    fun stripCommonCountryCode(normalizedDigits: String): String? {
      if (normalizedDigits.length < 8) return null
      val code = COMMON_COUNTRY_CODES.firstOrNull { normalizedDigits.startsWith(it) } ?: return null
      val national = normalizedDigits.removePrefix(code)
      return national.takeIf { it.length >= 6 }
    }

    internal fun isHighRiskIpqs(
      fraudScore: Int,
      isVoip: Boolean,
      riskLevel: RiskLevel,
    ): Boolean =
      riskLevel == RiskLevel.HIGH ||
        fraudScore >= IpQualityScoreClient.HIGH_RISK_SCORE_THRESHOLD ||
        isVoip

    private fun isHiddenPhoneNumberStatic(cleanNumber: String): Boolean {
      val lower = cleanNumber.trim().lowercase(Locale.ROOT)
      return lower.isBlank() ||
        lower == "unknown" ||
        lower == "private" ||
        lower == "restricted" ||
        lower == "oculto" ||
        lower == "desconocido" ||
        lower == "privado" ||
        lower == "anonymous" ||
        lower == "-1" ||
        lower == "-2"
    }

    /**
     * Groups pending suspicious call logs (Suspicious/Caution without manual user decision in
     * Whitelist/Blacklist and excluding SMS alerts) by canonical number key.
     */
    fun findPendingSuspiciousGroups(
      logs: List<CallLogEntity>,
      reputations: List<SpamReputationEntity>,
    ): List<List<CallLogEntity>> {
      val decidedDigits =
        reputations.mapNotNull { rep ->
            val d = normalizePhone(rep.phoneNumber)
            d.ifEmpty { rep.normalizedNumber }.takeIf { it.isNotBlank() }
          }
          .toSet()

      fun hasManualDecision(phoneNumber: String): Boolean {
        val normalized = normalizePhone(phoneNumber)
        if (normalized.isEmpty()) return false
        if (decidedDigits.contains(normalized)) return true
        val national = stripCommonCountryCode(normalized)
        if (national != null && decidedDigits.contains(national)) return true
        if (normalized.length >= 7) {
          val tail = normalized.takeLast(9)
          return decidedDigits.any { entry ->
            entry.endsWith(tail) || normalized.endsWith(entry)
          }
        }
        return false
      }

      val pendingLogs =
        logs.filter { log ->
          val isSuspicious =
            (log.direction == CallDirection.SCREENED_CAUTION || log.riskLevel == RiskLevel.CAUTION) &&
              log.direction != CallDirection.BLOCKED
          val isSms = log.classificationSource?.startsWith("SMS_SMISHING") == true
          isSuspicious &&
            !isSms &&
            !isHiddenPhoneNumberStatic(log.phoneNumber) &&
            !hasManualDecision(log.phoneNumber)
        }

      return pendingLogs
        .groupBy { log ->
          val e164 = IpQualityScoreClient.normalizeToE164(log.phoneNumber)
          e164.ifEmpty { normalizePhone(log.phoneNumber).ifEmpty { log.phoneNumber.trim() } }
        }
        .values
        .toList()
    }

    fun countPendingSuspiciousNumbers(
      logs: List<CallLogEntity>,
      reputations: List<SpamReputationEntity>,
    ): Int = findPendingSuspiciousGroups(logs, reputations).size
  }
}
