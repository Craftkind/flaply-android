package com.flaply.focus.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flaply.focus.model.contrastContentColor
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.min

/**
 * Real physical Corner Dog-Ear Peel STOP interaction for the bottom-right corner
 * of Flaply's finished dual 00/00 card.
 *
 * - Draws the exposed accent "STOP" wedge underneath a real diagonally-folded
 *   paper flap with cast crease shadow and edge highlight.
 * - Gently breathes while ringing so it reads unmistakably as a peelable corner.
 * - Supports BOTH diagonal drag-to-peel AND single-tap instant peel animation.
 */
@Composable
fun BoxScope.DogEarPeelStopOverlay(
    accentColor: Color,
    cardColor: Color,
    textColor: Color,
    hapticsEnabled: Boolean,
    onStop: () -> Unit,
    onSnooze5m: (() -> Unit)? = null
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val peelAnim = remember { Animatable(0f) }
    var crossedDetent by remember { mutableStateOf(false) }
    var isPeelingOut by remember { mutableStateOf(false) }

    val infinite = rememberInfiniteTransition(label = "dogEarBreathe")
    val breath by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dogEarBreathVal"
    )

    val onAccent = remember(accentColor) { contrastContentColor(accentColor) }
    val flapFront = remember(cardColor, textColor) {
        lerp(cardColor.copy(alpha = 1f), textColor, 0.14f)
    }
    val flapHighlight = remember(flapFront) { lerp(flapFront, Color.White, 0.24f) }
    val stopTextPaint = remember(onAccent, density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = onAccent.toArgb()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.14f
        }
    }

    fun triggerFullPeel() {
        if (isPeelingOut) return
        isPeelingOut = true
        if (hapticsEnabled) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        scope.launch {
            peelAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing)
            )
            onStop()
        }
    }

    // Quiet +5m pill mirroring the top card's subtle bottom-left duration label
    if (onSnooze5m != null) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 14.dp, bottom = 12.dp)
                .clip(RoundedCornerShape(50))
                .background(textColor.copy(alpha = 0.12f))
                .border(1.dp, textColor.copy(alpha = 0.20f), RoundedCornerShape(50))
                .clickable {
                    if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSnooze5m()
                }
                .padding(horizontal = 12.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "+5m",
                color = textColor.copy(alpha = 0.90f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }

    // Full-card-bound Canvas renders the peeled triangle cleanly clipped to the card
    val baseLegPx = with(density) { 86.dp.toPx() }
    val breathPx = with(density) { 10.dp.toPx() }
    val dragDistToFullPx = with(density) { 190.dp.toPx() }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        // Full diagonal sweep across ANY rectangular card requires leg = w + h (not min(w, h))
        val fullSweepLeg = (w + h) * 1.05f
        val idleLeg = (baseLegPx + breath * breathPx).coerceAtMost(min(w, h) * 0.56f)
        val p = peelAnim.value.coerceIn(0f, 1f)
        val leg = idleLeg + (fullSweepLeg - idleLeg) * p

        // Crease endpoints along bottom and right edges of the card
        val bottomPt = Offset(w - leg, h)
        val rightPt = Offset(w, h - leg)
        // Folded corner tip is the reflection of (w, h) across the diagonal crease (w-leg, h) <-> (w, h-leg)
        val tipPt = Offset(w - leg, h - leg)

        // 1. Underlying exposed "STOP" wedge (lower-right corner triangle expanding across entire tile)
        val exposedPath = Path().apply {
            moveTo(bottomPt.x, bottomPt.y)
            lineTo(w, h)
            lineTo(rightPt.x, rightPt.y)
            close()
        }
        drawPath(
            path = exposedPath,
            brush = Brush.linearGradient(
                colors = listOf(
                    accentColor,
                    lerp(accentColor, Color.Black, 0.14f)
                ),
                start = Offset((w - leg * 0.7f).coerceAtLeast(0f), (h - leg * 0.7f).coerceAtLeast(0f)),
                end = Offset(w, h)
            )
        )

        // Crisp "STOP" label angled in the exposed corner, settling smoothly toward tile center during full peel
        val labelCx = (w - leg * 0.29f).coerceAtLeast(w * 0.50f)
        val labelCy = (h - leg * 0.29f).coerceAtLeast(h * 0.50f)
        val labelAngle = -45f * (1f - (p * 1.25f).coerceIn(0f, 1f))
        stopTextPaint.textSize = (leg * 0.16f).coerceIn(13.sp.toPx(), 34.sp.toPx())
        drawContext.canvas.nativeCanvas.apply {
            save()
            rotate(labelAngle, labelCx, labelCy)
            drawText("STOP", labelCx, labelCy + stopTextPaint.textSize * 0.35f, stopTextPaint)
            restore()
        }

        // 2. Realistic diagonal crease drop shadow falling onto the exposed wedge
        if (p < 0.99f) {
            val shadowLen = (leg * 0.24f).coerceAtMost(32.dp.toPx())
            val shadowPath = Path().apply {
                moveTo(bottomPt.x, bottomPt.y)
                lineTo((bottomPt.x + shadowLen * 0.72f).coerceAtMost(w), bottomPt.y)
                lineTo(rightPt.x, (rightPt.y + shadowLen * 0.72f).coerceAtMost(h))
                lineTo(rightPt.x, rightPt.y)
                close()
            }
            drawPath(
                path = shadowPath,
                brush = Brush.linearGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.46f * (1f - p * 0.4f)), Color.Transparent),
                    start = Offset(w - leg * 0.5f, h - leg * 0.5f),
                    end = Offset(w - leg * 0.5f + shadowLen, h - leg * 0.5f + shadowLen)
                )
            )
        }

        // 3. The actual folded-back paper dog-ear triangle flap (glides cleanly off the top-left corner)
        if (p < 0.99f) {
            val tipRound = (20.dp.toPx()).coerceAtMost(leg * 0.32f)
            val flapPath = Path().apply {
                moveTo(bottomPt.x, bottomPt.y)
                lineTo(tipPt.x, tipPt.y + tipRound)
                quadraticTo(tipPt.x, tipPt.y, tipPt.x + tipRound, tipPt.y)
                lineTo(rightPt.x, rightPt.y)
                close()
            }
            // Subtle shadow under the lifted back corner on the card face
            drawPath(
                path = flapPath,
                color = Color.Black.copy(alpha = 0.34f),
                style = Stroke(width = 7.dp.toPx())
            )
            // Paper flap underside body gradient
            drawPath(
                path = flapPath,
                brush = Brush.linearGradient(
                    colors = listOf(flapHighlight, flapFront, lerp(flapFront, Color.Black, 0.22f)),
                    start = tipPt,
                    end = Offset(w - leg * 0.45f, h - leg * 0.45f)
                )
            )
            // Crisp specular edge highlight along the curl crease
            drawLine(
                color = Color.White.copy(alpha = 0.48f),
                start = bottomPt,
                end = rightPt,
                strokeWidth = 1.4.dp.toPx()
            )
            // Outer folded paper border
            drawPath(
                path = flapPath,
                color = Color.White.copy(alpha = 0.22f),
                style = Stroke(width = 1.dp.toPx())
            )
        }
    }

    // Generous bottom-right touch target for both diagonal drag-to-peel AND tap-to-peel
    Box(
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .size(136.dp)
            .pointerInput(Unit) {
                detectTapGestures(onTap = { triggerFullPeel() })
            }
            .pointerInput(dragDistToFullPx) {
                var accumUpLeft = 0f
                detectDragGestures(
                    onDragStart = {
                        accumUpLeft = 0f
                        crossedDetent = false
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        // Diagonal drag towards up-left increases peel progress smoothly
                        val diag = (-dragAmount.x - dragAmount.y) * 0.72f
                        accumUpLeft = (accumUpLeft + diag).coerceAtLeast(0f)
                        val frac = (accumUpLeft / dragDistToFullPx).coerceIn(0f, 1f)
                        if (frac >= 0.42f && !crossedDetent && hapticsEnabled) {
                            crossedDetent = true
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        scope.launch { peelAnim.snapTo(frac) }
                    },
                    onDragCancel = {
                        scope.launch {
                            peelAnim.animateTo(
                                0f,
                                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                            )
                        }
                    },
                    onDragEnd = {
                        if (peelAnim.value >= 0.36f || hypot(accumUpLeft, 0f) >= dragDistToFullPx * 0.36f) {
                            triggerFullPeel()
                        } else {
                            scope.launch {
                                peelAnim.animateTo(
                                    0f,
                                    spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                                )
                            }
                        }
                    }
                )
            }
    )
}
