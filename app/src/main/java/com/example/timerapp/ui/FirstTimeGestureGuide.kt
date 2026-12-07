package com.example.timerapp.ui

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.collectLatest

@Composable
fun FirstTimeGestureGuideOverlay(
    visible: Boolean,
    accentColor: Color,
    onDismiss: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(260)),
        exit = fadeOut(tween(220))
    ) {
        var step by remember { mutableIntStateOf(0) }
        val totalSteps = 3
        val infinite = rememberInfiniteTransition(label = "gestureGuideMotion")
        val cycle by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1750, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "gestureTrailCycle"
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.78f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    if (step < totalSteps - 1) step++ else onDismiss()
                }
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 18.dp)
        ) {
            // Top-right Close button
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.10f))
            ) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Close guide",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }

            // Center visual gesture canvas + labels
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 56.dp),
                contentAlignment = Alignment.Center
            ) {
                when (step) {
                    0 -> PageSwipeHelperVisual(
                        cycle = cycle,
                        accentColor = accentColor
                    )
                    1 -> TwoFingerBrightnessVisual(
                        cycle = cycle,
                        accentColor = accentColor
                    )
                    else -> PinchResizeVisual(
                        cycle = cycle,
                        accentColor = accentColor
                    )
                }
            }

            // Bottom step dots + action hint
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(totalSteps) { idx ->
                        val active = idx == step
                        val dotW by animateDpAsState(
                            targetValue = if (active) 22.dp else 7.dp,
                            animationSpec = tween(220),
                            label = "guideDotWidth"
                        )
                        Box(
                            modifier = Modifier
                                .height(7.dp)
                                .width(dotW)
                                .clip(CircleShape)
                                .background(
                                    if (active) accentColor else Color.White.copy(alpha = 0.28f)
                                )
                                .clickable { step = idx }
                        )
                    }
                }

                Text(
                    text = if (step < totalSteps - 1) "Tap anywhere for next" else "Tap anywhere to start",
                    color = Color.White.copy(alpha = 0.56f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun PageSwipeHelperVisual(
    cycle: Float,
    accentColor: Color
) {
    val fade = (1f - cycle).coerceIn(0f, 1f)
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isCompactHeight = maxHeight < 340.dp
        val trailCenterFraction = if (isCompactHeight) 0.62f else 0.54f

        Canvas(modifier = Modifier.fillMaxSize()) {
            val pillW = 68.dp.toPx()
            val pillH = 36.dp.toPx()
            val y = size.height * trailCenterFraction

            // Left trail moving right -> Settings
            val leftStart = size.width * 0.06f
            val leftTravel = size.width * 0.22f * cycle
            drawCapsuleTrail(
                start = Offset(leftStart, y - pillH / 2f),
                end = Offset(leftStart + pillW + leftTravel, y + pillH / 2f),
                horizontal = true,
                forward = true,
                accentColor = accentColor,
                alpha = 0.92f * (0.35f + 0.65f * fade)
            )

            // Right trail moving left -> Focus / Timer / Stopwatch / Alarms
            val rightEnd = size.width * 0.94f
            val rightTravel = size.width * 0.22f * cycle
            drawCapsuleTrail(
                start = Offset(rightEnd - pillW - rightTravel, y - pillH / 2f),
                end = Offset(rightEnd, y + pillH / 2f),
                horizontal = true,
                forward = false,
                accentColor = accentColor,
                alpha = 0.92f * (0.35f + 0.65f * fade)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.Center)
                .padding(bottom = if (isCompactHeight) 74.dp else 110.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = "Swipe right\nfor Settings",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 20.sp,
                modifier = Modifier.weight(1f)
            )

            Text(
                text = "Swipe left for\nFocus, Timer & more",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 20.sp,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun TwoFingerBrightnessVisual(
    cycle: Float,
    accentColor: Color
) {
    val osc = kotlin.math.sin(cycle * Math.PI.toFloat())
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val isCompactHeight = maxHeight < 340.dp
        val travelDp = if (isCompactHeight) 68.dp else 104.dp

        Canvas(modifier = Modifier.fillMaxSize()) {
            val pillW = 32.dp.toPx()
            val gap = 22.dp.toPx()
            val cx = size.width * 0.5f
            val baseBottom = size.height * (if (isCompactHeight) 0.52f else 0.54f)
            val travel = travelDp.toPx() * osc
            val topY = baseBottom - 40.dp.toPx() - travel

            // Left finger vertical trail
            drawCapsuleTrail(
                start = Offset(cx - gap / 2f - pillW, topY),
                end = Offset(cx - gap / 2f, baseBottom),
                horizontal = false,
                forward = false,
                accentColor = accentColor,
                alpha = 0.95f
            )
            // Right finger vertical trail
            drawCapsuleTrail(
                start = Offset(cx + gap / 2f, topY),
                end = Offset(cx + gap / 2f + pillW, baseBottom),
                horizontal = false,
                forward = false,
                accentColor = accentColor,
                alpha = 0.95f
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = if (isCompactHeight) 118.dp else 155.dp)
        ) {
            Text(
                text = "Swipe up or down with two fingers\nto adjust screen brightness",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                lineHeight = 21.sp
            )
        }
    }
}

@Composable
private fun PinchResizeVisual(
    cycle: Float,
    accentColor: Color
) {
    val osc = kotlin.math.sin(cycle * Math.PI.toFloat())
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val isCompactHeight = maxHeight < 340.dp
        val baseSpread = if (isCompactHeight) 46.dp else 76.dp
        val extraSpread = if (isCompactHeight) 40.dp else 64.dp
        val tailDp = if (isCompactHeight) 42.dp else 60.dp

        Canvas(modifier = Modifier.fillMaxSize()) {
            val pillW = 40.dp.toPx()
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val spread = baseSpread.toPx() + extraSpread.toPx() * osc
            val tail = tailDp.toPx()

            // Top finger trail (pinching down / expanding up)
            drawCapsuleTrail(
                start = Offset(cx - pillW / 2f, cy - spread - tail),
                end = Offset(cx + pillW / 2f, cy - spread),
                horizontal = false,
                forward = true,
                accentColor = accentColor,
                alpha = 0.95f
            )

            // Bottom finger trail (opposing)
            drawCapsuleTrail(
                start = Offset(cx - pillW / 2f, cy + spread),
                end = Offset(cx + pillW / 2f, cy + spread + tail),
                horizontal = false,
                forward = false,
                accentColor = accentColor,
                alpha = 0.95f
            )
        }

        Text(
            text = "Pinch in or out to resize clock",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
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
