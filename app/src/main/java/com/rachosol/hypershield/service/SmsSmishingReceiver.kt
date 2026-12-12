package com.rachosol.hypershield.service

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Telephony
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.rachosol.hypershield.HyperShieldApp
import com.rachosol.hypershield.MainActivity
import com.rachosol.hypershield.R
import com.rachosol.hypershield.ai.SmsSmishingAnalyzer
import com.rachosol.hypershield.ai.SmsSmishingVerdict
import com.rachosol.hypershield.data.local.RiskLevel
import com.rachosol.hypershield.data.repository.HyperShieldRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Lightweight BroadcastReceiver that inspects incoming SMS messages ONLY when:
 * 1. The user opted into the Anti-Smishing SMS Shield in Rules.
 * 2. The sender is NOT in the user's contacts (`READ_CONTACTS`) or Whitelist.
 * 3. The message passes the instant local pre-filter (links / smishing keywords).
 */
class SmsSmishingReceiver : BroadcastReceiver() {

  override fun onReceive(context: Context, intent: Intent?) {
    if (intent?.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

    val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
    if (messages.isNullOrEmpty()) return

    // Merge multipart SMS segments per sender
    val grouped = linkedMapOf<String, StringBuilder>()
    for (msg in messages) {
      val sender = msg.displayOriginatingAddress?.trim().orEmpty()
      val text = msg.displayMessageBody.orEmpty()
      if (sender.isBlank() || text.isBlank()) continue
      grouped.getOrPut(sender) { StringBuilder() }.append(text)
    }
    if (grouped.isEmpty()) return

    val app = context.applicationContext as? HyperShieldApp ?: return
    val pendingResult = goAsync()

    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
      try {
        for ((sender, bodyBuilder) in grouped) {
          val body = bodyBuilder.toString()
          processIncomingSms(
            context = app,
            repository = app.repository,
            analyzer = app.smsSmishingAnalyzer,
            sender = sender,
            body = body,
            onNotifySmishing = { verdict ->
              postSmishingAlert(app, sender, verdict)
            },
          )
        }
      } catch (e: Exception) {
        Log.e(TAG, "Error processing incoming SMS for smishing shield", e)
      } finally {
        pendingResult.finish()
      }
    }
  }

  private fun postSmishingAlert(
    context: Context,
    sender: String,
    verdict: SmsSmishingVerdict,
  ) {
    val title = context.getString(R.string.notif_sms_smishing_title)
    val senderLabel =
      if (!verdict.brandImpersonated.isNullOrBlank()) {
        "$sender (${verdict.brandImpersonated})"
      } else {
        sender
      }
    val body = context.getString(R.string.notif_suspicious_body, senderLabel, verdict.reason)

    if (
      Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
    ) {
      val openIntent =
        Intent(context, MainActivity::class.java).apply {
          flags =
            Intent.FLAG_ACTIVITY_NEW_TASK or
              Intent.FLAG_ACTIVITY_SINGLE_TOP or
              Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
          putExtra(HyperCallScreeningService.EXTRA_OPEN_FILTERED_HISTORY, true)
          putExtra(EXTRA_OPEN_SMS_ALERTS, true)
        }
      val pendingIntent =
        PendingIntent.getActivity(
          context,
          NOTIFICATION_ID_SMS_SMISHING,
          openIntent,
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

      val notification =
        NotificationCompat.Builder(context, HyperShieldApp.CHANNEL_SUSPICIOUS_ALERT)
          .setSmallIcon(R.mipmap.ic_launcher)
          .setContentTitle(title)
          .setContentText(body)
          .setStyle(NotificationCompat.BigTextStyle().bigText(body))
          .setPriority(NotificationCompat.PRIORITY_MAX)
          .setCategory(NotificationCompat.CATEGORY_MESSAGE)
          .setAutoCancel(true)
          .setContentIntent(pendingIntent)
          .build()

      context
        .getSystemService(NotificationManager::class.java)
        ?.notify(NOTIFICATION_ID_SMS_SMISHING, notification)
    }

    if (CallerAlertOverlayService.canDrawOverlays(context)) {
      CallerAlertOverlayService.showAlert(
        context = context,
        phoneNumber = senderLabel,
        riskTitle = title,
        categoryReason = verdict.reason,
        isBlocked = verdict.riskLevel == RiskLevel.HIGH,
      )
    }
  }

  companion object {
    private const val TAG = "SmsSmishingReceiver"
    const val EXTRA_OPEN_SMS_ALERTS = "extra_open_sms_alerts"
    const val NOTIFICATION_ID_SMS_SMISHING = 303
    const val SOURCE_SMS_AI = "SMS_SMISHING_AI"
    const val SOURCE_SMS_LOCAL = "SMS_SMISHING_LOCAL"

    internal suspend fun processIncomingSms(
      context: Context,
      repository: HyperShieldRepository,
      analyzer: SmsSmishingAnalyzer,
      sender: String,
      body: String,
      timestamp: Long = System.currentTimeMillis(),
      onNotifySmishing: (SmsSmishingVerdict) -> Unit,
    ): SmsSmishingVerdict? {
      val settings = (context.applicationContext as? HyperShieldApp)?.privacyPreferences?.getCurrentSettings()
        ?: return null
      return processIncomingSmsWithSettings(
        enabled = settings.smsSmishingShieldEnabled,
        geminiApiKey = settings.geminiApiKey,
        repository = repository,
        analyzer = analyzer,
        sender = sender,
        body = body,
        timestamp = timestamp,
        onNotifySmishing = onNotifySmishing,
      )
    }

    internal suspend fun processIncomingSmsWithSettings(
      enabled: Boolean,
      geminiApiKey: String,
      repository: HyperShieldRepository,
      analyzer: SmsSmishingAnalyzer,
      sender: String,
      body: String,
      timestamp: Long = System.currentTimeMillis(),
      onNotifySmishing: (SmsSmishingVerdict) -> Unit,
    ): SmsSmishingVerdict? {
      if (!enabled) return null
      if (sender.isBlank() || body.isBlank()) return null

      // Skip known contacts and whitelisted senders (zero processing, zero API calls)
      if (repository.isSenderWhitelisted(sender)) return null
      if (repository.lookupSystemContactByNumber(sender) != null) return null

      val verdict =
        analyzer.analyzeIncomingSms(
          sender = sender,
          body = body,
          geminiApiKey = geminiApiKey,
        ) ?: return null

      if (!verdict.isSmishing || verdict.riskLevel == RiskLevel.SAFE) {
        return verdict
      }

      val source = if (verdict.fromAi) SOURCE_SMS_AI else SOURCE_SMS_LOCAL
      repository.persistSmsSmishingAlert(
        sender = sender,
        brandImpersonated = verdict.brandImpersonated,
        reason = verdict.reason,
        riskLevel = verdict.riskLevel,
        source = source,
        messagePreview = body,
        timestamp = timestamp,
      )
      onNotifySmishing(verdict)
      return verdict
    }
  }
}
