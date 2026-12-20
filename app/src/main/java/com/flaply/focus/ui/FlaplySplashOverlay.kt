package com.flaply.focus.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Brand splash palette. The splash keeps its own dark ink backdrop on every theme.
private val SplashInk = Color(0xFF0A0A0C)
private val SplashTitle = Color(0xFFF5F5F7)

// Flaply brand dot, exact hex of Letteria's splash dot (#E9A23B).
// One constant for every amber mark on the splash: the dot on the tile, the
// halo behind it, the landing rings, the sparkles and the focus meter.
// Splash-only by design: the main clock keeps the user's chosen accent.
private val FlaplyDotAmber = Color(0xFFE9A23B)
private val SplashTopHalf = GenericShape { size, _ ->
    addRect(Rect(0f, 0f, size.width, size.height * 0.5f))
}
private val SplashBottomHalf = GenericShape { size, _ ->
    addRect(Rect(0f, size.height * 0.5f, size.width, size.height))
}

// R2 flap motion (same curves as the main clock): gravity fall, cushioned settle.
private val SplashTopEasing = CubicBezierEasing(0.55f, 0f, 0.85f, 0.40f)
private val SplashBottomEasing = CubicBezierEasing(0.15f, 0.65f, 0.35f, 1f)

// The tile counts down like a flip clock, then lands on the Flaply "F".
private val SplashFaces = listOf("3", "2", "1", "F")

private fun easeOutBack(t: Float): Float {
    val c1 = 1.70158f
    val c3 = c1 + 1f
    val x = t - 1f
    return 1f + c3 * x * x * x + c1 * x * x
}

/**
 * Brand launch screen, shown on every app launch (about 2.8 s).
 *
 * Story: the tile buzzes like a phone alarm (bob, hard vibrate, little white
 * "ringing" ticks at the top corners), then the flip clock ticks 3 · 2 · 1 (like "okay, let's focus"), flips to
 * the Flaply F, the tile does a happy hop, the amber brand dot pops into its
 * corner, amber rings ripple out and amber-and-white sparkles burst. The
 * wordmark bounces in letter by letter, then the tagline and grey byline
 * settle in while the amber focus meter fills. No speech pill.
 *
 * Flap motion is R2: each flip is split 50/50, top half falls with gravity
 * easing, bottom half settles with a cushioned decelerating curve.
 *
 * Exit is a giant split-flap reveal: the whole splash screen splits at the
 * middle, the top half falls forward with the same gravity curve, then the
 * bottom half flips away with the same cushioned curve, uncovering the app.
 *
 * Colour: the splash is pinned to [FlaplyDotAmber] on every theme. Amber is
 * reserved for the dot, halo, rings, sparkles and focus meter only. Wordmark
 * and tagline stay white/grey, the byline stays grey.
 *
 * Timeline (ms):
 *   0      tile visible on the very first frame showing "3", pops in, alarm-buzzes (0..340)
 *   350    3 -> 2 flip (360 = 180 fall + 180 settle)
 *   710    2 -> 1 flip (360 = 180 fall + 180 settle)
 *   1070   1 -> F flip (480 = 240 fall + 240 settle), lands at 1550
 *   1550   happy hop, amber dot pop, amber sparkle burst, amber rings
 *   1480   hairline "focus meter" starts filling (1000)
 *   1580   "Flaply" letters bounce in one by one
 *   1830   tagline + "by Craftkind · Yahya"
 *   2450   content starts revealing; giant flap reveal 400 (200 top falls + 200 bottom flips away) -> ~2.85 s total
 */
@Composable
fun FlaplySplashOverlay(
    onRevealContent: () -> Unit,
    onFinished: () -> Unit
) {
    val step = remember { mutableIntStateOf(0) }
    val flip = remember { Animatable(0f) }
    val entry = remember { Animatable(0.9f) }
    val glow = remember { Animatable(0f) }
    val hop = remember { Animatable(0f) }
    val pop = remember { Animatable(0f) }
    val shake = remember { Animatable(0f) }
    val dotScale = remember { Animatable(0f) }
    val pulse = remember { Animatable(0f) }
    val burst = remember { Animatable(0f) }
    val wordmark = remember { Animatable(0f) }
    val tagline = remember { Animatable(0f) }
    val progress = remember { Animatable(0f) }
    val exit = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch {
            entry.animateTo(
                1f,
                spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch { glow.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
        // Bob and vibrate while the clock "wakes up", before the countdown.
        launch { shake.animateTo(1f, tween(340, easing = LinearEasing)) }

        // Countdown flips, then the F lands and everything celebrates.
        launch {
            delay(350L)
            for (i in 0..2) {
                step.intValue = i
                flip.snapTo(0f)
                // R2 cadence: 360ms for 3->2 and 2->1 (180 fall + 180 settle),
                // 480ms for 1->F (240 + 240). No gaps between flips.
                flip.animateTo(
                    1f,
                    tween(if (i == 2) 480 else 360, easing = LinearEasing)
                )
            }
            // Firm little pop, like a surprise box opening.
            launch {
                pop.animateTo(1f, tween(90, easing = FastOutSlowInEasing))
                pop.animateTo(
                    0f,
                    spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                )
            }
            launch {
                hop.animateTo(1f, tween(170, easing = FastOutSlowInEasing))
                hop.animateTo(
                    0f,
                    spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                )
            }
            launch {
                dotScale.animateTo(
                    1f,
                    spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                )
            }
            launch { burst.animateTo(1f, tween(650, easing = FastOutSlowInEasing)) }
            launch { pulse.animateTo(1f, tween(800, easing = FastOutSlowInEasing)) }
        }

        launch {
            delay(1480L)
            progress.animateTo(1f, tween(1000, easing = FastOutSlowInEasing))
        }
        launch {
            delay(1580L)
            wordmark.animateTo(1f, tween(650, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)))
        }
        launch {
            delay(1830L)
            tagline.animateTo(1f, tween(350, easing = FastOutSlowInEasing))
        }

        delay(2450L)
        onRevealContent()
        exit.animateTo(1f, tween(400, easing = LinearEasing))
        onFinished()
    }

    val density = LocalDensity.current
    val fontScale = density.fontScale.coerceAtLeast(1f)
    // Giant split-flap exit: top half falls (0..0.5), bottom half flips away (0.5..1).
    // Camera distance is 400dp (it was 40dp in the owner's first cut): at 40dp the half
    // went edge-on within a frame or two, so the exit read as a cut instead of a flap.
    val exitValue = exit.value
    val exitTop = SplashTopEasing.transform((exitValue * 2f).coerceIn(0f, 1f))
    val exitBottom = SplashBottomEasing.transform(((exitValue - 0.5f) * 2f).coerceIn(0f, 1f))

    // Tiny tick-tock wobble while the digits flip.
    val wobbleDir = if (step.intValue % 2 == 0) -1f else 1f
    val wobble = sin(PI.toFloat() * flip.value) * wobbleDir * 2.2f

    // The whole splash scene, drawn once normally and twice (top / bottom half) while exiting.
    val scene: @Composable (Modifier) -> Unit = { sceneModifier ->
        Box(modifier = sceneModifier.fillMaxSize()) {
            // Full-bleed ink backdrop with a soft amber halo behind the flap tile.
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(color = SplashInk)
                val halo = glow.value
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            FlaplyDotAmber.copy(alpha = 0.17f * halo),
                            FlaplyDotAmber.copy(alpha = 0.05f * halo),
                            Color.Transparent
                        ),
                        center = Offset(size.width / 2f, size.height * 0.43f),
                        radius = size.maxDimension * 0.58f
                    )
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier.size(186.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Amber rings + happy sparkle burst when the F lands.
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // Alarm "ringing" ticks near the top corners while the tile buzzes.
                        val buzz = shake.value
                        if (buzz > 0f && buzz < 1f) {
                            val env = sin(PI.toFloat() * buzz)
                            val flicker = if ((buzz * 8f).toInt() % 2 == 0) 1f else 0.35f
                            val tickColor = SplashTitle.copy(alpha = 0.55f * env * flicker)
                            for (angle in listOf(-135f, -45f)) {
                                for (r in listOf(76.dp.toPx(), 84.dp.toPx())) {
                                    drawArc(
                                        color = tickColor,
                                        startAngle = angle - 12f,
                                        sweepAngle = 24f,
                                        useCenter = false,
                                        topLeft = Offset(center.x - r, center.y - r),
                                        size = Size(r * 2f, r * 2f),
                                        style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                                    )
                                }
                            }
                        }

                        val p = pulse.value
                        val ringStart = 68.dp.toPx()
                        val ringEnd = 91.dp.toPx()
                        val rings = listOf(
                            p to 0.40f,
                            ((p - 0.28f) / 0.72f) to 0.24f
                        )
                        rings.forEach { (fraction, strength) ->
                            if (fraction > 0f && fraction < 1f) {
                                val radius = ringStart + (ringEnd - ringStart) * fraction
                                drawCircle(
                                    color = FlaplyDotAmber.copy(alpha = strength * (1f - fraction)),
                                    radius = radius,
                                    style = Stroke(width = 1.3.dp.toPx())
                                )
                            }
                        }

                        val b = burst.value
                        if (b > 0f && b < 1f) {
                            val eased = 1f - (1f - b) * (1f - b)
                            val dist = 64.dp.toPx() + 26.dp.toPx() * eased
                            for (i in 0 until 10) {
                                val angle = (i * 36f - 90f) * (PI.toFloat() / 180f)
                                val color = if (i % 2 == 0) FlaplyDotAmber else SplashTitle
                                drawCircle(
                                    color = color.copy(alpha = (1f - b) * 0.9f),
                                    radius = (if (i % 2 == 0) 3.dp else 2.dp).toPx() * (1f - 0.5f * b),
                                    center = Offset(
                                        center.x + cos(angle) * dist,
                                        center.y + sin(angle) * dist
                                    )
                                )
                            }
                        }
                    }

                    SplashFlapTile(
                        dotColor = FlaplyDotAmber,
                        oldFace = SplashFaces[step.intValue],
                        newFace = SplashFaces[step.intValue + 1],
                        flip = flip.value,
                        tileScale = entry.value,
                        hop = hop.value,
                        pop = pop.value,
                        shake = shake.value,
                        wobble = wobble,
                        dotScale = dotScale.value
                    )
                }

                Column(
                    modifier = Modifier.offset(y = (-24).dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Wordmark: each letter bounces in with a little overshoot.
                    val word = wordmark.value
                    Row {
                        "Flaply".forEachIndexed { index, ch ->
                            val p = ((word * 1.7f) - index * 0.14f).coerceIn(0f, 1f)
                            Text(
                                text = ch.toString(),
                                color = SplashTitle,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = (-0.8).sp,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.graphicsLayer {
                                    alpha = p
                                    translationY = (1f - easeOutBack(p)) * 22.dp.toPx()
                                }
                            )
                        }
                    }

                    val tag = tagline.value
                    Text(
                        text = "FLIP CLOCK & FOCUS",
                        color = SplashTitle.copy(alpha = 0.48f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (2.2f / (fontScale * fontScale)).sp,
                        maxLines = 1,
                        softWrap = false,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .graphicsLayer {
                                alpha = tag
                                translationY = (1f - tag) * 14.dp.toPx()
                            }
                    )
                    Text(
                        text = "by Craftkind · Yahya",
                        // Neutral grey on purpose: gold body text reads noisy at large font sizes.
                        color = SplashTitle.copy(alpha = 0.62f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (1.0f / (fontScale * fontScale)).sp,
                        maxLines = 1,
                        softWrap = false,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .graphicsLayer {
                                alpha = tag
                                translationY = (1f - tag) * 10.dp.toPx()
                            }
                    )

                    Spacer(Modifier.height(22.dp))

                    // Short amber hairline that fills like a tiny focus meter.
                    Box(
                        modifier = Modifier
                            .width(80.dp)
                            .height(2.dp)
                            .graphicsLayer {
                                scaleX = progress.value
                                alpha = progress.value
                            }
                            .clip(RoundedCornerShape(1.dp))
                            .background(FlaplyDotAmber)
                    )
                }
            }
        }
    }

    if (exitValue <= 0f) {
        scene(Modifier)
    } else {
        Box(modifier = Modifier.fillMaxSize()) {
            // Bottom half sits underneath and flips away second.
            if (exitValue < 1f) {
                scene(
                    Modifier
                        .graphicsLayer {
                            clip = true
                            shape = SplashBottomHalf
                            transformOrigin = TransformOrigin(0.5f, 0.5f)
                            rotationX = 90f * exitBottom
                            cameraDistance = 1200f * density.density
                        }
                        .drawWithContent {
                            drawContent()
                            val shade = exitBottom * 0.30f
                            if (shade > 0.004f) drawRect(Color.Black.copy(alpha = shade))
                        }
                )
            }
            // Top half falls forward first, with the same gravity curve as the tile flaps.
            if (exitValue < 0.5f) {
                scene(
                    Modifier
                        .graphicsLayer {
                            clip = true
                            shape = SplashTopHalf
                            transformOrigin = TransformOrigin(0.5f, 0.5f)
                            rotationX = -90f * exitTop
                            cameraDistance = 1200f * density.density
                        }
                        .drawWithContent {
                            drawContent()
                            val shade = exitTop * 0.30f
                            if (shade > 0.004f) drawRect(Color.Black.copy(alpha = shade))
                        }
                )
            }
        }
    }
}

/**
 * Split-flap tile. While [flip] goes 0..1, the top half of [oldFace] falls
 * forward, then the bottom half of [newFace] lands, like a real flip clock.
 */
@Composable
private fun SplashFlapTile(
    dotColor: Color,
    oldFace: String,
    newFace: String,
    flip: Float,
    tileScale: Float,
    hop: Float,
    pop: Float,
    shake: Float,
    wobble: Float,
    dotScale: Float
) {
    val density = LocalDensity.current
    val cardSize = 116.dp
    val cardShape = RoundedCornerShape(28.dp)

    Box(
        modifier = Modifier
            .size(cardSize)
            .graphicsLayer {
                // Squash and stretch on the happy hop.
                val popScale = 1f + 0.07f * pop
                scaleX = tileScale * popScale * (1f - 0.06f * hop)
                scaleY = tileScale * popScale * (1f + 0.08f * hop)
                // Pre-countdown alarm buzz: bob, fast sideways vibrate, tiny rattle tilt.
                val envelope = sin(PI.toFloat() * shake)
                val bob = -5.dp.toPx() * envelope
                val vibrate = sin(PI.toFloat() * 14f * shake) * 2.4.dp.toPx() * envelope
                val rattle = sin(PI.toFloat() * 14f * shake + 1f) * 2.5f * envelope
                translationY = -hop * 14.dp.toPx() + bob
                translationX = vibrate
                rotationZ = wobble + rattle
            }
            .clip(cardShape)
            .border(1.dp, Color.White.copy(alpha = 0.08f), cardShape)
            .background(Color(0xFF16161A))
    ) {
        // Static top: the new face, revealed once the falling flap passes 90 degrees.
        FlapHalf(
            face = newFace,
            top = true,
            dotColor = dotColor,
            dotScale = dotScale,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    clip = true
                    shape = SplashTopHalf
                }
        )

        // Static bottom: the old face, until the new bottom flap lands on it.
        FlapHalf(
            face = oldFace,
            top = false,
            dotColor = dotColor,
            dotScale = dotScale,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    clip = true
                    shape = SplashBottomHalf
                }
        )

        // Falling flap: old top half tips forward around the center hinge.
        if (flip < 0.5f) {
            val topEased = SplashTopEasing.transform((flip * 2f).coerceIn(0f, 1f))
            FlapHalf(
                face = oldFace,
                top = true,
                dotColor = dotColor,
                dotScale = dotScale,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        clip = true
                        shape = SplashTopHalf
                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                        rotationX = -90f * topEased
                        cameraDistance = 14f * density.density
                    }
                    // R2: subtle darkening as the flap approaches vertical.
                    .drawWithContent {
                        drawContent()
                        val shade = topEased * 0.30f
                        if (shade > 0.004f) {
                            drawRect(Color.Black.copy(alpha = shade))
                        }
                    }
            )
        }

        // Landing flap: new bottom half swings down into place.
        if (flip >= 0.5f) {
            val botEased = SplashBottomEasing.transform(((flip - 0.5f) * 2f).coerceIn(0f, 1f))
            FlapHalf(
                face = newFace,
                top = false,
                dotColor = dotColor,
                dotScale = dotScale,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        clip = true
                        shape = SplashBottomHalf
                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                        rotationX = 90f * (1f - botEased)
                        cameraDistance = 14f * density.density
                    }
            )
        }

        // Crisp center hinge line with tiny side notches.
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(width = cardSize, height = 3.dp)
                .background(Color(0xFF0A0B0D))
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(width = 6.dp, height = 14.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0xFF0A0B0D))
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(width = 6.dp, height = 14.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0xFF0A0B0D))
        )
    }
}

/** One full-size face (digit or logo). The caller clips it to the top or bottom half. */
@Composable
private fun FlapHalf(
    face: String,
    top: Boolean,
    dotColor: Color,
    dotScale: Float,
    modifier: Modifier = Modifier
) {
    val glyphColor = if (top) Color(0xFFFFFFFF) else Color(0xFF97A1AB)
    if (face == "F") {
        FlaplyLogoTileHalf(
            glyphColor = glyphColor,
            dotColor = dotColor,
            dotScale = dotScale,
            top = top,
            modifier = modifier
        )
    } else {
        val density = LocalDensity.current
        Box(
            modifier = modifier.background(Brush.verticalGradient(tileSheen(top))),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = face,
                color = glyphColor,
                // Fixed size so the big digit ignores system font scaling.
                fontSize = with(density) { 76.dp.toSp() },
                fontWeight = FontWeight.Black,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

private fun tileSheen(top: Boolean): List<Color> =
    if (top) {
        listOf(Color(0xFF1C1E25), Color(0xFF17191E))
    } else {
        listOf(Color(0xFF15171B), Color(0xFF111216))
    }

@Composable
private fun FlaplyLogoTileHalf(
    glyphColor: Color,
    dotColor: Color,
    dotScale: Float,
    top: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.background(Brush.verticalGradient(tileSheen(top)))) {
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

        // Amber brand dot in bottom-right corner (pops in when the F lands)
        if (dotScale > 0.01f) {
            drawCircle(
                color = dotColor,
                radius = w * (26f / 512f) * dotScale,
                center = Offset(w * (409f / 512f), h * (409f / 512f))
            )
        }
    }
}
