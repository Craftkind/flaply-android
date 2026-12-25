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
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flaply.focus.data.SettingsRepository
import com.flaply.focus.model.TimerFormatter
import com.flaply.focus.model.contrastContentColor
import com.flaply.focus.ui.theme.TimerAppTheme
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
 * Full-screen lock-screen alert for Alarms, Timers, and Pomodoro sessions.
 * Renders directly over the lock screen without forcing keyguard unlock (like an incoming call)
 * with +5m / +10m snooze pills and a spring-physics swipe-up-to-stop gesture.
 */
class AlarmRingActivity : ComponentActivity() {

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
                val digitColor = appearance.digitColor
                val bg = Color(0xFF07070A)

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

                val badgeLabel = when (payload.source) {
                    "POMODORO" -> "POMODORO"
                    "TIMER" -> "TIMER"
                    else -> "ALARM"
                }

                val infinite = rememberInfiniteTransition(label = "ringPulse")
                val pulseA by infinite.animateFloat(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(1900, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "pulseA"
                )
                val pulseB by infinite.animateFloat(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(1900, delayMillis = 650, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "pulseB"
                )
                val badgeBreath by infinite.animateFloat(
                    initialValue = 0.96f,
                    targetValue = 1.04f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(750, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "breath"
                )

                var swipeProgress by remember { mutableFloatStateOf(0f) }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFF0A0A10),
                                    bg,
                                    Color(0xFF050507)
                                )
                            )
                        )
                ) {
                    // Ambient radial accent glow centered behind the pulsing ring badge
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height * 0.31f)
                        val maxRadius = size.minDimension * 0.85f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    accent.copy(alpha = 0.24f * (1f - swipeProgress * 0.5f)),
                                    accent.copy(alpha = 0.06f * (1f - swipeProgress * 0.5f)),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = maxRadius
                            ),
                            radius = maxRadius,
                            center = center
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .safeDrawingPadding()
                            .padding(horizontal = 28.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Spacer(Modifier.height(12.dp))

                        // Source badge pill (ALARM / TIMER / POMODORO)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(50))
                                .padding(horizontal = 16.dp, vertical = 7.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(accent)
                            )
                            Text(
                                text = badgeLabel,
                                color = accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 2.sp
                            )
                        }

                        Spacer(Modifier.height(34.dp))

                        // Pulsing concentric halo rings + central alert emblem
                        Box(
                            modifier = Modifier
                                .size(156.dp)
                                .alpha(1f - swipeProgress * 0.45f),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val c = Offset(size.width / 2f, size.height / 2f)
                                val baseR = size.minDimension * 0.28f
                                val expand = size.minDimension * 0.22f
                                drawCircle(
                                    color = accent.copy(alpha = (1f - pulseA) * 0.42f),
                                    radius = baseR + expand * pulseA,
                                    center = c,
                                    style = Stroke(width = 2.5.dp.toPx())
                                )
                                drawCircle(
                                    color = accent.copy(alpha = (1f - pulseB) * 0.35f),
                                    radius = baseR + expand * pulseB,
                                    center = c,
                                    style = Stroke(width = 2.dp.toPx())
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(86.dp)
                                    .scale(badgeBreath)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.16f))
                                    .border(1.5.dp, accent.copy(alpha = 0.7f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                AlertRingEmblem(
                                    source = payload.source,
                                    color = accent,
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(22.dp))

                        // Large crisp clock readout
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "${clockDisplay.leftDigits}:${clockDisplay.rightDigits}",
                                color = digitColor,
                                fontSize = 68.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = (-2).sp
                            )
                            if (!appearance.use24HourClock) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = clockDisplay.bottomLeftText,
                                    color = accent.copy(alpha = 0.9f),
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(bottom = 14.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        Text(
                            text = payload.title,
                            color = Color.White.copy(alpha = 0.88f),
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )

                        Spacer(Modifier.weight(1f))

                        // +5m and +10m snooze pills (enabled for ALL 3: Alarms, Timers, Pomodoro)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SnoozeChip(
                                label = "Snooze +5m",
                                accent = accent,
                                onClick = { snoozeAndFinish(payload, 5) }
                            )
                            SnoozeChip(
                                label = "Snooze +10m",
                                accent = accent,
                                onClick = { snoozeAndFinish(payload, 10) }
                            )
                        }

                        Spacer(Modifier.height(28.dp))

                        // WhatsApp-call-inspired Swipe-Up-to-Stop handle
                        SwipeUpStopControl(
                            accent = accent,
                            onProgressChange = { swipeProgress = it },
                            onStopTriggered = {
                                TimerOverlayService.stopAlertOnly(this@AlarmRingActivity)
                                finish()
                            }
                        )

                        Spacer(Modifier.height(10.dp))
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

    private var screenWakeLock: PowerManager.WakeLock? = null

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
        AlarmScheduler.scheduleSnooze(
            context = this,
            alarmId = payload.alertId,
            label = payload.title,
            soundUri = payload.soundUri,
            vibrate = payload.vibrate,
            minutes = minutes,
            alertSource = payload.source
        )
        TimerOverlayService.stopAlertOnly(this)
        finish()
    }
}

@Composable
private fun SnoozeChip(
    label: String,
    accent: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.09f))
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.94f),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.2.sp
        )
    }
    // Reference accent cleanly for semantic consistency if tweaked later
    @Suppress("UNUSED_EXPRESSION")
    accent
}

@Composable
private fun SwipeUpStopControl(
    accent: Color,
    onProgressChange: (Float) -> Unit,
    onStopTriggered: () -> Unit
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val trackHeightDp = 156.dp
    val handleSizeDp = 66.dp
    val maxDragPx = with(density) { (trackHeightDp - handleSizeDp - 14.dp).toPx() }
    val threshold = 0.68f

    val dragOffset = remember { Animatable(0f) }
    var crossedThreshold by remember { mutableStateOf(false) }

    val chevronPhase by rememberInfiniteTransition(label = "chevrons").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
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
                .width(82.dp)
                .height(trackHeightDp)
                .clip(RoundedCornerShape(50))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.10f + progress * 0.28f),
                            Color.White.copy(alpha = 0.08f)
                        )
                    )
                )
                .border(
                    width = 1.25.dp,
                    color = if (progress >= threshold) accent else Color.White.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(50)
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            // Rising animated chevrons inside the swipe track
            Canvas(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 18.dp)
                    .size(width = 28.dp, height = 56.dp)
                    .alpha((1f - progress * 1.4f).coerceIn(0f, 1f))
            ) {
                val stroke = Stroke(
                    width = 2.6.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
                for (i in 0..2) {
                    // Wave sweeps upward from bottom (i=2) to top (i=0)
                    val phaseOffset = (2 - i) * 0.22f
                    val wave = ((chevronPhase - phaseOffset + 1f) % 1f)
                    val alpha = when {
                        wave < 0.35f -> wave / 0.35f
                        wave < 0.7f -> 1f - ((wave - 0.35f) / 0.35f)
                        else -> 0.18f
                    }.coerceIn(0.18f, 1f)
                    val y = 10.dp.toPx() + i * 16.dp.toPx()
                    val path = Path().apply {
                        moveTo(size.width * 0.15f, y + 7.dp.toPx())
                        lineTo(size.width * 0.5f, y)
                        lineTo(size.width * 0.85f, y + 7.dp.toPx())
                    }
                    drawPath(path, color = Color.White.copy(alpha = alpha * 0.85f), style = stroke)
                }
            }

            // Draggable glowing circular STOP thumb
            Box(
                modifier = Modifier
                    .padding(bottom = 7.dp)
                    .offset { IntOffset(0, dragOffset.value.roundToInt()) }
                    .size(handleSizeDp)
                    .scale(1f + progress * 0.08f)
                    .clip(CircleShape)
                    .background(accent)
                    .pointerInput(maxDragPx) {
                        detectVerticalDragGestures(
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                val next = (dragOffset.value + dragAmount).coerceIn(-maxDragPx, 0f)
                                scope.launch { dragOffset.snapTo(next) }
                                val pct = (-next) / maxDragPx
                                if (pct >= threshold && !crossedThreshold) {
                                    crossedThreshold = true
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                } else if (pct < threshold * 0.88f) {
                                    crossedThreshold = false
                                }
                            },
                            onDragEnd = {
                                val pct = (-dragOffset.value) / maxDragPx
                                if (pct >= threshold) {
                                    scope.launch {
                                        dragOffset.animateTo(-maxDragPx, tween(110))
                                        onStopTriggered()
                                    }
                                } else {
                                    crossedThreshold = false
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
                                crossedThreshold = false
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
                Canvas(modifier = Modifier.size(22.dp)) {
                    val path = Path().apply {
                        moveTo(size.width * 0.14f, size.height * 0.65f)
                        lineTo(size.width * 0.5f, size.height * 0.25f)
                        lineTo(size.width * 0.86f, size.height * 0.65f)
                    }
                    drawPath(
                        path = path,
                        color = iconTint,
                        style = Stroke(
                            width = 3.2.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }
            }
        }

        Text(
            text = if (progress >= threshold) "Release to stop" else "Swipe up to stop",
            color = if (progress >= threshold) accent else Color.White.copy(alpha = 0.72f),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.3.sp
        )
    }
}

@Composable
private fun AlertRingEmblem(
    source: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val cx = size.width / 2f
        val cy = size.height / 2f
        if (source == "ALARM") {
            // Crisp bell outline
            val bell = Path().apply {
                moveTo(cx - size.width * 0.28f, cy + size.height * 0.20f)
                lineTo(cx - size.width * 0.20f, cy - size.height * 0.08f)
                cubicTo(
                    cx - size.width * 0.20f, cy - size.height * 0.34f,
                    cx + size.width * 0.20f, cy - size.height * 0.34f,
                    cx + size.width * 0.20f, cy - size.height * 0.08f
                )
                lineTo(cx + size.width * 0.28f, cy + size.height * 0.20f)
                close()
            }
            drawPath(bell, color = color, style = stroke)
            drawCircle(
                color = color,
                radius = size.minDimension * 0.08f,
                center = Offset(cx, cy + size.height * 0.31f)
            )
        } else {
            // Crisp stopwatch/timer dial outline
            val r = size.minDimension * 0.34f
            drawCircle(color = color, radius = r, center = Offset(cx, cy + 2.dp.toPx()), style = stroke)
            drawLine(
                color = color,
                start = Offset(cx - r * 0.4f, cy - r - 2.dp.toPx()),
                end = Offset(cx + r * 0.4f, cy - r - 2.dp.toPx()),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = color,
                start = Offset(cx, cy + 2.dp.toPx()),
                end = Offset(cx, cy - r * 0.52f),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = color,
                start = Offset(cx, cy + 2.dp.toPx()),
                end = Offset(cx + r * 0.40f, cy + 2.dp.toPx()),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}
