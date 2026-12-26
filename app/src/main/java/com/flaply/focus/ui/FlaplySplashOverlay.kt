package com.flaply.focus.ui

import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flaply.focus.ui.theme.OutfitFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Brand splash palette pinned on every theme (exact #E9A23B amber brand dot).
private val SplashInk = Color(0xFF0A0A0C)
private val SplashTitle = Color(0xFFF5F5F7)
private val FlaplyDotAmber = Color(0xFFE9A23B)

private val SplashTopHalf = GenericShape { size, _ ->
    addRect(Rect(0f, 0f, size.width, size.height * 0.5f))
}
private val SplashBottomHalf = GenericShape { size, _ ->
    addRect(Rect(0f, size.height * 0.5f, size.width, size.height))
}

// R2 flap motion curves matching the main split-flap clock.
private val SplashTopEasing = CubicBezierEasing(0.55f, 0f, 0.85f, 0.40f)
private val SplashBottomEasing = CubicBezierEasing(0.15f, 0.65f, 0.35f, 1f)
private val SplashSettleEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

private val SplashFaces = listOf("3", "2", "1", "F")

private fun easeOutBackSoft(t: Float): Float {
    val c1 = 1.3f
    val c3 = c1 + 1f
    val x = t - 1f
    return 1f + c3 * x * x * x + c1 * x * x
}

private fun playSplashHaptic(context: Context, view: View, scale: Float) {
    runCatching {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            @Suppress("DEPRECATION")
            val enabled = Settings.System.getInt(
                context.contentResolver,
                Settings.System.HAPTIC_FEEDBACK_ENABLED,
                1
            ) != 0
            if (!enabled) return
        }

        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator == null || !vibrator.hasVibrator()) {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            return
        }

        val clamped = scale.coerceIn(0.10f, 1f)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_TICK)
        ) {
            val effect = VibrationEffect.startComposition()
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, clamped)
                .compose()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                vibrator.vibrate(
                    effect,
                    VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH)
                )
            } else {
                vibrator.vibrate(effect)
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && vibrator.hasAmplitudeControl()) {
            val duration = if (clamped >= 0.30f) 8L else 6L
            val amplitude = (clamped * 180f).toInt().coerceIn(22, 72)
            vibrator.vibrate(VibrationEffect.createOneShot(duration, amplitude))
        } else {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }
}

/**
 * Refined Ritual brand splash (~2.85 s) with whisper-subtle watchmaker haptics.
 *
 * Timeline (ms):
 *   0–350     Quiet weighted entry showing "3" (scale 0.95 -> 1.0, zero buzz/jitter)
 *   350–700   3 -> 2 flip (soft PRIMITIVE_TICK 0.18 on landing)
 *   700–1050  2 -> 1 flip (soft PRIMITIVE_TICK 0.22 on landing)
 *   1050–1500 1 -> F flip (gentle PRIMITIVE_TICK 0.35 on landing)
 *   1500–2400 Amber dot bloom, ambient warm glow, wordmark + tagline, hairline amber filament + pill
 *   2400–2850 Signature full-screen R2 split-flap shutter exit (silent, no exit buzz)
 */
@Composable
fun FlaplySplashOverlay(
    onRevealContent: () -> Unit,
    onFinished: () -> Unit,
    hapticsEnabled: Boolean = true
) {
    val context = LocalContext.current
    val view = LocalView.current
    val step = remember { mutableIntStateOf(0) }
    val tileEntry = remember { Animatable(0f) }
    val flip = remember { Animatable(0f) }
    val glow = remember { Animatable(0f) }
    val dotProgress = remember { Animatable(0f) }
    val wordmark = remember { Animatable(0f) }
    val byline = remember { Animatable(0f) }
    val filament = remember { Animatable(0f) }
    val exit = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        // 0–350ms: Calm weighted arrival of the hinged card showing "3".
        launch {
            tileEntry.animateTo(1f, tween(350, easing = SplashSettleEasing))
        }

        // Warm ambient OLED glow fading softly behind the card.
        launch {
            delay(1100L)
            glow.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
        }

        // 350–1500ms: Three weighted R2 mechanical flips with whisper-subtle micro-ticks.
        launch {
            delay(350L)
            val tickScales = floatArrayOf(0.18f, 0.22f, 0.35f)
            for (i in 0..2) {
                step.intValue = i
                flip.snapTo(0f)
                val durationMs = if (i == 2) 450 else 350
                flip.animateTo(1f, tween(durationMs, easing = LinearEasing))
                if (hapticsEnabled) {
                    playSplashHaptic(context, view, scale = tickScales[i])
                }
            }
            // Amber dot blooms smoothly into upper-right corner.
            dotProgress.animateTo(1f, tween(280, easing = LinearEasing))
        }

        // 1540–2380ms: Ultra-thin bottom amber filament bar.
        launch {
            delay(1540L)
            filament.animateTo(1f, tween(840, easing = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)))
        }

        // 1580–1980ms: Wordmark + tagline glide cleanly into place.
        launch {
            delay(1580L)
            wordmark.animateTo(1f, tween(400, easing = SplashSettleEasing))
        }

        // 1760–2100ms: Bottom filament + Option B capsule pill reveal.
        launch {
            delay(1760L)
            byline.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
        }

        // 2400–2850ms: Full-screen R2 split-flap shutter exit (silent — no exit buzz).
        delay(2400L)
        onRevealContent()
        exit.animateTo(1f, tween(450, easing = LinearEasing))
        onFinished()
    }

    val density = LocalDensity.current
    val cameraDistPx = with(density) { 400.dp.toPx() }
    val tileCameraDistPx = with(density) { 110.dp.toPx() }
    val exitValue = exit.value
    val exitTop = SplashTopEasing.transform((exitValue * 2f).coerceIn(0f, 1f))
    val exitBottom = SplashBottomEasing.transform(((exitValue - 0.5f) * 2f).coerceIn(0f, 1f))

    val currentFace = SplashFaces[step.intValue.coerceIn(0, SplashFaces.lastIndex)]
    val nextFace = SplashFaces[(step.intValue + 1).coerceIn(0, SplashFaces.lastIndex)]
    val flipValue = flip.value

    val scene: @Composable (Modifier) -> Unit = { sceneModifier ->
        Box(modifier = sceneModifier.fillMaxSize()) {
            // Deep OLED ink backdrop with warm radial amber halo behind the tile.
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(color = SplashInk)
                val halo = glow.value
                if (halo > 0f) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val radius = size.minDimension * 0.62f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                FlaplyDotAmber.copy(alpha = 0.18f * halo),
                                FlaplyDotAmber.copy(alpha = 0.03f * halo),
                                Color.Transparent
                            ),
                            center = center,
                            radius = radius
                        ),
                        radius = radius,
                        center = center
                    )
                }
            }

            // Center monumental split-flap tile (exact screen vertical center so the shutter cuts cleanly).
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .graphicsLayer {
                        val s = 0.95f + tileEntry.value * 0.05f
                        scaleX = s
                        scaleY = s
                        alpha = tileEntry.value
                    }
            ) {
                SplashFlapTile(
                    currentFace = currentFace,
                    nextFace = nextFace,
                    flipProgress = flipValue,
                    dotRawProgress = dotProgress.value,
                    cameraDistPx = tileCameraDistPx
                )
            }

            // Wordmark & tagline positioned below the center tile.
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = 132.dp)
                    .graphicsLayer {
                        alpha = wordmark.value
                        translationY = (1f - wordmark.value) * with(density) { 10.dp.toPx() }
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Flaply",
                    color = SplashTitle,
                    fontFamily = OutfitFontFamily,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.6).sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Time, felt like hardware.",
                    color = Color.White.copy(alpha = 0.48f),
                    fontFamily = OutfitFontFamily,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.3.sp,
                    textAlign = TextAlign.Center
                )
            }

            // Minimal bottom amber filament progress bar + byline.
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .safeDrawingPadding()
                    .padding(bottom = 32.dp)
                    .alpha(byline.value),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .width(112.dp)
                        .height(1.5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.10f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(filament.value.coerceIn(0f, 1f))
                            .clip(RoundedCornerShape(50))
                            .background(FlaplyDotAmber)
                    )
                }
                Spacer(Modifier.height(12.dp))
                // Option B: Hairline capsule pill for crisp legibility on OLED ink.
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(50))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "by Craftkind",
                        color = Color.White.copy(alpha = 0.88f),
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.45.sp
                    )
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(FlaplyDotAmber)
                    )
                    Text(
                        text = "Yahya",
                        color = Color.White.copy(alpha = 0.78f),
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.45.sp
                    )
                }
            }
        }
    }

    // Draw once before exit, then split into two deep-perspective halves along the exact midline.
    if (exitValue <= 0f) {
        scene(Modifier)
    } else {
        Box(modifier = Modifier.fillMaxSize()) {
            if (exitTop < 0.999f) {
                scene(
                    Modifier
                        .graphicsLayer {
                            clip = true
                            shape = SplashTopHalf
                            transformOrigin = TransformOrigin(0.5f, 0.5f)
                            rotationX = -exitTop * 92f
                            cameraDistance = cameraDistPx
                        }
                        .drawWithContent {
                            drawContent()
                            drawRect(Color.Black.copy(alpha = exitTop * 0.62f))
                        }
                )
            }
            if (exitBottom < 0.999f) {
                scene(
                    Modifier
                        .graphicsLayer {
                            clip = true
                            shape = SplashBottomHalf
                            transformOrigin = TransformOrigin(0.5f, 0.5f)
                            rotationX = exitBottom * 92f
                            cameraDistance = cameraDistPx
                        }
                        .drawWithContent {
                            drawContent()
                            drawRect(Color.Black.copy(alpha = exitBottom * 0.62f))
                        }
                )
            }
        }
    }
}

@Composable
private fun SplashFlapTile(
    currentFace: String,
    nextFace: String,
    flipProgress: Float,
    dotRawProgress: Float,
    cameraDistPx: Float
) {
    val tileShape = RoundedCornerShape(24.dp)
    val inFirstHalf = flipProgress < 0.5f
    val topAngle = if (flipProgress <= 0f) 0f else -SplashTopEasing.transform((flipProgress * 2f).coerceIn(0f, 1f)) * 90f
    val botAngle = if (flipProgress <= 0.5f) 90f else (1f - SplashBottomEasing.transform(((flipProgress - 0.5f) * 2f).coerceIn(0f, 1f))) * 90f
    val topShade = if (flipProgress <= 0f) 0f else SplashTopEasing.transform((flipProgress * 2f).coerceIn(0f, 1f)) * 0.55f
    val botShade = if (flipProgress <= 0.5f) 0f else (1f - SplashBottomEasing.transform(((flipProgress - 0.5f) * 2f).coerceIn(0f, 1f))) * 0.50f

    val dotScale = if (dotRawProgress <= 0f) 0f else easeOutBackSoft(dotRawProgress).coerceAtLeast(0f)
    val dotAlpha = (dotRawProgress / 0.42f).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .size(width = 138.dp, height = 166.dp),
        contentAlignment = Alignment.Center
    ) {
        // Outer tile container with subtle rim highlight
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(tileShape)
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF1B1D24), Color(0xFF121318), Color(0xFF0D0E12))
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.11f), tileShape)
        ) {
            // Static top half shows NEXT face (uncovered as current top half falls away)
            HalfGlyphFace(
                face = if (flipProgress <= 0f) currentFace else nextFace,
                isTop = true,
                shadeAlpha = 0f,
                modifier = Modifier.fillMaxSize()
            )
            // Static bottom half shows CURRENT face until the new bottom half settles over it
            HalfGlyphFace(
                face = if (flipProgress >= 1f) nextFace else currentFace,
                isTop = false,
                shadeAlpha = 0f,
                modifier = Modifier.fillMaxSize()
            )

            // Dynamic falling top half (0..0.5)
            if (inFirstHalf) {
                HalfGlyphFace(
                    face = currentFace,
                    isTop = true,
                    shadeAlpha = topShade,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            clip = true
                            shape = SplashTopHalf
                            transformOrigin = TransformOrigin(0.5f, 0.5f)
                            rotationX = topAngle
                            cameraDistance = cameraDistPx
                        }
                )
            } else {
                // Dynamic settling bottom half (0.5..1)
                HalfGlyphFace(
                    face = nextFace,
                    isTop = false,
                    shadeAlpha = botShade,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            clip = true
                            shape = SplashBottomHalf
                            transformOrigin = TransformOrigin(0.5f, 0.5f)
                            rotationX = botAngle
                            cameraDistance = cameraDistPx
                        }
                )
            }

            // Crisp horizontal split-flap center hinge seam + subtle bottom bevel
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.5.dp)
                        .background(Color.Black.copy(alpha = 0.88f))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.07f))
                )
            }

            // Signature amber dot blooming cleanly in upper-right corner on "F"
            if (dotAlpha > 0f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 20.dp, end = 19.dp)
                        .size(14.dp)
                        .graphicsLayer {
                            scaleX = dotScale
                            scaleY = dotScale
                            alpha = dotAlpha
                        }
                        .clip(CircleShape)
                        .background(FlaplyDotAmber)
                )
            }
        }

        // Left & right metallic hinge pins sitting flush on tile edges
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = (-3).dp)
                .size(width = 5.dp, height = 16.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.34f),
                            Color(0xFF1A1B20),
                            Color.Black.copy(alpha = 0.90f),
                            Color.White.copy(alpha = 0.18f)
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .offset(x = 3.dp)
                .size(width = 5.dp, height = 16.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.34f),
                            Color(0xFF1A1B20),
                            Color.Black.copy(alpha = 0.90f),
                            Color.White.copy(alpha = 0.18f)
                        )
                    )
                )
        )
    }
}

@Composable
private fun HalfGlyphFace(
    face: String,
    isTop: Boolean,
    shadeAlpha: Float,
    modifier: Modifier = Modifier
) {
    val bgBrush = if (isTop) {
        Brush.verticalGradient(listOf(Color(0xFF1D1F26), Color(0xFF13141A), Color(0xFF13141A)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFF101116), Color(0xFF101116), Color(0xFF0C0D11)))
    }
    Box(
        modifier = modifier
            .graphicsLayer {
                clip = true
                shape = if (isTop) SplashTopHalf else SplashBottomHalf
            }
            .background(bgBrush)
            .drawWithContent {
                drawContent()
                if (shadeAlpha > 0f) {
                    drawRect(Color.Black.copy(alpha = shadeAlpha))
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = face,
            color = SplashTitle,
            fontFamily = OutfitFontFamily,
            fontSize = 108.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-3).sp,
            textAlign = TextAlign.Center
        )
    }
}
