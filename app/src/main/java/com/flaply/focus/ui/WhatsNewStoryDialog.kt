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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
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

@Immutable
private data class WhatsNewSlide(
    val kicker: String,
    val num: String,
    val title: String,
    val description: String
)

private val CurrentReleaseSlides = listOf(
    WhatsNewSlide(
        kicker = "NAVIGATION",
        num = "01",
        title = "Accent Edge Scrubber",
        description = "An accent-colored indicator line peeks on the right edge when you swipe or tap — drag vertically to jump across all 8 screens in 1 frame."
    ),
    WhatsNewSlide(
        kicker = "ORIENTATION",
        num = "02",
        title = "Smart 3-Way Auto-Rotate",
        description = "Auto-rotate now follows Portrait and both Landscapes while locking out upside-down portrait. The first-time setup guide stays comfortably in Portrait."
    ),
    WhatsNewSlide(
        kicker = "DESIGN",
        num = "03",
        title = "Bottom-Glow Ghost UI",
        description = "Buttons, chips, cards, and dialogs across Flaply now feature an OLED-ready obsidian surface with a razor bottom accent glow — zero extra lag."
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
                            .padding(vertical = 12.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = slide.kicker,
                            color = accentColor.copy(alpha = 0.85f),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp
                        )
                        Text(
                            text = slide.num,
                            color = Color.White.copy(alpha = 0.12f),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 64.sp,
                            fontWeight = FontWeight.Black,
                            lineHeight = 64.sp
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = slide.title,
                            color = Color(0xFFF5F6FA),
                            fontFamily = OutfitFontFamily,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.4).sp,
                            lineHeight = 28.sp
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = slide.description,
                            color = Color.White.copy(alpha = 0.70f),
                            fontSize = 14.sp,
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
