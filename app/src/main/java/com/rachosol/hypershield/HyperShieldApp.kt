package com.rachosol.hypershield

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.res.Configuration
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import com.rachosol.hypershield.ai.GeminiCallRiskClassifier
import com.rachosol.hypershield.ai.SmsSmishingAnalyzer
import com.rachosol.hypershield.data.local.HyperDatabase
import com.rachosol.hypershield.data.network.IpQualityScoreClient
import com.rachosol.hypershield.data.preferences.PrivacyPreferences
import com.rachosol.hypershield.data.repository.HyperShieldRepository
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class HyperShieldApp : Application() {

  private val _localeTag = MutableStateFlow(Locale.getDefault().toLanguageTag())
  val localeTag: StateFlow<String> = _localeTag.asStateFlow()

  val database: HyperDatabase by lazy { HyperDatabase.getInstance(this) }
  val privacyPreferences: PrivacyPreferences by lazy { PrivacyPreferences(this) }
  val aiClassifier: GeminiCallRiskClassifier by lazy { GeminiCallRiskClassifier(this) }
  val ipqsClient: IpQualityScoreClient by lazy { IpQualityScoreClient(this) }
  val smsSmishingAnalyzer: SmsSmishingAnalyzer by lazy { SmsSmishingAnalyzer(this, aiClassifier) }
  val repository: HyperShieldRepository by lazy {
    HyperShieldRepository(
      context = this,
      callLogDao = database.callLogDao(),
      ruleDao = database.smartBlockRuleDao(),
      reputationDao = database.spamReputationDao(),
      privacyPreferences = privacyPreferences,
      aiClassifier = aiClassifier,
      reputationCacheDao = database.phoneReputationCacheDao(),
      ipqsClient = ipqsClient,
    )
  }

  override fun onCreate() {
    super.onCreate()
    _localeTag.value = extractLocaleTag(resources.configuration)
    createNotificationChannels()
  }

  override fun onConfigurationChanged(newConfig: Configuration) {
    super.onConfigurationChanged(newConfig)
    onLocaleConfigurationChanged(newConfig)
  }

  fun onLocaleConfigurationChanged(newConfig: Configuration) {
    val nextTag = extractLocaleTag(newConfig)
    if (nextTag != _localeTag.value) {
      _localeTag.value = nextTag
    }
    createNotificationChannels()
  }

  private fun extractLocaleTag(config: Configuration): String {
    val primaryLocale =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        config.locales.takeIf { !it.isEmpty }?.get(0)
      } else {
        @Suppress("DEPRECATION") config.locale
      }
    return (primaryLocale ?: Locale.getDefault()).toLanguageTag()
  }

  private fun createNotificationChannels() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = getSystemService(NotificationManager::class.java) ?: return
      // Clean up any legacy dialer/recording channels if present
      manager.deleteNotificationChannel("hyper_screening_channel")
      manager.deleteNotificationChannel("hyper_screening_channel_v2")
      manager.deleteNotificationChannel("hyper_incoming_call_channel")
      manager.deleteNotificationChannel("hyper_incoming_call_channel_v2")
      manager.deleteNotificationChannel("hyper_incoming_call_channel_v3")
      manager.deleteNotificationChannel("hyper_ongoing_call_channel_v1")
      manager.deleteNotificationChannel("hyper_call_recording_fgs_v1")
      manager.deleteNotificationChannel("hyper_call_recording_fgs_v2")

      val alertSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
      val alertAttrs =
        AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_NOTIFICATION)
          .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
          .build()

      val warningChannel =
        NotificationChannel(
            CHANNEL_SUSPICIOUS_ALERT,
            getString(R.string.channel_suspicious_name),
            NotificationManager.IMPORTANCE_HIGH,
          )
          .apply {
            description = getString(R.string.channel_suspicious_desc)
            setSound(alertSoundUri, alertAttrs)
            enableVibration(true)
            setShowBadge(true)
          }
      manager.createNotificationChannel(warningChannel)
    }
  }

  companion object {
    const val CHANNEL_SUSPICIOUS_ALERT = "hyper_suspicious_call_alert_v1"
  }
}
