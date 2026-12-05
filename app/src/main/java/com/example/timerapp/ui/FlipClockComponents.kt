package com.example.timerapp.ui

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.timerapp.R
import com.example.timerapp.model.AppearanceSettings
import com.example.timerapp.model.BackgroundStyleType
import com.example.timerapp.model.ClockVisualStyle
import com.example.timerapp.model.DefaultPresets
import com.example.timerapp.model.FlipClockDisplay
import com.example.timerapp.ui.theme.JetBrainsMonoFontFamily
import com.example.timerapp.ui.theme.toFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private val TopHalfShape = GenericShape { size, _ ->
    addRect(Rect(0f, 0f, size.width, size.height * 0.5f))
}

private val BottomHalfShape = GenericShape { size, _ ->
    addRect(Rect(0f, size.height * 0.5f, size.width, size.height))
}

private val FlipEasing = CubicBezierEasing(0.36f, 0.04f, 0.20f, 1.0f)
private val AirDropEasing = CubicBezierEasing(0.14f, 0.88f, 0.28f, 1.0f)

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
    val accent by animateColorAsState(
        targetValue = appearance.accentColor,
        animationSpec = tween(500),
        label = "bgAccent"
    )

    val bitmap by produceState<ImageBitmap?>(initialValue = null, appearance.customImagePath) {
        value = withContext(Dispatchers.IO) {
            val path = appearance.customImagePath ?: return@withContext null
            decodeDownsampledBitmap(path, maxEdgePx = 1280)?.asImageBitmap()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        when {
            appearance.styleType == BackgroundStyleType.WALLPAPER -> {
                val wp = DefaultPresets.minimalistWallpapers.firstOrNull { it.id == appearance.wallpaperId }
                    ?: DefaultPresets.minimalistWallpapers.first()
                Image(
                    painter = painterResource(id = wallpaperDrawableId(wp.drawableName)),
                    contentDescription = wp.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = appearance.imageDimAlpha))
                )
            }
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
                val shift = if (appearance.animateBackground) {
                    val infiniteTransition = rememberInfiniteTransition(label = "bgOrbit")
                    val animatedShift by infiniteTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = (2.0 * Math.PI).toFloat(),
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 16000, easing = LinearEasing),
                            repeatMode = RepeatMode.Restart
                        ),
                        label = "gradientOrbit"
                    )
                    animatedShift
                } else {
                    0.7f
                }

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val dx = cos(shift) * 0.25f
                    val dy = sin(shift) * 0.2f
                    val start = Offset(size.width * (0.25f + dx), size.height * (0.1f + dy))
                    val end = Offset(size.width * (0.75f - dx), size.height * (0.9f - dy))
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(primary, secondary, primary.copy(alpha = 0.96f)),
                            start = start,
                            end = end
                        )
                    )
                    if (appearance.ambientOrbsEnabled && appearance.animateBackground) {
                        val orb1Center = Offset(
                            x = size.width * (0.3f + 0.18f * cos(shift)),
                            y = size.height * (0.35f + 0.14f * sin(shift))
                        )
                        val orb2Center = Offset(
                            x = size.width * (0.72f - 0.16f * sin(shift)),
                            y = size.height * (0.68f - 0.14f * cos(shift))
                        )
                        val radius = size.maxDimension * 0.48f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(accent.copy(alpha = 0.16f), Color.Transparent),
                                center = orb1Center,
                                radius = radius
                            ),
                            center = orb1Center,
                            radius = radius
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(secondary.copy(alpha = 0.35f), Color.Transparent),
                                center = orb2Center,
                                radius = radius
                            ),
                            center = orb2Center,
                            radius = radius
                        )
                    }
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
            val finishTransition = rememberInfiniteTransition(label = "finishPulse")
            val finishPulse by finishTransition.animateFloat(
                initialValue = 0f,
                targetValue = 0.26f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "finishAlpha"
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(accent.copy(alpha = finishPulse))
            )
        }
    }
}

private fun decodeDownsampledBitmap(path: String, maxEdgePx: Int): android.graphics.Bitmap? =
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val maxSide = max(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (maxSide / sample > maxEdgePx) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeFile(path, opts)
    }.getOrNull()

@Composable
fun wallpaperDrawableId(drawableName: String): Int = when (drawableName) {
    "wall_terracotta_arch" -> R.drawable.wall_terracotta_arch
    "wall_midnight_horizon" -> R.drawable.wall_midnight_horizon
    "wall_moss_waves" -> R.drawable.wall_moss_waves
    "wall_solar_eclipse" -> R.drawable.wall_solar_eclipse
    "wall_monolith_mono" -> R.drawable.wall_monolith_mono
    else -> R.drawable.wall_terracotta_arch
}

@Composable
fun FlipClockBoard(
    display: FlipClockDisplay,
    appearance: AppearanceSettings,
    progress: Float?,
    isFinished: Boolean,
    isFastTicking: Boolean,
    onDigitFlip: () -> Unit,
    modifier: Modifier = Modifier,
    onLeftCardTap: (() -> Unit)? = null,
    onRightCardTap: (() -> Unit)? = null,
    onRightCardLongPress: (() -> Unit)? = null,
    leftBottomCenterHint: String = "",
    rightBottomCenterHint: String = "",
    rightBottomHintExtraInset: Dp = 0.dp,
    showLabels: Boolean = true
) {
    val cardColor by animateColorAsState(
        targetValue = appearance.cardColor.copy(alpha = appearance.cardOpacity),
        animationSpec = tween(350),
        label = "cardColor"
    )
    val digitColor by animateColorAsState(
        targetValue = appearance.digitColor,
        animationSpec = tween(350),
        label = "digitColor"
    )
    val accentColor by animateColorAsState(
        targetValue = appearance.accentColor,
        animationSpec = tween(350),
        label = "accentColor"
    )

    // Lightweight periodic OLED shift (zero continuous 60/120fps layout churn)
    var shiftStep by remember { mutableIntStateOf(0) }
    LaunchedEffect(appearance.oledPixelShift) {
        if (!appearance.oledPixelShift) {
            shiftStep = 0
            return@LaunchedEffect
        }
        while (isActive) {
            delay(45_000L)
            shiftStep = (shiftStep + 1) % 4
        }
    }
    val density = LocalDensity.current
    val shiftTarget = if (appearance.oledPixelShift) {
        val px = with(density) { 2.dp.roundToPx() }
        when (shiftStep) {
            1 -> IntOffset(px, 0)
            2 -> IntOffset(px, px)
            3 -> IntOffset(0, px)
            else -> IntOffset.Zero
        }
    } else {
        IntOffset.Zero
    }
    val shiftOffset by animateIntOffsetAsState(
        targetValue = shiftTarget,
        animationSpec = tween(800, easing = FastOutSlowInEasing),
        label = "oledStepShift"
    )

    val leftFlipMs = 360
    val rightFlipMs = if (isFastTicking) 250 else 360
    val resolvedFontFamily = appearance.fontStyle.toFontFamily()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .offset { shiftOffset }
    ) {
        val isLandscape = maxWidth >= maxHeight
        val spacing = if (isLandscape) 18.dp else 14.dp

        if (isLandscape) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlipCard(
                    value = display.leftDigits,
                    cardColor = cardColor,
                    digitColor = digitColor,
                    hingeColor = appearance.backgroundPrimary,
                    fontFamily = resolvedFontFamily,
                    visualStyle = appearance.visualStyle,
                    showFlipCrease = appearance.showFlipCrease,
                    flipDurationMs = leftFlipMs,
                    topLeftText = display.topLeftText,
                    topRightText = "",
                    bottomLeftText = display.bottomLeftText,
                    bottomCenterHint = leftBottomCenterHint,
                    cornerTextColor = digitColor.copy(alpha = 0.85f),
                    accentColor = accentColor,
                    isFinished = isFinished,
                    onFlipStarted = onDigitFlip,
                    onTapCard = onLeftCardTap,
                    showLabels = showLabels,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                FlipCard(
                    value = display.rightDigits,
                    cardColor = cardColor,
                    digitColor = digitColor,
                    hingeColor = appearance.backgroundPrimary,
                    fontFamily = resolvedFontFamily,
                    visualStyle = appearance.visualStyle,
                    showFlipCrease = appearance.showFlipCrease,
                    flipDurationMs = rightFlipMs,
                    topRightText = display.topRightText,
                    bottomRightText = display.bottomRightText,
                    bottomCenterHint = rightBottomCenterHint,
                    animateBottomRight = !isFastTicking,
                    cornerTextColor = digitColor.copy(alpha = 0.85f),
                    accentColor = accentColor,
                    ringProgress = progress,
                    isFinished = isFinished,
                    onFlipStarted = onDigitFlip,
                    onTapCard = onRightCardTap,
                    onLongPressCard = onRightCardLongPress,
                    bottomHintExtraInset = rightBottomHintExtraInset,
                    showLabels = showLabels,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(spacing),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                FlipCard(
                    value = display.leftDigits,
                    cardColor = cardColor,
                    digitColor = digitColor,
                    hingeColor = appearance.backgroundPrimary,
                    fontFamily = resolvedFontFamily,
                    visualStyle = appearance.visualStyle,
                    showFlipCrease = appearance.showFlipCrease,
                    flipDurationMs = leftFlipMs,
                    topLeftText = display.topLeftText,
                    topRightText = display.topRightText,
                    bottomLeftText = display.bottomLeftText,
                    bottomCenterHint = leftBottomCenterHint,
                    cornerTextColor = digitColor.copy(alpha = 0.85f),
                    accentColor = accentColor,
                    isFinished = isFinished,
                    onFlipStarted = onDigitFlip,
                    onTapCard = onLeftCardTap,
                    showLabels = showLabels,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
                FlipCard(
                    value = display.rightDigits,
                    cardColor = cardColor,
                    digitColor = digitColor,
                    hingeColor = appearance.backgroundPrimary,
                    fontFamily = resolvedFontFamily,
                    visualStyle = appearance.visualStyle,
                    showFlipCrease = appearance.showFlipCrease,
                    flipDurationMs = rightFlipMs,
                    bottomRightText = display.bottomRightText,
                    bottomCenterHint = rightBottomCenterHint,
                    animateBottomRight = !isFastTicking,
                    cornerTextColor = digitColor.copy(alpha = 0.85f),
                    accentColor = accentColor,
                    ringProgress = progress,
                    isFinished = isFinished,
                    onFlipStarted = onDigitFlip,
                    onTapCard = onRightCardTap,
                    onLongPressCard = onRightCardLongPress,
                    bottomHintExtraInset = rightBottomHintExtraInset,
                    showLabels = showLabels,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FlipCard(
    value: String,
    cardColor: Color,
    digitColor: Color,
    hingeColor: Color,
    fontFamily: FontFamily,
    showFlipCrease: Boolean,
    flipDurationMs: Int,
    cornerTextColor: Color,
    accentColor: Color,
    isFinished: Boolean,
    onFlipStarted: () -> Unit,
    modifier: Modifier = Modifier,
    visualStyle: ClockVisualStyle = ClockVisualStyle.SPLIT_FLAP,
    topLeftText: String = "",
    topRightText: String = "",
    bottomLeftText: String = "",
    bottomRightText: String = "",
    bottomCenterHint: String = "",
    animateBottomRight: Boolean = false,
    ringProgress: Float? = null,
    onTapCard: (() -> Unit)? = null,
    onLongPressCard: (() -> Unit)? = null,
    bottomHintExtraInset: Dp = 0.dp,
    showLabels: Boolean = true,
    cornerRadius: Dp = 22.dp
) {
    val scope = rememberCoroutineScope()
    var previousValue by remember { mutableStateOf(value) }
    var targetValue by remember { mutableStateOf(value) }
    val flipAnim = remember { Animatable(1f) }
    val eInkRefresh = remember { Animatable(0f) }

    // Dual-channel Apple AirDrop-style luminous wave + elastic 3D spring physics
    val pulseA = remember { Animatable(0f) }
    val pulseB = remember { Animatable(0f) }
    var useChannelA by remember { mutableStateOf(true) }
    val airDropScale = remember { Animatable(1f) }
    val airDropTilt = remember { Animatable(0f) }
    val holdProgress = remember { Animatable(0f) }

    fun fireAirDropPulse(isLongPressBurst: Boolean = false) {
        val channel = if (useChannelA) pulseA else pulseB
        useChannelA = !useChannelA
        scope.launch {
            channel.snapTo(0.001f)
            channel.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = if (isLongPressBurst) 920 else 820,
                    easing = AirDropEasing
                )
            )
            channel.snapTo(0f)
        }
        scope.launch {
            airDropScale.animateTo(
                targetValue = if (isLongPressBurst) 1.036f else 1.026f,
                animationSpec = tween(115, easing = FastOutSlowInEasing)
            )
            airDropScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.58f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        scope.launch {
            airDropTilt.animateTo(
                targetValue = if (isLongPressBurst) 2.2f else 1.5f,
                animationSpec = tween(120, easing = FastOutSlowInEasing)
            )
            airDropTilt.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.62f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    LaunchedEffect(value) {
        if (value != targetValue) {
            previousValue = targetValue
            targetValue = value
            onFlipStarted()
            if (visualStyle == ClockVisualStyle.E_INK) {
                launch {
                    eInkRefresh.snapTo(0.32f)
                    eInkRefresh.animateTo(0f, tween(140))
                }
            }
            flipAnim.snapTo(0f)
            flipAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = flipDurationMs, easing = FlipEasing)
            )
            previousValue = targetValue
        }
    }

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && (onTapCard != null || onLongPressCard != null)) 0.968f else 1f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "cardSpringScale"
    )
    // Smooth, interruptible charging aura while long-pressing Seconds
    LaunchedEffect(pressed, onLongPressCard != null) {
        if (pressed && onLongPressCard != null) {
            holdProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 480, easing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f))
            )
        } else if (holdProgress.value > 0f) {
            holdProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
            )
        }
    }

    val animatedRing by animateFloatAsState(
        targetValue = ringProgress ?: 0f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "wrappedProgress"
    )
    val labelsAlpha by animateFloatAsState(
        targetValue = if (showLabels) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (showLabels) 220 else 360,
            easing = FastOutSlowInEasing
        ),
        label = "cardLabelsAlpha"
    )

    val effCardColor = when (visualStyle) {
        ClockVisualStyle.SPLIT_FLAP -> cardColor
        ClockVisualStyle.FROSTED_GLASS -> cardColor.copy(alpha = (cardColor.alpha * 0.42f).coerceIn(0.18f, 0.48f))
        ClockVisualStyle.BRUTALIST -> cardColor
        ClockVisualStyle.E_INK -> Color(0xFFF2EFE7)
        ClockVisualStyle.NIXIE_GLOW -> Color(0xFF0A0706)
        ClockVisualStyle.AIRY_MINIMAL -> Color.Transparent
    }
    val effDigitColor = when (visualStyle) {
        ClockVisualStyle.E_INK -> Color(0xFF17171A)
        ClockVisualStyle.NIXIE_GLOW -> Color(0xFFFF8638)
        else -> digitColor
    }
    val effCornerTextColor = when (visualStyle) {
        ClockVisualStyle.E_INK -> Color(0xFF17171A).copy(alpha = 0.78f)
        ClockVisualStyle.NIXIE_GLOW -> Color(0xFFFFA566).copy(alpha = 0.86f)
        else -> cornerTextColor
    }
    val effFontFamily = if (visualStyle == ClockVisualStyle.BRUTALIST) JetBrainsMonoFontFamily else fontFamily
    val effCornerRadius = when (visualStyle) {
        ClockVisualStyle.BRUTALIST -> 4.dp
        ClockVisualStyle.E_INK -> 14.dp
        ClockVisualStyle.FROSTED_GLASS -> 26.dp
        ClockVisualStyle.NIXIE_GLOW -> 28.dp
        else -> cornerRadius
    }
    val effShowCrease = when (visualStyle) {
        ClockVisualStyle.SPLIT_FLAP -> showFlipCrease
        ClockVisualStyle.BRUTALIST -> true
        else -> false
    }
    val digitShadow = remember(visualStyle) {
        when (visualStyle) {
            ClockVisualStyle.NIXIE_GLOW -> Shadow(
                color = Color(0xFFFF550D).copy(alpha = 0.88f),
                blurRadius = 36f
            )
            ClockVisualStyle.AIRY_MINIMAL -> Shadow(
                color = Color.Black.copy(alpha = 0.45f),
                blurRadius = 22f
            )
            else -> null
        }
    }

    val progress = flipAnim.value
    val isTranslucent = effCardColor.alpha < 0.99f
    val showAnimatedFlap = previousValue != targetValue
    val cardShape = RoundedCornerShape(effCornerRadius)

    val borderModifier = when {
        ringProgress != null -> Modifier
        isFinished -> Modifier.border(1.5.dp, accentColor.copy(alpha = 0.9f), cardShape)
        visualStyle == ClockVisualStyle.FROSTED_GLASS -> Modifier.border(
            width = 1.4.dp,
            brush = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.38f), Color.White.copy(alpha = 0.06f))
            ),
            shape = cardShape
        )
        visualStyle == ClockVisualStyle.BRUTALIST -> Modifier.border(
            width = 2.dp,
            color = effDigitColor.copy(alpha = 0.82f),
            shape = cardShape
        )
        visualStyle == ClockVisualStyle.E_INK -> Modifier.border(
            width = 1.2.dp,
            color = Color(0xFF17171A).copy(alpha = 0.24f),
            shape = cardShape
        )
        visualStyle == ClockVisualStyle.NIXIE_GLOW -> Modifier.border(
            width = 1.4.dp,
            brush = Brush.verticalGradient(
                listOf(Color(0xFFFF964F).copy(alpha = 0.42f), Color(0xFF5A2C16).copy(alpha = 0.35f))
            ),
            shape = cardShape
        )
        visualStyle == ClockVisualStyle.AIRY_MINIMAL -> Modifier
        else -> Modifier.border(1.dp, effDigitColor.copy(alpha = 0.09f), cardShape)
    }

    val fullRingPath = remember { Path() }
    val progressRingPath = remember { Path() }
    val pathMeasure = remember { PathMeasure() }

    val clickableMod = if (onTapCard != null || onLongPressCard != null) {
        Modifier.combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = {
                if (onTapCard != null) {
                    fireAirDropPulse(isLongPressBurst = false)
                    onTapCard()
                }
            },
            onLongClick = {
                if (onLongPressCard != null) {
                    scope.launch { holdProgress.snapTo(0f) }
                    fireAirDropPulse(isLongPressBurst = true)
                    onLongPressCard()
                }
            }
        )
    } else {
        Modifier
    }

    val localDensity = LocalDensity.current
    BoxWithConstraints(
        modifier = modifier
            .graphicsLayer {
                val s = pressScale * airDropScale.value
                scaleX = s
                scaleY = s
                rotationX = airDropTilt.value
                cameraDistance = 24f * localDensity.density
            }
            .clip(cardShape)
            .then(borderModifier)
            .then(clickableMod)
    ) {
        val density = LocalDensity.current
        val minDimPx = with(density) { min(maxWidth.toPx(), maxHeight.toPx()) }
        val digitSp = with(density) { (minDimPx * 0.60f).toSp() }
        val cornerSp = with(density) { (minDimPx * 0.065f).coerceIn(12.dp.toPx(), 20.dp.toPx()).toSp() }
        val hintSp = with(density) { (minDimPx * 0.048f).coerceIn(10.dp.toPx(), 13.dp.toPx()).toSp() }
        val cornerPadding = (min(maxWidth.value, maxHeight.value) * 0.06f).coerceIn(12f, 22f).dp

        val digitStyle = remember(digitSp, effFontFamily, digitShadow) {
            TextStyle(
                fontSize = digitSp,
                fontWeight = FontWeight.Black,
                fontFamily = effFontFamily,
                fontFeatureSettings = "tnum",
                textAlign = TextAlign.Center,
                letterSpacing = (-2).sp,
                shadow = digitShadow,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
                lineHeightStyle = LineHeightStyle(
                    alignment = LineHeightStyle.Alignment.Center,
                    trim = LineHeightStyle.Trim.Both
                )
            )
        }

        // Base flip / static digits
        if (!showAnimatedFlap || visualStyle == ClockVisualStyle.AIRY_MINIMAL || visualStyle == ClockVisualStyle.E_INK) {
            FlipHalfPanel(
                text = targetValue,
                cardColor = effCardColor,
                digitColor = effDigitColor,
                textStyle = digitStyle,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val topPhase = (progress / 0.5f).coerceIn(0f, 1f)
            val bottomPhase = ((progress - 0.5f) / 0.5f).coerceIn(0f, 1f)

            FlipHalfPanel(
                text = targetValue,
                cardColor = effCardColor,
                digitColor = effDigitColor,
                textStyle = digitStyle,
                textAlpha = if (isTranslucent) topPhase else 1f,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        clip = true
                        shape = TopHalfShape
                    }
            )

            FlipHalfPanel(
                text = previousValue,
                cardColor = effCardColor,
                digitColor = effDigitColor,
                textStyle = digitStyle,
                textAlpha = if (isTranslucent) (1f - bottomPhase) else 1f,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        clip = true
                        shape = BottomHalfShape
                    }
            )

            if (progress < 0.5f) {
                FlipHalfPanel(
                    text = previousValue,
                    cardColor = effCardColor,
                    digitColor = effDigitColor,
                    textStyle = digitStyle,
                    textAlpha = if (isTranslucent) (1f - topPhase) else 1f,
                    shadeAlpha = topPhase * 0.28f,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            clip = true
                            shape = TopHalfShape
                            transformOrigin = TransformOrigin(0.5f, 0.5f)
                            rotationX = -90f * topPhase
                            cameraDistance = 24f * density.density
                        }
                )
            }

            if (progress >= 0.5f) {
                FlipHalfPanel(
                    text = targetValue,
                    cardColor = effCardColor,
                    digitColor = effDigitColor,
                    textStyle = digitStyle,
                    textAlpha = if (isTranslucent) bottomPhase else 1f,
                    shadeAlpha = (1f - bottomPhase) * 0.24f,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            clip = true
                            shape = BottomHalfShape
                            transformOrigin = TransformOrigin(0.5f, 0.5f)
                            rotationX = 90f * (1f - bottomPhase)
                            cameraDistance = 24f * density.density
                        }
                )
            }
        }

        // Studio style decorative overlays
        when (visualStyle) {
            ClockVisualStyle.SPLIT_FLAP -> {
                // Subtle top/bottom dual-flap lighting split
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.5f)
                        .align(Alignment.TopCenter)
                        .background(Color.White.copy(alpha = 0.025f))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.5f)
                        .align(Alignment.BottomCenter)
                        .background(Color.Black.copy(alpha = 0.06f))
                )
                if (effShowCrease) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 4.dp)
                            .size(width = 4.dp, height = 14.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(effDigitColor.copy(alpha = 0.16f))
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 4.dp)
                            .size(width = 4.dp, height = 14.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(effDigitColor.copy(alpha = 0.16f))
                    )
                }
            }
            ClockVisualStyle.FROSTED_GLASS -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.14f),
                                Color.Transparent,
                                Color.White.copy(alpha = 0.04f)
                            ),
                            start = Offset.Zero,
                            end = Offset(size.width, size.height)
                        )
                    )
                }
            }
            ClockVisualStyle.BRUTALIST -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val m = 12.dp.toPx()
                    val t = 8.dp.toPx()
                    val c = effDigitColor.copy(alpha = 0.45f)
                    val s = 1.5.dp.toPx()
                    // Corner index crosshairs
                    drawLine(c, Offset(m, m), Offset(m + t, m), s)
                    drawLine(c, Offset(m, m), Offset(m, m + t), s)
                    drawLine(c, Offset(size.width - m, m), Offset(size.width - m - t, m), s)
                    drawLine(c, Offset(size.width - m, m), Offset(size.width - m, m + t), s)
                    drawLine(c, Offset(m, size.height - m), Offset(m + t, size.height - m), s)
                    drawLine(c, Offset(m, size.height - m), Offset(m, size.height - m - t), s)
                    drawLine(c, Offset(size.width - m, size.height - m), Offset(size.width - m - t, size.height - m), s)
                    drawLine(c, Offset(size.width - m, size.height - m), Offset(size.width - m, size.height - m - t), s)
                }
            }
            ClockVisualStyle.E_INK -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp)
                        .border(0.75.dp, Color(0xFF17171A).copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                )
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val refreshAlpha = eInkRefresh.value
                    if (refreshAlpha > 0.01f) {
                        drawRect(Color(0xFF17171A).copy(alpha = refreshAlpha))
                    }
                }
            }
            ClockVisualStyle.NIXIE_GLOW -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Warm cathode core glow
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFFF6E1A).copy(alpha = 0.20f),
                                Color(0xFF3A1204).copy(alpha = 0.08f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.5f),
                            radius = size.maxDimension * 0.56f
                        )
                    )
                    // Subtle wire-mesh anode grid
                    val step = 14.dp.toPx()
                    val meshColor = Color(0xFFFF8638).copy(alpha = 0.045f)
                    var x = step
                    while (x < size.width) {
                        drawLine(meshColor, Offset(x, 0f), Offset(x, size.height), 0.7f)
                        x += step
                    }
                    var y = step
                    while (y < size.height) {
                        drawLine(meshColor, Offset(0f, y), Offset(size.width, y), 0.7f)
                        y += step
                    }
                    // Glass tube specular reflection on left edge
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.White.copy(alpha = 0.09f), Color.Transparent),
                            startX = size.width * 0.05f,
                            endX = size.width * 0.16f
                        )
                    )
                }
            }
            ClockVisualStyle.AIRY_MINIMAL -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.24f), Color.Transparent),
                            center = Offset(size.width * 0.5f, size.height * 0.5f),
                            radius = size.minDimension * 0.55f
                        )
                    )
                }
            }
        }

        if (effShowCrease) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .height(if (visualStyle == ClockVisualStyle.BRUTALIST) 1.5.dp else 2.5.dp)
                    .background(
                        if (visualStyle == ClockVisualStyle.BRUTALIST) effDigitColor.copy(alpha = 0.26f)
                        else hingeColor.copy(alpha = 0.85f)
                    )
            )
        }

        // Apple AirDrop-style feathered luminous waves, glass shimmer, and charging hold aura
        // All Animatable reads stay inside Canvas draw phase to prevent per-frame recompositions.
        Canvas(modifier = Modifier.fillMaxSize()) {
            val wA = pulseA.value
            val wB = pulseB.value
            val hold = holdProgress.value
            if (wA <= 0.001f && wB <= 0.001f && hold <= 0.001f) return@Canvas

            val cornerPx = effCornerRadius.toPx()
            if (hold > 0.001f && size.minDimension > 0f) {
                val breath = 0.88f + 0.12f * sin(hold * Math.PI.toFloat() * 2.5f)
                val holdRadius = size.maxDimension * (0.24f + 0.44f * hold)
                val holdCenter = Offset(size.width * 0.5f, size.height * (0.35f - 0.12f * hold))
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to Color.White.copy(alpha = 0.18f * hold * breath),
                        0.38f to accentColor.copy(alpha = 0.28f * hold),
                        0.72f to accentColor.copy(alpha = 0.09f * hold),
                        1.0f to Color.Transparent,
                        center = holdCenter,
                        radius = holdRadius
                    ),
                    center = holdCenter,
                    radius = holdRadius
                )
                // Soft charging rim glow
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color.White.copy(alpha = 0.48f * hold),
                        0.35f to accentColor.copy(alpha = 0.44f * hold),
                        1.0f to accentColor.copy(alpha = 0.14f * hold)
                    ),
                    cornerRadius = CornerRadius(cornerPx, cornerPx),
                    style = Stroke(width = (1.5f + 2.5f * hold).dp.toPx())
                )
            }

            if (wA > 0.001f) {
                drawAirDropWave(
                    wave = wA,
                    accentColor = accentColor,
                    cornerPx = cornerPx
                )
            }
            if (wB > 0.001f) {
                drawAirDropWave(
                    wave = wB,
                    accentColor = accentColor,
                    cornerPx = cornerPx
                )
            }
        }

        // Wrapped progress ring right around the seconds box border!
        if (ringProgress != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokePx = 4.dp.toPx()
                val inset = strokePx / 2f
                val w = size.width
                val h = size.height
                val r = (effCornerRadius.toPx() - inset).coerceIn(4f, min(w, h) / 2f - inset)

                drawRoundRect(
                    color = effDigitColor.copy(alpha = 0.14f),
                    topLeft = Offset(inset, inset),
                    size = Size(w - strokePx, h - strokePx),
                    cornerRadius = CornerRadius(r, r),
                    style = Stroke(width = strokePx)
                )

                if (animatedRing > 0.002f) {
                    val left = inset
                    val top = inset
                    val right = w - inset
                    val bottom = h - inset
                    val cx = w / 2f

                    fullRingPath.reset()
                    fullRingPath.moveTo(cx, top)
                    fullRingPath.lineTo(right - r, top)
                    fullRingPath.arcTo(Rect(right - 2f * r, top, right, top + 2f * r), -90f, 90f, false)
                    fullRingPath.lineTo(right, bottom - r)
                    fullRingPath.arcTo(Rect(right - 2f * r, bottom - 2f * r, right, bottom), 0f, 90f, false)
                    fullRingPath.lineTo(left + r, bottom)
                    fullRingPath.arcTo(Rect(left, bottom - 2f * r, left + 2f * r, bottom), 90f, 90f, false)
                    fullRingPath.lineTo(left, top + r)
                    fullRingPath.arcTo(Rect(left, top, left + 2f * r, top + 2f * r), 180f, 90f, false)
                    fullRingPath.lineTo(cx, top)

                    pathMeasure.setPath(fullRingPath, false)
                    progressRingPath.reset()
                    pathMeasure.getSegment(
                        0f,
                        pathMeasure.length * animatedRing.coerceIn(0f, 1f),
                        progressRingPath,
                        true
                    )
                    drawPath(
                        path = progressRingPath,
                        color = accentColor,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }
            }
        }

        if (topLeftText.isNotEmpty() || topRightText.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .graphicsLayer { alpha = labelsAlpha }
                    .padding(horizontal = cornerPadding, vertical = cornerPadding * 0.72f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (topLeftText.isNotEmpty()) {
                    Text(
                        text = topLeftText,
                        color = effCornerTextColor,
                        fontSize = cornerSp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                if (topRightText.isNotEmpty()) {
                    Text(
                        text = topRightText,
                        color = effCornerTextColor,
                        fontSize = cornerSp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        if (bottomLeftText.isNotEmpty() || bottomCenterHint.isNotEmpty() || bottomRightText.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .graphicsLayer { alpha = labelsAlpha }
                    .padding(
                        start = cornerPadding,
                        end = cornerPadding,
                        top = cornerPadding * 0.72f,
                        bottom = cornerPadding * 0.72f + bottomHintExtraInset
                    ),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (bottomLeftText.isNotEmpty()) {
                    Text(
                        text = bottomLeftText,
                        color = effCornerTextColor,
                        fontSize = cornerSp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (bottomCenterHint.isNotEmpty()) {
                    val hintModifier = if (bottomLeftText.isEmpty() || bottomRightText.isNotEmpty()) {
                        Modifier.weight(1f)
                    } else {
                        Modifier
                    }
                    Text(
                        text = bottomCenterHint,
                        color = effCornerTextColor.copy(alpha = 0.56f),
                        fontSize = hintSp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = bottomLeftText.isEmpty(),
                        overflow = TextOverflow.Ellipsis,
                        textAlign = when {
                            bottomLeftText.isEmpty() && bottomRightText.isEmpty() -> TextAlign.Center
                            bottomRightText.isEmpty() -> TextAlign.End
                            else -> TextAlign.Start
                        },
                        modifier = hintModifier
                    )
                } else if (bottomLeftText.isEmpty()) {
                    Spacer(Modifier.weight(1f))
                }
                if (bottomRightText.isNotEmpty()) {
                    if (animateBottomRight) {
                        AnimatedContent(
                            targetState = bottomRightText,
                            transitionSpec = {
                                (fadeIn(tween(180)) + slideInVertically { it / 3 })
                                    .togetherWith(fadeOut(tween(150)) + slideOutVertically { -it / 3 })
                            },
                            label = "cornerSecAnim"
                        ) { sec ->
                            Text(
                                text = sec,
                                color = effCornerTextColor,
                                fontSize = cornerSp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                    } else {
                        Text(
                            text = bottomRightText,
                            color = effCornerTextColor,
                            fontSize = cornerSp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                }
            }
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
    textAlpha: Float = 1f,
    shadeAlpha: Float = 0f
) {
    Box(
        modifier = modifier.background(cardColor),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = digitColor.copy(alpha = digitColor.alpha * textAlpha),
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

private fun DrawScope.drawAirDropWave(
    wave: Float,
    accentColor: Color,
    cornerPx: Float
) {
    if (size.minDimension <= 0f) return
    val fadeIn = (wave / 0.12f).coerceIn(0f, 1f)
    val fadeOut = (1f - wave).coerceIn(0f, 1f)
    val smoothTail = fadeOut * fadeOut
    val origin = Offset(size.width * 0.5f, size.height * 0.12f)

    // 1. Soft top-edge luminous core bloom
    val coreRadius = size.maxDimension * (0.28f + 0.72f * wave)
    drawCircle(
        brush = Brush.radialGradient(
            0.0f to Color.White.copy(alpha = 0.24f * fadeIn * smoothTail),
            0.32f to accentColor.copy(alpha = 0.32f * fadeIn * smoothTail),
            0.72f to accentColor.copy(alpha = 0.08f * fadeIn * smoothTail),
            1.0f to Color.Transparent,
            center = origin,
            radius = coreRadius
        ),
        center = origin,
        radius = coreRadius
    )

    // 2. Primary feathered caustic waveband (zero hard strokes)
    val bandRadius = size.maxDimension * (0.22f + 1.05f * wave)
    drawCircle(
        brush = Brush.radialGradient(
            0.0f to Color.Transparent,
            0.44f to Color.Transparent,
            0.58f to accentColor.copy(alpha = 0.28f * fadeIn * fadeOut),
            0.68f to Color.White.copy(alpha = 0.32f * fadeIn * fadeOut),
            0.78f to accentColor.copy(alpha = 0.18f * fadeIn * fadeOut),
            0.94f to Color.Transparent,
            1.0f to Color.Transparent,
            center = origin,
            radius = bandRadius
        ),
        center = origin,
        radius = bandRadius
    )

    // 3. Secondary trailing whisper wave
    if (wave > 0.14f) {
        val w2 = ((wave - 0.14f) / 0.86f).coerceIn(0f, 1f)
        val fade2 = ((w2 / 0.18f).coerceIn(0f, 1f)) * (1f - w2)
        val r2 = size.maxDimension * (0.18f + 0.88f * w2)
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to Color.Transparent,
                0.50f to Color.Transparent,
                0.65f to accentColor.copy(alpha = 0.22f * fade2),
                0.74f to Color.White.copy(alpha = 0.18f * fade2),
                0.88f to Color.Transparent,
                1.0f to Color.Transparent,
                center = origin,
                radius = r2
            ),
            center = origin,
            radius = r2
        )
    }

    // 4. Travelling diagonal glass refraction sheen
    val sweepY = size.height * (-0.35f + 1.70f * wave)
    val bandHalf = size.height * 0.24f
    drawRect(
        brush = Brush.linearGradient(
            0.0f to Color.Transparent,
            0.5f to Color.White.copy(alpha = 0.12f * fadeIn * fadeOut),
            1.0f to Color.Transparent,
            start = Offset(0f, sweepY - bandHalf),
            end = Offset(size.width * 0.35f, sweepY + bandHalf)
        )
    )

    // 5. Luminous perimeter rim sweep
    val rimSweepY = size.height * (-0.20f + 1.40f * wave)
    val rimSpan = size.height * 0.34f
    drawRoundRect(
        brush = Brush.verticalGradient(
            0.0f to Color.Transparent,
            0.42f to accentColor.copy(alpha = 0.45f * fadeIn * fadeOut),
            0.55f to Color.White.copy(alpha = 0.55f * fadeIn * fadeOut),
            0.70f to accentColor.copy(alpha = 0.35f * fadeIn * fadeOut),
            1.0f to Color.Transparent,
            startY = rimSweepY - rimSpan,
            endY = rimSweepY + rimSpan
        ),
        cornerRadius = CornerRadius(cornerPx, cornerPx),
        style = Stroke(width = 2.2.dp.toPx())
    )
}
