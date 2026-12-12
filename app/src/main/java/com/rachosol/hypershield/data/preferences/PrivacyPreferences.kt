package com.rachosol.hypershield.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.shieldDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "hypershield_preferences")

data class PrivacySettings(
  val aiScreeningEnabled: Boolean = true,
  val autoBlockHighRisk: Boolean = true,
  val warnMediumRisk: Boolean = true,
  val blockSuspiciousCalls: Boolean = false,
  val blockHiddenNumbers: Boolean = true,
  val blockFailedStirShaken: Boolean = true,
  val blockInternationalUnknown: Boolean = false,
  val quietHoursEnabled: Boolean = false,
  val quietHoursStartHour: Int = 23,
  val quietHoursEndHour: Int = 7,
  val allowContactsInQuietHours: Boolean = true,
  val geminiApiKey: String = "",
  val ipqsApiKey: String = "",
  val smsSmishingShieldEnabled: Boolean = false,
)

class PrivacyPreferences(private val context: Context) {

  private object Keys {
    val AI_SCREENING_ENABLED = booleanPreferencesKey("ai_screening_enabled")
    val AUTO_BLOCK_HIGH_RISK = booleanPreferencesKey("auto_block_high_risk")
    val WARN_MEDIUM_RISK = booleanPreferencesKey("warn_medium_risk")
    val BLOCK_SUSPICIOUS_CALLS = booleanPreferencesKey("block_suspicious_calls")
    val BLOCK_HIDDEN = booleanPreferencesKey("block_hidden_numbers")
    val BLOCK_FAILED_STIR = booleanPreferencesKey("block_failed_stir_shaken")
    val BLOCK_INTL_UNKNOWN = booleanPreferencesKey("block_international_unknown")
    val QUIET_ENABLED = booleanPreferencesKey("quiet_hours_enabled")
    val QUIET_START = intPreferencesKey("quiet_hours_start")
    val QUIET_END = intPreferencesKey("quiet_hours_end")
    val ALLOW_CONTACTS_QUIET = booleanPreferencesKey("allow_contacts_in_quiet")
    val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
    val IPQS_API_KEY = stringPreferencesKey("ipqs_api_key")
    val SMS_SMISHING_SHIELD_ENABLED = booleanPreferencesKey("sms_smishing_shield_enabled")
  }

  val settingsFlow: Flow<PrivacySettings> =
    context.shieldDataStore.data.map { prefs ->
      PrivacySettings(
        aiScreeningEnabled = prefs[Keys.AI_SCREENING_ENABLED] ?: true,
        autoBlockHighRisk = prefs[Keys.AUTO_BLOCK_HIGH_RISK] ?: true,
        warnMediumRisk = prefs[Keys.WARN_MEDIUM_RISK] ?: true,
        blockSuspiciousCalls = prefs[Keys.BLOCK_SUSPICIOUS_CALLS] ?: false,
        blockHiddenNumbers = prefs[Keys.BLOCK_HIDDEN] ?: true,
        blockFailedStirShaken = prefs[Keys.BLOCK_FAILED_STIR] ?: true,
        blockInternationalUnknown = prefs[Keys.BLOCK_INTL_UNKNOWN] ?: false,
        quietHoursEnabled = prefs[Keys.QUIET_ENABLED] ?: false,
        quietHoursStartHour = prefs[Keys.QUIET_START] ?: 23,
        quietHoursEndHour = prefs[Keys.QUIET_END] ?: 7,
        allowContactsInQuietHours = prefs[Keys.ALLOW_CONTACTS_QUIET] ?: true,
        geminiApiKey = prefs[Keys.GEMINI_API_KEY] ?: "",
        ipqsApiKey = prefs[Keys.IPQS_API_KEY] ?: "",
        smsSmishingShieldEnabled = prefs[Keys.SMS_SMISHING_SHIELD_ENABLED] ?: false,
      )
    }

  suspend fun getCurrentSettings(): PrivacySettings = settingsFlow.first()

  suspend fun updateSettings(transform: (PrivacySettings) -> PrivacySettings) {
    context.shieldDataStore.edit { prefs ->
      val current =
        PrivacySettings(
          aiScreeningEnabled = prefs[Keys.AI_SCREENING_ENABLED] ?: true,
          autoBlockHighRisk = prefs[Keys.AUTO_BLOCK_HIGH_RISK] ?: true,
          warnMediumRisk = prefs[Keys.WARN_MEDIUM_RISK] ?: true,
          blockSuspiciousCalls = prefs[Keys.BLOCK_SUSPICIOUS_CALLS] ?: false,
          blockHiddenNumbers = prefs[Keys.BLOCK_HIDDEN] ?: true,
          blockFailedStirShaken = prefs[Keys.BLOCK_FAILED_STIR] ?: true,
          blockInternationalUnknown = prefs[Keys.BLOCK_INTL_UNKNOWN] ?: false,
          quietHoursEnabled = prefs[Keys.QUIET_ENABLED] ?: false,
          quietHoursStartHour = prefs[Keys.QUIET_START] ?: 23,
          quietHoursEndHour = prefs[Keys.QUIET_END] ?: 7,
          allowContactsInQuietHours = prefs[Keys.ALLOW_CONTACTS_QUIET] ?: true,
          geminiApiKey = prefs[Keys.GEMINI_API_KEY] ?: "",
          ipqsApiKey = prefs[Keys.IPQS_API_KEY] ?: "",
          smsSmishingShieldEnabled = prefs[Keys.SMS_SMISHING_SHIELD_ENABLED] ?: false,
        )
      val next = transform(current)
      prefs[Keys.AI_SCREENING_ENABLED] = next.aiScreeningEnabled
      prefs[Keys.AUTO_BLOCK_HIGH_RISK] = next.autoBlockHighRisk
      prefs[Keys.WARN_MEDIUM_RISK] = next.warnMediumRisk
      prefs[Keys.BLOCK_SUSPICIOUS_CALLS] = next.blockSuspiciousCalls
      prefs[Keys.BLOCK_HIDDEN] = next.blockHiddenNumbers
      prefs[Keys.BLOCK_FAILED_STIR] = next.blockFailedStirShaken
      prefs[Keys.BLOCK_INTL_UNKNOWN] = next.blockInternationalUnknown
      prefs[Keys.QUIET_ENABLED] = next.quietHoursEnabled
      prefs[Keys.QUIET_START] = next.quietHoursStartHour
      prefs[Keys.QUIET_END] = next.quietHoursEndHour
      prefs[Keys.ALLOW_CONTACTS_QUIET] = next.allowContactsInQuietHours
      prefs[Keys.GEMINI_API_KEY] = next.geminiApiKey.trim()
      prefs[Keys.IPQS_API_KEY] = next.ipqsApiKey.trim()
      prefs[Keys.SMS_SMISHING_SHIELD_ENABLED] = next.smsSmishingShieldEnabled
    }
  }
}
