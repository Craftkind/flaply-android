package com.flaply.focus.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flaply.focus.model.RotationMode
import com.flaply.focus.ui.theme.JetBrainsMonoFontFamily
import com.flaply.focus.ui.theme.SpaceGroteskFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.collectLatest

private data class GuideStepMeta(
    val title: String,
    val subtitle: String
)

private val GuideSteps = listOf(
    GuideStepMeta(
        title = "Swipe to switch pages",
        subtitle = "Slide right for Settings, left for Focus, Timer & Alarms."
    ),
    GuideStepMeta(
        title = "Quick-jump edge rail",
        subtitle = "Tap or swipe to peek the glowing right-edge line. Drag it vertically to jump all 8 screens."
    ),
    GuideStepMeta(
        title = "Adjust brightness",
        subtitle = "Drag up or down with two fingers anywhere on the clock."
    ),
    GuideStepMeta(
        title = "Resize your clock",
        subtitle = "Pinch in or out to scale the split-flap digits smoothly."
    ),
    GuideStepMeta(
        title = "See your day, visually",
        subtitle = "Built for ADHD brains and time blindness. Set your day hours inside Calendar to see how much day is actually left."
    ),
    GuideStepMeta(
        title = "Choose orientation",
        subtitle = "Auto rotates 3 ways (no upside-down portrait)."
    )
)

@Composable
fun FirstTimeGestureGuideOverlay(
    visible: Boolean,
    accentColor: Color,
    selectedRotationMode: RotationMode,
    onSelectRotationMode: (RotationMode) -> Unit,
    hapticsEnabled: Boolean = true,
    onDismiss: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(260)),
        exit = fadeOut(tween(220))
    ) {
        val view = LocalView.current
        var step by remember { mutableIntStateOf(0) }
        val totalSteps = GuideSteps.size

        LaunchedEffect(visible) {
            if (visible) step = 0
        }

        val softTick: () -> Unit = {
            if (hapticsEnabled) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
        }

        val infinite = rememberInfiniteTransition(label = "gestureGuideMotion")
        val cycle by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "gestureTrailCycle"
        )

        val onAccent = if (accentColor.luminance() > 0.52f) Color(0xFF050608) else Color(0xFFF5F6FA)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF040508).copy(alpha = 0.78f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .safeDrawingPadding(),
            contentAlignment = Alignment.Center
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 520.dp)
            ) {
                val isCompact = maxHeight < 460.dp
                val hPad = if (isCompact) 20.dp else 24.dp
                val vPad = if (isCompact) 12.dp else 20.dp
                val meta = GuideSteps[step]

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = hPad, vertical = vPad),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Top bar: Step eyebrow pill + Skip / Close
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.07f))
                                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(50))
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "STEP ${step + 1} OF $totalSteps",
                                color = accentColor,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.4.sp
                            )
                        }

                        if (step < totalSteps - 1) {
                            FlaplyGhostButton(
                                onClick = {
                                    softTick()
                                    onDismiss()
                                },
                                accentColor = accentColor,
                                isPrimary = false,
                                textColor = Color.White.copy(alpha = 0.78f),
                                cornerRadius = 50.dp
                            ) {
                                Text(
                                    text = "Skip",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                                    .clickable {
                                        softTick()
                                        onDismiss()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Close guide",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(if (isCompact) 10.dp else 22.dp))

                    // Title + concise 1-line subtitle
                    AnimatedContent(
                        targetState = meta,
                        transitionSpec = {
                            (fadeIn(tween(220)) togetherWith fadeOut(tween(150)))
                        },
                        label = "guideHeaderCopy"
                    ) { current ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp)
                        ) {
                            Text(
                                text = current.title,
                                color = Color(0xFFF5F6FA),
                                fontFamily = SpaceGroteskFontFamily,
                                fontSize = if (isCompact) 19.sp else 23.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.4).sp,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(if (isCompact) 2.dp else 6.dp))
                            Text(
                                text = current.subtitle,
                                color = Color.White.copy(alpha = 0.64f),
                                fontSize = if (isCompact) 12.sp else 13.sp,
                                fontWeight = FontWeight.Medium,
                                lineHeight = if (isCompact) 16.sp else 19.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Spacer(Modifier.height(if (isCompact) 10.dp else 22.dp))

                    // Bottom-Glow Ghost smoked-glass stage card
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .bottomGlowGhost(
                                accentColor = accentColor,
                                isActive = true,
                                cornerRadius = 26.dp,
                                surfaceColor = Color(0xFF0E1117),
                                surfaceAlpha = 0.92f,
                                borderAlpha = 0.16f,
                                glowStrength = 0.65f
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        // Subtle split-flap center hairline for visual continuity with Flaply
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(Color.White.copy(alpha = 0.05f))
                        )

                        AnimatedContent(
                            targetState = step,
                            transitionSpec = {
                                val dir = if (targetState > initialState) 1 else -1
                                (fadeIn(tween(240)) + slideInHorizontally(tween(260)) { it / 6 * dir }) togetherWith
                                    (fadeOut(tween(180)) + slideOutHorizontally(tween(200)) { -it / 6 * dir })
                            },
                            label = "guideStageContent",
                            modifier = Modifier.fillMaxSize()
                        ) { stageStep ->
                            when (stageStep) {
                                0 -> PageSwipeStage(cycle = cycle, accentColor = accentColor, isCompact = isCompact)
                                1 -> EdgeScrubberStage(cycle = cycle, accentColor = accentColor, isCompact = isCompact)
                                2 -> BrightnessStage(cycle = cycle, accentColor = accentColor, isCompact = isCompact)
                                3 -> PinchResizeStage(cycle = cycle, accentColor = accentColor, isCompact = isCompact)
                                4 -> DayLeftGuideStage(cycle = cycle, accentColor = accentColor, isCompact = isCompact)
                                else -> OrientationStage(
                                    selectedMode = selectedRotationMode,
                                    accentColor = accentColor,
                                    isCompact = isCompact,
                                    onSelect = { mode ->
                                        softTick()
                                        onSelectRotationMode(mode)
                                    }
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(if (isCompact) 10.dp else 18.dp))

                    // Animated step indicator dots
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(totalSteps) { idx ->
                            val active = idx == step
                            val dotW by animateDpAsState(
                                targetValue = if (active) 22.dp else 6.dp,
                                animationSpec = tween(220),
                                label = "guideDotWidth"
                            )
                            Box(
                                modifier = Modifier
                                    .height(6.dp)
                                    .width(dotW)
                                    .clip(CircleShape)
                                    .background(
                                        if (active) accentColor else Color.White.copy(alpha = 0.28f)
                                    )
                                    .clickable {
                                        softTick()
                                        step = idx
                                    }
                            )
                        }
                    }

                    Spacer(Modifier.height(if (isCompact) 10.dp else 16.dp))

                    // Ghost Back + Next / Start Flaply controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val canGoBack = step > 0
                        FlaplyGhostButton(
                            onClick = {
                                softTick()
                                step--
                            },
                            enabled = canGoBack,
                            accentColor = accentColor,
                            isPrimary = false,
                            textColor = Color.White.copy(alpha = 0.88f),
                            cornerRadius = 50.dp
                        ) {
                            Text(
                                text = "Back",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        FlaplyGhostButton(
                            onClick = {
                                softTick()
                                if (step < totalSteps - 1) step++ else onDismiss()
                            },
                            accentColor = accentColor,
                            isPrimary = true,
                            textColor = accentColor,
                            cornerRadius = 50.dp,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = if (step == totalSteps - 1) "Start Flaply" else "Next",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayLeftGuideStage(
    cycle: Float,
    accentColor: Color,
    isCompact: Boolean
) {
    val barFrac = (0.35f + 0.42f * kotlin.math.sin(cycle * Math.PI).toFloat()).coerceIn(0.25f, 0.82f)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = if (isCompact) 14.dp else 22.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "64% DAY LEFT",
            color = accentColor,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.6.sp
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "09:00 to 23:00",
            color = Color(0xFFF5F6FA),
            fontFamily = SpaceGroteskFontFamily,
            fontSize = if (isCompact) 22.sp else 26.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(16.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.09f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(barFrac)
                    .clip(RoundedCornerShape(50))
                    .background(accentColor)
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = "Time blindness makes hours vanish quietly. Seeing your real day left inside Calendar keeps your focus grounded.",
            color = Color.White.copy(alpha = 0.62f),
            fontSize = if (isCompact) 11.sp else 12.sp,
            lineHeight = 17.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun PageSwipeStage(
    cycle: Float,
    accentColor: Color,
    isCompact: Boolean
) {
    val fade = (1f - cycle).coerceIn(0f, 1f)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp, vertical = if (isCompact) 12.dp else 20.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Swipe right -> Settings
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Canvas(
                modifier = Modifier
                    .width(96.dp)
                    .height(22.dp)
            ) {
                val pillW = 36.dp.toPx()
                val travel = (size.width - pillW) * cycle
                drawCapsuleTrail(
                    start = Offset(travel, 0f),
                    end = Offset(travel + pillW, size.height),
                    horizontal = true,
                    forward = true,
                    accentColor = accentColor,
                    alpha = 0.92f * (0.35f + 0.65f * fade)
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "Settings",
                    color = Color(0xFFF5F6FA),
                    fontFamily = SpaceGroteskFontFamily,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Swipe right",
                    color = Color.White.copy(alpha = 0.46f),
                    fontFamily = SpaceGroteskFontFamily,
                    fontSize = 11.5.sp
                )
            }
        }

        Spacer(Modifier.height(if (isCompact) 18.dp else 28.dp))

        // Swipe left -> Focus & Tools
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.Start) {
                Text(
                    text = "Focus & Tools",
                    color = Color(0xFFF5F6FA),
                    fontFamily = SpaceGroteskFontFamily,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Swipe left",
                    color = Color.White.copy(alpha = 0.46f),
                    fontFamily = SpaceGroteskFontFamily,
                    fontSize = 11.5.sp
                )
            }
            Canvas(
                modifier = Modifier
                    .width(96.dp)
                    .height(22.dp)
            ) {
                val pillW = 36.dp.toPx()
                val travel = (size.width - pillW) * (1f - cycle)
                drawCapsuleTrail(
                    start = Offset(travel, 0f),
                    end = Offset(travel + pillW, size.height),
                    horizontal = true,
                    forward = false,
                    accentColor = accentColor,
                    alpha = 0.92f * (0.35f + 0.65f * fade)
                )
            }
        }

        Spacer(Modifier.height(if (isCompact) 16.dp else 26.dp))

        // Mini pager dots preview
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(6) { idx ->
                val isCenter = idx == 1
                Box(
                    modifier = Modifier
                        .height(6.dp)
                        .width(if (isCenter) 18.dp else 6.dp)
                        .clip(CircleShape)
                        .background(if (isCenter) accentColor else Color.White.copy(alpha = 0.25f))
                )
            }
        }
    }
}

@Composable
private fun BrightnessStage(
    cycle: Float,
    accentColor: Color,
    isCompact: Boolean
) {
    val osc = kotlin.math.sin(cycle * Math.PI.toFloat())
    val frameH = if (isCompact) 112.dp else 172.dp
    val frameW = if (isCompact) 104.dp else 128.dp

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = frameW, height = frameH)
                .clip(RoundedCornerShape(18.dp))
                .background(Color.White.copy(alpha = 0.03f))
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val pillW = 24.dp.toPx()
                val pillH = if (isCompact) 36.dp.toPx() else 48.dp.toPx()
                val gap = 14.dp.toPx()
                val cx = size.width / 2f
                val maxTravel = (size.height - pillH) * 0.62f
                val baseTop = size.height * 0.5f - pillH * 0.5f + maxTravel * 0.45f
                val topY = baseTop - maxTravel * osc

                drawCapsuleTrail(
                    start = Offset(cx - gap / 2f - pillW, topY),
                    end = Offset(cx - gap / 2f, topY + pillH),
                    horizontal = false,
                    forward = false,
                    accentColor = accentColor,
                    alpha = 0.48f + 0.52f * osc
                )
                drawCapsuleTrail(
                    start = Offset(cx + gap / 2f, topY),
                    end = Offset(cx + gap / 2f + pillW, topY + pillH),
                    horizontal = false,
                    forward = false,
                    accentColor = accentColor,
                    alpha = 0.48f + 0.52f * osc
                )
            }
        }

        Spacer(Modifier.height(if (isCompact) 10.dp else 16.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                Icons.Rounded.BrightnessMedium,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Two fingers up / down",
                color = Color.White.copy(alpha = 0.74f),
                fontFamily = SpaceGroteskFontFamily,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun PinchResizeStage(
    cycle: Float,
    accentColor: Color,
    isCompact: Boolean
) {
    val osc = kotlin.math.sin(cycle * Math.PI.toFloat())
    val demoScale = 0.86f + 0.24f * osc
    val spreadBase = if (isCompact) 36.dp else 52.dp
    val spreadExtra = if (isCompact) 18.dp else 30.dp

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        // Scaled mini split-flap clock tile
        Box(
            modifier = Modifier
                .graphicsLayer {
                    scaleX = demoScale
                    scaleY = demoScale
                }
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF1A1C24), Color(0xFF101218), Color(0xFF0B0D12))
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.11f), RoundedCornerShape(16.dp))
                .padding(horizontal = 24.dp, vertical = if (isCompact) 8.dp else 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize(),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color.Black.copy(alpha = 0.75f))
                )
            }
            Text(
                text = "09:30",
                color = Color(0xFFF5F6FA),
                fontFamily = SpaceGroteskFontFamily,
                fontSize = if (isCompact) 26.sp else 32.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.5).sp
            )
        }

        // Animated opposing pinch dots
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pillW = 34.dp.toPx()
            val pillH = 12.dp.toPx()
            val cx = size.width / 2f
            val cy = size.height / 2f
            val spread = spreadBase.toPx() + spreadExtra.toPx() * osc

            drawRoundRect(
                color = accentColor,
                topLeft = Offset(cx - pillW / 2f, cy - spread - pillH / 2f),
                size = Size(pillW, pillH),
                cornerRadius = CornerRadius(pillH / 2f, pillH / 2f)
            )
            drawRoundRect(
                color = accentColor,
                topLeft = Offset(cx - pillW / 2f, cy + spread - pillH / 2f),
                size = Size(pillW, pillH),
                cornerRadius = CornerRadius(pillH / 2f, pillH / 2f)
            )
        }

        Text(
            text = "Spread or pinch clock",
            color = Color.White.copy(alpha = 0.70f),
            fontFamily = SpaceGroteskFontFamily,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (isCompact) 12.dp else 22.dp)
        )
    }
}

@Composable
private fun OrientationStage(
    selectedMode: RotationMode,
    accentColor: Color,
    isCompact: Boolean,
    onSelect: (RotationMode) -> Unit
) {
    val options = listOf(
        Triple(RotationMode.AUTO, "Auto", "3-way rotation (no upside-down)"),
        Triple(RotationMode.PORTRAIT, "Portrait", "Locked upright for one-handed use"),
        Triple(RotationMode.LANDSCAPE, "Landscape", "Wide desk-clock orientation")
    )
    val hint = options.firstOrNull { it.first == selectedMode }?.third ?: options.first().third

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = if (isCompact) 10.dp else 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { (mode, shortLabel, _) ->
                val selected = mode == selectedMode
                val cardShape = RoundedCornerShape(18.dp)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(cardShape)
                        .background(
                            if (selected) accentColor.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.05f)
                        )
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) accentColor else Color.White.copy(alpha = 0.12f),
                            shape = cardShape
                        )
                        .clickable { onSelect(mode) }
                        .padding(vertical = if (isCompact) 12.dp else 16.dp, horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 10.dp)
                ) {
                    Box(
                        modifier = Modifier.size(36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val iconTint = if (selected) accentColor else Color.White.copy(alpha = 0.78f)
                        when (mode) {
                            RotationMode.AUTO -> Icon(
                                Icons.Rounded.ScreenRotation,
                                contentDescription = shortLabel,
                                tint = iconTint,
                                modifier = Modifier.size(26.dp)
                            )
                            RotationMode.PORTRAIT -> Box(
                                modifier = Modifier
                                    .size(width = 22.dp, height = 32.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .border(1.8.dp, iconTint, RoundedCornerShape(5.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(iconTint.copy(alpha = 0.45f))
                                )
                            }
                            RotationMode.LANDSCAPE -> Box(
                                modifier = Modifier
                                    .size(width = 34.dp, height = 22.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .border(1.8.dp, iconTint, RoundedCornerShape(5.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .width(1.dp)
                                        .background(iconTint.copy(alpha = 0.45f))
                                )
                            }
                        }
                    }

                    Text(
                        text = shortLabel,
                        color = Color(0xFFF5F6FA),
                        fontFamily = SpaceGroteskFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(Modifier.height(if (isCompact) 10.dp else 18.dp))

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(accentColor.copy(alpha = 0.12f))
                .border(1.dp, accentColor.copy(alpha = 0.30f), RoundedCornerShape(50))
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Text(
                text = hint,
                color = accentColor,
                fontFamily = SpaceGroteskFontFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
        }

        Spacer(Modifier.height(if (isCompact) 6.dp else 12.dp))

        Text(
            text = "Change this or replay anytime in Settings → Behavior.",
            color = Color.White.copy(alpha = 0.46f),
            fontFamily = SpaceGroteskFontFamily,
            fontSize = 11.5.sp,
            textAlign = TextAlign.Center
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCapsuleTrail(
    start: Offset,
    end: Offset,
    horizontal: Boolean,
    forward: Boolean,
    accentColor: Color,
    alpha: Float
) {
    val width = (end.x - start.x).coerceAtLeast(1f)
    val height = (end.y - start.y).coerceAtLeast(1f)
    val radius = (minOf(width, height) * 0.5f)
    val brightHead = accentColor.copy(alpha = alpha)
    val softTail = accentColor.copy(alpha = 0.0f)
    val brush = if (horizontal) {
        Brush.horizontalGradient(
            colors = if (forward) listOf(softTail, brightHead) else listOf(brightHead, softTail),
            startX = start.x,
            endX = end.x
        )
    } else {
        Brush.verticalGradient(
            colors = if (forward) listOf(softTail, brightHead) else listOf(brightHead, softTail),
            startY = start.y,
            endY = end.y
        )
    }
    drawRoundRect(
        brush = brush,
        topLeft = start,
        size = Size(width, height),
        cornerRadius = CornerRadius(radius, radius)
    )
}

@Composable
fun BrightnessHudCapsule(
    trigger: SharedFlow<Unit>,
    brightnessProvider: () -> Float,
    accentColor: Color,
    cardColor: Color,
    textColor: Color,
    onResetAuto: () -> Unit,
    modifier: Modifier = Modifier
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(trigger) {
        trigger.collectLatest {
            visible = true
            delay(1800L)
            visible = false
        }
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(260)),
        modifier = modifier
    ) {
        val brightness = brightnessProvider()
        val displayPct = if (brightness < 0f) "Auto" else "${(brightness * 100).toInt()}%"
        val fillFrac = if (brightness < 0f) 0.5f else brightness.coerceIn(0.02f, 1f)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(26.dp))
                .background(cardColor.copy(alpha = 0.92f))
                .border(1.dp, textColor.copy(alpha = 0.16f), RoundedCornerShape(26.dp))
                .padding(horizontal = 12.dp, vertical = 14.dp)
        ) {
            Icon(
                Icons.Rounded.BrightnessMedium,
                contentDescription = "Brightness",
                tint = accentColor,
                modifier = Modifier.size(18.dp)
            )
            Box(
                modifier = Modifier
                    .width(8.dp)
                    .height(110.dp)
                    .clip(CircleShape)
                    .background(textColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(fillFrac)
                        .clip(CircleShape)
                        .background(accentColor)
                )
            }
            Text(
                text = displayPct,
                color = textColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Auto",
                color = accentColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(accentColor.copy(alpha = 0.16f))
                    .clickable(onClick = onResetAuto)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
fun ClockScaleHudPill(
    trigger: SharedFlow<Unit>,
    scaleProvider: () -> Float,
    accentColor: Color,
    cardColor: Color,
    textColor: Color,
    onResetScale: () -> Unit,
    modifier: Modifier = Modifier
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(trigger) {
        trigger.collectLatest {
            visible = true
            delay(1500L)
            visible = false
        }
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(260)),
        modifier = modifier
    ) {
        val scale = scaleProvider()
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(cardColor.copy(alpha = 0.92f))
                .border(1.dp, textColor.copy(alpha = 0.16f), RoundedCornerShape(50))
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text(
                text = "Clock ${(scale * 100).toInt()}%",
                color = textColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            if (kotlin.math.abs(scale - 1.0f) > 0.02f) {
                Text(
                    text = "Reset",
                    color = accentColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(accentColor.copy(alpha = 0.16f))
                        .clickable(onClick = onResetScale)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun EdgeScrubberStage(
    cycle: Float,
    accentColor: Color,
    isCompact: Boolean
) {
    val activeIdx = (cycle * 8f).toInt().coerceIn(0, 7)
    val expandedFrac = if (cycle < 0.18f) cycle / 0.18f else if (cycle > 0.86f) (1f - cycle) / 0.14f else 1f
    val cardW = if (isCompact) 142.dp else 168.dp
    val cardH = if (isCompact) 156.dp else 210.dp

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(cardW)
                .height(cardH)
                .bottomGlowGhost(
                    accentColor = accentColor,
                    isActive = true,
                    cornerRadius = 22.dp,
                    surfaceColor = Color(0xFF10141C),
                    surfaceAlpha = 0.94f,
                    borderAlpha = 0.20f,
                    glowStrength = 0.45f
                )
        ) {
            // Miniature split-flap clock silhouette
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(end = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(if (isCompact) 66.dp else 80.dp)
                        .height(if (isCompact) 42.dp else 54.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                )
                Box(
                    modifier = Modifier
                        .width(if (isCompact) 66.dp else 80.dp)
                        .height(if (isCompact) 42.dp else 54.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                )
            }

            // Right-edge glowing accent indicator line + animated 8-dot scrub rail
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 6.dp)
                    .width((6f + 16f * expandedFrac).dp)
                    .height(if (isCompact) 108.dp else 138.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (expandedFrac > 0.35f) Color(0xFF0A0D12).copy(alpha = 0.90f * expandedFrac)
                        else Color.Transparent
                    )
                    .border(
                        width = if (expandedFrac > 0.35f) 1.dp else 0.dp,
                        color = accentColor.copy(alpha = 0.35f * expandedFrac),
                        shape = RoundedCornerShape(50)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (expandedFrac < 0.35f) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(42.dp)
                            .clip(RoundedCornerShape(50))
                            .background(accentColor)
                    )
                } else {
                    Column(
                        modifier = Modifier.fillMaxHeight().padding(vertical = 8.dp),
                        verticalArrangement = Arrangement.SpaceEvenly,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        repeat(8) { idx ->
                            val isSel = idx == activeIdx
                            Box(
                                modifier = Modifier
                                    .size(if (isSel) 9.dp else 5.dp)
                                    .clip(CircleShape)
                                    .background(if (isSel) accentColor else Color.White.copy(alpha = 0.28f))
                            )
                        }
                    }
                }
            }
        }
    }
}

