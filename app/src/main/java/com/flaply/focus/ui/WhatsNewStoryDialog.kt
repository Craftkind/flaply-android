package com.flaply.focus.ui

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flaply.focus.BuildConfig
import com.flaply.focus.ui.theme.JetBrainsMonoFontFamily
import com.flaply.focus.ui.theme.OutfitFontFamily

private enum class WhatsNewIconKind {
    CALENDAR,
    HEATMAP,
    SPOTLIGHT,
    TEAR_SOUND,
    MEMORY
}

@Immutable
private data class WhatsNewSlide(
    val kicker: String,
    val num: String,
    val title: String,
    val description: String,
    val icon: WhatsNewIconKind
)

private val CurrentReleaseSlides = listOf(
    WhatsNewSlide(
        kicker = "CALENDAR",
        num = "01",
        title = "Monolith Editorial Day View",
        description = "Clean full-screen edge-to-edge day page with a cropped ghost numeral, live Day Left countdown, mini streak bars, and quiet gesture hints.",
        icon = WhatsNewIconKind.CALENDAR
    ),
    WhatsNewSlide(
        kicker = "MONTH VIEW",
        num = "02",
        title = "Borderless Focus Heatmap",
        description = "Long-press anywhere to open a ruler-free month grid with a faint month watermark, stepped focus intensity tiles, and quick note or reminder markers.",
        icon = WhatsNewIconKind.HEATMAP
    ),
    WhatsNewSlide(
        kicker = "QUICK ACTIONS",
        num = "03",
        title = "Top Spotlight Note & Remind Bar",
        description = "Tap any date to dim the rest and morph the header into an inline Note and Reminder bar — always clear of your keyboard.",
        icon = WhatsNewIconKind.SPOTLIGHT
    ),
    WhatsNewSlide(
        kicker = "FEEL & SOUND",
        num = "04",
        title = "Glue-Bound Tear + Soft Cotton Slip",
        description = "Full-screen sheets tug, tilt, and release with soft matte shadow and a whisper-quiet Soft Cotton Slip paper sound.",
        icon = WhatsNewIconKind.TEAR_SOUND
    ),
    WhatsNewSlide(
        kicker = "PERFORMANCE",
        num = "05",
        title = "Lighter Memory & Faster Frames",
        description = "Tighter thumbnail caching and lower peak decode memory while keeping every visual style and Liquid Glass at full fidelity.",
        icon = WhatsNewIconKind.MEMORY
    )
)

object WhatsNewPrefs {
    private const val PREFS = "flaply_whats_new"
    private const val KEY_LAST_SEEN_CODE = "last_seen_version_code"

    fun shouldShowOnLaunch(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val last = prefs.getInt(KEY_LAST_SEEN_CODE, -1)
        return last < BuildConfig.VERSION_CODE
    }

    fun markCurrentVersionSeen(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit().putInt(KEY_LAST_SEEN_CODE, BuildConfig.VERSION_CODE).apply()
    }
}

/**
 * Approved Concept A — Swipeable Story Slides "What's New" overlay
 * styled in Flaply's Bottom-Glow Ghost theme.
 */
@Composable
fun WhatsNewStoryOverlay(
    visible: Boolean,
    accentColor: Color,
    hapticsEnabled: Boolean,
    onDismiss: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(180))
    ) {
        val haptics = LocalHapticFeedback.current
        var slideIndex by remember(visible) { mutableIntStateOf(0) }
        var dragAccum by remember { mutableFloatStateOf(0f) }
        val total = CurrentReleaseSlides.size

        fun goTo(next: Int) {
            val clamped = next.coerceIn(0, total - 1)
            if (clamped != slideIndex) {
                slideIndex = clamped
                if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF040508).copy(alpha = 0.84f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .safeDrawingPadding()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .height(430.dp)
                    .bottomGlowGhost(
                        accentColor = accentColor,
                        isActive = true,
                        cornerRadius = 26.dp,
                        surfaceColor = Color(0xFF0E1117),
                        surfaceAlpha = 0.96f,
                        borderAlpha = 0.24f,
                        glowStrength = 0.9f
                    )
                    .pointerInput(slideIndex) {
                        detectHorizontalDragGestures(
                            onDragStart = { dragAccum = 0f },
                            onHorizontalDrag = { _, dx -> dragAccum += dx },
                            onDragEnd = {
                                if (dragAccum < -60f) goTo(slideIndex + 1)
                                else if (dragAccum > 60f) goTo(slideIndex - 1)
                                dragAccum = 0f
                            }
                        )
                    }
                    .padding(22.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Instagram-style story progress bars
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        repeat(total) { i ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.White.copy(alpha = 0.16f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(if (i <= slideIndex) 1f else 0f)
                                        .clip(RoundedCornerShape(50))
                                        .background(accentColor)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "WHAT'S NEW · v${BuildConfig.VERSION_NAME}",
                            color = accentColor,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "Skip",
                            color = Color.White.copy(alpha = 0.56f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onDismiss)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                // Story slide body
                AnimatedContent(
                    targetState = slideIndex,
                    transitionSpec = {
                        val dir = if (targetState > initialState) 1 else -1
                        (fadeIn(tween(200)) + slideInHorizontally(tween(220)) { it / 5 * dir }) togetherWith
                            (fadeOut(tween(150)) + slideOutHorizontally(tween(170)) { -it / 5 * dir })
                    },
                    label = "whatsNewSlide",
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                if (slideIndex < total - 1) goTo(slideIndex + 1)
                            }
                        )
                ) { idx ->
                    val slide = CurrentReleaseSlides[idx]
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = 10.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .bottomGlowGhost(
                                        accentColor = accentColor,
                                        isActive = true,
                                        cornerRadius = 17.dp,
                                        surfaceColor = Color(0xFF141923),
                                        surfaceAlpha = 0.96f,
                                        borderAlpha = 0.18f,
                                        glowStrength = 0.92f
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                WhatsNewIconGlyph(
                                    kind = slide.icon,
                                    color = accentColor,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Text(
                                text = slide.num,
                                color = Color.White.copy(alpha = 0.11f),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 54.sp,
                                fontWeight = FontWeight.Black,
                                lineHeight = 54.sp
                            )
                        }
                        Spacer(Modifier.height(18.dp))
                        Text(
                            text = slide.kicker,
                            color = accentColor.copy(alpha = 0.90f),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = slide.title,
                            color = Color(0xFFF5F6FA),
                            fontFamily = OutfitFontFamily,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.4).sp,
                            lineHeight = 27.sp
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = slide.description,
                            color = Color.White.copy(alpha = 0.70f),
                            fontSize = 13.5.sp,
                            lineHeight = 21.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // Bottom navigation controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FlaplyGhostButton(
                        onClick = { goTo(slideIndex - 1) },
                        accentColor = accentColor,
                        isPrimary = false,
                        enabled = slideIndex > 0,
                        cornerRadius = 50.dp
                    ) {
                        Text("Prev", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    Text(
                        text = "${slideIndex + 1} / $total",
                        color = Color.White.copy(alpha = 0.45f),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )

                    FlaplyGhostButton(
                        onClick = {
                            if (slideIndex == total - 1) {
                                if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onDismiss()
                            } else {
                                goTo(slideIndex + 1)
                            }
                        },
                        accentColor = accentColor,
                        isPrimary = true,
                        cornerRadius = 50.dp
                    ) {
                        Text(
                            text = if (slideIndex == total - 1) "Done" else "Next →",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (slideIndex == total - 1) accentColor else Color(0xFFF5F6FA)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WhatsNewIconGlyph(
    kind: WhatsNewIconKind,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = w / 24f
        val stroke = Stroke(width = 1.8f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (kind) {
            WhatsNewIconKind.CALENDAR -> {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(3.5f * s, 4.5f * s),
                    size = Size(17f * s, 16f * s),
                    cornerRadius = CornerRadius(3.2f * s, 3.2f * s),
                    style = stroke
                )
                drawLine(color, Offset(8f * s, 2.8f * s), Offset(8f * s, 6.2f * s), strokeWidth = stroke.width, cap = StrokeCap.Round)
                drawLine(color, Offset(16f * s, 2.8f * s), Offset(16f * s, 6.2f * s), strokeWidth = stroke.width, cap = StrokeCap.Round)
                drawLine(color, Offset(3.5f * s, 9.2f * s), Offset(20.5f * s, 9.2f * s), strokeWidth = stroke.width, cap = StrokeCap.Round)
                val one = Path().apply {
                    moveTo(9.6f * s, 15.2f * s)
                    lineTo(11.2f * s, 14f * s)
                    lineTo(11.2f * s, 18.1f * s)
                }
                drawPath(one, color, style = stroke)
                drawCircle(color, radius = 1.1f * s, center = Offset(15.2f * s, 15.8f * s))
            }

            WhatsNewIconKind.HEATMAP -> {
                val alphas = floatArrayOf(
                    0.22f, 0.62f, 0.95f,
                    0.45f, 0.95f, 0.32f,
                    0.72f, 0.18f, 0.54f
                )
                val xs = floatArrayOf(3.5f, 9.7f, 15.9f)
                val ys = floatArrayOf(3.5f, 9.7f, 15.9f)
                for (r in 0..2) {
                    for (c in 0..2) {
                        drawRoundRect(
                            color = color.copy(alpha = alphas[r * 3 + c]),
                            topLeft = Offset(xs[c] * s, ys[r] * s),
                            size = Size(4.6f * s, 4.6f * s),
                            cornerRadius = CornerRadius(1.2f * s, 1.2f * s)
                        )
                    }
                }
            }

            WhatsNewIconKind.SPOTLIGHT -> {
                val bubble = Path().apply {
                    moveTo(5f * s, 6.2f * s)
                    quadraticTo(5f * s, 4f * s, 7.2f * s, 4f * s)
                    lineTo(16.8f * s, 4f * s)
                    quadraticTo(19f * s, 4f * s, 19f * s, 6.2f * s)
                    lineTo(19f * s, 12.8f * s)
                    quadraticTo(19f * s, 15f * s, 16.8f * s, 15f * s)
                    lineTo(11f * s, 15f * s)
                    lineTo(7f * s, 18.4f * s)
                    lineTo(7f * s, 15f * s)
                    quadraticTo(5f * s, 15f * s, 5f * s, 12.8f * s)
                    close()
                }
                drawPath(bubble, color, style = stroke)
                drawLine(color, Offset(9f * s, 8.5f * s), Offset(15f * s, 8.5f * s), strokeWidth = stroke.width, cap = StrokeCap.Round)
                drawLine(color, Offset(9f * s, 11.4f * s), Offset(12.5f * s, 11.4f * s), strokeWidth = stroke.width, cap = StrokeCap.Round)
                drawCircle(color = Color(0xFF141923), radius = 2.6f * s, center = Offset(17.8f * s, 6.2f * s))
                drawCircle(color = color, radius = 1.9f * s, center = Offset(17.8f * s, 6.2f * s))
            }

            WhatsNewIconKind.TEAR_SOUND -> {
                val sheet = Path().apply {
                    moveTo(5.5f * s, 5.2f * s)
                    lineTo(16.5f * s, 5.2f * s)
                    quadraticTo(18.5f * s, 5.2f * s, 18.5f * s, 7.2f * s)
                    lineTo(18.5f * s, 15.4f * s)
                    lineTo(13.3f * s, 20f * s)
                    lineTo(7.5f * s, 20f * s)
                    quadraticTo(5.5f * s, 20f * s, 5.5f * s, 18f * s)
                    close()
                }
                drawPath(sheet, color, style = stroke)
                val fold = Path().apply {
                    moveTo(13.3f * s, 20f * s)
                    lineTo(13.3f * s, 16.8f * s)
                    quadraticTo(13.3f * s, 15.4f * s, 14.7f * s, 15.4f * s)
                    lineTo(18.5f * s, 15.4f * s)
                }
                drawPath(fold, color, style = stroke)
                drawLine(color.copy(alpha = 0.72f), Offset(9f * s, 11.5f * s), Offset(13.5f * s, 11.5f * s), strokeWidth = stroke.width, cap = StrokeCap.Round)
                drawLine(color.copy(alpha = 0.72f), Offset(9f * s, 14.3f * s), Offset(11.6f * s, 14.3f * s), strokeWidth = stroke.width, cap = StrokeCap.Round)
            }

            WhatsNewIconKind.MEMORY -> {
                val bolt = Path().apply {
                    moveTo(13.2f * s, 2.8f * s)
                    lineTo(5.4f * s, 13.1f * s)
                    lineTo(11.2f * s, 13.1f * s)
                    lineTo(10.2f * s, 21.2f * s)
                    lineTo(18.6f * s, 10.6f * s)
                    lineTo(12.6f * s, 10.6f * s)
                    close()
                }
                drawPath(bolt, color.copy(alpha = 0.16f))
                drawPath(bolt, color, style = stroke)
            }
        }
    }
}

