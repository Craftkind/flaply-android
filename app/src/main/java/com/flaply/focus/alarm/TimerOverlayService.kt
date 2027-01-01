package com.flaply.focus.alarm

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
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
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.flaply.focus.MainActivity
import com.flaply.focus.R
import com.flaply.focus.data.SettingsRepository
import com.flaply.focus.model.TimerFormatter
import kotlin.math.abs

class TimerOverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var chevronAnimator: ValueAnimator? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannels()
        var keepSticky = false
        when (intent?.action) {
            ACTION_KEEP_ALIVE -> {
                keepSticky = true
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "Flaply running"
                val subtitle = intent.getStringExtra(EXTRA_SUBTITLE) ?: "Tap to return"
                startAsForeground(RUNNING_NOTIFICATION_ID, buildRunningNotification(title, subtitle))
            }
            ACTION_SHOW_ALERT -> {
                keepSticky = true
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "Time's Up!"
                val accent = intent.getIntExtra(EXTRA_ACCENT_COLOR, 0xFF5EC8FF.toInt())
                val source = intent.getStringExtra(AlarmScheduler.EXTRA_ALERT_SOURCE) ?: "TIMER"
                val soundUri = intent.getStringExtra(AlarmScheduler.EXTRA_SOUND_URI)
                val vibrate = intent.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATE, true)
                val alertId = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_ID)
                    ?: "alert_${source.lowercase()}"

                presentAlert(alertId, title, source, soundUri, vibrate, accent)
            }
            ACTION_TRIGGER_ALARM -> {
                keepSticky = true
                val alarmId = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_ID) ?: "alarm"
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "Alarm"
                val soundUri = intent.getStringExtra(AlarmScheduler.EXTRA_SOUND_URI)
                val vibrate = intent.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATE, true)
                val accent = intent.getIntExtra(EXTRA_ACCENT_COLOR, 0xFF5EC8FF.toInt())
                val source = intent.getStringExtra(AlarmScheduler.EXTRA_ALERT_SOURCE) ?: "ALARM"

                val helper = AlarmHelper.getInstance(applicationContext).also {
                    OverlayAlertBridge.activeAlarmHelper = it
                }
                helper.triggerAlert(playSound = true, vibrate = vibrate, soundUriString = soundUri)

                presentAlert(alarmId, title, source, soundUri, vibrate, accent)
            }
            ACTION_HIDE_OVERLAY -> removeFloatingOverlay()
            ACTION_SILENCE_ALERT -> {
                removeFloatingOverlay()
                cancelAlertNotification()
                releaseWakeLock()
                AlarmHelper.getInstance(applicationContext).stopAll()
                SettingsRepository(this).clearPendingSnooze()
                stopSelfSafe()
            }
            ACTION_STOP_ALERT -> {
                removeFloatingOverlay()
                cancelAlertNotification()
                releaseWakeLock()
                AlarmHelper.getInstance(applicationContext).stopAll()
                SettingsRepository(this).clearPendingSnooze()
                OverlayAlertBridge.requestStopFromOverlay(lastAlertSource)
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
        return if (keepSticky) START_STICKY else START_NOT_STICKY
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

        val fullScreenPending = buildFullScreenAlertIntent(alertId, title, source, soundUri, vibrate)
        val lockedOrOff = isDeviceLockedOrScreenOff()
        val showOverlayOnly = !lockedOrOff && !OverlayAlertBridge.isAppVisible && canDrawOverlays(this)

        if (lockedOrOff) {
            val alertNotification = buildAlertNotification(
                title = title,
                source = source,
                fullScreenIntent = fullScreenPending,
                highPriority = true
            )
            // Post the alert ONCE on its own dedicated ALERT_NOTIFICATION_ID (separate from
            // RUNNING_NOTIFICATION_ID) so Android evaluates setFullScreenIntent cleanly.
            startAsForeground(ALERT_NOTIFICATION_ID, alertNotification)
            acquireScreenWakeLock()
            // Always attempt explicit lock-screen launch too — several OEM skins throttle
            // setFullScreenIntent when the screen is off even when USE_FULL_SCREEN_INTENT is granted.
            launchLockScreenFallback(alertId, title, source, soundUri, vibrate, fullScreenPending)
        } else if (showOverlayOnly) {
            // Keep foreground alive with a minimal silent running notification (no CATEGORY_ALARM)
            // so no second heads-up banner collides with the thumb-area swipe-up sheet.
            cancelAlertNotification()
            val quietSubtitle = when (source) {
                "POMODORO" -> "Pomodoro finished"
                "TIMER" -> "Timer finished"
                else -> "Alarm ringing"
            }
            startAsForeground(RUNNING_NOTIFICATION_ID, buildRunningNotification(title, quietSubtitle))
            val added = showSplitFlapBottomSheet(title = title, source = source, accentColor = accent)
            if (!added) {
                // OEM blocked background overlay addView — fall back cleanly to heads-up alert.
                val alertNotification = buildAlertNotification(
                    title = title,
                    source = source,
                    fullScreenIntent = fullScreenPending,
                    highPriority = true
                )
                startAsForeground(ALERT_NOTIFICATION_ID, alertNotification)
            }
        } else if (!OverlayAlertBridge.isAppVisible) {
            // Overlay permission not granted: fall back to system heads-up notification.
            val alertNotification = buildAlertNotification(
                title = title,
                source = source,
                fullScreenIntent = fullScreenPending,
                highPriority = true
            )
            startAsForeground(ALERT_NOTIFICATION_ID, alertNotification)
        } else {
            // Flaply is visibly open: stay silent in the shade.
            cancelAlertNotification()
            val quietSubtitle = when (source) {
                "POMODORO" -> "Pomodoro finished"
                "TIMER" -> "Timer finished"
                else -> "Alarm ringing"
            }
            startAsForeground(RUNNING_NOTIFICATION_ID, buildRunningNotification(title, quietSubtitle))
        }
    }

    private fun handleSnooze(minutes: Int) {
        removeFloatingOverlay()
        cancelAlertNotification()
        releaseWakeLock()
        val id = lastAlertId ?: "alert_snooze"
        val source = lastAlertSource
        if (source == "TIMER" || source == "POMODORO") {
            SettingsRepository(this).savePendingSnooze(
                source = source,
                endEpochMs = System.currentTimeMillis() + minutes * 60_000L,
                minutes = minutes,
                alertId = id
            )
        }
        AlarmScheduler.scheduleSnooze(
            context = this,
            alarmId = id,
            label = lastAlertTitle ?: "Flaply",
            soundUri = lastAlertSoundUri,
            vibrate = lastAlertVibrate,
            minutes = minutes,
            alertSource = source
        )
        OverlayAlertBridge.requestSnoozeFromOverlay(minutes = minutes, source = source, alertId = id)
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

    private fun launchLockScreenFallback(
        alertId: String,
        title: String,
        source: String,
        soundUri: String?,
        vibrate: Boolean,
        pending: PendingIntent
    ) {
        val sent = runCatching {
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

        if (!sent) {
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
     * Two-half frosted split-flap bottom sheet matching Flaply's approved interactive preview.
     * Uses bundled Outfit typography, a mini hinged split-flap tile, rising thin dual chevrons,
     * a crisp horizontal hinge seam separating the display half from the +5m/+10m action tray,
     * and silky upward swipe-to-stop physics.
     */
    private fun showSplitFlapBottomSheet(title: String, source: String, accentColor: Int): Boolean {
        removeFloatingOverlay()
        val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return false
        windowManager = wm

        val outfitBold = runCatching { ResourcesCompat.getFont(this, R.font.outfit_extrabold) }
            .getOrNull() ?: Typeface.create("sans-serif", Typeface.BOLD)
        val outfitSemi = runCatching { ResourcesCompat.getFont(this, R.font.outfit_semibold) }
            .getOrNull() ?: Typeface.create("sans-serif-medium", Typeface.NORMAL)

        val appearance = runCatching { SettingsRepository(this).loadAppearance() }.getOrNull()
        val digitsText = if (source == "ALARM") {
            val display = TimerFormatter.formatClockDisplay(
                epochMillis = System.currentTimeMillis(),
                use24Hour = appearance?.use24HourClock ?: false,
                showSeconds = false
            )
            "${display.leftDigits}:${display.rightDigits}"
        } else {
            "00:00"
        }

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val cardWidth = (resources.displayMetrics.widthPixels - dp(28)).coerceAtMost(dp(400))
        val params = WindowManager.LayoutParams(
            cardWidth,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            x = 0
            y = dp(18)
        }

        val aR = Color.red(accentColor)
        val aG = Color.green(accentColor)
        val aB = Color.blue(accentColor)

        val shellBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(28).toFloat()
            setColor(0xEE0D0F14.toInt())
            setStroke(dp(1), 0x24FFFFFF)
        }

        // Draw drag sheen as a foreground drawable (NOT a MATCH_PARENT child View, which
        // causes WindowManager + FrameLayout WRAP_CONTENT to stretch to the entire screen height).
        val dragSheenDrawable = GradientDrawable(
            GradientDrawable.Orientation.BOTTOM_TOP,
            intArrayOf(
                Color.argb(68, aR, aG, aB),
                Color.argb(0, aR, aG, aB)
            )
        ).apply {
            cornerRadius = dp(28).toFloat()
            alpha = 0
        }

        val root = FrameLayout(this).apply {
            background = shellBg
            foreground = dragSheenDrawable
            elevation = dp(24).toFloat()
            clipToOutline = true
        }

        val stack = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        }

        // --- TOP HALF: Grabber + Mini Split-Flap Tile + Title + Rising Dual Chevrons ---
        val topHalf = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(16), dp(10), dp(16), dp(14))
        }

        val grabberBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(4).toFloat()
            setColor(0x4DFFFFFF)
        }
        val grabber = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(3)).apply {
                bottomMargin = dp(12)
            }
            background = grabberBg
        }
        topHalf.addView(grabber)

        val infoRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        // Mini authentic hinged split-flap tile
        val miniTile = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(84), dp(46)).apply {
                marginEnd = dp(14)
            }
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xF516181F.toInt(), 0xFA0A0C10.toInt())
            ).apply {
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), 0x1DFFFFFF)
            }
        }
        val miniDigits = TextView(this).apply {
            text = digitsText
            setTextColor(0xFFF5F6FA.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 21f)
            typeface = outfitBold
            letterSpacing = -0.02f
            includeFontPadding = false
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        }
        val miniHingeDark = View(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                dp(1),
                Gravity.CENTER_VERTICAL
            )
            setBackgroundColor(0xDE000000.toInt())
        }
        val miniHingeBevel = View(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                dp(1),
                Gravity.CENTER_VERTICAL
            ).apply { topMargin = dp(1) }
            setBackgroundColor(0x10FFFFFF)
        }
        miniTile.addView(miniDigits)
        miniTile.addView(miniHingeDark)
        miniTile.addView(miniHingeBevel)
        infoRow.addView(miniTile)

        // Title & eyebrow column
        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(10)
            }
        }
        val eyebrowRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val eyebrowDot = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(6), dp(6)).apply {
                marginEnd = dp(6)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(accentColor)
            }
        }
        val eyebrowText = TextView(this).apply {
            text = when (source) {
                "POMODORO" -> "POMODORO"
                "TIMER" -> "TIMER"
                else -> "ALARM"
            }
            setTextColor(accentColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = outfitBold
            letterSpacing = 0.16f
            includeFontPadding = false
        }
        eyebrowRow.addView(eyebrowDot)
        eyebrowRow.addView(eyebrowText)

        val titleView = TextView(this).apply {
            text = title
            setTextColor(0xFFF5F6FA.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17.5f)
            typeface = outfitBold
            letterSpacing = -0.01f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            includeFontPadding = false
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(3) }
        }
        titleCol.addView(eyebrowRow)
        titleCol.addView(titleView)
        infoRow.addView(titleCol)

        // Delicate dual rising chevron indicator
        val chevrons = DualChevronView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(18), dp(28))
        }
        chevronAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1450L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { anim -> chevrons.setPhase(anim.animatedValue as Float) }
            start()
        }
        infoRow.addView(chevrons)
        topHalf.addView(infoRow)
        stack.addView(topHalf)

        // --- CENTER SPLIT-FLAP HINGE SEAM ---
        stack.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(1)
            )
            setBackgroundColor(0xC8000000.toInt())
        })
        stack.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(1)
            )
            setBackgroundColor(0x10FFFFFF)
        })

        // --- BOTTOM HALF: Darker action tray with hint + +5m / +10m hairline pills ---
        val bottomHalf = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(0x8C07080C.toInt())
            setPadding(dp(16), dp(11), dp(14), dp(12))
        }

        val hintView = TextView(this).apply {
            text = "Swipe up to stop"
            setTextColor(0x99FFFFFF.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = outfitSemi
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        bottomHalf.addView(hintView)

        fun makeSnoozePill(minutes: Int, endMarginDp: Int): TextView = TextView(this).apply {
            text = "+${minutes}m"
            gravity = Gravity.CENTER
            setTextColor(0xFFF5F6FA.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = outfitSemi
            includeFontPadding = false
            setPadding(dp(14), dp(8), dp(14), dp(8))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(50).toFloat()
                setColor(0x17FFFFFF)
                setStroke(dp(1), 0x1FFFFFFF)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(endMarginDp) }
            setOnClickListener { handleSnooze(minutes) }
        }

        bottomHalf.addView(makeSnoozePill(5, 8))
        bottomHalf.addView(makeSnoozePill(10, 0))
        stack.addView(bottomHalf)
        root.addView(stack)

        // Weighted swipe-up-to-stop physics
        val thresholdPx = dp(74).toFloat()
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
                    val rawDy = event.rawY - startRawY
                    if (abs(rawDy) > dp(6)) moved = true
                    val ty = if (rawDy < 0f) rawDy else rawDy * 0.18f
                    currentLift = -ty
                    val pct = (currentLift / thresholdPx).coerceIn(0f, 1.25f)

                    view.translationY = ty
                    val s = 1f - (pct.coerceAtMost(1f) * 0.03f)
                    view.scaleX = s
                    view.scaleY = s
                    view.alpha = (1f - (pct * 0.28f)).coerceIn(0.58f, 1f)
                    dragSheenDrawable.alpha = (pct.coerceIn(0f, 1f) * 255f).toInt()

                    if (currentLift >= thresholdPx && !crossed) {
                        crossed = true
                        hintView.text = "Release to stop"
                        hintView.setTextColor(accentColor)
                        grabberBg.setColor(accentColor)
                        shellBg.setStroke(dp(1), Color.argb(180, aR, aG, aB))
                        triggerTickHaptic()
                    } else if (currentLift < thresholdPx * 0.85f && crossed) {
                        crossed = false
                        hintView.text = "Swipe up to stop"
                        hintView.setTextColor(0x99FFFFFF.toInt())
                        grabberBg.setColor(0x4DFFFFFF)
                        shellBg.setStroke(dp(1), 0x24FFFFFF)
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (!moved && event.actionMasked == MotionEvent.ACTION_UP) {
                        startActivity(Intent(this@TimerOverlayService, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        })
                    } else if (currentLift >= thresholdPx && event.actionMasked == MotionEvent.ACTION_UP) {
                        view.animate()
                            .translationY(-dp(210).toFloat())
                            .scaleX(0.94f)
                            .scaleY(0.94f)
                            .alpha(0f)
                            .setDuration(190L)
                            .setInterpolator(DecelerateInterpolator())
                            .setListener(object : AnimatorListenerAdapter() {
                                override fun onAnimationEnd(animation: Animator) {
                                    removeFloatingOverlay()
                                    cancelAlertNotification()
                                    releaseWakeLock()
                                    SettingsRepository(this@TimerOverlayService).clearPendingSnooze()
                                    OverlayAlertBridge.requestStopFromOverlay(lastAlertSource)
                                    stopSelfSafe()
                                }
                            })
                            .start()
                    } else {
                        hintView.text = "Swipe up to stop"
                        hintView.setTextColor(0x99FFFFFF.toInt())
                        grabberBg.setColor(0x4DFFFFFF)
                        shellBg.setStroke(dp(1), 0x24FFFFFF)
                        dragSheenDrawable.alpha = 0
                        view.animate()
                            .translationY(0f)
                            .scaleX(1f)
                            .scaleY(1f)
                            .alpha(1f)
                            .setDuration(300L)
                            .setInterpolator(OvershootInterpolator(0.70f))
                            .start()
                    }
                    true
                }
                else -> false
            }
        }

        root.alpha = 0f
        root.translationY = dp(44).toFloat()
        root.scaleX = 0.96f
        root.scaleY = 0.96f

        return runCatching {
            wm.addView(root, params)
            overlayView = root
            root.animate()
                .alpha(1f)
                .translationY(0f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(270L)
                .setInterpolator(OvershootInterpolator(0.70f))
                .start()
            true
        }.getOrDefault(false)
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
        fullScreenIntent: PendingIntent,
        highPriority: Boolean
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

        val channelId = if (highPriority) CHANNEL_ALERT else CHANNEL_RUNNING
        val builder = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_stat_flaply)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setContentIntent(fullScreenIntent)
            .setOngoing(true)
            .setAutoCancel(false)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setDefaults(0)
            .addAction(0, "+5m", snooze5Pending)
            .addAction(0, "+10m", snooze10Pending)
            .addAction(0, "Stop", stopPending)

        if (highPriority) {
            builder
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setFullScreenIntent(fullScreenIntent, true)
        } else {
            builder
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setSilent(true)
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

    /** Delicate stacked thin-stroke rising chevron wave matching the approved HTML preview. */
    private class DualChevronView(context: Context) : View(context) {
        private var phase = 0f
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                1.8f,
                context.resources.displayMetrics
            )
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val path = Path()

        fun setPhase(value: Float) {
            phase = value
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            val strokeOffsets = floatArrayOf(0.32f, 0.0f)
            val yBases = floatArrayOf(h * 0.24f, h * 0.58f)
            for (i in 0..1) {
                val wave = (phase - strokeOffsets[i] + 1f) % 1f
                val alpha = when {
                    wave < 0.40f -> wave / 0.40f
                    wave < 0.78f -> 1f - ((wave - 0.40f) / 0.38f)
                    else -> 0.18f
                }.coerceIn(0.18f, 0.88f)
                paint.alpha = (alpha * 255f).toInt()
                val shift = (0.5f - wave) * h * 0.08f
                val y = yBases[i] + shift
                path.reset()
                path.moveTo(w * 0.16f, y + h * 0.18f)
                path.lineTo(w * 0.50f, y)
                path.lineTo(w * 0.84f, y + h * 0.18f)
                canvas.drawPath(path, paint)
            }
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
        private const val ACTION_SILENCE_ALERT = "com.flaply.focus.ACTION_SILENCE_ALERT"
        private const val ACTION_SNOOZE_5 = "com.flaply.focus.ACTION_SNOOZE_5"
        private const val ACTION_SNOOZE_10 = "com.flaply.focus.ACTION_SNOOZE_10"
        private const val ACTION_STOP_SERVICE = "com.flaply.focus.ACTION_STOP_SERVICE"

        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_SUBTITLE = "extra_subtitle"
        private const val EXTRA_ACCENT_COLOR = "extra_accent_color"

        fun areNotificationsEnabled(context: Context): Boolean =
            NotificationManagerCompat.from(context).areNotificationsEnabled()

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

        fun isIgnoringBatteryOptimizations(context: Context): Boolean {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                return pm?.isIgnoringBatteryOptimizations(context.packageName) ?: true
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
                action = ACTION_SILENCE_ALERT
            }
            runCatching { context.startService(intent) }
        }

        fun snoozeAlert(context: Context, minutes: Int) {
            val intent = Intent(context, TimerOverlayService::class.java).apply {
                action = if (minutes >= 10) ACTION_SNOOZE_10 else ACTION_SNOOZE_5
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
