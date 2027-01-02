package com.flaply.focus.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flaply.focus.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val DeleteDangerColor = Color(0xFFFF5D5D)

/**
 * X1 Lid-Pop animated trash icon.
 */
@Composable
fun LidPopDeleteIconButton(
    isArmed: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 30.dp,
    onClick: () -> Unit
) {
    val lidAngle by animateFloatAsState(
        targetValue = if (isArmed) -30f else 0f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 420f),
        label = "lidPopAngle"
    )
    val lidShift by animateFloatAsState(
        targetValue = if (isArmed) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 420f),
        label = "lidPopShift"
    )
    val activeTint = if (isArmed) DeleteDangerColor else tint
    val bgColor = if (isArmed) DeleteDangerColor.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.06f)

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(9.dp))
            .background(bgColor)
            .border(
                width = 1.dp,
                color = if (isArmed) DeleteDangerColor.copy(alpha = 0.55f) else Color.Transparent,
                shape = RoundedCornerShape(9.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(16.dp)) {
            val w = this.size.width
            val h = this.size.height
            val sw = 1.8.dp.toPx()

            // Lid group rotating from left hinge
            translate(left = -lidShift * 1.4.dp.toPx(), top = -lidShift * 1.4.dp.toPx()) {
                rotate(
                    degrees = lidAngle,
                    pivot = Offset(w * 0.22f, h * 0.28f)
                ) {
                    drawLine(
                        color = activeTint,
                        start = Offset(w * 0.16f, h * 0.28f),
                        end = Offset(w * 0.84f, h * 0.28f),
                        strokeWidth = sw,
                        cap = StrokeCap.Round
                    )
                    val handle = Path().apply {
                        moveTo(w * 0.37f, h * 0.28f)
                        lineTo(w * 0.37f, h * 0.16f)
                        lineTo(w * 0.63f, h * 0.16f)
                        lineTo(w * 0.63f, h * 0.28f)
                    }
                    drawPath(
                        path = handle,
                        color = activeTint,
                        style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }

            // Bin body
            val body = Path().apply {
                moveTo(w * 0.25f, h * 0.30f)
                lineTo(w * 0.31f, h * 0.85f)
                lineTo(w * 0.69f, h * 0.85f)
                lineTo(w * 0.75f, h * 0.30f)
            }
            drawPath(
                path = body,
                color = activeTint,
                style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

/**
 * Reusable row wrapper combining X1 lid-pop icon + XC5 x XC7 flip-in confirm bar
 * with YES button glowing bright red and fading smoothly out with the row.
 */
@Composable
fun AnimatedDeleteContainer(
    modifier: Modifier = Modifier,
    promptText: String = "Remove item?",
    iconTint: Color = Color.White.copy(alpha = 0.65f),
    hapticsEnabled: Boolean = true,
    onConfirmedDelete: () -> Unit,
    rowContent: @Composable (deleteButton: @Composable () -> Unit) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var isArmed by remember { mutableStateOf(false) }
    var isFiring by remember { mutableStateOf(false) }

    val yesGlowProgress = remember { Animatable(0f) }
    val rowAlpha = remember { Animatable(1f) }
    val rowScale = remember { Animatable(1f) }
    val flipIn = remember { Animatable(0f) }

    LaunchedEffect(isArmed) {
        if (isArmed) {
            flipIn.snapTo(0f)
            flipIn.animateTo(1f, tween(240, easing = CubicBezierEasing(0.22f, 0.9f, 0.34f, 1f)))
        }
    }

    fun triggerDelete() {
        if (isFiring) return
        isFiring = true
        if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch {
            yesGlowProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 620, easing = CubicBezierEasing(0.22f, 0.88f, 0.32f, 1f))
            )
        }
        scope.launch {
            delay(180L)
            rowAlpha.animateTo(0f, tween(420, easing = CubicBezierEasing(0.22f, 0.88f, 0.32f, 1f)))
        }
        scope.launch {
            delay(180L)
            rowScale.animateTo(0.95f, tween(420, easing = CubicBezierEasing(0.22f, 0.88f, 0.32f, 1f)))
            onConfirmedDelete()
        }
    }

    Column(
        modifier = modifier
            .graphicsLayer {
                alpha = rowAlpha.value
                scaleX = rowScale.value
                scaleY = rowScale.value
            }
    ) {
        rowContent {
            LidPopDeleteIconButton(
                isArmed = isArmed || isFiring,
                tint = iconTint,
                onClick = {
                    if (!isFiring) {
                        isArmed = !isArmed
                        if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
            )
        }

        AnimatedVisibility(
            visible = isArmed || isFiring,
            enter = expandVertically(tween(190)) + fadeIn(tween(170)),
            exit = shrinkVertically(tween(170)) + fadeOut(tween(140))
        ) {
            val t = flipIn.value
            val p = yesGlowProgress.value
            // Button glow peaks at ~28% progress then fades smoothly out
            val glowPeak = when {
                p <= 0f -> 0f
                p < 0.28f -> p / 0.28f
                else -> (1f - (p - 0.28f) / 0.72f).coerceIn(0f, 1f)
            }
            val yesAlpha = if (!isFiring) 1f else (1f - ((p - 0.22f) / 0.78f).coerceIn(0f, 1f))
            val yesScale = if (!isFiring) 1f else {
                if (p < 0.28f) 1f + 0.05f * (p / 0.28f)
                else 1.05f - 0.13f * ((p - 0.28f) / 0.72f)
            }
            val yesBg = if (!isFiring) {
                DeleteDangerColor.copy(alpha = 0.18f)
            } else {
                DeleteDangerColor.copy(alpha = (0.24f + 0.70f * glowPeak).coerceIn(0f, 0.94f))
            }
            val yesTextColor = if (isFiring && p in 0.12f..0.48f) {
                Color(0xFF1A0707)
            } else {
                DeleteDangerColor
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        rotationX = (1f - t) * -68f
                        cameraDistance = 12f * density
                    }
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = promptText,
                    color = Color.White.copy(alpha = 0.62f),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .clickable(
                                enabled = !isFiring,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { isArmed = false }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "Keep",
                            color = Color.White.copy(alpha = 0.78f),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Box(
                        modifier = Modifier
                            .graphicsLayer {
                                scaleX = yesScale
                                scaleY = yesScale
                                alpha = yesAlpha
                            }
                            .drawBehind {
                                if (glowPeak > 0.01f) {
                                    val spread = (12.dp.toPx() * (0.6f + p * 0.8f))
                                    drawRoundRect(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                DeleteDangerColor.copy(alpha = 0.68f * glowPeak),
                                                DeleteDangerColor.copy(alpha = 0.24f * glowPeak),
                                                Color.Transparent
                                            ),
                                            center = Offset(size.width / 2f, size.height / 2f),
                                            radius = size.maxDimension * 0.9f + spread
                                        ),
                                        topLeft = Offset(-spread, -spread),
                                        size = Size(size.width + spread * 2f, size.height + spread * 2f),
                                        cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
                                    )
                                }
                            }
                            .clip(RoundedCornerShape(8.dp))
                            .background(yesBg)
                            .border(
                                width = 1.dp,
                                color = DeleteDangerColor.copy(alpha = if (isFiring) 0.95f else 0.78f),
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable(
                                enabled = !isFiring,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { triggerDelete() }
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "YES",
                            color = yesTextColor,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.8.sp
                        )
                    }
                }
            }
        }
    }
}
