package com.rachosol.hypershield.service

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.telecom.Call
import android.telecom.CallScreeningService
import android.telecom.Connection
import android.telecom.TelecomManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.rachosol.hypershield.HyperShieldApp
import com.rachosol.hypershield.MainActivity
import com.rachosol.hypershield.R
import com.rachosol.hypershield.data.local.RiskLevel
import com.rachosol.hypershield.data.local.StirShakenStatus
import com.rachosol.hypershield.data.repository.HyperShieldRepository
import com.rachosol.hypershield.data.repository.ScreeningVerdict
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SuspiciousCallAlert(
  val phoneNumber: String,
  val cnapLabel: String?,
  val countryRegion: String,
  val reason: String,
  val source: String,
  val stirShakenStatus: StirShakenStatus,
  val timestamp: Long = System.currentTimeMillis(),
)

object ScreeningEventBus {
  private val _suspiciousAlert = MutableStateFlow<SuspiciousCallAlert?>(null)
  val suspiciousAlert: StateFlow<SuspiciousCallAlert?> = _suspiciousAlert.asStateFlow()

  fun postSuspiciousAlert(alert: SuspiciousCallAlert) {
    _suspiciousAlert.value = alert
  }

  fun clearAlert() {
    _suspiciousAlert.value = null
  }
}

class HyperCallScreeningService : CallScreeningService() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  override fun onScreenCall(callDetails: Call.Details) {
    if (
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
        shouldSkipCallScreening(callDetails.callDirection)
    ) {
      respondToCall(
        callDetails,
        CallResponse.Builder()
          .setDisallowCall(false)
          .setRejectCall(false)
          .setSilenceCall(false)
          .setSkipCallLog(false)
          .setSkipNotification(false)
          .build(),
      )
      return
    }

    val rawNumber =
      callDetails.handle?.schemeSpecificPart?.trim().orEmpty().ifBlank {
        getString(R.string.hidden_number_label)
      }
    val cnapDisplay =
      extractCarrierDisplayName(
        callerDisplayName = callDetails.callerDisplayName,
        extras = callDetails.extras,
      )
    val stirStatus =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        when (callDetails.callerNumberVerificationStatus) {
          Connection.VERIFICATION_STATUS_PASSED -> StirShakenStatus.PASSED
          Connection.VERIFICATION_STATUS_FAILED -> StirShakenStatus.FAILED
          else -> StirShakenStatus.NOT_VERIFIED
        }
      } else {
        StirShakenStatus.NOT_VERIFIED
      }

    val app = application as HyperShieldApp
    val repository = app.repository

    serviceScope.launch {
      handleIncomingCallScreening(
        repository = repository,
        rawNumber = rawNumber,
        stirStatus = stirStatus,
        cnapDisplay = cnapDisplay,
        fallbackAllowReason = getString(R.string.ai_reason_low_default),
        onPostSuspiciousAlert = { alert ->
          ScreeningEventBus.postSuspiciousAlert(alert)
          postSuspiciousHeadsUpNotification(alert)
        },
        onPostBlockedAlert = { alert -> postBlockedCallNotification(alert) },
        onShowLiveOverlay = { alert, isBlocked -> showLiveCallerOverlay(alert, isBlocked) },
        onRespond = { response -> respondToCall(callDetails, response) },
      )
    }
  }

  private fun showLiveCallerOverlay(alert: SuspiciousCallAlert, isBlocked: Boolean) {
    val showCnapInHeader =
      !alert.cnapLabel.isNullOrBlank() &&
        !alert.reason.contains(alert.cnapLabel, ignoreCase = true)
    val callerLabel =
      if (showCnapInHeader) "${alert.phoneNumber} (${alert.cnapLabel})"
      else alert.phoneNumber
    val title =
      if (isBlocked) getString(R.string.overlay_title_blocked)
      else getString(R.string.overlay_title_suspicious)
    CallerAlertOverlayService.showAlert(
      context = this,
      phoneNumber = callerLabel,
      riskTitle = title,
      categoryReason = alert.reason,
      isBlocked = isBlocked,
      stirShakenStatus = alert.stirShakenStatus,
    )
  }

  private fun postSuspiciousHeadsUpNotification(alert: SuspiciousCallAlert) {
    postScreeningNotification(
      alert = alert,
      notificationId = NOTIFICATION_ID_SUSPICIOUS_ALERT,
      title = getString(R.string.notif_suspicious_title),
      timeoutMs = 45_000L,
    )
  }

  private fun postBlockedCallNotification(alert: SuspiciousCallAlert) {
    postScreeningNotification(
      alert = alert,
      notificationId = NOTIFICATION_ID_BLOCKED_ALERT,
      title = getString(R.string.notif_blocked_title),
      timeoutMs = 30_000L,
    )
  }

  private fun postScreeningNotification(
    alert: SuspiciousCallAlert,
    notificationId: Int,
    title: String,
    timeoutMs: Long,
  ) {
    if (
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
          PackageManager.PERMISSION_GRANTED
    ) {
      return
    }
    val openIntent =
      Intent(this, MainActivity::class.java).apply {
        flags =
          Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_SINGLE_TOP or
            Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
        putExtra(EXTRA_OPEN_FILTERED_HISTORY, true)
      }
    val pendingIntent =
      PendingIntent.getActivity(
        this,
        notificationId,
        openIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    val showCnapInHeader =
      !alert.cnapLabel.isNullOrBlank() &&
        !alert.reason.contains(alert.cnapLabel, ignoreCase = true)
    val callerLabel =
      if (showCnapInHeader) "${alert.phoneNumber} (${alert.cnapLabel})"
      else alert.phoneNumber
    val body = getString(R.string.notif_suspicious_body, callerLabel, alert.reason)

    val notification =
      NotificationCompat.Builder(this, HyperShieldApp.CHANNEL_SUSPICIOUS_ALERT)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle(title)
        .setContentText(body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        .setPriority(NotificationCompat.PRIORITY_MAX)
        .setCategory(NotificationCompat.CATEGORY_CALL)
        .setAutoCancel(true)
        .setTimeoutAfter(timeoutMs)
        .setContentIntent(pendingIntent)
        .build()

    getSystemService(NotificationManager::class.java)?.notify(notificationId, notification)
  }

  override fun onDestroy() {
    super.onDestroy()
    serviceScope.cancel()
  }

  companion object {
    private const val TAG = "HyperCallScreening"
    const val EXTRA_OPEN_FILTERED_HISTORY = "extra_open_filtered_history"
    const val NOTIFICATION_ID_SUSPICIOUS_ALERT = 301
    const val NOTIFICATION_ID_BLOCKED_ALERT = 302

    internal fun shouldSkipCallScreening(callDirection: Int): Boolean =
      callDirection == Call.Details.DIRECTION_OUTGOING ||
        callDirection != Call.Details.DIRECTION_INCOMING

    internal fun extractCarrierDisplayName(
      callerDisplayName: String?,
      extras: Bundle?,
    ): String? {
      val primary = callerDisplayName?.trim()?.takeIf { it.isNotBlank() }
      if (primary != null) return primary
      if (extras == null) return null
      val candidateKeys =
        listOf(
          TelecomManager.EXTRA_CALL_SUBJECT,
          "android.telecom.extra.CALLER_DISPLAY_NAME",
          "caller_display_name",
          "cnap_name",
          "cnap",
          "display_name",
          Intent.EXTRA_TITLE,
        )
      for (key in candidateKeys) {
        val value = extras.getString(key)?.trim()?.takeIf { it.isNotBlank() }
        if (value != null) return value
      }
      return null
    }

    internal suspend fun handleIncomingCallScreening(
      repository: HyperShieldRepository,
      rawNumber: String,
      stirStatus: StirShakenStatus,
      cnapDisplay: String?,
      fallbackAllowReason: String,
      eventTimestamp: Long = System.currentTimeMillis(),
      onPostSuspiciousAlert: (SuspiciousCallAlert) -> Unit,
      onPostBlockedAlert: (SuspiciousCallAlert) -> Unit = {},
      onShowLiveOverlay: (SuspiciousCallAlert, Boolean) -> Unit = { _, _ -> },
      onRespond: (CallResponse) -> Unit,
    ): ScreeningVerdict {
      val verdict =
        try {
          repository.evaluateIncomingCall(
            phoneNumber = rawNumber,
            stirShakenStatus = stirStatus,
            cnapDisplayName = cnapDisplay,
          )
        } catch (ce: CancellationException) {
          throw ce
        } catch (e: Exception) {
          Log.e(TAG, "Call screening evaluation failed; allowing call as fallback", e)
          ScreeningVerdict.Allow(
            matchedContact = null,
            reason = fallbackAllowReason,
            riskLevel = RiskLevel.SAFE,
            source = "FALLBACK_ALLOW",
          )
        }

      // Persist atomically BEFORE respondToCall so Android/HyperOS unbinding cannot drop the log.
      withContext(NonCancellable) {
        runCatching {
            repository.persistScreeningVerdict(
              phoneNumber = rawNumber,
              stirShakenStatus = stirStatus,
              verdict = verdict,
              timestamp = eventTimestamp,
            )
          }
          .onFailure { err ->
            Log.e(TAG, "Failed to persist call screening log before respondToCall", err)
          }
      }

      val response =
        when (verdict) {
          is ScreeningVerdict.Block -> {
            val alert =
              SuspiciousCallAlert(
                phoneNumber = rawNumber,
                cnapLabel = verdict.cnapLabel,
                countryRegion = verdict.countryRegion,
                reason = verdict.reason,
                source = verdict.source,
                stirShakenStatus = stirStatus,
                timestamp = eventTimestamp,
              )
            onPostBlockedAlert(alert)
            onShowLiveOverlay(alert, true)
            CallResponse.Builder()
              .setDisallowCall(true)
              .setRejectCall(true)
              .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                  setSilenceCall(true)
                }
              }
              .setSkipCallLog(false)
              .setSkipNotification(true)
              .build()
          }
          is ScreeningVerdict.WarnMedium -> {
            val alert =
              SuspiciousCallAlert(
                phoneNumber = rawNumber,
                cnapLabel = verdict.cnapLabel,
                countryRegion = verdict.countryRegion,
                reason = verdict.reason,
                source = verdict.source,
                stirShakenStatus = stirStatus,
                timestamp = eventTimestamp,
              )
            onPostSuspiciousAlert(alert)
            onShowLiveOverlay(alert, false)
            CallResponse.Builder()
              .setDisallowCall(false)
              .setRejectCall(false)
              .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                  setSilenceCall(false)
                }
              }
              .setSkipCallLog(false)
              .setSkipNotification(false)
              .build()
          }
          is ScreeningVerdict.Allow ->
            CallResponse.Builder()
              .setDisallowCall(false)
              .setRejectCall(false)
              .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                  setSilenceCall(false)
                }
              }
              .build()
        }

      onRespond(response)
      return verdict
    }
  }
}
