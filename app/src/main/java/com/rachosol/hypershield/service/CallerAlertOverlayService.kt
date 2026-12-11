package com.rachosol.hypershield.service

import android.Manifest
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import android.text.TextUtils
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.rachosol.hypershield.R
import com.rachosol.hypershield.data.local.StirShakenStatus

/**
 * Displays a compact floating risk alert pill at the top of the screen (including over the
 * lockscreen / incoming call UI) when [HyperCallScreeningService] classifies an incoming call
 * as Suspicious (Medium Risk) or Blocked (High Risk) and overlay permission is granted.
 */
class CallerAlertOverlayService : Service() {

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent?.action == ACTION_DISMISS_ALERT) {
      LiveOverlayWindowController.dismiss(applicationContext)
      stopSelf()
      return START_NOT_STICKY
    }

    val phoneNumber = intent?.getStringExtra(EXTRA_PHONE_NUMBER).orEmpty()
    val riskTitle =
      intent?.getStringExtra(EXTRA_RISK_TITLE).orEmpty().ifBlank {
        getString(R.string.overlay_title_suspicious)
      }
    val categoryReason = intent?.getStringExtra(EXTRA_CATEGORY_REASON).orEmpty()
    val isBlocked = intent?.getBooleanExtra(EXTRA_IS_BLOCKED, false) ?: false
    val stirShakenStatus =
      intent?.getStringExtra(EXTRA_STIR_SHAKEN_STATUS)?.let { raw ->
        runCatching { StirShakenStatus.valueOf(raw) }.getOrNull()
      } ?: StirShakenStatus.NOT_VERIFIED

    if (phoneNumber.isBlank() || !canDrawOverlays(applicationContext)) {
      stopSelf()
      return START_NOT_STICKY
    }

    LiveOverlayWindowController.show(
      appContext = applicationContext,
      phoneNumber = phoneNumber,
      riskTitle = riskTitle,
      categoryReason = categoryReason,
      isBlocked = isBlocked,
      stirShakenStatus = stirShakenStatus,
      onDismissed = { stopSelf() },
    )
    return START_NOT_STICKY
  }

  override fun onDestroy() {
    LiveOverlayWindowController.dismiss(applicationContext, notifyCallback = false)
    super.onDestroy()
  }

  companion object {
    private const val TAG = "CallerAlertOverlay"
    const val ACTION_SHOW_ALERT = "com.rachosol.hypershield.action.SHOW_CALLER_ALERT"
    const val ACTION_DISMISS_ALERT = "com.rachosol.hypershield.action.DISMISS_CALLER_ALERT"

    const val EXTRA_PHONE_NUMBER = "extra_phone_number"
    const val EXTRA_RISK_TITLE = "extra_risk_title"
    const val EXTRA_CATEGORY_REASON = "extra_category_reason"
    const val EXTRA_IS_BLOCKED = "extra_is_blocked"
    const val EXTRA_STIR_SHAKEN_STATUS = "extra_stir_shaken_status"

    internal const val TIMEOUT_SUSPICIOUS_MS = 25_000L
    internal const val TIMEOUT_BLOCKED_MS = 8_000L

    fun canDrawOverlays(context: Context): Boolean =
      runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)

    /**
     * Launches the live floating alert over the incoming call / lockscreen if overlay permission is
     * granted. Falls back safely to attaching directly via [WindowManager] if Android 12+ restricts
     * background service starts from [android.telecom.CallScreeningService].
     */
    fun showAlert(
      context: Context,
      phoneNumber: String,
      riskTitle: String,
      categoryReason: String,
      isBlocked: Boolean,
      stirShakenStatus: StirShakenStatus = StirShakenStatus.NOT_VERIFIED,
    ): Boolean {
      if (!canDrawOverlays(context)) return false
      val appContext = context.applicationContext
      val intent =
        Intent(appContext, CallerAlertOverlayService::class.java).apply {
          action = ACTION_SHOW_ALERT
          putExtra(EXTRA_PHONE_NUMBER, phoneNumber)
          putExtra(EXTRA_RISK_TITLE, riskTitle)
          putExtra(EXTRA_CATEGORY_REASON, categoryReason)
          putExtra(EXTRA_IS_BLOCKED, isBlocked)
          putExtra(EXTRA_STIR_SHAKEN_STATUS, stirShakenStatus.name)
        }
      return try {
        appContext.startService(intent)
        true
      } catch (e: Exception) {
        Log.w(TAG, "Background service start restricted; displaying overlay directly", e)
        LiveOverlayWindowController.show(
          appContext = appContext,
          phoneNumber = phoneNumber,
          riskTitle = riskTitle,
          categoryReason = categoryReason,
          isBlocked = isBlocked,
          stirShakenStatus = stirShakenStatus,
        )
        true
      }
    }

    fun dismissAlert(context: Context) {
      LiveOverlayWindowController.dismiss(context.applicationContext)
    }

    internal fun buildOverlayLayoutParams(context: Context): WindowManager.LayoutParams {
      val windowType =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
          @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        }

      @Suppress("DEPRECATION")
      val flags =
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
          WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
          WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
          WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
          WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN

      return WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        windowType,
        flags,
        PixelFormat.TRANSLUCENT,
      ).apply {
        gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        y = dpToPx(context, 44)
      }
    }

    internal fun dpToPx(context: Context, dp: Int): Int =
      TypedValue.applyDimension(
          TypedValue.COMPLEX_UNIT_DIP,
          dp.toFloat(),
          context.resources.displayMetrics,
        )
        .toInt()
  }
}

/**
 * Single-instance main-looper window controller shared by [CallerAlertOverlayService] and the
 * Android 12+ background fallback so at most one alert card is ever attached to [WindowManager].
 */
internal object LiveOverlayWindowController {
  private const val TAG = "LiveOverlayController"

  private val mainHandler = Handler(Looper.getMainLooper())
  private var currentView: View? = null
  private var dismissRunnable: Runnable? = null
  private var onDismissCallback: (() -> Unit)? = null
  private var telephonyCallbackApi31: Any? = null
  @Suppress("DEPRECATION") private var legacyPhoneListener: PhoneStateListener? = null
  private var registeredTelephonyManager: TelephonyManager? = null
  private var sawRingingState: Boolean = false

  fun show(
    appContext: Context,
    phoneNumber: String,
    riskTitle: String,
    categoryReason: String,
    isBlocked: Boolean,
    stirShakenStatus: StirShakenStatus = StirShakenStatus.NOT_VERIFIED,
    onDismissed: (() -> Unit)? = null,
  ) {
    mainHandler.post {
      if (!CallerAlertOverlayService.canDrawOverlays(appContext)) {
        onDismissed?.invoke()
        return@post
      }

      removeCurrentViewInternal(appContext, notifyCallback = false)
      onDismissCallback = onDismissed
      sawRingingState = false

      val windowManager =
        appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: run {
          onDismissed?.invoke()
          return@post
        }

      val cardView =
        buildOverlayCardView(
          context = appContext,
          phoneNumber = phoneNumber,
          riskTitle = riskTitle,
          categoryReason = categoryReason,
          isBlocked = isBlocked,
          stirShakenStatus = stirShakenStatus,
          onCloseClick = { dismiss(appContext) },
        )
      val layoutParams = CallerAlertOverlayService.buildOverlayLayoutParams(appContext)

      try {
        windowManager.addView(cardView, layoutParams)
        currentView = cardView
      } catch (e: Exception) {
        Log.e(TAG, "Unable to attach live caller alert overlay", e)
        currentView = null
        onDismissCallback?.invoke()
        onDismissCallback = null
        return@post
      }

      if (!isBlocked) {
        registerCallStateAutoDismiss(appContext)
      }

      val timeoutMs =
        if (isBlocked) CallerAlertOverlayService.TIMEOUT_BLOCKED_MS
        else CallerAlertOverlayService.TIMEOUT_SUSPICIOUS_MS
      val timeoutTask = Runnable { dismiss(appContext) }
      dismissRunnable = timeoutTask
      mainHandler.postDelayed(timeoutTask, timeoutMs)
    }
  }

  fun dismiss(appContext: Context, notifyCallback: Boolean = true) {
    mainHandler.post { removeCurrentViewInternal(appContext, notifyCallback) }
  }

  private fun removeCurrentViewInternal(appContext: Context, notifyCallback: Boolean) {
    dismissRunnable?.let { mainHandler.removeCallbacks(it) }
    dismissRunnable = null
    unregisterCallStateListener()

    val viewToRemove = currentView
    currentView = null
    if (viewToRemove != null) {
      val wm = appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
      runCatching { wm?.removeViewImmediate(viewToRemove) }
        .onFailure { runCatching { wm?.removeView(viewToRemove) } }
    }

    val cb = onDismissCallback
    onDismissCallback = null
    if (notifyCallback) {
      cb?.invoke()
    }
  }

  private fun registerCallStateAutoDismiss(appContext: Context) {
    if (
      ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_PHONE_STATE) !=
        PackageManager.PERMISSION_GRANTED
    ) {
      return
    }
    val tm = appContext.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager ?: return
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val callback = createApi31CallStateCallback(appContext)
        tm.registerTelephonyCallback(appContext.mainExecutor, callback)
        telephonyCallbackApi31 = callback
        registeredTelephonyManager = tm
      } else {
        @Suppress("DEPRECATION")
        val listener =
          object : PhoneStateListener() {
            @Deprecated("Deprecated in Java")
            override fun onCallStateChanged(state: Int, incomingNumber: String?) {
              handleCallStateChange(appContext, state)
            }
          }
        @Suppress("DEPRECATION") tm.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
        legacyPhoneListener = listener
        registeredTelephonyManager = tm
      }
    } catch (se: SecurityException) {
      Log.w(TAG, "READ_PHONE_STATE missing; relying on safety timeout for overlay auto-dismiss", se)
    } catch (e: Exception) {
      Log.w(TAG, "Could not register call state listener for overlay", e)
    }
  }

  @RequiresApi(Build.VERSION_CODES.S)
  private fun createApi31CallStateCallback(appContext: Context): TelephonyCallback =
    object : TelephonyCallback(), TelephonyCallback.CallStateListener {
      override fun onCallStateChanged(state: Int) {
        handleCallStateChange(appContext, state)
      }
    }

  private fun handleCallStateChange(appContext: Context, state: Int) {
    when (state) {
      TelephonyManager.CALL_STATE_RINGING -> sawRingingState = true
      TelephonyManager.CALL_STATE_OFFHOOK -> dismiss(appContext)
      TelephonyManager.CALL_STATE_IDLE -> {
        if (sawRingingState) {
          dismiss(appContext)
        }
      }
    }
  }

  private fun unregisterCallStateListener() {
    val tm = registeredTelephonyManager ?: return
    registeredTelephonyManager = null
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val cb = telephonyCallbackApi31 as? TelephonyCallback
      telephonyCallbackApi31 = null
      if (cb != null) {
        runCatching { tm.unregisterTelephonyCallback(cb) }
      }
    } else {
      @Suppress("DEPRECATION") val listener = legacyPhoneListener
      legacyPhoneListener = null
      if (listener != null) {
        @Suppress("DEPRECATION") runCatching { tm.listen(listener, PhoneStateListener.LISTEN_NONE) }
      }
    }
  }

  internal fun buildOverlayCardView(
    context: Context,
    phoneNumber: String,
    riskTitle: String,
    categoryReason: String,
    isBlocked: Boolean,
    stirShakenStatus: StirShakenStatus = StirShakenStatus.NOT_VERIFIED,
    onCloseClick: () -> Unit,
  ): View {
    val accentColor = if (isBlocked) Color.parseColor("#EF4444") else Color.parseColor("#F59E0B")
    val softAccentText = if (isBlocked) Color.parseColor("#FCA5A5") else Color.parseColor("#FDE68A")
    val badgeBgColor = if (isBlocked) Color.parseColor("#33EF4444") else Color.parseColor("#33F59E0B")
    val cardBgColor = Color.parseColor("#F20F172A")

    val root =
      FrameLayout(context).apply {
        val hPad = CallerAlertOverlayService.dpToPx(context, 16)
        val vPad = CallerAlertOverlayService.dpToPx(context, 6)
        setPadding(hPad, vPad, hPad, vPad)
      }

    val cardBackground =
      GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = CallerAlertOverlayService.dpToPx(context, 22).toFloat()
        setColor(cardBgColor)
        setStroke(CallerAlertOverlayService.dpToPx(context, 2), accentColor)
      }

    val card =
      LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = cardBackground
        elevation = CallerAlertOverlayService.dpToPx(context, 12).toFloat()
        setPadding(
          CallerAlertOverlayService.dpToPx(context, 14),
          CallerAlertOverlayService.dpToPx(context, 12),
          CallerAlertOverlayService.dpToPx(context, 8),
          CallerAlertOverlayService.dpToPx(context, 12),
        )
      }

    val iconContainerSize = CallerAlertOverlayService.dpToPx(context, 42)
    val iconBadge =
      FrameLayout(context).apply {
        layoutParams = LinearLayout.LayoutParams(iconContainerSize, iconContainerSize)
        background =
          GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(badgeBgColor)
          }
      }
    val shieldIcon =
      ImageView(context).apply {
        val iconSize = CallerAlertOverlayService.dpToPx(context, 24)
        layoutParams = FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER)
        setImageResource(R.drawable.ic_shield_alert_overlay)
        setColorFilter(accentColor)
        contentDescription = riskTitle
      }
    iconBadge.addView(shieldIcon)

    val textColumn =
      LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams =
          LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = CallerAlertOverlayService.dpToPx(context, 12)
            marginEnd = CallerAlertOverlayService.dpToPx(context, 6)
          }
      }

    val titleView =
      TextView(context).apply {
        text = riskTitle
        setTextColor(Color.parseColor("#F8FAFC"))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        setTypeface(Typeface.DEFAULT_BOLD)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
      }
    textColumn.addView(titleView)

    val numberView =
      TextView(context).apply {
        text = phoneNumber
        setTextColor(Color.parseColor("#CBD5E1"))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        typeface = Typeface.MONOSPACE
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        setPadding(0, CallerAlertOverlayService.dpToPx(context, 2), 0, 0)
      }
    textColumn.addView(numberView)

    if (categoryReason.isNotBlank()) {
      val reasonView =
        TextView(context).apply {
          text = categoryReason
          setTextColor(softAccentText)
          setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
          maxLines = 2
          ellipsize = TextUtils.TruncateAt.END
          setPadding(0, CallerAlertOverlayService.dpToPx(context, 2), 0, 0)
        }
      textColumn.addView(reasonView)
    }

    if (
      stirShakenStatus == StirShakenStatus.PASSED ||
        stirShakenStatus == StirShakenStatus.FAILED
    ) {
      val isPassed = stirShakenStatus == StirShakenStatus.PASSED
      val badgeText =
        if (isPassed) context.getString(R.string.stir_badge_passed)
        else context.getString(R.string.stir_badge_failed)
      val pillTextColor =
        if (isPassed) Color.parseColor("#6EE7B7") else Color.parseColor("#FCA5A5")
      val pillFillColor =
        if (isPassed) Color.parseColor("#2E10B981") else Color.parseColor("#33EF4444")
      val pillStrokeColor =
        if (isPassed) Color.parseColor("#8010B981") else Color.parseColor("#99EF4444")

      val stirBadgeView =
        TextView(context).apply {
          tag = "overlay_stir_badge_${stirShakenStatus.name.lowercase()}"
          text = badgeText
          setTextColor(pillTextColor)
          setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
          setTypeface(Typeface.DEFAULT_BOLD)
          maxLines = 1
          ellipsize = TextUtils.TruncateAt.END
          background =
            GradientDrawable().apply {
              shape = GradientDrawable.RECTANGLE
              cornerRadius = CallerAlertOverlayService.dpToPx(context, 10).toFloat()
              setColor(pillFillColor)
              setStroke(CallerAlertOverlayService.dpToPx(context, 1), pillStrokeColor)
            }
          val hPad = CallerAlertOverlayService.dpToPx(context, 8)
          val vPad = CallerAlertOverlayService.dpToPx(context, 3)
          setPadding(hPad, vPad, hPad, vPad)
          layoutParams =
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
              )
              .apply { topMargin = CallerAlertOverlayService.dpToPx(context, 5) }
        }
      textColumn.addView(stirBadgeView)
    }

    val touchSize = CallerAlertOverlayService.dpToPx(context, 48)
    val closeButton =
      ImageButton(context).apply {
        layoutParams = LinearLayout.LayoutParams(touchSize, touchSize)
        setImageResource(R.drawable.ic_close_overlay)
        setColorFilter(Color.parseColor("#E2E8F0"))
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        val pad = CallerAlertOverlayService.dpToPx(context, 12)
        setPadding(pad, pad, pad, pad)
        background =
          GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#24FFFFFF"))
          }
        contentDescription = context.getString(R.string.overlay_close_cd)
        setOnClickListener { onCloseClick() }
      }

    card.addView(iconBadge)
    card.addView(textColumn)
    card.addView(closeButton)

    val cardParams =
      FrameLayout.LayoutParams(
        FrameLayout.LayoutParams.MATCH_PARENT,
        FrameLayout.LayoutParams.WRAP_CONTENT,
      )
    root.addView(card, cardParams)
    return root
  }
}
