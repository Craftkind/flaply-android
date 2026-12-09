package com.flaply.focus.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SplashTopHalf = GenericShape { size, _ ->
    addRect(Rect(0f, 0f, size.width, size.height * 0.5f))
}

private val SplashBottomHalf = GenericShape { size, _ ->
    addRect(Rect(0f, size.height * 0.5f, size.width, size.height))
}

@Composable
fun FlaplySplashOverlay(
    accentColor: Color,
    onRevealContent: () -> Unit,
    onFinished: () -> Unit
) {
    val cardReveal = remember { Animatable(0f) }
    val flapFlip = remember { Animatable(0f) }
    val dotScale = remember { Animatable(0f) }
    val wordmarkProgress = remember { Animatable(0f) }
    val exitProgress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch {
            cardReveal.animateTo(
                1f,
                animationSpec = tween(320, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
            )
        }
        delay(130L)
        launch {
            flapFlip.animateTo(
                1f,
                animationSpec = tween(420, easing = FastOutSlowInEasing)
            )
        }
        delay(170L)
        launch {
            dotScale.animateTo(
                1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
        delay(90L)
        launch {
            wordmarkProgress.animateTo(
                1f,
                animationSpec = tween(340, easing = FastOutSlowInEasing)
            )
        }
        delay(540L)
        onRevealContent()
        exitProgress.animateTo(
            1f,
            animationSpec = tween(360, easing = FastOutSlowInEasing)
        )
        onFinished()
    }

    val density = LocalDensity.current
    val overallAlpha = 1f - exitProgress.value
    val overallScale = 1f + 0.06f * exitProgress.value

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = overallAlpha
                scaleX = overallScale
                scaleY = overallScale
            }
            .background(Color(0xFF0A0A0C)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            val cardSize = 116.dp
            val cardShape = RoundedCornerShape(28.dp)
            val cardScale = 0.84f + 0.16f * cardReveal.value

            Box(
                modifier = Modifier
                    .size(cardSize)
                    .graphicsLayer {
                        alpha = cardReveal.value
                        scaleX = cardScale
                        scaleY = cardScale
                    }
                    .clip(cardShape)
                    .border(1.dp, Color.White.copy(alpha = 0.08f), cardShape)
                    .background(Color(0xFF16161A))
            ) {
                // Bottom half of split-flap F + dot
                FlaplyLogoTileHalf(
                    glyphColor = Color(0xFF97A1AB),
                    accentColor = Color(0xFFFF5C3D),
                    dotScale = dotScale.value,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            clip = true
                            shape = SplashBottomHalf
                        }
                )

                // Top half of split-flap F folding down into place around center hinge
                FlaplyLogoTileHalf(
                    glyphColor = Color(0xFFFFFFFF),
                    accentColor = Color(0xFFFF5C3D),
                    dotScale = dotScale.value,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            clip = true
                            shape = SplashTopHalf
                            transformOrigin = TransformOrigin(0.5f, 0.5f)
                            rotationX = (1f - flapFlip.value) * 88f
                            cameraDistance = 14f * density.density
                        }
                )

                // Crisp center flip-clock hinge line
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(width = cardSize, height = 3.dp)
                        .background(Color(0xFF0A0B0D))
                )
            }

            Spacer(Modifier.height(22.dp))

            Text(
                text = "Flaply",
                color = Color(0xFFF5F5F7),
                fontSize = 30.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.8).sp,
                modifier = Modifier.graphicsLayer {
                    alpha = wordmarkProgress.value
                    translationY = (1f - wordmarkProgress.value) * 20f
                }
            )
            Text(
                text = "FLIP CLOCK & FOCUS",
                color = Color(0xFFF5F5F7).copy(alpha = 0.48f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.2.sp,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .graphicsLayer {
                        alpha = wordmarkProgress.value
                        translationY = (1f - wordmarkProgress.value) * 16f
                    }
            )
            Text(
                text = "by Yahya",
                color = accentColor.copy(alpha = 0.85f),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.0.sp,
                modifier = Modifier
                    .padding(top = 6.dp)
                    .graphicsLayer {
                        alpha = wordmarkProgress.value
                        translationY = (1f - wordmarkProgress.value) * 14f
                    }
            )
        }
    }
}

@Composable
private fun FlaplyLogoTileHalf(
    glyphColor: Color,
    accentColor: Color,
    dotScale: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.background(Color(0xFF18191D))) {
        val w = size.width
        val h = size.height

        // Vertical stem of split-flap 'F' (matches flaply_icon.svg proportions)
        val stemLeft = w * (158f / 512f)
        val stemTop = h * (110f / 512f)
        val glyphRadius = CornerRadius(w * (11f / 512f), w * (11f / 512f))
        drawRoundRect(
            color = glyphColor,
            topLeft = Offset(stemLeft, stemTop),
            size = Size(w * (69f / 512f), h * (292f / 512f)),
            cornerRadius = glyphRadius
        )

        // Upper crossbar of 'F'
        drawRoundRect(
            color = glyphColor,
            topLeft = Offset(stemLeft, stemTop),
            size = Size(w * (196f / 512f), h * (62f / 512f)),
            cornerRadius = glyphRadius
        )

        // Middle crossbar of 'F'
        drawRoundRect(
            color = glyphColor,
            topLeft = Offset(stemLeft, h * (226f / 512f)),
            size = Size(w * (179f / 512f), h * (58f / 512f)),
            cornerRadius = glyphRadius
        )

        // Coral dot in bottom-right corner
        if (dotScale > 0.01f) {
            drawCircle(
                color = accentColor,
                radius = w * (26f / 512f) * dotScale,
                center = Offset(w * (409f / 512f), h * (409f / 512f))
            )
        }
    }
}
