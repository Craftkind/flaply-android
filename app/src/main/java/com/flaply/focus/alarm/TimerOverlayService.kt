package com.flaply.focus.alarm

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.ActivityOptions
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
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
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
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
    private var breathAnimator: ObjectAnimator? = null
    private var chevronAnimator: ValueAnimator? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannels()
        when (intent?.action) {
            ACTION_KEEP_ALIVE -> {
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "Flaply running"
                val subtitle = intent.getStringExtra(EXTRA_SUBTITLE) ?: "Tap to return"
                startAsForeground(RUNNING_NOTIFICATION_ID, buildRunningNotification(title, subtitle))
            }
            ACTION_SHOW_ALERT -> {
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "Time's Up!"
                val accent = intent.getIntExtra(EXTRA_ACCENT_COLOR, 0xFFFF6B4A.toInt())
                val source = intent.getStringExtra(AlarmScheduler.EXTRA_ALERT_SOURCE) ?: "TIMER"
                val soundUri = intent.getStringExtra(AlarmScheduler.EXTRA_SOUND_URI)
                val vibrate = intent.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATE, true)
                val alertId = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_ID)
                    ?: "alert_${source.lowercase()}"

                presentAlert(
                    alertId = alertId,
                    title = title,
                    source = source,
                    soundUri = soundUri,
                    vibrate = vibrate,
                    accent = accent
                )
            }
            ACTION_TRIGGER_ALARM -> {
                val alarmId = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_ID) ?: "alarm"
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "Alarm"
                val soundUri = intent.getStringExtra(AlarmScheduler.EXTRA_SOUND_URI)
                val vibrate = intent.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATE, true)
                val accent = intent.getIntExtra(EXTRA_ACCENT_COLOR, 0xFFFF6B4A.toInt())
                val source = intent.getStringExtra(AlarmScheduler.EXTRA_ALERT_SOURCE) ?: "ALARM"

                val helper = OverlayAlertBridge.activeAlarmHelper ?: AlarmHelper(applicationContext).also {
                    OverlayAlertBridge.activeAlarmHelper = it
                }
                helper.triggerAlert(playSound = true, vibrate = vibrate, soundUriString = soundUri)

                presentAlert(
                    alertId = alarmId,
                    title = title,
                    source = source,
                    soundUri = soundUri,
                    vibrate = vibrate,
                    accent = accent
                )
            }
            ACTION_HIDE_OVERLAY -> removeFloatingOverlay()
            ACTION_STOP_ALERT -> {
                removeFloatingOverlay()
                cancelAlertNotification()
                releaseWakeLock()
                OverlayAlertBridge.requestStopFromOverlay()
                stopSelfSafe()
            }
            ACTION_SNOOZE_5 -> handleSnooze(5)
            ACTION_SNOOZE_10 -> handleSnooze(10)
            ACTION_STOP_SERVICE -> {
                removeFloatingOverlay()
                cancelAlertNotification()
                releaseWakeLock()
                stopSelfSafe()
            }
        }
        return START_NOT_STICKY
    }

    private fun presentAlert(
        alertId: String,
        title: String,
        source: String,
        soundUri: String?,
        vibrate: Boolean,
        accent: Int
    ) {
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

        val alertNotification = buildAlertNotification(
            title = title,
            source = source,
            fullScreenIntent = fullScreenIntent
        )

        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        // Post on a dedicated ALERT_NOTIFICATION_ID (separate from RUNNING_NOTIFICATION_ID)
        // so Android always evaluates setFullScreenIntent freshly.
        nm?.cancel(ALERT_NOTIFICATION_ID)
        startAsForeground(ALERT_NOTIFICATION_ID, alertNotification)
        nm?.notify(ALERT_NOTIFICATION_ID, alertNotification)

        if (isDeviceLockedOrScreenOff()) {
            acquireScreenWakeLock()
            launchLockScreenActivity(
                alertId = alertId,
                title = title,
                source = source,
                soundUri = soundUri,
                vibrate = vibrate,
                pending = fullScreenIntent
            )
        } else if (!OverlayAlertBridge.isAppVisible && canDrawOverlays(this)) {
            showSleekBottomBar(title = title, source = source, accentColor = accent)
        }
    }

    private fun handleSnooze(minutes: Int) {
        removeFloatingOverlay()
        cancelAlertNotification()
        releaseWakeLock()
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

    private fun acquireScreenWakeLock() {
        releaseWakeLock()
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        @Suppress("DEPRECATION")
        val flags = PowerManager.SCREEN_BRIGHT_WAKE_LOCK or
            PowerManager.ACQUIRE_CAUSES_WAKEUP or
            PowerManager.ON_AFTER_RELEASE
        wakeLock = runCatching {
            pm.newWakeLock(flags, "Flaply:AlertScreenWake").apply {
                setReferenceCounted(false)
                acquire(6_000L)
            }
        }.getOrNull()
    }

    private fun releaseWakeLock() {
        wakeLock?.let { wl ->
            runCatching { if (wl.isHeld) wl.release() }
        }
        wakeLock = null
    }

    private fun buildFullScreenIntentObject(
        alertId: String,
        title: String,
        source: String,
        soundUri: String?,
        vibrate: Boolean
    ): Intent = Intent(this, AlarmRingActivity::class.java).apply {
        addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        )
        putExtra(AlarmScheduler.EXTRA_ALARM_ID, alertId)
        putExtra(AlarmScheduler.EXTRA_ALARM_LABEL, title)
        putExtra(AlarmScheduler.EXTRA_ALERT_SOURCE, source)
        putExtra(AlarmScheduler.EXTRA_SOUND_URI, soundUri)
        putExtra(AlarmScheduler.EXTRA_VIBRATE, vibrate)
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
        buildFullScreenIntentObject(alertId, title, source, soundUri, vibrate),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun launchLockScreenActivity(
        alertId: String,
        title: String,
        source: String,
        soundUri: String?,
        vibrate: Boolean,
        pending: PendingIntent
    ) {
        val sentViaPending = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val opts = ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                    )
                    .toBundle()
                pending.send(this, 0, null, null, null, null, opts)
            } else {
                pending.send()
            }
            true
        }.getOrDefault(false)

        if (!sentViaPending) {
            runCatching {
                startActivity(buildFullScreenIntentObject(alertId, title, source, soundUri, vibrate))
            }
        }
    }

    private fun startAsForeground(notificationId: Int, notification: Notification) {
        runCatching {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            } else {
                0
            }
            ServiceCompat.startForeground(this, notificationId, notification, fgsType)
        }
    }

    private fun cancelAlertNotification() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.cancel(ALERT_NOTIFICATION_ID)
    }

    private fun stopSelfSafe() {
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        stopSelf()
    }

    /**
     * Sleek, minimal floating glass pill anchored near the bottom edge for effortless thumb reach.
     * Single balanced horizontal row: breathing vector emblem | title + rising micro-chevron hint | +5m / +10m chips.
     * Swipe up anywhere on the pill to stop with hairline progress feedback and crisp Taptic-style tick.
     */
    private fun showSleekBottomBar(title: String, source: String, accentColor: Int) {
        removeFloatingOverlay()
        val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        windowManager = wm

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val barWidth = (resources.displayMetrics.widthPixels - dp(28)).coerceAtMost(dp(404))
        val params = WindowManager.LayoutParams(
            barWidth,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            x = 0
            y = dp(30)
        }

        val accentR = Color.red(accentColor)
        val accentG = Color.green(accentColor)
        val accentB = Color.blue(accentColor)

        val shellBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(30).toFloat()
            setColor(0xEE0D0D11.toInt())
            setStroke(dp(1), 0x28FFFFFF)
        }

        val root = FrameLayout(this).apply {
            background = shellBg
            elevation = dp(22).toFloat()
            clipToOutline = true
        }

        // Subtle inner vertical accent sheen that intensifies only while dragging up
        val dragSheen = View(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            background = GradientDrawable(
                GradientDrawable.Orientation.BOTTOM_TOP,
                intArrayOf(
                    Color.argb(65, accentR, accentG, accentB),
                    Color.argb(0, accentR, accentG, accentB)
                )
            )
            alpha = 0f
        }
        root.addView(dragSheen)

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(14), dp(8), dp(12), dp(13))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        }

        // Delicate top grabber hairline
        val grabberBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(4).toFloat()
            setColor(0x45FFFFFF)
        }
        val grabber = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(3)).apply {
                bottomMargin = dp(10)
            }
            background = grabberBg
        }
        content.addView(grabber)

        // Single clean horizontal row
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        // Left: Minimal circular tinted icon badge with custom-drawn vector bell/timer
        val badge = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply {
                marginEnd = dp(12)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(38, accentR, accentG, accentB))
                setStroke(dp(1), Color.argb(110, accentR, accentG, accentB))
            }
        }
        val iconView = AlertEmblemView(this, source == "ALARM", accentColor).apply {
            layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
        }
        badge.addView(iconView)
        breathAnimator = ObjectAnimator.ofFloat(badge, View.ALPHA, 1f, 0.58f).apply {
            duration = 820L
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator()
            start()
        }
        row.addView(badge)

        // Center: Title + sleek rising micro-chevron hint
        val textCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(10)
            }
        }

        val titleView = TextView(this).apply {
            text = title
            setTextColor(0xFFF5F5F7.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            letterSpacing = -0.01f
        }

        val hintRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(2) }
        }

        val microChevron = RisingChevronView(this, Color.argb(200, accentR, accentG, accentB)).apply {
            layoutParams = LinearLayout.LayoutParams(dp(12), dp(12)).apply {
                marginEnd = dp(5)
            }
        }
        chevronAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1250L
            repeatCount = ValueAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { anim ->
                microChevron.setProgress(anim.animatedValue as Float)
            }
            start()
        }

        val subtitleView = TextView(this).apply {
            text = "Swipe up to stop"
            setTextColor(0x9EFFFFFF.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            letterSpacing = 0.01f
        }

        hintRow.addView(microChevron)
        hintRow.addView(subtitleView)
        textCol.addView(titleView)
        textCol.addView(hintRow)
        row.addView(textCol)

        // Right: Compact hairline frosted snooze chips (+5m, +10m)
        fun makeChip(minutes: Int, endMarginDp: Int): TextView = TextView(this).apply {
            text = "+${minutes}m"
            gravity = Gravity.CENTER
            setTextColor(0xE6FFFFFF.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            minWidth = dp(46)
            setPadding(dp(11), dp(8), dp(11), dp(8))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(50).toFloat()
                setColor(0x16FFFFFF)
                setStroke(dp(1), 0x22FFFFFF)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(endMarginDp) }
            setOnClickListener { handleSnooze(minutes) }
        }

        row.addView(makeChip(5, 6))
        row.addView(makeChip(10, 0))

        content.addView(row)
        root.addView(content)

        // Silky swipe-up gesture across the bar
        val stopThresholdPx = dp(68).toFloat()
        var startRawY = 0f
        var currentLift = 0f
        var moved = false
        var crossed = false

        root.setOnTouchListener { view, event ->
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
                    val dy = event.rawY - startRawY
                    if (abs(dy) > dp(6)) moved = true
                    val ty = if (dy < 0f) dy else dy * 0.18f
                    currentLift = -ty
                    val pct = (currentLift / stopThresholdPx).coerceIn(0f, 1.35f)

                    view.translationY = ty
                    val s = 1f - (pct.coerceAtMost(1f) * 0.035f)
                    view.scaleX = s
                    view.scaleY = s
                    dragSheen.alpha = pct.coerceIn(0f, 1f)
                    view.alpha = (1f - (pct * 0.28f)).coerceIn(0.62f, 1f)

                    if (currentLift >= stopThresholdPx && !crossed) {
                        crossed = true
                        subtitleView.text = "Release to stop"
                        subtitleView.setTextColor(accentColor)
                        grabberBg.setColor(accentColor)
                        shellBg.setStroke(dp(1), Color.argb(170, accentR, accentG, accentB))
                        triggerTickHaptic()
                    } else if (currentLift < stopThresholdPx * 0.84f && crossed) {
                        crossed = false
                        subtitleView.text = "Swipe up to stop"
                        subtitleView.setTextColor(0x9EFFFFFF.toInt())
                        grabberBg.setColor(0x45FFFFFF)
                        shellBg.setStroke(dp(1), 0x28FFFFFF)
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
                            .translationY(-dp(210).toFloat())
                            .scaleX(0.92f)
                            .scaleY(0.92f)
                            .alpha(0f)
                            .setDuration(180L)
                            .setInterpolator(DecelerateInterpolator())
                            .setListener(object : AnimatorListenerAdapter() {
                                override fun onAnimationEnd(animation: Animator) {
                                    removeFloatingOverlay()
                                    cancelAlertNotification()
                                    releaseWakeLock()
                                    OverlayAlertBridge.requestStopFromOverlay()
                                    stopSelfSafe()
                                }
                            })
                            .start()
                    } else {
                        subtitleView.text = "Swipe up to stop"
                        subtitleView.setTextColor(0x9EFFFFFF.toInt())
                        grabberBg.setColor(0x45FFFFFF)
                        shellBg.setStroke(dp(1), 0x28FFFFFF)
                        dragSheen.animate().alpha(0f).setDuration(220L).start()
                        view.animate()
                            .translationY(0f)
                            .scaleX(1f)
                            .scaleY(1f)
                            .alpha(1f)
                            .setDuration(260L)
                            .setInterpolator(OvershootInterpolator(0.75f))
                            .start()
                    }
                    true
                }
                else -> false
            }
        }

        root.alpha = 0f
        root.translationY = dp(48).toFloat()
        root.scaleX = 0.96f
        root.scaleY = 0.96f

        runCatching {
            wm.addView(root, params)
            overlayView = root
            root.animate()
                .alpha(1f)
                .translationY(0f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(260L)
                .setInterpolator(OvershootInterpolator(0.8f))
                .start()
        }
    }

    private fun triggerTickHaptic() {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return
        if (!vibrator.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(18L, 140))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(18L)
        }
    }

    private fun removeFloatingOverlay() {
        breathAnimator?.cancel()
        breathAnimator = null
        chevronAnimator?.cancel()
        chevronAnimator = null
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
            "POMODORO" -> "Pomodoro finished"
            "TIMER" -> "Timer finished"
            else -> "Alarm ringing"
        }

        return NotificationCompat.Builder(this, CHANNEL_ALERT)
            .setSmallIcon(R.drawable.ic_stat_flaply)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setContentIntent(fullScreenIntent)
            .setFullScreenIntent(fullScreenIntent, true)
            .setOngoing(true)
            .setAutoCancel(false)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setDefaults(0)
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
            // Fresh channel ID ensures VISIBILITY_PUBLIC + bypassDnd take effect on upgrades.
            val alertChannel = NotificationChannel(
                CHANNEL_ALERT,
                "Timer & Alarm Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                setSound(null, null)
                enableVibration(false)
                enableLights(true)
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
        releaseWakeLock()
        super.onDestroy()
    }

    /** Crisp thin-stroke bell / timer vector emblem drawn via Canvas. */
    private class AlertEmblemView(
        context: Context,
        private val isBell: Boolean,
        color: Int
    ) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                1.7f,
                context.resources.displayMetrics
            )
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
        }
        private val path = Path()
        private val oval = RectF()

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            val cx = w / 2f
            val cy = h / 2f
            if (isBell) {
                path.reset()
                path.moveTo(cx - w * 0.30f, cy + h * 0.22f)
                path.lineTo(cx - w * 0.21f, cy - h * 0.08f)
                path.cubicTo(
                    cx - w * 0.21f, cy - h * 0.36f,
                    cx + w * 0.21f, cy - h * 0.36f,
                    cx + w * 0.21f, cy - h * 0.08f
                )
                path.lineTo(cx + w * 0.30f, cy + h * 0.22f)
                path.close()
                canvas.drawPath(path, paint)
                canvas.drawCircle(cx, cy + h * 0.34f, w * 0.075f, dotPaint)
            } else {
                val r = w * 0.34f
                oval.set(cx - r, cy - r + h * 0.06f, cx + r, cy + r + h * 0.06f)
                canvas.drawOval(oval, paint)
                canvas.drawLine(cx - r * 0.38f, cy - r - h * 0.05f, cx + r * 0.38f, cy - r - h * 0.05f, paint)
                canvas.drawLine(cx, cy + h * 0.06f, cx, cy - r * 0.45f, paint)
                canvas.drawLine(cx, cy + h * 0.06f, cx + r * 0.38f, cy + h * 0.06f, paint)
            }
        }
    }

    /** Delicate animated rising chevron stroke replacing chunky emoji arrows. */
    private class RisingChevronView(
        context: Context,
        private val baseColor: Int
    ) : View(context) {
        private var progress = 0f
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = baseColor
            style = Paint.Style.STROKE
            strokeWidth = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                1.6f,
                context.resources.displayMetrics
            )
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val path = Path()

        fun setProgress(value: Float) {
            progress = value
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            val shift = (0.5f - progress) * h * 0.28f
            val alpha = when {
                progress < 0.25f -> progress / 0.25f
                progress > 0.75f -> (1f - progress) / 0.25f
                else -> 1f
            }.coerceIn(0.25f, 1f)
            paint.alpha = (Color.alpha(baseColor) * alpha).toInt()
            path.reset()
            path.moveTo(w * 0.16f, h * 0.66f + shift)
            path.lineTo(w * 0.50f, h * 0.30f + shift)
            path.lineTo(w * 0.84f, h * 0.66f + shift)
            canvas.drawPath(path, paint)
        }
    }

    companion object {
        private var lastAlertId: String? = null
        private var lastAlertTitle: String? = null
        private var lastAlertSource: String = "ALARM"
        private var lastAlertSoundUri: String? = null
        private var lastAlertVibrate: Boolean = true

        private const val CHANNEL_RUNNING = "flaply_running"
        private const val CHANNEL_ALERT = "flaply_alerts_v2"
        private const val RUNNING_NOTIFICATION_ID = 4041
        private const val ALERT_NOTIFICATION_ID = 4042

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

        fun canUseFullScreenIntent(context: Context): Boolean {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                return nm?.canUseFullScreenIntent() ?: true
            }
            return true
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
