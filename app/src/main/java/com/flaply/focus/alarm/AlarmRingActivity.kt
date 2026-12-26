package com.flaply.focus.alarm

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flaply.focus.data.SettingsRepository
import com.flaply.focus.model.TimerFormatter
import com.flaply.focus.model.contrastContentColor
import com.flaply.focus.ui.theme.OutfitFontFamily
import com.flaply.focus.ui.theme.TimerAppTheme
import com.flaply.focus.ui.theme.toFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private data class ActiveRingPayload(
    val alertId: String,
    val title: String,
    val source: String,
    val soundUri: String?,
    val vibrate: Boolean
)

/**
 * Full-screen lock-screen alert matching Flaply's split-flap hardware aesthetic.
 * Renders directly over the lock screen without forcing keyguard unlock, for
 * Alarms, Timers, and Pomodoro sessions, with +5m/+10m snooze and swipe-up-to-stop.
 */
class AlarmRingActivity : ComponentActivity() {

    private var screenWakeLock: PowerManager.WakeLock? = null
    private var payloadState by mutableStateOf(
        ActiveRingPayload(
            alertId = "alarm",
            title = "Alarm",
            source = "ALARM",
            soundUri = null,
            vibrate = true
        )
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureLockScreenWindow()
        payloadState = readPayload(intent)

        val appearance = SettingsRepository(this).loadAppearance()

        setContent {
            TimerAppTheme(appearance = appearance) {
                val payload = payloadState
                val accent = appearance.accentColor
                val digitFont = appearance.fontStyle.toFontFamily()
                val isAlarm = payload.source == "ALARM"

                var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
                LaunchedEffect(Unit) {
                    while (isActive) {
                        nowMs = System.currentTimeMillis()
                        delay(1000L)
                    }
                }
                LaunchedEffect(Unit) {
                    OverlayAlertBridge.dismissEvents.collect { finish() }
                }
                LaunchedEffect(Unit) {
                    OverlayAlertBridge.snoozeEvents.collect { finish() }
                }

                val clockDisplay = remember(nowMs, appearance.use24HourClock) {
                    TimerFormatter.formatClockDisplay(
                        epochMillis = nowMs,
                        use24Hour = appearance.use24HourClock,
                        showSeconds = false
                    )
                }

                val displayDigits = if (isAlarm) {
                    "${clockDisplay.leftDigits}:${clockDisplay.rightDigits}"
                } else {
                    "00:00"
                }
                val displaySuffix = if (isAlarm && !appearance.use24HourClock) {
                    clockDisplay.bottomLeftText
                } else {
                    ""
                }
                val badgeLabel = when (payload.source) {
                    "POMODORO" -> "POMODORO"
                    "TIMER" -> "TIMER"
                    else -> "ALARM"
                }
                val subtitle = when (payload.source) {
                    "POMODORO" -> "Focus Session Complete"
                    "TIMER" -> "Countdown Complete"
                    else -> "Flaply Alarm"
                }

                val haloEase = remember { CubicBezierEasing(0.22f, 0.61f, 0.36f, 1f) }
                val infinite = rememberInfiniteTransition(label = "calmHalo")
                val haloA by infinite.animateFloat(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(2600, easing = haloEase),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "haloA"
                )
                val haloB by infinite.animateFloat(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(2600, delayMillis = 1300, easing = haloEase),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "haloB"
                )

                var swipeProgress by remember { mutableFloatStateOf(0f) }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF050608))
                ) {
                    // Ambient radial accent glow centered behind the split-flap card
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height * 0.31f)
                        val radius = size.minDimension * 0.85f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    accent.copy(alpha = 0.24f * (1f - swipeProgress * 0.45f)),
                                    accent.copy(alpha = 0.05f * (1f - swipeProgress * 0.45f)),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = radius
                            ),
                            radius = radius,
                            center = center
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .safeDrawingPadding()
                            .padding(horizontal = 26.dp, vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Spacer(Modifier.height(10.dp))

                        // Quiet source eyebrow pill
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.06f))
                                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(50))
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(accent)
                            )
                            Text(
                                text = badgeLabel,
                                color = Color.White.copy(alpha = 0.82f),
                                fontFamily = OutfitFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 2.sp
                            )
                        }

                        Spacer(Modifier.height(40.dp))

                        // Authentic Flaply Split-Flap Tile with calm expanding halos
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(1f - swipeProgress * 0.38f),
                            contentAlignment = Alignment.Center
                        ) {
                            // Calm expanding halo frames
                            Box(
                                modifier = Modifier
                                    .width(256.dp)
                                    .height(152.dp)
                                    .scale(0.94f + haloA * 0.28f)
                                    .alpha((1f - haloA) * 0.42f)
                                    .border(1.5.dp, accent, RoundedCornerShape(28.dp))
                            )
                            Box(
                                modifier = Modifier
                                    .width(256.dp)
                                    .height(152.dp)
                                    .scale(0.94f + haloB * 0.28f)
                                    .alpha((1f - haloB) * 0.35f)
                                    .border(1.5.dp, accent, RoundedCornerShape(28.dp))
                            )

                            FlapAlertCard(
                                digits = displayDigits,
                                suffix = displaySuffix,
                                accent = accent,
                                digitFont = digitFont
                            )
                        }

                        Spacer(Modifier.height(26.dp))

                        Text(
                            text = payload.title,
                            color = Color(0xFFF5F6FA),
                            fontFamily = OutfitFontFamily,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.4).sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = subtitle,
                            color = Color.White.copy(alpha = 0.50f),
                            fontFamily = OutfitFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )

                        Spacer(Modifier.weight(1f))

                        // Quiet hairline snooze pills (+5m / +10m) for all 3 alert types
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SnoozePill(
                                label = "Snooze +5m",
                                onClick = { snoozeAndFinish(payload, 5) }
                            )
                            SnoozePill(
                                label = "Snooze +10m",
                                onClick = { snoozeAndFinish(payload, 10) }
                            )
                        }

                        Spacer(Modifier.height(28.dp))

                        SwipeUpStopRail(
                            accent = accent,
                            onProgressChange = { swipeProgress = it },
                            onStopTriggered = {
                                TimerOverlayService.stopAlertOnly(this@AlarmRingActivity)
                                finish()
                            }
                        )

                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        payloadState = readPayload(intent)
    }

    private fun configureLockScreenWindow() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_ALLOW_LOCK_WHILE_SCREEN_ON
        )
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (pm != null && !pm.isInteractive) {
            @Suppress("DEPRECATION")
            screenWakeLock = runCatching {
                pm.newWakeLock(
                    PowerManager.SCREEN_BRIGHT_WAKE_LOCK or
                        PowerManager.ACQUIRE_CAUSES_WAKEUP or
                        PowerManager.ON_AFTER_RELEASE,
                    "Flaply:RingScreenWake"
                ).apply {
                    setReferenceCounted(false)
                    acquire(10_000L)
                }
            }.getOrNull()
        }
    }

    override fun onDestroy() {
        screenWakeLock?.let { wl ->
            runCatching { if (wl.isHeld) wl.release() }
        }
        screenWakeLock = null
        super.onDestroy()
    }

    private fun readPayload(intent: Intent): ActiveRingPayload = ActiveRingPayload(
        alertId = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_ID) ?: "alarm",
        title = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_LABEL) ?: "Alarm",
        source = intent.getStringExtra(AlarmScheduler.EXTRA_ALERT_SOURCE) ?: "ALARM",
        soundUri = intent.getStringExtra(AlarmScheduler.EXTRA_SOUND_URI),
        vibrate = intent.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATE, true)
    )

    private fun snoozeAndFinish(payload: ActiveRingPayload, minutes: Int) {
        // Persist pending snooze right away in case the service was already stopped
        if (payload.source == "TIMER" || payload.source == "POMODORO") {
            SettingsRepository(this).savePendingSnooze(
                source = payload.source,
                endEpochMs = System.currentTimeMillis() + minutes * 60_000L,
                minutes = minutes,
                alertId = payload.alertId
            )
        }
        TimerOverlayService.snoozeAlert(this, minutes)
        finish()
    }
}

@Composable
private fun FlapAlertCard(
    digits: String,
    suffix: String,
    accent: Color,
    digitFont: FontFamily
) {
    Box(
        modifier = Modifier
            .width(268.dp)
            .shadow(28.dp, RoundedCornerShape(24.dp), ambientColor = Color.Black, spotColor = Color.Black)
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xF516181F),
                        Color(0xF70D0F14),
                        Color(0xFA0A0C10)
                    )
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.11f), RoundedCornerShape(24.dp))
            .padding(horizontal = 20.dp, vertical = 28.dp),
        contentAlignment = Alignment.Center
    ) {
        // Large geometric split-flap time readout
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = digits,
                color = Color(0xFFF5F6FA),
                fontFamily = digitFont,
                fontSize = 68.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-2.5).sp
            )
            if (suffix.isNotEmpty()) {
                Spacer(Modifier.width(7.dp))
                Text(
                    text = suffix,
                    color = accent,
                    fontFamily = OutfitFontFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }
        }

        // Authentic split-flap horizontal center hinge seam + subtle bottom bevel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.Center)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.5.dp)
                    .background(Color.Black.copy(alpha = 0.86f))
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.06f))
            )
        }

        // Metallic left & right hinge pins
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = (-14).dp)
                .size(width = 5.dp, height = 16.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.24f),
                            Color.Black.copy(alpha = 0.72f),
                            Color.White.copy(alpha = 0.14f)
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .offset(x = 14.dp)
                .size(width = 5.dp, height = 16.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.24f),
                            Color.Black.copy(alpha = 0.72f),
                            Color.White.copy(alpha = 0.14f)
                        )
                    )
                )
        )
    }
}

@Composable
private fun SnoozePill(
    label: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, Color.White.copy(alpha = 0.13f), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.92f),
            fontFamily = OutfitFontFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.2.sp
        )
    }
}

@Composable
private fun SwipeUpStopRail(
    accent: Color,
    onProgressChange: (Float) -> Unit,
    onStopTriggered: () -> Unit
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val trackHeightDp = 146.dp
    val handleSizeDp = 62.dp
    val maxDragPx = with(density) { (trackHeightDp - handleSizeDp - 14.dp).toPx() }
    val threshold = 0.68f

    val dragOffset = remember { Animatable(0f) }
    var crossed by remember { mutableStateOf(false) }

    val chevronPhase by rememberInfiniteTransition(label = "chevrons").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1450, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "chevronPhase"
    )

    val progress = ((-dragOffset.value) / maxDragPx).coerceIn(0f, 1f)
    LaunchedEffect(progress) {
        onProgressChange(progress)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .width(78.dp)
                .height(trackHeightDp)
                .clip(RoundedCornerShape(50))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            accent.copy(alpha = progress * 0.30f),
                            Color.White.copy(alpha = 0.06f)
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    color = if (progress >= threshold) accent else Color.White.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(50)
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            // Stacked rising chevrons
            Canvas(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 18.dp)
                    .size(width = 22.dp, height = 46.dp)
                    .alpha((1f - progress * 1.45f).coerceIn(0f, 1f))
            ) {
                val stroke = Stroke(
                    width = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
                for (i in 0..2) {
                    val phaseOffset = (2 - i) * 0.22f
                    val wave = ((chevronPhase - phaseOffset + 1f) % 1f)
                    val a = when {
                        wave < 0.40f -> wave / 0.40f
                        wave < 0.78f -> 1f - ((wave - 0.40f) / 0.38f)
                        else -> 0.18f
                    }.coerceIn(0.18f, 0.92f)
                    val y = 6.dp.toPx() + i * 13.dp.toPx()
                    val path = Path().apply {
                        moveTo(size.width * 0.15f, y + 6.dp.toPx())
                        lineTo(size.width * 0.5f, y)
                        lineTo(size.width * 0.85f, y + 6.dp.toPx())
                    }
                    drawPath(path, color = Color.White.copy(alpha = a * 0.85f), style = stroke)
                }
            }

            // Draggable accent circular thumb
            Box(
                modifier = Modifier
                    .padding(bottom = 7.dp)
                    .offset { IntOffset(0, dragOffset.value.roundToInt()) }
                    .size(handleSizeDp)
                    .scale(1f + progress * 0.06f)
                    .shadow(16.dp, CircleShape, ambientColor = accent, spotColor = accent)
                    .clip(CircleShape)
                    .background(accent)
                    .pointerInput(maxDragPx) {
                        detectVerticalDragGestures(
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                val next = (dragOffset.value + dragAmount).coerceIn(-maxDragPx, 0f)
                                scope.launch { dragOffset.snapTo(next) }
                                val pct = (-next) / maxDragPx
                                if (pct >= threshold && !crossed) {
                                    crossed = true
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                } else if (pct < threshold * 0.86f) {
                                    crossed = false
                                }
                            },
                            onDragEnd = {
                                val pct = (-dragOffset.value) / maxDragPx
                                if (pct >= threshold) {
                                    scope.launch {
                                        dragOffset.animateTo(-maxDragPx, tween(120))
                                        onStopTriggered()
                                    }
                                } else {
                                    crossed = false
                                    scope.launch {
                                        dragOffset.animateTo(
                                            0f,
                                            spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            )
                                        )
                                    }
                                }
                            },
                            onDragCancel = {
                                crossed = false
                                scope.launch {
                                    dragOffset.animateTo(
                                        0f,
                                        spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMedium
                                        )
                                    )
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                val iconTint = contrastContentColor(accent)
                Canvas(modifier = Modifier.size(21.dp)) {
                    val path = Path().apply {
                        moveTo(size.width * 0.14f, size.height * 0.65f)
                        lineTo(size.width * 0.5f, size.height * 0.27f)
                        lineTo(size.width * 0.86f, size.height * 0.65f)
                    }
                    drawPath(
                        path = path,
                        color = iconTint,
                        style = Stroke(
                            width = 2.6.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }
            }
        }

        Text(
            text = if (progress >= threshold) "Release to stop" else "Swipe up to stop",
            color = if (progress >= threshold) accent else Color.White.copy(alpha = 0.58f),
            fontFamily = OutfitFontFamily,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.3.sp
        )
    }
}
