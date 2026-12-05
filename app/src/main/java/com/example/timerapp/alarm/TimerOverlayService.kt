package com.example.timerapp.alarm

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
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
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.timerapp.MainActivity
import com.example.timerapp.R
import kotlin.math.abs

class TimerOverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var pulseAnimator: ObjectAnimator? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannels()
        when (intent?.action) {
            ACTION_KEEP_ALIVE -> {
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "Tock running"
                val subtitle = intent.getStringExtra(EXTRA_SUBTITLE) ?: "Tap to return"
                startAsForeground(buildRunningNotification(title, subtitle))
            }
            ACTION_SHOW_ALERT -> {
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "Time's Up!"
                val accent = intent.getIntExtra(EXTRA_ACCENT_COLOR, 0xFFFF6B4A.toInt())
                val allowSnooze = intent.getBooleanExtra(EXTRA_ALLOW_SNOOZE, false)
                startAsForeground(buildAlertNotification(title, allowSnooze, fullScreenIntent = null))
                if (!OverlayAlertBridge.isAppVisible && canDrawOverlays(this)) {
                    showFloatingOverlay(title = title, accentColor = accent, allowSnooze = allowSnooze)
                }
            }
            ACTION_TRIGGER_ALARM -> {
                val alarmId = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_ID) ?: "alarm"
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "Alarm"
                val soundUri = intent.getStringExtra(AlarmScheduler.EXTRA_SOUND_URI)
                val vibrate = intent.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATE, true)
                val accent = intent.getIntExtra(EXTRA_ACCENT_COLOR, 0xFFFF6B4A.toInt())

                lastAlarmId = alarmId
                lastAlarmTitle = title
                lastAlarmSoundUri = soundUri
                lastAlarmVibrate = vibrate

                val helper = OverlayAlertBridge.activeAlarmHelper ?: AlarmHelper(applicationContext).also {
                    OverlayAlertBridge.activeAlarmHelper = it
                }
                helper.triggerAlert(playSound = true, vibrate = vibrate, soundUriString = soundUri)

                val fullScreenIntent = PendingIntent.getActivity(
                    this,
                    21,
                    Intent(this, AlarmRingActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                        putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
                        putExtra(AlarmScheduler.EXTRA_ALARM_LABEL, title)
                        putExtra(AlarmScheduler.EXTRA_SOUND_URI, soundUri)
                        putExtra(AlarmScheduler.EXTRA_VIBRATE, vibrate)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                startAsForeground(
                    buildAlertNotification(
                        title = title,
                        allowSnooze = true,
                        fullScreenIntent = fullScreenIntent
                    )
                )
                if (!OverlayAlertBridge.isAppVisible && canDrawOverlays(this)) {
                    showFloatingOverlay(title = title, accentColor = accent, allowSnooze = true)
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
            ACTION_SNOOZE_ALERT -> {
                removeFloatingOverlay()
                lastAlarmId?.let { id ->
                    AlarmScheduler.scheduleSnooze(
                        context = this,
                        alarmId = id,
                        label = lastAlarmTitle ?: "Alarm",
                        soundUri = lastAlarmSoundUri,
                        vibrate = lastAlarmVibrate,
                        minutes = 5
                    )
                }
                OverlayAlertBridge.requestSnoozeFromOverlay()
                stopSelfSafe()
            }
            ACTION_STOP_SERVICE -> {
                removeFloatingOverlay()
                stopSelfSafe()
            }
        }
        return START_NOT_STICKY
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

    private fun showFloatingOverlay(title: String, accentColor: Int, allowSnooze: Boolean) {
        removeFloatingOverlay()
        val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        windowManager = wm

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = 0
            y = dp(46)
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(10), dp(10), dp(10))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(28).toFloat()
                setColor(0xF016161B.toInt())
                setStroke(dp(2), accentColor)
            }
            elevation = dp(12).toFloat()
        }

        // Pulsing status dot
        val dot = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(10), dp(10)).apply {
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

        // Label (tap to open app)
        val labelView = TextView(this).apply {
            text = title
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setPadding(0, 0, dp(12), 0)
            setOnClickListener {
                val openIntent = Intent(this@TimerOverlayService, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                startActivity(openIntent)
            }
        }

        container.addView(dot)
        container.addView(labelView)

        if (allowSnooze) {
            val snoozeBtn = TextView(this).apply {
                text = "5m"
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                setPadding(dp(12), dp(8), dp(12), dp(8))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(20).toFloat()
                    setColor(0xFF2B2B33.toInt())
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(6) }
                setOnClickListener {
                    removeFloatingOverlay()
                    lastAlarmId?.let { id ->
                        AlarmScheduler.scheduleSnooze(
                            context = this@TimerOverlayService,
                            alarmId = id,
                            label = lastAlarmTitle ?: "Alarm",
                            soundUri = lastAlarmSoundUri,
                            vibrate = lastAlarmVibrate,
                            minutes = 5
                        )
                    }
                    OverlayAlertBridge.requestSnoozeFromOverlay()
                    stopSelfSafe()
                }
            }
            container.addView(snoozeBtn)
        }

        // Big STOP button
        val stopBtn = TextView(this).apply {
            text = "STOP"
            setTextColor(Color.BLACK)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setPadding(dp(16), dp(8), dp(16), dp(8))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(20).toFloat()
                setColor(accentColor)
            }
            setOnClickListener {
                removeFloatingOverlay()
                OverlayAlertBridge.requestStopFromOverlay()
                stopSelfSafe()
            }
        }
        container.addView(stopBtn)

        // Allow dragging the floating pill anywhere on screen
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false

        container.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > 8 || abs(dy) > 8) moved = true
                    params.x = initialX + dx
                    params.y = initialY + dy
                    runCatching { wm.updateViewLayout(container, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        val openIntent = Intent(this@TimerOverlayService, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        }
                        startActivity(openIntent)
                    }
                    true
                }
                else -> false
            }
        }

        container.alpha = 0f
        container.translationY = -dp(30).toFloat()

        runCatching {
            wm.addView(container, params)
            overlayView = container
            container.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(260L)
                .setInterpolator(OvershootInterpolator(1.1f))
                .start()
        }
    }

    private fun removeFloatingOverlay() {
        pulseAnimator?.cancel()
        pulseAnimator = null
        overlayView?.let { view ->
            runCatching { windowManager?.removeView(view) }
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
            .setSmallIcon(R.drawable.ic_launcher)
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
        allowSnooze: Boolean,
        fullScreenIntent: PendingIntent?
    ): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            11,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopPending = PendingIntent.getService(
            this,
            12,
            Intent(this, TimerOverlayService::class.java).apply { action = ACTION_STOP_ALERT },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ALERT)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle(title)
            .setContentText("Tap Stop to silence")
            .setContentIntent(fullScreenIntent ?: openIntent)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(0, "Stop", stopPending)

        if (fullScreenIntent != null) {
            builder.setFullScreenIntent(fullScreenIntent, true)
        }

        if (allowSnooze) {
            val snoozePending = PendingIntent.getService(
                this,
                13,
                Intent(this, TimerOverlayService::class.java).apply { action = ACTION_SNOOZE_ALERT },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Snooze 5m", snoozePending)
        }

        return builder.build()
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
        private var lastAlarmId: String? = null
        private var lastAlarmTitle: String? = null
        private var lastAlarmSoundUri: String? = null
        private var lastAlarmVibrate: Boolean = true

        private const val CHANNEL_RUNNING = "fliptimer_running"
        private const val CHANNEL_ALERT = "fliptimer_alerts"
        private const val NOTIFICATION_ID = 4041

        private const val ACTION_KEEP_ALIVE = "com.example.timerapp.ACTION_KEEP_ALIVE"
        private const val ACTION_SHOW_ALERT = "com.example.timerapp.ACTION_SHOW_ALERT"
        private const val ACTION_TRIGGER_ALARM = "com.example.timerapp.ACTION_TRIGGER_ALARM"
        private const val ACTION_HIDE_OVERLAY = "com.example.timerapp.ACTION_HIDE_OVERLAY"
        private const val ACTION_STOP_ALERT = "com.example.timerapp.ACTION_STOP_ALERT"
        private const val ACTION_SNOOZE_ALERT = "com.example.timerapp.ACTION_SNOOZE_ALERT"
        private const val ACTION_STOP_SERVICE = "com.example.timerapp.ACTION_STOP_SERVICE"

        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_SUBTITLE = "extra_subtitle"
        private const val EXTRA_ACCENT_COLOR = "extra_accent_color"
        private const val EXTRA_ALLOW_SNOOZE = "extra_allow_snooze"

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
            allowSnooze: Boolean
        ) {
            val intent = Intent(context, TimerOverlayService::class.java).apply {
                action = ACTION_SHOW_ALERT
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_ACCENT_COLOR, accentColorArgb)
                putExtra(EXTRA_ALLOW_SNOOZE, allowSnooze)
            }
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun triggerBackgroundAlarm(
            context: Context,
            alarmId: String,
            title: String,
            soundUri: String?,
            vibrate: Boolean,
            accentColorArgb: Int
        ) {
            val intent = Intent(context, TimerOverlayService::class.java).apply {
                action = ACTION_TRIGGER_ALARM
                putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
                putExtra(EXTRA_TITLE, title)
                putExtra(AlarmScheduler.EXTRA_SOUND_URI, soundUri)
                putExtra(AlarmScheduler.EXTRA_VIBRATE, vibrate)
                putExtra(EXTRA_ACCENT_COLOR, accentColorArgb)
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
