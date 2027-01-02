package com.flaply.focus.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.os.Build
import android.util.LruCache
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flaply.focus.R
import com.flaply.focus.model.AppearanceSettings
import com.flaply.focus.model.BackgroundStyleType
import com.flaply.focus.model.ClockVisualStyle
import com.flaply.focus.model.DefaultPresets
import com.flaply.focus.model.FlipClockDisplay
import com.flaply.focus.model.TimerProgressStyle
import com.flaply.focus.ui.theme.JetBrainsMonoFontFamily
import com.flaply.focus.ui.theme.toFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

// Hardware-accelerated Outline.Rectangle shapes (avoids offscreen path clip masks during 3D rotation).
private val TopHalfShape = object : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rectangle(Rect(0f, 0f, size.width, size.height * 0.5f))
}

private val BottomHalfShape = object : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rectangle(Rect(0f, size.height * 0.5f, size.width, size.height))
}

// C1-continuous harmonic hinge physics: zero velocity kink across 90° (23.3°/frame peak vs 50° spike).
internal val TopFlapGravityEasing = Easing { fraction ->
    val t = fraction.coerceIn(0f, 1f)
    1f - cos(t * (PI * 0.5)).toFloat()
}
internal val BottomFlapDropEasing = Easing { fraction ->
    val t = fraction.coerceIn(0f, 1f)
    sin(t * (PI * 0.5)).toFloat()
}
internal val AirySlideEasing = CubicBezierEasing(0.22f, 0.65f, 0.25f, 1.0f)
internal val AirDropEasing = CubicBezierEasing(0.22f, 0.62f, 0.30f, 1.0f)

private const val SPLIT_FLAP_MIDPOINT = 0.50f

private const val MAX_WALLPAPER_CACHE_BYTES = 4 * 1024 * 1024

private data class CachedWallpaper(val bitmap: ImageBitmap, val byteCount: Int)

private val wallpaperBitmapCache = object : LruCache<Int, CachedWallpaper>(MAX_WALLPAPER_CACHE_BYTES) {
    override fun sizeOf(key: Int, value: CachedWallpaper): Int = value.byteCount
}

fun clearWallpaperBitmapCache() {
    wallpaperBitmapCache.evictAll()
}

@Stable
class ClockBackdropState(
    val appearance: AppearanceSettings,
    val isFinished: Boolean,
    val primaryColor: State<Color>,
    val secondaryColor: State<Color>,
    val accentColor: State<Color>,
    val orbShift: State<Float>,
    val finishPulse: State<Float>,
    val wallpaperResId: Int,
    val wallpaperBitmap: ImageBitmap?,
    val customBitmap: ImageBitmap?,
    val rootSize: IntSize
)

val LocalClockBackdrop = compositionLocalOf<ClockBackdropState?> { null }

@Composable
fun rememberClockBackdropState(
    appearance: AppearanceSettings,
    isFinished: Boolean,
    rootSize: IntSize
): ClockBackdropState {
    val primary = animateColorAsState(
        targetValue = appearance.backgroundPrimary,
        animationSpec = tween(500),
        label = "bgPrimary"
    )
    val secondary = animateColorAsState(
        targetValue = appearance.backgroundSecondary,
        animationSpec = tween(500),
        label = "bgSecondary"
    )
    val accent = animateColorAsState(
        targetValue = appearance.accentColor,
        animationSpec = tween(500),
        label = "bgAccent"
    )

    val orbShift = if (appearance.styleType == BackgroundStyleType.GRADIENT && appearance.animateBackground) {
        val infiniteTransition = rememberInfiniteTransition(label = "bgOrbit")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 16000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "gradientOrbit"
        )
    } else {
        remember { mutableFloatStateOf(0.7f) }
    }

    val finishPulse = if (isFinished) {
        val finishTransition = rememberInfiniteTransition(label = "finishPulse")
        finishTransition.animateFloat(
            initialValue = 0f,
            targetValue = 0.26f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "finishAlpha"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val context = LocalContext.current
    val resolvedWallpaperResId = remember(appearance.styleType, appearance.wallpaperId) {
        if (appearance.styleType == BackgroundStyleType.WALLPAPER) {
            val wp = DefaultPresets.minimalistWallpapers.firstOrNull { it.id == appearance.wallpaperId }
                ?: DefaultPresets.defaultWallpaper
            wallpaperDrawableId(wp.drawableName)
        } else 0
    }

    var wallpaperBitmap by remember {
        mutableStateOf(
            if (resolvedWallpaperResId != 0) wallpaperBitmapCache.get(resolvedWallpaperResId)?.bitmap else null
        )
    }
    LaunchedEffect(resolvedWallpaperResId) {
        if (resolvedWallpaperResId == 0) {
            wallpaperBitmap = null
            return@LaunchedEffect
        }
        val cached = wallpaperBitmapCache.get(resolvedWallpaperResId)?.bitmap
        if (cached != null) {
            wallpaperBitmap = cached
            return@LaunchedEffect
        }
        val decoded = withContext(Dispatchers.IO) {
            decodeWallpaperResourceBitmap(context, resolvedWallpaperResId, maxEdgePx = 1920)
        }
        if (decoded != null) {
            wallpaperBitmapCache.put(resolvedWallpaperResId, decoded)
            wallpaperBitmap = decoded.bitmap
        }
    }

    val bitmap by produceState<ImageBitmap?>(initialValue = null, appearance.customImagePath) {
        value = withContext(Dispatchers.IO) {
            val path = appearance.customImagePath ?: return@withContext null
            decodeDownsampledBitmap(path, maxEdgePx = 1280)?.asImageBitmap()
        }
    }

    return remember(appearance, isFinished, resolvedWallpaperResId, wallpaperBitmap, bitmap, rootSize) {
        ClockBackdropState(
            appearance = appearance,
            isFinished = isFinished,
            primaryColor = primary,
            secondaryColor = secondary,
            accentColor = accent,
            orbShift = orbShift,
            finishPulse = finishPulse,
            wallpaperResId = resolvedWallpaperResId,
            wallpaperBitmap = wallpaperBitmap,
            customBitmap = bitmap,
            rootSize = rootSize
        )
    }
}

@Composable
fun AnimatedBackgroundLayer(
    appearance: AppearanceSettings,
    isFinished: Boolean,
    modifier: Modifier = Modifier
) {
    val backdrop = rememberClockBackdropState(
        appearance = appearance,
        isFinished = isFinished,
        rootSize = IntSize.Zero
    )
    AnimatedBackgroundLayer(backdrop = backdrop, modifier = modifier)
}

@Composable
fun AnimatedBackgroundLayer(
    backdrop: ClockBackdropState,
    modifier: Modifier = Modifier,
    crossfadeWallpaper: Boolean = true
) {
    val appearance = backdrop.appearance
    val bitmap = backdrop.customBitmap

    Box(modifier = modifier.fillMaxSize()) {
        when {
            appearance.styleType == BackgroundStyleType.WALLPAPER -> {
                if (crossfadeWallpaper) {
                    Crossfade(
                        targetState = backdrop.wallpaperBitmap,
                        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
                        label = "wallpaperCrossfade"
                    ) { wpBitmap ->
                        if (wpBitmap != null) {
                            Image(
                                bitmap = wpBitmap,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(backdrop.primaryColor.value)
                            )
                        }
                    }
                } else {
                    val wpBitmap = backdrop.wallpaperBitmap
                    if (wpBitmap != null) {
                        Image(
                            bitmap = wpBitmap,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(backdrop.primaryColor.value)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = appearance.imageDimAlpha))
                )
            }
            appearance.styleType == BackgroundStyleType.CUSTOM_IMAGE && bitmap != null -> {
                Image(
                    bitmap = bitmap,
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
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val primary = backdrop.primaryColor.value
                    val secondary = backdrop.secondaryColor.value
                    val accent = backdrop.accentColor.value
                    val shift = backdrop.orbShift.value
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
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(backdrop.primaryColor.value)
                }
            }
        }

        if (backdrop.isFinished) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val alpha = backdrop.finishPulse.value
                if (alpha > 0.001f) {
                    drawRect(backdrop.accentColor.value.copy(alpha = alpha))
                }
            }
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
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            // RGB_565 halves RAM on opaque photos; BitmapFactory falls back to ARGB_8888 if alpha is present.
            inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
        }
        BitmapFactory.decodeFile(path, opts)
    }.getOrNull()

private fun decodeWallpaperResourceBitmap(
    context: Context,
    resId: Int,
    maxEdgePx: Int
): CachedWallpaper? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeResource(context.resources, resId, bounds)
    val maxSide = max(bounds.outWidth, bounds.outHeight)
    var sample = 1
    while (maxSide / sample > maxEdgePx) {
        sample *= 2
    }
    val opts = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
    }
    BitmapFactory.decodeResource(context.resources, resId, opts)?.let { bmp ->
        CachedWallpaper(bitmap = bmp.asImageBitmap(), byteCount = bmp.allocationByteCount)
    }
}.getOrNull()

fun wallpaperDrawableId(drawableName: String): Int = when (drawableName) {
    "wall_stone_lotus" -> R.drawable.wall_stone_lotus
    "wall_breakwater_swell" -> R.drawable.wall_breakwater_swell
    "wall_nordic_fjord" -> R.drawable.wall_nordic_fjord
    "wall_amethyst_gorge" -> R.drawable.wall_amethyst_gorge
    "wall_slot_canyon" -> R.drawable.wall_slot_canyon
    "wall_mineral_dunes" -> R.drawable.wall_mineral_dunes
    "wall_emerald_cliffs" -> R.drawable.wall_emerald_cliffs
    "wall_kelp_beams" -> R.drawable.wall_kelp_beams
    "wall_glacial_cavern" -> R.drawable.wall_glacial_cavern
    "wall_crescent_tide" -> R.drawable.wall_crescent_tide
    else -> R.drawable.wall_crescent_tide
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
    isProgressRunning: Boolean = false,
    clockScaleProvider: () -> Float = { appearance.clockScale },
    onLeftCardTap: (() -> Unit)? = null,
    onLeftCardLongPress: (() -> Unit)? = null,
    onRightCardTap: (() -> Unit)? = null,
    onRightCardLongPress: (() -> Unit)? = null,
    leftBottomCenterHint: String = "",
    rightBottomCenterHint: String = "",
    leftBottomRightSlot: (@Composable () -> Unit)? = null,
    rightBottomHintExtraInset: Dp = 0.dp,
    showLabels: Boolean = true,
    onPeelStop: (() -> Unit)? = null,
    onSnooze5m: (() -> Unit)? = null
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

    // Readable, tactile mechanical flip durations (320–420 ms) across every 1-second tick.
    val baseFlipMs = when (appearance.visualStyle) {
        ClockVisualStyle.BRUTALIST -> 320
        ClockVisualStyle.HERITAGE_IVORY -> 420
        else -> 400
    }
    val leftFlipMs = baseFlipMs
    val rightFlipMs = baseFlipMs
    val resolvedFontFamily = appearance.fontStyle.toFontFamily()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val s = clockScaleProvider()
                scaleX = s
                scaleY = s
            }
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
                    bottomRightSlot = leftBottomRightSlot,
                    cornerTextColor = digitColor.copy(alpha = 0.85f),
                    accentColor = accentColor,
                    isFinished = isFinished,
                    onFlipStarted = onDigitFlip,
                    onTapCard = onLeftCardTap,
                    onLongPressCard = onLeftCardLongPress,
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
                    progressStyle = appearance.progressStyle,
                    progressGyroEnabled = appearance.progressGyroEnabled,
                    isProgressRunning = isProgressRunning,
                    isFinished = isFinished,
                    onFlipStarted = onDigitFlip,
                    onTapCard = onRightCardTap,
                    onLongPressCard = onRightCardLongPress,
                    bottomHintExtraInset = rightBottomHintExtraInset,
                    showLabels = showLabels,
                    flutterDelayMs = 130L,
                    hapticsEnabled = appearance.hapticsEnabled,
                    onPeelStop = onPeelStop,
                    onSnooze5m = onSnooze5m,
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
                    bottomRightSlot = leftBottomRightSlot,
                    cornerTextColor = digitColor.copy(alpha = 0.85f),
                    accentColor = accentColor,
                    isFinished = isFinished,
                    onFlipStarted = onDigitFlip,
                    onTapCard = onLeftCardTap,
                    onLongPressCard = onLeftCardLongPress,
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
                    progressStyle = appearance.progressStyle,
                    progressGyroEnabled = appearance.progressGyroEnabled,
                    isProgressRunning = isProgressRunning,
                    isFinished = isFinished,
                    onFlipStarted = onDigitFlip,
                    onTapCard = onRightCardTap,
                    onLongPressCard = onRightCardLongPress,
                    bottomHintExtraInset = rightBottomHintExtraInset,
                    showLabels = showLabels,
                    flutterDelayMs = 130L,
                    hapticsEnabled = appearance.hapticsEnabled,
                    onPeelStop = onPeelStop,
                    onSnooze5m = onSnooze5m,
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
    bottomRightSlot: (@Composable () -> Unit)? = null,
    animateBottomRight: Boolean = false,
    ringProgress: Float? = null,
    progressStyle: TimerProgressStyle = TimerProgressStyle.BORDER_SHIMMER,
    progressGyroEnabled: Boolean = true,
    isProgressRunning: Boolean = false,
    onTapCard: (() -> Unit)? = null,
    onLongPressCard: (() -> Unit)? = null,
    bottomHintExtraInset: Dp = 0.dp,
    showLabels: Boolean = true,
    cornerRadius: Dp = 22.dp,
    flutterDelayMs: Long = 0L,
    hapticsEnabled: Boolean = true,
    onPeelStop: (() -> Unit)? = null,
    onSnooze5m: (() -> Unit)? = null
) {
    val scope = rememberCoroutineScope()
    var previousValue by remember { mutableStateOf(value) }
    var targetValue by remember { mutableStateOf(value) }
    val flipAnim = remember { Animatable(1f) }
    val shutterFlutter = remember { Animatable(0f) }

    LaunchedEffect(isFinished, flutterDelayMs) {
        if (!isFinished) {
            shutterFlutter.snapTo(0f)
            return@LaunchedEffect
        }
        delay(flutterDelayMs)
        while (isActive) {
            shutterFlutter.animateTo(-10.5f, tween(95, easing = FastOutSlowInEasing))
            shutterFlutter.animateTo(5.2f, tween(95, easing = FastOutSlowInEasing))
            shutterFlutter.animateTo(-2.6f, tween(85, easing = FastOutSlowInEasing))
            shutterFlutter.animateTo(1.1f, tween(75, easing = FastOutSlowInEasing))
            shutterFlutter.animateTo(0f, tween(110, easing = FastOutSlowInEasing))
            delay(1300L)
        }
    }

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
                    durationMillis = if (isLongPressBurst) 1180 else 1080,
                    easing = AirDropEasing
                )
            )
            channel.snapTo(0f)
        }
        scope.launch {
            airDropScale.animateTo(
                targetValue = if (isLongPressBurst) 1.038f else 1.028f,
                animationSpec = tween(
                    durationMillis = 175,
                    easing = CubicBezierEasing(0.22f, 0.68f, 0.36f, 1.0f)
                )
            )
            airDropScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.80f,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
        scope.launch {
            airDropTilt.animateTo(
                targetValue = if (isLongPressBurst) 2.5f else 1.8f,
                animationSpec = tween(
                    durationMillis = 185,
                    easing = CubicBezierEasing(0.22f, 0.68f, 0.36f, 1.0f)
                )
            )
            airDropTilt.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
    }

    LaunchedEffect(value) {
        if (value != targetValue) {
            val from = targetValue
            // Reset progress to 0f BEFORE swapping digits so no frame ever flashes the new
            // digit at rotationX = 0 / alpha = 1 before the flip begins.
            flipAnim.snapTo(0f)
            previousValue = from
            targetValue = value
            onFlipStarted()
            flipAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = flipDurationMs, easing = LinearEasing)
            )
        }
    }

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScaleState = animateFloatAsState(
        targetValue = if (pressed && (onTapCard != null || onLongPressCard != null)) 0.972f else 1f,
        animationSpec = spring(
            dampingRatio = 0.80f,
            stiffness = Spring.StiffnessMediumLow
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
                animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
            )
        }
    }

    val animatedRingState = animateFloatAsState(
        targetValue = ringProgress ?: 0f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "wrappedProgress"
    )
    val isContainerProgress = ringProgress != null &&
        (progressStyle == TimerProgressStyle.LIQUID || progressStyle == TimerProgressStyle.SAND)
    val isLiquidGlass = visualStyle == ClockVisualStyle.LIQUID_GLASS
    val progressTiltState = rememberGravityTiltDegrees(
        enabled = (isContainerProgress && progressGyroEnabled) || isLiquidGlass
    )
    val labelsAlphaState = animateFloatAsState(
        targetValue = if (showLabels) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (showLabels) 220 else 360,
            easing = FastOutSlowInEasing
        ),
        label = "cardLabelsAlpha"
    )

    val isLightThemeBg = hingeColor.luminance() > 0.5f
    val effCardColor = when (visualStyle) {
        ClockVisualStyle.SPLIT_FLAP -> cardColor
        ClockVisualStyle.FROSTED_GLASS -> {
            if (isLightThemeBg) {
                Color.White.copy(alpha = (cardColor.alpha * 0.48f).coerceIn(0.28f, 0.54f))
            } else {
                cardColor.copy(alpha = (cardColor.alpha * 0.36f).coerceIn(0.18f, 0.40f))
            }
        }
        ClockVisualStyle.LIQUID_GLASS -> {
            if (isLightThemeBg) Color.Black.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.36f)
        }
        ClockVisualStyle.BRUTALIST -> cardColor
        ClockVisualStyle.AIRY_MINIMAL -> Color.Transparent
        ClockVisualStyle.HERITAGE_IVORY -> Color(0xFFF3E9D6)
    }
    val effDigitColor = when (visualStyle) {
        ClockVisualStyle.HERITAGE_IVORY -> Color(0xFF211B16)
        else -> digitColor
    }
    val effCornerTextColor = when (visualStyle) {
        ClockVisualStyle.HERITAGE_IVORY -> Color(0xFF211B16).copy(alpha = 0.72f)
        else -> cornerTextColor
    }
    val effFontFamily = if (visualStyle == ClockVisualStyle.BRUTALIST) JetBrainsMonoFontFamily else fontFamily
    val effCornerRadius = when (visualStyle) {
        ClockVisualStyle.BRUTALIST -> 2.dp
        ClockVisualStyle.FROSTED_GLASS -> 28.dp
        ClockVisualStyle.LIQUID_GLASS -> 32.dp
        ClockVisualStyle.SPLIT_FLAP -> 20.dp
        ClockVisualStyle.AIRY_MINIMAL -> 22.dp
        ClockVisualStyle.HERITAGE_IVORY -> 20.dp
    }
    val effShowCrease = when (visualStyle) {
        ClockVisualStyle.SPLIT_FLAP -> showFlipCrease
        ClockVisualStyle.BRUTALIST, ClockVisualStyle.HERITAGE_IVORY -> true
        else -> false
    }
    val digitShadow = remember(visualStyle, isLightThemeBg) {
        when (visualStyle) {
            ClockVisualStyle.AIRY_MINIMAL, ClockVisualStyle.LIQUID_GLASS -> Shadow(
                color = if (isLightThemeBg) Color.Black.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.44f),
                blurRadius = 12f
            )
            ClockVisualStyle.FROSTED_GLASS -> Shadow(
                color = Color.Black.copy(alpha = 0.28f),
                blurRadius = 8f
            )
            else -> null
        }
    }

    val isTranslucentStyle = visualStyle == ClockVisualStyle.FROSTED_GLASS ||
        visualStyle == ClockVisualStyle.LIQUID_GLASS ||
        visualStyle == ClockVisualStyle.AIRY_MINIMAL
    val isOpaqueCardPanel = !isTranslucentStyle && effCardColor.alpha >= 0.98f
    val cardShape = RoundedCornerShape(effCornerRadius)

    val borderModifier = when {
        ringProgress != null -> Modifier
        isFinished -> Modifier.border(1.5.dp, accentColor.copy(alpha = 0.9f), cardShape)
        visualStyle == ClockVisualStyle.FROSTED_GLASS -> Modifier.border(
            width = 1.5.dp,
            brush = Brush.linearGradient(
                0.0f to Color.White.copy(alpha = 0.62f),
                0.35f to accentColor.copy(alpha = 0.22f),
                0.70f to Color.White.copy(alpha = 0.16f),
                1.0f to Color.White.copy(alpha = 0.08f)
            ),
            shape = cardShape
        )
        visualStyle == ClockVisualStyle.LIQUID_GLASS -> Modifier.border(
            width = 1.5.dp,
            brush = Brush.linearGradient(
                0.0f to Color.White.copy(alpha = 0.86f),
                0.32f to Color(0xFF80EAFF).copy(alpha = 0.56f),
                0.68f to Color(0xFFFFCA82).copy(alpha = 0.48f),
                1.0f to Color.White.copy(alpha = 0.32f)
            ),
            shape = cardShape
        )
        visualStyle == ClockVisualStyle.BRUTALIST -> Modifier.border(
            width = 2.5.dp,
            color = effDigitColor.copy(alpha = 0.90f),
            shape = cardShape
        )
        visualStyle == ClockVisualStyle.HERITAGE_IVORY -> Modifier.border(
            width = 2.5.dp,
            color = Color(0xFF2B2017),
            shape = cardShape
        )
        visualStyle == ClockVisualStyle.SPLIT_FLAP -> Modifier.border(
            width = 2.dp,
            brush = Brush.verticalGradient(
                listOf(effDigitColor.copy(alpha = 0.14f), Color.Black.copy(alpha = 0.45f))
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

    val outerShadowModifier = when (visualStyle) {
        ClockVisualStyle.BRUTALIST -> Modifier.drawBehind {
            val offsetPx = 6.dp.toPx()
            val cr = effCornerRadius.toPx()
            drawRoundRect(
                color = accentColor.copy(alpha = 0.85f),
                topLeft = Offset(offsetPx, offsetPx),
                size = size,
                cornerRadius = CornerRadius(cr, cr)
            )
        }
        ClockVisualStyle.FROSTED_GLASS, ClockVisualStyle.LIQUID_GLASS -> Modifier.drawBehind {
            val cr = (effCornerRadius + 5.dp).toPx()
            val expand = 5.dp.toPx()
            drawRoundRect(
                color = Color.Black.copy(alpha = if (isLightThemeBg) 0.12f else 0.36f),
                topLeft = Offset(-expand * 0.5f, expand * 0.55f),
                size = Size(size.width + expand, size.height + expand),
                cornerRadius = CornerRadius(cr, cr)
            )
        }
        ClockVisualStyle.SPLIT_FLAP, ClockVisualStyle.HERITAGE_IVORY -> Modifier.drawBehind {
            val cr = (effCornerRadius + 3.dp).toPx()
            val expand = 3.dp.toPx()
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.38f),
                topLeft = Offset(-expand * 0.4f, expand * 0.6f),
                size = Size(size.width + expand * 0.8f, size.height + expand * 0.8f),
                cornerRadius = CornerRadius(cr, cr)
            )
        }
        else -> Modifier
    }

    val backdrop = LocalClockBackdrop.current
    val cardWindowPos = remember { mutableStateOf(Offset.Zero) }

    BoxWithConstraints(
        modifier = modifier
            .graphicsLayer {
                val s = pressScaleState.value * airDropScale.value
                scaleX = s
                scaleY = s
                rotationX = airDropTilt.value + shutterFlutter.value
                cameraDistance = 24f
            }
            .then(outerShadowModifier)
            .clip(cardShape)
            .then(borderModifier)
            .then(clickableMod)
    ) {
        val density = LocalDensity.current
        val minDimPx = with(density) { min(maxWidth.toPx(), maxHeight.toPx()) }
        val cardWpx = with(density) { maxWidth.toPx() }
        val cardHpx = with(density) { maxHeight.toPx() }
        val cornerPx = with(density) { effCornerRadius.toPx() }
        val bezelPx = with(density) { 46.dp.toPx() }
        val refractPx = with(density) { 20.dp.toPx() }
        val chromaPx = with(density) { 2.8.dp.toPx() }
        // Strong, realistic 3D hinge perspective (~1.45x card height => +32% edge flare at 45°, +43% at 60°).
        // Android Skia multiplies RenderNode cameraDistance by 72px.
        val flapCameraDistance = remember(cardHpx) { ((cardHpx * 1.45f) / 72f).coerceIn(14f, 28f) }
        val flapCameraPx = remember(flapCameraDistance) { flapCameraDistance * 72f }
        val digitSp = with(density) { (minDimPx * 0.60f).toSp() }
        val cornerSp = with(density) { (minDimPx * 0.065f).coerceIn(12.dp.toPx(), 20.dp.toPx()).toSp() }
        val hintSp = with(density) { (minDimPx * 0.048f).coerceIn(10.dp.toPx(), 13.dp.toPx()).toSp() }
        val cornerPadding = (min(maxWidth.value, maxHeight.value) * 0.06f).coerceIn(12f, 22f).dp

        val digitStyle = remember(digitSp, effFontFamily, digitShadow, visualStyle) {
            TextStyle(
                fontSize = digitSp,
                fontWeight = if (visualStyle == ClockVisualStyle.AIRY_MINIMAL) FontWeight.Bold else FontWeight.Black,
                fontFamily = effFontFamily,
                fontFeatureSettings = "tnum",
                textAlign = TextAlign.Center,
                letterSpacing = if (visualStyle == ClockVisualStyle.AIRY_MINIMAL) (-1).sp else (-2).sp,
                shadow = digitShadow,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
                lineHeightStyle = LineHeightStyle(
                    alignment = LineHeightStyle.Alignment.Center,
                    trim = LineHeightStyle.Trim.Both
                )
            )
        }

        // Single-pass backdrop behind digit halves so translucent cards never double-alpha during flips.
        // Liquid Glass applies true AGSL light-bending refraction (API 33+) on the live backdrop,
        // reading origin and gyro tilt inside graphicsLayer only (zero recompositions during flips).
        if (visualStyle == ClockVisualStyle.FROSTED_GLASS || visualStyle == ClockVisualStyle.LIQUID_GLASS) {
            if (backdrop != null && backdrop.rootSize.width > 0 && backdrop.rootSize.height > 0) {
                val effectMod = if (visualStyle == ClockVisualStyle.LIQUID_GLASS) {
                    Modifier.liquidGlassBackdropEffect(
                        cardOriginState = cardWindowPos,
                        cardWidth = cardWpx,
                        cardHeight = cardHpx,
                        cornerRadiusPx = cornerPx,
                        bezelWidthPx = bezelPx,
                        refractStrengthPx = refractPx,
                        chromaOffsetPx = chromaPx,
                        tiltState = progressTiltState
                    )
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Modifier.blur(26.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                } else {
                    Modifier
                }
                Layout(
                    content = {
                        AnimatedBackgroundLayer(
                            backdrop = backdrop,
                            crossfadeWallpaper = false,
                            modifier = Modifier
                                .fillMaxSize()
                                .then(effectMod)
                        )
                    },
                    modifier = Modifier
                        .matchParentSize()
                        .onGloballyPositioned { coords ->
                            cardWindowPos.value = coords.positionInWindow()
                        }
                ) { measurables, constraints ->
                    val placeable = measurables.first().measure(
                        Constraints.fixed(backdrop.rootSize.width, backdrop.rootSize.height)
                    )
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeable.placeWithLayer(0, 0) {
                            val pos = cardWindowPos.value
                            translationX = -pos.x
                            translationY = -pos.y
                        }
                    }
                }
            }
            // Subtle optical core tint (much clearer center for Liquid Glass than Frosted Glass)
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(effCardColor)
                if (visualStyle == ClockVisualStyle.FROSTED_GLASS) {
                    drawRect(
                        brush = Brush.linearGradient(
                            0.0f to Color.White.copy(alpha = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.12f else 0.18f),
                            0.5f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.08f else 0.14f)
                        )
                    )
                }
            }
        } else if (effCardColor.alpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(effCardColor)
            )
        }

        // Single-pass backdrop behind digit halves already drawn above.
        // Liquid / Sand containers render behind crisp digits on translucent card styles.
        if (isContainerProgress && !isOpaqueCardPanel) {
            ContainerProgressFill(
                style = progressStyle,
                progressState = animatedRingState,
                tiltDegState = progressTiltState,
                isRunning = isProgressRunning,
                accentColor = accentColor,
                alphaScale = 1f
            )
        }

        // Digit transition layer: stable panel tree + zero per-frame Compose recompositions
        // Card surface background is drawn once behind the panels unless panels are opaque.
        val panelCardColor = if (isOpaqueCardPanel) effCardColor else Color.Transparent
        if (visualStyle == ClockVisualStyle.AIRY_MINIMAL) {
            FlipHalfPanel(
                text = previousValue,
                cardColor = Color.Transparent,
                digitColor = effDigitColor,
                textStyle = digitStyle,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = flipAnim.value.coerceIn(0f, 1f)
                        val eased = AirySlideEasing.transform(p)
                        translationY = -size.height * 0.10f * eased
                        alpha = if (p >= 1f) 0f else 1f - eased
                    }
            )
            FlipHalfPanel(
                text = targetValue,
                cardColor = Color.Transparent,
                digitColor = effDigitColor,
                textStyle = digitStyle,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = flipAnim.value.coerceIn(0f, 1f)
                        val eased = AirySlideEasing.transform(p)
                        translationY = size.height * 0.10f * (1f - eased)
                        val s = 0.96f + 0.04f * eased
                        scaleX = s
                        scaleY = s
                        alpha = eased
                    }
            )
        } else {
            // Zero-FBO, C1-smooth 2-phase split-flap for Split-Flap, Glass, Liquid Glass, Brutalist, and Ivory.
            // Digits stay crisp & opaque (alpha = 1f). On opaque plates, SrcOver shades plate + digit together.
            // On transparent wallpaper themes, BasicText ColorProducer shades ONLY the glyph color in the draw phase —
            // zero offscreen FBOs, zero ghost rectangles, zero recomposition.
            val maxCastShadow = if (isOpaqueCardPanel) 0.34f else 0.22f
            val maxTopFlapShade = 0.45f
            val maxBotFlapShade = 0.40f
            val panel2ColorProducer = remember(effDigitColor, isOpaqueCardPanel) {
                if (!isOpaqueCardPanel) {
                    ColorProducer {
                        val p = flipAnim.value.coerceIn(0f, 1f)
                        val castAlpha = if (p < SPLIT_FLAP_MIDPOINT) {
                            TopFlapGravityEasing.transform((p / SPLIT_FLAP_MIDPOINT).coerceIn(0f, 1f)) * maxCastShadow
                        } else {
                            (1f - BottomFlapDropEasing.transform(((p - SPLIT_FLAP_MIDPOINT) / (1f - SPLIT_FLAP_MIDPOINT)).coerceIn(0f, 1f))) * maxCastShadow
                        }
                        darkenDigitColor(effDigitColor, castAlpha)
                    }
                } else null
            }
            val panel3ColorProducer = remember(effDigitColor, isOpaqueCardPanel) {
                if (!isOpaqueCardPanel) {
                    ColorProducer {
                        val p = flipAnim.value.coerceIn(0f, 1f)
                        val shade = if (p < SPLIT_FLAP_MIDPOINT) {
                            TopFlapGravityEasing.transform((p / SPLIT_FLAP_MIDPOINT).coerceIn(0f, 1f)) * maxTopFlapShade
                        } else 0f
                        darkenDigitColor(effDigitColor, shade)
                    }
                } else null
            }
            val panel4ColorProducer = remember(effDigitColor, isOpaqueCardPanel) {
                if (!isOpaqueCardPanel) {
                    ColorProducer {
                        val p = flipAnim.value.coerceIn(0f, 1f)
                        val shade = if (p >= SPLIT_FLAP_MIDPOINT && p < 1f) {
                            (1f - BottomFlapDropEasing.transform(((p - SPLIT_FLAP_MIDPOINT) / (1f - SPLIT_FLAP_MIDPOINT)).coerceIn(0f, 1f))) * maxBotFlapShade
                        } else 0f
                        darkenDigitColor(effDigitColor, shade)
                    }
                } else null
            }

            // Panel 1: Static Base Top (newValue / targetValue) — always flat at rotationX = 0°, alpha = 1f
            FlipHalfPanel(
                text = targetValue,
                cardColor = panelCardColor,
                digitColor = effDigitColor,
                textStyle = digitStyle,
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        val p = flipAnim.value.coerceIn(0f, 1f)
                        val mid = size.height * 0.5f
                        if (isOpaqueCardPanel || p >= SPLIT_FLAP_MIDPOINT) {
                            clipRect(left = 0f, top = 0f, right = size.width, bottom = mid) {
                                this@drawWithContent.drawContent()
                            }
                        } else {
                            val uTop = (p / SPLIT_FLAP_MIDPOINT).coerceIn(0f, 1f)
                            val topEased = TopFlapGravityEasing.transform(uTop)
                            val theta = (topEased * PI * 0.5).toFloat()
                            val projScale = flapCameraPx / (flapCameraPx - mid * sin(theta)).coerceAtLeast(flapCameraPx * 0.4f)
                            val uncoveredBottom = (mid - mid * cos(theta) * projScale - 1.5f).coerceIn(0f, mid)
                            if (uncoveredBottom > 0.5f) {
                                clipRect(left = 0f, top = 0f, right = size.width, bottom = uncoveredBottom) {
                                    this@drawWithContent.drawContent()
                                }
                            }
                        }
                    }
            )

            // Panel 2: Static Base Bottom (oldValue / previousValue) — visible until covered by Phase 2
            FlipHalfPanel(
                text = previousValue,
                cardColor = panelCardColor,
                digitColor = effDigitColor,
                textStyle = digitStyle,
                colorProducer = panel2ColorProducer,
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        val p = flipAnim.value.coerceIn(0f, 1f)
                        if (p >= 1f) return@drawWithContent
                        val mid = size.height * 0.5f
                        val clipTop = if (isOpaqueCardPanel || p < SPLIT_FLAP_MIDPOINT) {
                            mid
                        } else {
                            val uBot = ((p - SPLIT_FLAP_MIDPOINT) / (1f - SPLIT_FLAP_MIDPOINT)).coerceIn(0f, 1f)
                            val botEased = BottomFlapDropEasing.transform(uBot)
                            val theta = ((1f - botEased) * PI * 0.5).toFloat()
                            val projScale = flapCameraPx / (flapCameraPx - mid * sin(theta)).coerceAtLeast(flapCameraPx * 0.4f)
                            (mid + mid * cos(theta) * projScale + 1.5f).coerceIn(mid, size.height)
                        }
                        if (clipTop < size.height - 0.5f) {
                            clipRect(left = 0f, top = clipTop, right = size.width, bottom = size.height) {
                                this@drawWithContent.drawContent()
                                if (isOpaqueCardPanel) {
                                    val castAlpha = if (p < SPLIT_FLAP_MIDPOINT) {
                                        TopFlapGravityEasing.transform((p / SPLIT_FLAP_MIDPOINT).coerceIn(0f, 1f)) * maxCastShadow
                                    } else {
                                        (1f - BottomFlapDropEasing.transform(((p - SPLIT_FLAP_MIDPOINT) / (1f - SPLIT_FLAP_MIDPOINT)).coerceIn(0f, 1f))) * maxCastShadow
                                    }
                                    if (castAlpha > 0.004f) {
                                        drawRect(Color.Black.copy(alpha = castAlpha))
                                    }
                                }
                            }
                        }
                    }
            )

            // Panel 3: Phase 1 — Falling Top Flap (oldValue / previousValue, t in [0.0, 0.5], 0° -> -90°)
            FlipHalfPanel(
                text = previousValue,
                cardColor = panelCardColor,
                digitColor = effDigitColor,
                textStyle = digitStyle,
                colorProducer = panel3ColorProducer,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        clip = true
                        shape = TopHalfShape
                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                        val p = flipAnim.value.coerceIn(0f, 1f)
                        val topEased = TopFlapGravityEasing.transform((p / SPLIT_FLAP_MIDPOINT).coerceIn(0f, 1f))
                        rotationX = -90f * topEased
                        alpha = if (p < SPLIT_FLAP_MIDPOINT) 1f else 0f
                        cameraDistance = flapCameraDistance
                    }
                    .then(
                        if (isOpaqueCardPanel) {
                            Modifier.drawWithContent {
                                drawContent()
                                val p = flipAnim.value.coerceIn(0f, 1f)
                                if (p < SPLIT_FLAP_MIDPOINT) {
                                    val shade = TopFlapGravityEasing.transform((p / SPLIT_FLAP_MIDPOINT).coerceIn(0f, 1f)) * maxTopFlapShade
                                    if (shade > 0.004f) {
                                        drawRect(Color.Black.copy(alpha = shade))
                                    }
                                }
                            }
                        } else Modifier
                    )
            )

            // Panel 4: Phase 2 — Landing Bottom Flap (newValue / targetValue, t in [0.5, 1.0], +90° -> 0°)
            FlipHalfPanel(
                text = targetValue,
                cardColor = panelCardColor,
                digitColor = effDigitColor,
                textStyle = digitStyle,
                colorProducer = panel4ColorProducer,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        clip = true
                        shape = BottomHalfShape
                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                        val p = flipAnim.value.coerceIn(0f, 1f)
                        val botEased = BottomFlapDropEasing.transform(((p - SPLIT_FLAP_MIDPOINT) / (1f - SPLIT_FLAP_MIDPOINT)).coerceIn(0f, 1f))
                        rotationX = 90f * (1f - botEased)
                        alpha = if (p >= SPLIT_FLAP_MIDPOINT) 1f else 0f
                        cameraDistance = flapCameraDistance
                    }
                    .then(
                        if (isOpaqueCardPanel) {
                            Modifier.drawWithContent {
                                drawContent()
                                val p = flipAnim.value.coerceIn(0f, 1f)
                                if (p >= SPLIT_FLAP_MIDPOINT && p < 1f) {
                                    val shade = (1f - BottomFlapDropEasing.transform(((p - SPLIT_FLAP_MIDPOINT) / (1f - SPLIT_FLAP_MIDPOINT)).coerceIn(0f, 1f))) * maxBotFlapShade
                                    if (shade > 0.004f) {
                                        drawRect(Color.Black.copy(alpha = shade))
                                    }
                                }
                            }
                        } else Modifier
                    )
            )
        }

        // Static style overlay brushes/strokes cached per size & color (zero per-frame allocations).
        when (visualStyle) {
            ClockVisualStyle.SPLIT_FLAP -> {
                // Anodized mechanical Solari housing bezel + top catchlight + lower flap shadow
                Spacer(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val grad = Brush.verticalGradient(
                                0.0f to Color.White.copy(alpha = 0.06f),
                                0.04f to Color.White.copy(alpha = 0.02f),
                                0.495f to Color.Transparent,
                                0.505f to Color.Black.copy(alpha = 0.16f),
                                0.56f to Color.Black.copy(alpha = 0.04f),
                                1.0f to Color.Black.copy(alpha = 0.08f)
                            )
                            val bezelInset = 3.dp.toPx()
                            val cr = (effCornerRadius.toPx() - bezelInset).coerceAtLeast(6f)
                            val bezelColor = hingeColor.copy(alpha = 0.55f)
                            val bezelSize = Size((size.width - bezelInset * 2f).coerceAtLeast(1f), (size.height - bezelInset * 2f).coerceAtLeast(1f))
                            val stroke = Stroke(width = 1.dp.toPx())
                            val topLeft = Offset(bezelInset, bezelInset)
                            val cornerRadiusObj = CornerRadius(cr, cr)
                            onDrawBehind {
                                drawRect(brush = grad)
                                drawRoundRect(
                                    color = bezelColor,
                                    topLeft = topLeft,
                                    size = bezelSize,
                                    cornerRadius = cornerRadiusObj,
                                    style = stroke
                                )
                            }
                        }
                )
                if (effShowCrease) {
                    SplitFlapHingePin(
                        digitColor = effDigitColor,
                        hingeColor = hingeColor,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 5.dp)
                    )
                    SplitFlapHingePin(
                        digitColor = effDigitColor,
                        hingeColor = hingeColor,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 5.dp)
                    )
                }
            }
            ClockVisualStyle.FROSTED_GLASS -> {
                Spacer(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val faceGrad = Brush.linearGradient(
                                0.0f to Color.White.copy(alpha = 0.24f),
                                0.24f to Color.White.copy(alpha = 0.06f),
                                0.52f to Color.Transparent,
                                0.82f to accentColor.copy(alpha = 0.04f),
                                1.0f to Color.White.copy(alpha = 0.07f),
                                start = Offset.Zero,
                                end = Offset(size.width, size.height)
                            )
                            val rimGrad = Brush.linearGradient(
                                0.0f to Color.White.copy(alpha = 0.42f),
                                0.40f to Color.White.copy(alpha = 0.10f),
                                1.0f to Color.Transparent
                            )
                            val inset = 1.6.dp.toPx()
                            val cr = (effCornerRadius.toPx() - inset).coerceAtLeast(4f)
                            val topLeft = Offset(inset, inset)
                            val rimSize = Size((size.width - inset * 2f).coerceAtLeast(1f), (size.height - inset * 2f).coerceAtLeast(1f))
                            val cornerRadiusObj = CornerRadius(cr, cr)
                            val stroke = Stroke(width = 1.1.dp.toPx())
                            onDrawBehind {
                                drawRect(brush = faceGrad)
                                drawRoundRect(
                                    brush = rimGrad,
                                    topLeft = topLeft,
                                    size = rimSize,
                                    cornerRadius = cornerRadiusObj,
                                    style = stroke
                                )
                            }
                        }
                )
            }
            ClockVisualStyle.LIQUID_GLASS -> {
                // Static chromatic optical rim cached separately from the gyro-tracked sheen.
                Spacer(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val inset = 2.dp.toPx()
                            val cr = (effCornerRadius.toPx() - inset).coerceAtLeast(4f)
                            val rimGrad = Brush.linearGradient(
                                0.0f to Color.White.copy(alpha = 0.68f),
                                0.28f to Color(0xFF80EAFF).copy(alpha = 0.36f),
                                0.64f to Color.Transparent,
                                0.88f to Color(0xFFFFCB80).copy(alpha = 0.32f),
                                1.0f to Color.White.copy(alpha = 0.28f)
                            )
                            val topLeft = Offset(inset, inset)
                            val rimSize = Size((size.width - inset * 2f).coerceAtLeast(1f), (size.height - inset * 2f).coerceAtLeast(1f))
                            val cornerRadiusObj = CornerRadius(cr, cr)
                            val stroke = Stroke(width = 1.4.dp.toPx())
                            val topGlowColors = listOf(Color.White.copy(alpha = 0.13f), Color(0xFF88ECFF).copy(alpha = 0.06f), Color.Transparent)
                            val botGlowColors = listOf(Color(0xFFFFD088).copy(alpha = 0.07f), Color.Transparent)
                            val topRadius = size.maxDimension * 0.72f
                            val botRadius = size.maxDimension * 0.52f
                            onDrawBehind {
                                val tilt = progressTiltState.value
                                val cx = size.width * (0.5f + (tilt / 60f)).coerceIn(0.12f, 0.88f)
                                val cy = size.height * (0.18f + kotlin.math.abs(tilt) * 0.003f)
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = topGlowColors,
                                        center = Offset(cx, cy),
                                        radius = topRadius
                                    )
                                )
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = botGlowColors,
                                        center = Offset(size.width - cx, size.height * 0.88f),
                                        radius = botRadius
                                    )
                                )
                                drawRoundRect(
                                    brush = rimGrad,
                                    topLeft = topLeft,
                                    size = rimSize,
                                    cornerRadius = cornerRadiusObj,
                                    style = stroke
                                )
                            }
                        }
                )
            }
            ClockVisualStyle.HERITAGE_IVORY -> {
                // Warm vintage airport ceramic tile sheen + subtle bronze inner lip + brass hinge pins
                Spacer(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val grad = Brush.verticalGradient(
                                0.0f to Color.White.copy(alpha = 0.34f),
                                0.495f to Color.Transparent,
                                0.505f to Color(0xFF4A3620).copy(alpha = 0.12f),
                                1.0f to Color(0xFF4A3620).copy(alpha = 0.09f)
                            )
                            val bezelInset = 3.dp.toPx()
                            val cr = (effCornerRadius.toPx() - bezelInset).coerceAtLeast(6f)
                            val bezelColor = Color(0xFF3A2B1C).copy(alpha = 0.25f)
                            val topLeft = Offset(bezelInset, bezelInset)
                            val bezelSize = Size((size.width - bezelInset * 2f).coerceAtLeast(1f), (size.height - bezelInset * 2f).coerceAtLeast(1f))
                            val cornerRadiusObj = CornerRadius(cr, cr)
                            val stroke = Stroke(width = 1.dp.toPx())
                            onDrawBehind {
                                drawRect(brush = grad)
                                drawRoundRect(
                                    color = bezelColor,
                                    topLeft = topLeft,
                                    size = bezelSize,
                                    cornerRadius = cornerRadiusObj,
                                    style = stroke
                                )
                            }
                        }
                )
                if (effShowCrease) {
                    SplitFlapHingePin(
                        digitColor = Color(0xFFD8A94E),
                        hingeColor = Color(0xFF4A3519),
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 5.dp)
                    )
                    SplitFlapHingePin(
                        digitColor = Color(0xFFD8A94E),
                        hingeColor = Color(0xFF4A3519),
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 5.dp)
                    )
                }
            }
            ClockVisualStyle.BRUTALIST -> {
                Spacer(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val gridStep = 28.dp.toPx()
                            val gridColor = effDigitColor.copy(alpha = 0.045f)
                            val m = 11.dp.toPx()
                            val t = 10.dp.toPx()
                            val c = effDigitColor.copy(alpha = 0.72f)
                            val s = 1.8.dp.toPx()
                            val blockW = 18.dp.toPx()
                            val blockH = 3.dp.toPx()
                            val blockTopLeft = Offset((size.width - blockW) * 0.5f, m - blockH * 0.5f)
                            val blockSize = Size(blockW, blockH)
                            onDrawBehind {
                                var gx = gridStep
                                while (gx < size.width) {
                                    drawLine(gridColor, Offset(gx, 0f), Offset(gx, size.height), 0.7f)
                                    gx += gridStep
                                }
                                var gy = gridStep
                                while (gy < size.height) {
                                    drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), 0.7f)
                                    gy += gridStep
                                }
                                drawLine(c, Offset(m, m), Offset(m + t, m), s)
                                drawLine(c, Offset(m, m), Offset(m, m + t), s)
                                drawLine(c, Offset(size.width - m, m), Offset(size.width - m - t, m), s)
                                drawLine(c, Offset(size.width - m, m), Offset(size.width - m, m + t), s)
                                drawLine(c, Offset(m, size.height - m), Offset(m + t, size.height - m), s)
                                drawLine(c, Offset(m, size.height - m), Offset(m, size.height - m - t), s)
                                drawLine(c, Offset(size.width - m, size.height - m), Offset(size.width - m - t, size.height - m), s)
                                drawLine(c, Offset(size.width - m, size.height - m), Offset(size.width - m, size.height - m - t), s)
                                drawRect(color = accentColor, topLeft = blockTopLeft, size = blockSize)
                            }
                        }
                )
            }
            ClockVisualStyle.AIRY_MINIMAL -> {
                Spacer(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val halo = Brush.radialGradient(
                                colors = listOf(
                                    if (isLightThemeBg) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.24f),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.5f, size.height * 0.5f),
                                radius = size.minDimension * 0.56f
                            )
                            val lineW = size.width * 0.14f
                            val yLine = size.height - 6.dp.toPx()
                            val lineStart = Offset((size.width - lineW) * 0.5f, yLine)
                            val lineEnd = Offset((size.width + lineW) * 0.5f, yLine)
                            val lineStroke = 1.5.dp.toPx()
                            val lineColor = accentColor.copy(alpha = 0.55f)
                            onDrawBehind {
                                drawRect(brush = halo)
                                drawLine(
                                    color = lineColor,
                                    start = lineStart,
                                    end = lineEnd,
                                    strokeWidth = lineStroke,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                )
            }
        }

        if (effShowCrease) {
            val isBrutalist = visualStyle == ClockVisualStyle.BRUTALIST
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .height(if (isBrutalist) 1.5.dp else 2.dp)
                    .drawBehind {
                        val shadowH = 3.5.dp.toPx()
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.30f), Color.Transparent),
                                startY = size.height,
                                endY = size.height + shadowH
                            ),
                            topLeft = Offset(0f, size.height),
                            size = Size(size.width, shadowH)
                        )
                    }
                    .background(
                        if (isBrutalist) effDigitColor.copy(alpha = 0.34f)
                        else hingeColor.copy(alpha = 0.94f)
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

        // Progress indicator around or inside the seconds card according to user's chosen style.
        if (ringProgress != null) {
            when (progressStyle) {
                TimerProgressStyle.BORDER_SHIMMER -> {
                    ShimmerBorderProgressRing(
                        ringProgressState = animatedRingState,
                        isRunning = isProgressRunning,
                        cornerRadius = effCornerRadius,
                        trackColor = effDigitColor.copy(alpha = 0.14f),
                        accentColor = accentColor
                    )
                }
                TimerProgressStyle.LIQUID, TimerProgressStyle.SAND -> {
                    if (isOpaqueCardPanel) {
                        // Subtle translucent overlay so Liquid/Sand stay visible on opaque cards.
                        ContainerProgressFill(
                            style = progressStyle,
                            progressState = animatedRingState,
                            tiltDegState = progressTiltState,
                            isRunning = isProgressRunning,
                            accentColor = accentColor,
                            alphaScale = 0.36f
                        )
                    }
                }
                TimerProgressStyle.NONE -> Unit
            }
        }

        if (topLeftText.isNotEmpty() || topRightText.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .graphicsLayer { alpha = labelsAlphaState.value }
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

        if (bottomLeftText.isNotEmpty() || bottomCenterHint.isNotEmpty() || bottomRightText.isNotEmpty() || bottomRightSlot != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .graphicsLayer { alpha = labelsAlphaState.value }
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
                    val hintModifier = if (bottomLeftText.isEmpty() || bottomRightText.isNotEmpty() || bottomRightSlot != null) {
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
                            bottomLeftText.isEmpty() && bottomRightText.isEmpty() && bottomRightSlot == null -> TextAlign.Center
                            bottomRightText.isEmpty() && bottomRightSlot == null -> TextAlign.End
                            else -> TextAlign.Start
                        },
                        modifier = hintModifier
                    )
                } else if (bottomLeftText.isEmpty()) {
                    Spacer(Modifier.weight(1f))
                }
                if (bottomRightSlot != null) {
                    bottomRightSlot()
                } else if (bottomRightText.isNotEmpty()) {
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

        if (isFinished && onPeelStop != null) {
            DogEarPeelStopOverlay(
                accentColor = accentColor,
                cardColor = cardColor,
                textColor = effDigitColor,
                hapticsEnabled = hapticsEnabled,
                onStop = onPeelStop,
                onSnooze5m = onSnooze5m
            )
        }
    }
}

@Composable
private fun SplitFlapHingePin(
    digitColor: Color,
    hingeColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(width = 6.dp, height = 16.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(hingeColor.copy(alpha = 0.92f))
            .border(0.75.dp, digitColor.copy(alpha = 0.18f), RoundedCornerShape(3.dp)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 3.dp, height = 10.dp)
                .clip(RoundedCornerShape(1.5.dp))
                .background(digitColor.copy(alpha = 0.24f))
        )
    }
}

private fun darkenDigitColor(base: Color, shade: Float): Color {
    val factor = (1f - shade).coerceIn(0f, 1f)
    return Color(
        red = base.red * factor,
        green = base.green * factor,
        blue = base.blue * factor,
        alpha = base.alpha
    )
}

@Composable
private fun FlipHalfPanel(
    text: String,
    cardColor: Color,
    digitColor: Color,
    textStyle: TextStyle,
    modifier: Modifier = Modifier,
    colorProducer: ColorProducer? = null,
    ghostText: String? = null,
    ghostStyle: TextStyle? = null
) {
    Box(
        modifier = if (cardColor.alpha > 0f) modifier.background(cardColor) else modifier,
        contentAlignment = Alignment.Center
    ) {
        if (ghostText != null && ghostStyle != null) {
            Text(
                text = ghostText,
                color = Color(0xFF421C0B).copy(alpha = 0.40f),
                style = ghostStyle,
                maxLines = 1,
                softWrap = false
            )
        }
        if (colorProducer != null) {
            BasicText(
                text = text,
                style = textStyle,
                color = colorProducer,
                maxLines = 1,
                softWrap = false
            )
        } else {
            Text(
                text = text,
                color = digitColor,
                style = textStyle,
                maxLines = 1,
                softWrap = false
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
