package com.example.timerapp.ui

import android.graphics.BitmapFactory
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.timerapp.model.AppearanceSettings
import com.example.timerapp.model.BackgroundStyleType
import com.example.timerapp.model.FlipClockDisplay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.min

private val TopHalfShape = GenericShape { size, _ ->
    addRect(Rect(0f, 0f, size.width, size.height * 0.5f))
}

private val BottomHalfShape = GenericShape { size, _ ->
    addRect(Rect(0f, size.height * 0.5f, size.width, size.height))
}

@Composable
fun AnimatedBackgroundLayer(
    appearance: AppearanceSettings,
    isFinished: Boolean,
    modifier: Modifier = Modifier
) {
    val primary by animateColorAsState(
        targetValue = appearance.backgroundPrimary,
        animationSpec = tween(500),
        label = "bgPrimary"
    )
    val secondary by animateColorAsState(
        targetValue = appearance.backgroundSecondary,
        animationSpec = tween(500),
        label = "bgSecondary"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "bgPulse")
    val shift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "gradientShift"
    )

    val finishPulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "finishPulse"
    )

    val bitmap by produceState<ImageBitmap?>(initialValue = null, appearance.customImagePath) {
        value = withContext(Dispatchers.IO) {
            val path = appearance.customImagePath ?: return@withContext null
            runCatching {
                BitmapFactory.decodeFile(path)?.asImageBitmap()
            }.getOrNull()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        when {
            appearance.styleType == BackgroundStyleType.CUSTOM_IMAGE && bitmap != null -> {
                Image(
                    bitmap = bitmap!!,
                    contentDescription = "Custom background",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = appearance.imageDimAlpha))
                )
            }
            appearance.styleType == BackgroundStyleType.GRADIENT -> {
                val drift = if (appearance.animateBackground) shift else 0.35f
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val start = Offset(
                        x = size.width * (0.1f + 0.3f * drift),
                        y = 0f
                    )
                    val end = Offset(
                        x = size.width * (0.9f - 0.3f * drift),
                        y = size.height
                    )
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(primary, secondary, primary.copy(alpha = 0.95f)),
                            start = start,
                            end = end
                        )
                    )
                }
            }
            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(primary)
                )
            }
        }

        if (isFinished) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(appearance.accentColor.copy(alpha = finishPulse))
            )
        }
    }
}

@Composable
fun FlipClockBoard(
    display: FlipClockDisplay,
    appearance: AppearanceSettings,
    progress: Float?,
    isFinished: Boolean,
    modifier: Modifier = Modifier
) {
    val cardColor by animateColorAsState(
        targetValue = appearance.cardColor.copy(alpha = appearance.cardOpacity),
        animationSpec = tween(400),
        label = "cardColor"
    )
    val digitColor by animateColorAsState(
        targetValue = appearance.digitColor,
        animationSpec = tween(400),
        label = "digitColor"
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isLandscape = maxWidth >= maxHeight
        val spacing = if (isLandscape) 18.dp else 14.dp

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (isLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FlipCard(
                        value = display.leftDigits,
                        cardColor = cardColor,
                        digitColor = digitColor,
                        hingeColor = appearance.backgroundPrimary,
                        topLeftText = display.topLeftText,
                        bottomLeftText = display.bottomLeftText,
                        cornerTextColor = digitColor.copy(alpha = 0.85f),
                        accentColor = appearance.accentColor,
                        isFinished = isFinished,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    FlipCard(
                        value = display.rightDigits,
                        cardColor = cardColor,
                        digitColor = digitColor,
                        hingeColor = appearance.backgroundPrimary,
                        topRightText = display.topRightText,
                        bottomRightText = display.bottomRightText,
                        cornerTextColor = digitColor.copy(alpha = 0.85f),
                        accentColor = appearance.accentColor,
                        isFinished = isFinished,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(spacing),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    FlipCard(
                        value = display.leftDigits,
                        cardColor = cardColor,
                        digitColor = digitColor,
                        hingeColor = appearance.backgroundPrimary,
                        topLeftText = display.topLeftText,
                        topRightText = display.topRightText,
                        bottomLeftText = display.bottomLeftText,
                        cornerTextColor = digitColor.copy(alpha = 0.85f),
                        accentColor = appearance.accentColor,
                        isFinished = isFinished,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                    FlipCard(
                        value = display.rightDigits,
                        cardColor = cardColor,
                        digitColor = digitColor,
                        hingeColor = appearance.backgroundPrimary,
                        bottomRightText = display.bottomRightText,
                        cornerTextColor = digitColor.copy(alpha = 0.85f),
                        accentColor = appearance.accentColor,
                        isFinished = isFinished,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                }
            }

            if (progress != null) {
                val animatedProgress by animateFloatAsState(
                    targetValue = progress,
                    animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
                    label = "timerProgress"
                )
                Box(
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(digitColor.copy(alpha = 0.14f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress)
                            .fillMaxHeight()
                            .background(appearance.accentColor)
                    )
                }
            }
        }
    }
}

@Composable
fun FlipCard(
    value: String,
    cardColor: Color,
    digitColor: Color,
    hingeColor: Color,
    cornerTextColor: Color,
    accentColor: Color,
    isFinished: Boolean,
    modifier: Modifier = Modifier,
    topLeftText: String = "",
    topRightText: String = "",
    bottomLeftText: String = "",
    bottomRightText: String = "",
    cornerRadius: Dp = 22.dp
) {
    var previousValue by remember { mutableStateOf(value) }
    var targetValue by remember { mutableStateOf(value) }
    val flipAnim = remember { Animatable(1f) }

    LaunchedEffect(value) {
        if (value != targetValue) {
            previousValue = targetValue
            targetValue = value
            flipAnim.snapTo(0f)
            flipAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 460, easing = FastOutSlowInEasing)
            )
            previousValue = targetValue
        }
    }

    val progress = flipAnim.value
    val cardShape = RoundedCornerShape(cornerRadius)
    val borderColor = if (isFinished) {
        accentColor.copy(alpha = 0.8f)
    } else {
        digitColor.copy(alpha = 0.08f)
    }

    BoxWithConstraints(
        modifier = modifier
            .clip(cardShape)
            .border(1.dp, borderColor, cardShape)
    ) {
        val density = LocalDensity.current
        val minDimPx = with(density) { min(maxWidth.toPx(), maxHeight.toPx()) }
        val digitSp = with(density) { (minDimPx * 0.62f).toSp() }
        val cornerSp = with(density) { (minDimPx * 0.065f).coerceIn(12.dp.toPx(), 20.dp.toPx()).toSp() }
        val cornerPadding = (min(maxWidth.value, maxHeight.value) * 0.06f).coerceIn(12f, 22f).dp

        val digitStyle = TextStyle(
            fontSize = digitSp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.SansSerif,
            fontFeatureSettings = "tnum",
            textAlign = TextAlign.Center,
            letterSpacing = (-2).sp
        )

        // 1. Static top half shows the target value
        FlipHalfPanel(
            text = targetValue,
            cardColor = cardColor,
            digitColor = digitColor,
            textStyle = digitStyle,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    clip = true
                    shape = TopHalfShape
                }
        )

        // 2. Static bottom half shows the previous value until the bottom flap covers it
        FlipHalfPanel(
            text = previousValue,
            cardColor = cardColor,
            digitColor = digitColor,
            textStyle = digitStyle,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    clip = true
                    shape = BottomHalfShape
                }
        )

        // 3. Animated top flap (0f -> 0.5f) folding down from 0 deg to -90 deg
        if (progress < 0.5f) {
            val phase = (progress / 0.5f).coerceIn(0f, 1f)
            FlipHalfPanel(
                text = previousValue,
                cardColor = cardColor,
                digitColor = digitColor,
                textStyle = digitStyle,
                shadeAlpha = phase * 0.25f,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        clip = true
                        shape = TopHalfShape
                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                        rotationX = -90f * phase
                        cameraDistance = 14f * density.density
                    }
            )
        }

        // 4. Animated bottom flap (0.5f -> 1f) unfolding from 90 deg to 0 deg
        if (progress >= 0.5f && progress < 1f) {
            val phase = ((progress - 0.5f) / 0.5f).coerceIn(0f, 1f)
            FlipHalfPanel(
                text = targetValue,
                cardColor = cardColor,
                digitColor = digitColor,
                textStyle = digitStyle,
                shadeAlpha = (1f - phase) * 0.22f,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        clip = true
                        shape = BottomHalfShape
                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                        rotationX = 90f * (1f - phase)
                        cameraDistance = 14f * density.density
                    }
            )
        }

        // Classic center split hinge crease
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .height(2.5.dp)
                .background(hingeColor.copy(alpha = 0.85f))
        )

        // Corner metadata labels matching the desk flip-clock photo
        if (topLeftText.isNotEmpty()) {
            Text(
                text = topLeftText,
                color = cornerTextColor,
                fontSize = cornerSp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = cornerPadding, top = cornerPadding * 0.75f)
            )
        }
        if (topRightText.isNotEmpty()) {
            Text(
                text = topRightText,
                color = cornerTextColor,
                fontSize = cornerSp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = cornerPadding, top = cornerPadding * 0.75f)
            )
        }
        if (bottomLeftText.isNotEmpty()) {
            Text(
                text = bottomLeftText,
                color = cornerTextColor,
                fontSize = cornerSp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = cornerPadding, bottom = cornerPadding * 0.75f)
            )
        }
        if (bottomRightText.isNotEmpty()) {
            Text(
                text = bottomRightText,
                color = cornerTextColor,
                fontSize = cornerSp,
                fontWeight = FontWeight.Bold,
                style = TextStyle(fontFeatureSettings = "tnum"),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = cornerPadding, bottom = cornerPadding * 0.75f)
            )
        }
    }
}

@Composable
private fun FlipHalfPanel(
    text: String,
    cardColor: Color,
    digitColor: Color,
    textStyle: TextStyle,
    modifier: Modifier = Modifier,
    shadeAlpha: Float = 0f
) {
    Box(
        modifier = modifier.background(cardColor),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = digitColor,
            style = textStyle,
            maxLines = 1,
            softWrap = false
        )
        if (shadeAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = shadeAlpha))
            )
        }
    }
}
