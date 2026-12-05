package com.example.timerapp.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class ConfettiParticle(
    val angle: Float,
    val speed: Float,
    val size: Float,
    val spinSpeed: Float,
    val color: Color,
    val isCircle: Boolean
)

@Composable
fun CelebrationConfettiBurst(
    trigger: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    if (!trigger) return

    val progress = remember { Animatable(0f) }
    val particles = remember(accentColor) {
        val rng = Random(System.currentTimeMillis())
        val palette = listOf(
            accentColor,
            Color(0xFF56CCF2),
            Color(0xFF6FCF97),
            Color(0xFFF2C94C),
            Color(0xFFFF85A1),
            Color.White
        )
        List(44) {
            ConfettiParticle(
                angle = rng.nextFloat() * (2f * Math.PI.toFloat()),
                speed = 0.25f + rng.nextFloat() * 0.75f,
                size = 8f + rng.nextFloat() * 10f,
                spinSpeed = (rng.nextFloat() - 0.5f) * 540f,
                color = palette[it % palette.size],
                isCircle = it % 3 == 0
            )
        }
    }

    LaunchedEffect(trigger) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1500, easing = LinearEasing)
        )
    }

    val t = progress.value
    if (t >= 0.99f) return

    Canvas(modifier = modifier.fillMaxSize()) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.44f
        val maxDist = size.minDimension * 0.65f
        val alpha = (1f - t).coerceIn(0f, 1f)
        val gravity = t * t * size.height * 0.24f

        particles.forEach { p ->
            val dist = maxDist * p.speed * (1f - (1f - t) * (1f - t))
            val x = cx + cos(p.angle) * dist
            val y = cy + sin(p.angle) * dist + gravity
            val c = p.color.copy(alpha = alpha)

            if (p.isCircle) {
                drawCircle(color = c, radius = p.size * 0.5f, center = Offset(x, y))
            } else {
                rotate(degrees = p.spinSpeed * t, pivot = Offset(x, y)) {
                    drawRect(
                        color = c,
                        topLeft = Offset(x - p.size / 2f, y - p.size * 0.35f),
                        size = Size(p.size, p.size * 0.7f)
                    )
                }
            }
        }
    }
}
