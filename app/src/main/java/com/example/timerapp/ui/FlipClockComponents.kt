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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private val TopHalfShape = GenericShape { size, _ ->
    addRect(Rect(0f, 0f, size.width, size.height * 0.5f))
}

private val BottomHalfShape = GenericShape { size, _ ->
    addRect(Rect(0f, size.height * 0.5f, size.width, size.height))
}

private val FlipEasing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)

@Composable
fun AnimatedBackgroundLayer(
    appearance: AppearanceSettings,
    isFinished: Boolean,
    modifier: Modifier = Modifier
) {
    val primary by animateColorAsState(
        targetValue = appearance.backgroundPrimary,
        animationSpec = tween(550),
        label = "bgPrimary"
    )
    val secondary by animateColorAsState(
        targetValue = appearance.backgroundSecondary,
        animationSpec = tween(550),
        label = "bgSecondary"
    )
    val accent by animateColorAsState(
        targetValue = appearance.accentColor,
        animationSpec = tween(550),
        label = "bgAccent"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "bgPulse")
    val shift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "gradientOrbit"
    )

    val finishPulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 0.28f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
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
            appearance.styleType == BackgroundStyleType.WALLPAPER -> {
                val wp = DefaultPresets.minimalistWallpapers.firstOrNull { it.id == appearance.wallpaperId }
                    ?: DefaultPresets.minimalistWallpapers.first()
                val resId = wallpaperDrawableId(wp.drawableName)
                Image(
                    painter = painterResource(id = resId),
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
                val angle = if (appearance.animateBackground) shift else 0.7f
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val dx = cos(angle) * 0.25f
                    val dy = sin(angle) * 0.2f
                    val start = Offset(
                        x = size.width * (0.25f + dx),
                        y = size.height * (0.1f + dy)
                    )
                    val end = Offset(
                        x = size.width * (0.75f - dx),
                        y = size.height * (0.9f - dy)
                    )
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(primary, secondary, primary.copy(alpha = 0.96f)),
                            start = start,
                            end = end
                        )
                    )
                    if (appearance.ambientOrbsEnabled && appearance.animateBackground) {
                        val orb1Center = Offset(
                            x = size.width * (0.3f + 0.18f * cos(angle)),
                            y = size.height * (0.35f + 0.14f * sin(angle))
                        )
                        val orb2Center = Offset(
                            x = size.width * (0.72f - 0.16f * sin(angle)),
                            y = size.height * (0.68f - 0.14f * cos(angle))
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
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(accent.copy(alpha = finishPulse))
            )
        }
    }
}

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
    rightBottomCenterHint: String = ""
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
    val accentColor by animateColorAsState(
        targetValue = appearance.accentColor,
        animationSpec = tween(400),
        label = "accentColor"
    )

    val shiftTransition = rememberInfiniteTransition(label = "oledShift")
    val shiftPhase by shiftTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 60000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "oledPhase"
    )
    val density = LocalDensity.current
    val shiftOffset = if (appearance.oledPixelShift) {
        val maxShiftPx = with(density) { 2.dp.toPx() }
        IntOffset(
            x = (cos(shiftPhase) * maxShiftPx).roundToInt(),
            y = (sin(shiftPhase) * maxShiftPx).roundToInt()
        )
    } else {
        IntOffset.Zero
    }

    val leftFlipMs = 380
    val rightFlipMs = if (isFastTicking) 260 else 380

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
                    fontFamily = appearance.fontStyle.fontFamily,
                    visualStyle = appearance.visualStyle,
                    showFlipCrease = appearance.showFlipCrease,
                    flipDurationMs = leftFlipMs,
                    topLeftText = display.topLeftText,
                    topRightText = if (isLandscape) "" else display.topRightText,
                    bottomLeftText = display.bottomLeftText,
                    bottomCenterHint = leftBottomCenterHint,
                    cornerTextColor = digitColor.copy(alpha = 0.85f),
                    accentColor = accentColor,
                    isFinished = isFinished,
                    onFlipStarted = onDigitFlip,
                    onTapCard = onLeftCardTap,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                FlipCard(
                    value = display.rightDigits,
                    cardColor = cardColor,
                    digitColor = digitColor,
                    hingeColor = appearance.backgroundPrimary,
                    fontFamily = appearance.fontStyle.fontFamily,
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
                    fontFamily = appearance.fontStyle.fontFamily,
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
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
                FlipCard(
                    value = display.rightDigits,
                    cardColor = cardColor,
                    digitColor = digitColor,
                    hingeColor = appearance.backgroundPrimary,
                    fontFamily = appearance.fontStyle.fontFamily,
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
    cornerRadius: Dp = 22.dp
) {
    var previousValue by remember { mutableStateOf(value) }
    var targetValue by remember { mutableStateOf(value) }
    val flipAnim = remember { Animatable(1f) }

    LaunchedEffect(value) {
        if (value != targetValue) {
            previousValue = targetValue
            targetValue = value
            onFlipStarted()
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
        targetValue = if (pressed && (onTapCard != null || onLongPressCard != null)) 0.955f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "cardSpringScale"
    )

    val animatedRing by animateFloatAsState(
        targetValue = ringProgress ?: 0f,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "wrappedProgress"
    )

    val effCardColor = when (visualStyle) {
        ClockVisualStyle.SPLIT_FLAP -> cardColor
        ClockVisualStyle.FROSTED_GLASS -> cardColor.copy(alpha = (cardColor.alpha * 0.44f).coerceIn(0.20f, 0.52f))
        ClockVisualStyle.BRUTALIST -> cardColor
        ClockVisualStyle.E_INK -> Color(0xFFF3F0E8)
        ClockVisualStyle.NIXIE_GLOW -> Color(0xFF0C0908)
        ClockVisualStyle.AIRY_MINIMAL -> Color.Transparent
    }
    val effDigitColor = when (visualStyle) {
        ClockVisualStyle.E_INK -> Color(0xFF18181B)
        ClockVisualStyle.NIXIE_GLOW -> Color(0xFFFF8638)
        else -> digitColor
    }
    val effCornerTextColor = when (visualStyle) {
        ClockVisualStyle.E_INK -> Color(0xFF18181B).copy(alpha = 0.78f)
        ClockVisualStyle.NIXIE_GLOW -> Color(0xFFFFA05C).copy(alpha = 0.85f)
        else -> cornerTextColor
    }
    val effFontFamily = if (visualStyle == ClockVisualStyle.BRUTALIST) FontFamily.Monospace else fontFamily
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
    val digitShadow = when (visualStyle) {
        ClockVisualStyle.NIXIE_GLOW -> Shadow(
            color = Color(0xFFFF5E14).copy(alpha = 0.78f),
            blurRadius = 30f
        )
        ClockVisualStyle.AIRY_MINIMAL -> Shadow(
            color = Color.Black.copy(alpha = 0.42f),
            blurRadius = 18f
        )
        else -> null
    }

    val progress = flipAnim.value
    val isTranslucent = effCardColor.alpha < 0.99f
    val showAnimatedFlap = previousValue != targetValue
    val cardShape = RoundedCornerShape(effCornerRadius)

    val borderModifier = when {
        ringProgress != null -> Modifier
        isFinished -> Modifier.border(1.5.dp, accentColor.copy(alpha = 0.9f), cardShape)
        visualStyle == ClockVisualStyle.FROSTED_GLASS -> Modifier.border(
            width = 1.2.dp,
            brush = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.34f), Color.White.copy(alpha = 0.06f))
            ),
            shape = cardShape
        )
        visualStyle == ClockVisualStyle.BRUTALIST -> Modifier.border(
            width = 2.dp,
            color = effDigitColor.copy(alpha = 0.78f),
            shape = cardShape
        )
        visualStyle == ClockVisualStyle.E_INK -> Modifier.border(
            width = 1.2.dp,
            color = Color(0xFF18181B).copy(alpha = 0.22f),
            shape = cardShape
        )
        visualStyle == ClockVisualStyle.NIXIE_GLOW -> Modifier.border(
            width = 1.2.dp,
            color = Color(0xFFFF8638).copy(alpha = 0.30f),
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
            onClick = { onTapCard?.invoke() },
            onLongClick = { onLongPressCard?.invoke() }
        )
    } else {
        Modifier
    }

    BoxWithConstraints(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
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

        val digitStyle = TextStyle(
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

        if (visualStyle == ClockVisualStyle.NIXIE_GLOW) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0xFFFF6A1A).copy(alpha = 0.14f), Color.Transparent)
                        )
                    )
            )
        } else if (visualStyle == ClockVisualStyle.FROSTED_GLASS) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = 0.08f), Color.Transparent)
                        )
                    )
            )
        }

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
                            cameraDistance = 16f * density.density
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
                            cameraDistance = 16f * density.density
                        }
                )
            }
        }

        if (effShowCrease) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .height(if (visualStyle == ClockVisualStyle.BRUTALIST) 1.5.dp else 2.5.dp)
                    .background(
                        if (visualStyle == ClockVisualStyle.BRUTALIST) effDigitColor.copy(alpha = 0.24f)
                        else hingeColor.copy(alpha = 0.85f)
                    )
            )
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
                    androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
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
                    .padding(horizontal = cornerPadding, vertical = cornerPadding * 0.72f),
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
                        modifier = if (bottomCenterHint.isEmpty()) Modifier.weight(1f) else Modifier
                    )
                }
                if (bottomCenterHint.isNotEmpty()) {
                    Text(
                        text = bottomCenterHint,
                        color = effCornerTextColor.copy(alpha = 0.56f),
                        fontSize = hintSp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = if (bottomLeftText.isEmpty() && bottomRightText.isEmpty()) TextAlign.Center else TextAlign.Start,
                        modifier = Modifier.weight(1f)
                    )
                } else if (bottomLeftText.isEmpty()) {
                    androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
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
