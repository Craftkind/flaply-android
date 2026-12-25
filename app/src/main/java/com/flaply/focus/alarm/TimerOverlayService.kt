package com.flaply.focus.alarm

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.flaply.focus.MainActivity
import com.flaply.focus.R
import kotlin.math.abs

class TimerOverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var pulseAnimator: ObjectAnimator? = null
    private var hintAnimator: ObjectAnimator? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannels()
        when (intent?.action) {
            ACTION_KEEP_ALIVE -> {
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "Flaply running"
                val subtitle = intent.getStringExtra(EXTRA_SUBTITLE) ?: "Tap to return"
                startAsForeground(buildRunningNotification(title, subtitle))
            }
            ACTION_SHOW_ALERT -> {
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "Time's Up!"
                val accent = intent.getIntExtra(EXTRA_ACCENT_COLOR, 0xFFFF6B4A.toInt())
                val source = intent.getStringExtra(AlarmScheduler.EXTRA_ALERT_SOURCE) ?: "TIMER"
                val soundUri = intent.getStringExtra(AlarmScheduler.EXTRA_SOUND_URI)
                val vibrate = intent.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATE, true)
                val alertId = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_ID)
                    ?: "alert_${source.lowercase()}"

                lastAlertId = alertId
                lastAlertTitle = title
                lastAlertSource = source
                lastAlertSoundUri = soundUri
                lastAlertVibrate = vibrate

                val fullScreenIntent = buildFullScreenAlertIntent(
                    alertId = alertId,
                    title = title,
                    source = source,
                    soundUri = soundUri,
                    vibrate = vibrate
                )

                startAsForeground(
                    buildAlertNotification(
                        title = title,
                        source = source,
                        fullScreenIntent = fullScreenIntent
                    )
                )

                val lockedOrScreenOff = isDeviceLockedOrScreenOff()
                if (lockedOrScreenOff) {
                    // Launch lock-screen full-screen alert right away if allowed by OS
                    launchFullScreenFallbackIfAllowed(fullScreenIntent)
                } else if (!OverlayAlertBridge.isAppVisible && canDrawOverlays(this)) {
                    showBottomSwipeOverlay(title = title, source = source, accentColor = accent)
                }
            }
            ACTION_TRIGGER_ALARM -> {
                val alarmId = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_ID) ?: "alarm"
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "Alarm"
                val soundUri = intent.getStringExtra(AlarmScheduler.EXTRA_SOUND_URI)
                val vibrate = intent.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATE, true)
                val accent = intent.getIntExtra(EXTRA_ACCENT_COLOR, 0xFFFF6B4A.toInt())
                val source = intent.getStringExtra(AlarmScheduler.EXTRA_ALERT_SOURCE) ?: "ALARM"

                lastAlertId = alarmId
                lastAlertTitle = title
                lastAlertSource = source
                lastAlertSoundUri = soundUri
                lastAlertVibrate = vibrate

                val helper = OverlayAlertBridge.activeAlarmHelper ?: AlarmHelper(applicationContext).also {
                    OverlayAlertBridge.activeAlarmHelper = it
                }
                helper.triggerAlert(playSound = true, vibrate = vibrate, soundUriString = soundUri)

                val fullScreenIntent = buildFullScreenAlertIntent(
                    alertId = alarmId,
                    title = title,
                    source = source,
                    soundUri = soundUri,
                    vibrate = vibrate
                )

                startAsForeground(
                    buildAlertNotification(
                        title = title,
                        source = source,
                        fullScreenIntent = fullScreenIntent
                    )
                )

                if (isDeviceLockedOrScreenOff()) {
                    launchFullScreenFallbackIfAllowed(fullScreenIntent)
                } else if (!OverlayAlertBridge.isAppVisible && canDrawOverlays(this)) {
                    showBottomSwipeOverlay(title = title, source = source, accentColor = accent)
                }
            }
            ACTION_HIDE_OVERLAY -> {
                removeFloatingOverlay()
            }
            ACTION_STOP_ALERT -> {
                removeFloatingOverlay()
                OverlayAlertBridge.requestStopFromOverlay()
                stopSelfSafe()
            }
            ACTION_SNOOZE_5 -> handleSnooze(5)
            ACTION_SNOOZE_10 -> handleSnooze(10)
            ACTION_STOP_SERVICE -> {
                removeFloatingOverlay()
                stopSelfSafe()
            }
        }
        return START_NOT_STICKY
    }

    private fun handleSnooze(minutes: Int) {
        removeFloatingOverlay()
        val id = lastAlertId ?: "alert_snooze"
        AlarmScheduler.scheduleSnooze(
            context = this,
            alarmId = id,
            label = lastAlertTitle ?: "Flaply",
            soundUri = lastAlertSoundUri,
            vibrate = lastAlertVibrate,
            minutes = minutes,
            alertSource = lastAlertSource
        )
        OverlayAlertBridge.requestSnoozeFromOverlay()
        stopSelfSafe()
    }

    private fun isDeviceLockedOrScreenOff(): Boolean {
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val screenOff = pm != null && !pm.isInteractive
        val locked = km != null && km.isKeyguardLocked
        return screenOff || locked
    }

    private fun buildFullScreenAlertIntent(
        alertId: String,
        title: String,
        source: String,
        soundUri: String?,
        vibrate: Boolean
    ): PendingIntent = PendingIntent.getActivity(
        this,
        21,
        Intent(this, AlarmRingActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(AlarmScheduler.EXTRA_ALARM_ID, alertId)
            putExtra(AlarmScheduler.EXTRA_ALARM_LABEL, title)
            putExtra(AlarmScheduler.EXTRA_ALERT_SOURCE, source)
            putExtra(AlarmScheduler.EXTRA_SOUND_URI, soundUri)
            putExtra(AlarmScheduler.EXTRA_VIBRATE, vibrate)
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun launchFullScreenFallbackIfAllowed(pending: PendingIntent) {
        // Primary delivery is NotificationCompat.setFullScreenIntent; also try direct send
        // when screen is already on & locked or overlay permission is granted.
        if (canDrawOverlays(this)) {
            runCatching { pending.send() }
        }
    }

    private fun startAsForeground(notification: Notification) {
        runCatching {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            } else {
                0
            }
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
        }
    }

    private fun stopSelfSafe() {
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        stopSelf()
    }

    /**
     * Lightweight native View floating card anchored at the bottom for easy thumb reach.
     * Dragging upward anywhere on the card lifts it with a subtle progress glow and haptic tick,
     * stopping the alert once released past the threshold (or springing back cleanly).
     */
    private fun showBottomSwipeOverlay(title: String, source: String, accentColor: Int) {
        removeFloatingOverlay()
        val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        windowManager = wm

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val maxCardWidth = (resources.displayMetrics.widthPixels - dp(24)).coerceAtMost(dp(420))
        val baseBottomY = dp(28)

        val params = WindowManager.LayoutParams(
            maxCardWidth,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            x = 0
            y = baseBottomY
        }

        val cardBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(28).toFloat()
            setColor(0xF5121217.toInt())
            setStroke(dp(2), Color.argb(180, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)))
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(18), dp(10), dp(18), dp(16))
            background = cardBg
            elevation = dp(16).toFloat()
        }

        // Top subtle pill drag handle
        val handleBar = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(4)).apply {
                bottomMargin = dp(6)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(4).toFloat()
                setColor(0x66FFFFFF)
            }
        }

        // Animated swipe-up hint label
        val hintText = TextView(this).apply {
            text = "▲  Swipe up to stop"
            setTextColor(accentColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            letterSpacing = 0.04f
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        hintAnimator = ObjectAnimator.ofFloat(hintText, View.TRANSLATION_Y, 0f, -dp(4).toFloat()).apply {
            duration = 680L
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            start()
        }

        // Middle content row: pulsing dot + source + title (tap to open Flaply)
        val infoRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) }
        }

        val dot = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(11), dp(11)).apply {
                marginEnd = dp(10)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(accentColor)
            }
        }
        pulseAnimator = ObjectAnimator.ofFloat(dot, View.ALPHA, 1f, 0.25f).apply {
            duration = 550L
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            start()
        }

        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val sourceView = TextView(this).apply {
            text = when (source) {
                "POMODORO" -> "POMODORO"
                "TIMER" -> "TIMER"
                else -> "ALARM"
            }
            setTextColor(accentColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            letterSpacing = 0.14f
        }
        val labelView = TextView(this).apply {
            text = title
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            maxLines = 1
        }
        titleCol.addView(sourceView)
        titleCol.addView(labelView)
        infoRow.addView(dot)
        infoRow.addView(titleCol)

        // Bottom snooze row: +5m and +10m for ALL 3 (Alarms, Timers, Pomodoro)
        val snoozeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        fun makeSnoozeChip(minutes: Int, marginEndDp: Int): TextView = TextView(this).apply {
            text = "Snooze +${minutes}m"
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setPadding(dp(14), dp(11), dp(14), dp(11))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(50).toFloat()
                setColor(0xFF23232B.toInt())
                setStroke(dp(1), 0x2EFFFFFF)
            }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(marginEndDp)
            }
            setOnClickListener { handleSnooze(minutes) }
        }

        snoozeRow.addView(makeSnoozeChip(5, 8))
        snoozeRow.addView(makeSnoozeChip(10, 0))

        card.addView(handleBar)
        card.addView(hintText)
        card.addView(infoRow)
        card.addView(snoozeRow)

        // Swipe-up-to-stop gesture across the card surface
        val stopThresholdPx = dp(92).toFloat()
        var startRawY = 0f
        var currentLift = 0f
        var moved = false
        var crossed = false

        card.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startRawY = event.rawY
                    currentLift = 0f
                    moved = false
                    crossed = false
                    view.animate().cancel()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = event.rawY - startRawY // negative when dragging UP
                    if (abs(dy) > dp(6)) moved = true
                    // Elastic resistance when pulling slightly downward; smooth 1:1 upward
                    val translation = if (dy < 0f) dy else dy * 0.22f
                    currentLift = -translation
                    view.translationY = translation
                    val progress = (currentLift / stopThresholdPx).coerceIn(0f, 1.4f)
                    view.alpha = (1f - (progress * 0.42f)).coerceIn(0.45f, 1f)
                    if (currentLift >= stopThresholdPx && !crossed) {
                        crossed = true
                        hintText.text = "▲  Release to stop"
                        cardBg.setStroke(dp(2), accentColor)
                        triggerThresholdHaptic()
                    } else if (currentLift < stopThresholdPx * 0.85f && crossed) {
                        crossed = false
                        hintText.text = "▲  Swipe up to stop"
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (!moved && event.actionMasked == MotionEvent.ACTION_UP) {
                        val openIntent = Intent(this@TimerOverlayService, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        }
                        startActivity(openIntent)
                    } else if (currentLift >= stopThresholdPx && event.actionMasked == MotionEvent.ACTION_UP) {
                        view.animate()
                            .translationY(-dp(240).toFloat())
                            .alpha(0f)
                            .setDuration(190L)
                            .setInterpolator(DecelerateInterpolator())
                            .setListener(object : AnimatorListenerAdapter() {
                                override fun onAnimationEnd(animation: Animator) {
                                    removeFloatingOverlay()
                                    OverlayAlertBridge.requestStopFromOverlay()
                                    stopSelfSafe()
                                }
                            })
                            .start()
                    } else {
                        hintText.text = "▲  Swipe up to stop"
                        view.animate()
                            .translationY(0f)
                            .alpha(1f)
                            .setDuration(280L)
                            .setInterpolator(OvershootInterpolator(1.25f))
                            .start()
                    }
                    true
                }
                else -> false
            }
        }

        card.alpha = 0f
        card.translationY = dp(80).toFloat()

        runCatching {
            wm.addView(card, params)
            overlayView = card
            card.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(280L)
                .setInterpolator(OvershootInterpolator(1.05f))
                .start()
        }
    }

    private fun triggerThresholdHaptic() {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return
        if (!vibrator.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(24L, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(24L)
        }
    }

    private fun removeFloatingOverlay() {
        pulseAnimator?.cancel()
        pulseAnimator = null
        hintAnimator?.cancel()
        hintAnimator = null
        overlayView?.let { view ->
            runCatching {
                view.animate().cancel()
                windowManager?.removeView(view)
            }
        }
        overlayView = null
    }

    private fun buildRunningNotification(title: String, subtitle: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            10,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_RUNNING)
            .setSmallIcon(R.drawable.ic_stat_flaply)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun buildAlertNotification(
        title: String,
        source: String,
        fullScreenIntent: PendingIntent
    ): Notification {
        val stopPending = PendingIntent.getService(
            this,
            12,
            Intent(this, TimerOverlayService::class.java).apply { action = ACTION_STOP_ALERT },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val snooze5Pending = PendingIntent.getService(
            this,
            13,
            Intent(this, TimerOverlayService::class.java).apply { action = ACTION_SNOOZE_5 },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val snooze10Pending = PendingIntent.getService(
            this,
            14,
            Intent(this, TimerOverlayService::class.java).apply { action = ACTION_SNOOZE_10 },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val subtitle = when (source) {
            "POMODORO" -> "Pomodoro finished — swipe up or tap Stop"
            "TIMER" -> "Timer finished — swipe up or tap Stop"
            else -> "Alarm ringing — swipe up or tap Stop"
        }

        return NotificationCompat.Builder(this, CHANNEL_ALERT)
            .setSmallIcon(R.drawable.ic_stat_flaply)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setContentIntent(fullScreenIntent)
            .setFullScreenIntent(fullScreenIntent, true)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(0, "+5m", snooze5Pending)
            .addAction(0, "+10m", snooze10Pending)
            .addAction(0, "Stop", stopPending)
            .build()
    }

    private fun ensureChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val runningChannel = NotificationChannel(
                CHANNEL_RUNNING,
                "Active Timers",
                NotificationManager.IMPORTANCE_LOW
            )
            val alertChannel = NotificationChannel(
                CHANNEL_ALERT,
                "Timer & Alarm Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setBypassDnd(true)
            }
            nm.createNotificationChannel(runningChannel)
            nm.createNotificationChannel(alertChannel)
        }
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()

    override fun onDestroy() {
        removeFloatingOverlay()
        super.onDestroy()
    }

    companion object {
        private var lastAlertId: String? = null
        private var lastAlertTitle: String? = null
        private var lastAlertSource: String = "ALARM"
        private var lastAlertSoundUri: String? = null
        private var lastAlertVibrate: Boolean = true

        private const val CHANNEL_RUNNING = "flaply_running"
        private const val CHANNEL_ALERT = "flaply_alerts"
        private const val NOTIFICATION_ID = 4041

        private const val ACTION_KEEP_ALIVE = "com.flaply.focus.ACTION_KEEP_ALIVE"
        private const val ACTION_SHOW_ALERT = "com.flaply.focus.ACTION_SHOW_ALERT"
        private const val ACTION_TRIGGER_ALARM = "com.flaply.focus.ACTION_TRIGGER_ALARM"
        private const val ACTION_HIDE_OVERLAY = "com.flaply.focus.ACTION_HIDE_OVERLAY"
        private const val ACTION_STOP_ALERT = "com.flaply.focus.ACTION_STOP_ALERT"
        private const val ACTION_SNOOZE_5 = "com.flaply.focus.ACTION_SNOOZE_5"
        private const val ACTION_SNOOZE_10 = "com.flaply.focus.ACTION_SNOOZE_10"
        private const val ACTION_STOP_SERVICE = "com.flaply.focus.ACTION_STOP_SERVICE"

        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_SUBTITLE = "extra_subtitle"
        private const val EXTRA_ACCENT_COLOR = "extra_accent_color"

        fun canDrawOverlays(context: Context): Boolean =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Settings.canDrawOverlays(context)
            } else {
                true
            }

        fun startKeepAlive(context: Context, title: String, subtitle: String) {
            val intent = Intent(context, TimerOverlayService::class.java).apply {
                action = ACTION_KEEP_ALIVE
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_SUBTITLE, subtitle)
            }
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun showAlertOverlay(
            context: Context,
            title: String,
            accentColorArgb: Int,
            alertSource: String = "TIMER",
            alertId: String = "alert_${alertSource.lowercase()}",
            soundUri: String? = null,
            vibrate: Boolean = true
        ) {
            val intent = Intent(context, TimerOverlayService::class.java).apply {
                action = ACTION_SHOW_ALERT
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_ACCENT_COLOR, accentColorArgb)
                putExtra(AlarmScheduler.EXTRA_ALARM_ID, alertId)
                putExtra(AlarmScheduler.EXTRA_ALERT_SOURCE, alertSource)
                putExtra(AlarmScheduler.EXTRA_SOUND_URI, soundUri)
                putExtra(AlarmScheduler.EXTRA_VIBRATE, vibrate)
            }
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun triggerBackgroundAlarm(
            context: Context,
            alarmId: String,
            title: String,
            soundUri: String?,
            vibrate: Boolean,
            accentColorArgb: Int,
            alertSource: String = "ALARM"
        ) {
            val intent = Intent(context, TimerOverlayService::class.java).apply {
                action = ACTION_TRIGGER_ALARM
                putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
                putExtra(EXTRA_TITLE, title)
                putExtra(AlarmScheduler.EXTRA_SOUND_URI, soundUri)
                putExtra(AlarmScheduler.EXTRA_VIBRATE, vibrate)
                putExtra(EXTRA_ACCENT_COLOR, accentColorArgb)
                putExtra(AlarmScheduler.EXTRA_ALERT_SOURCE, alertSource)
            }
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun stopAlertOnly(context: Context) {
            val intent = Intent(context, TimerOverlayService::class.java).apply {
                action = ACTION_STOP_ALERT
            }
            runCatching { context.startService(intent) }
        }

        fun hideOverlayOnly(context: Context) {
            val intent = Intent(context, TimerOverlayService::class.java).apply {
                action = ACTION_HIDE_OVERLAY
            }
            runCatching { context.startService(intent) }
        }

        fun stopAll(context: Context) {
            val intent = Intent(context, TimerOverlayService::class.java).apply {
                action = ACTION_STOP_SERVICE
            }
            runCatching { context.startService(intent) }
        }
    }
}
