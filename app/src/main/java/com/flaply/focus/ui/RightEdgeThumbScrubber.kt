package com.flaply.focus.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Timelapse
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flaply.focus.model.AppPage
import com.flaply.focus.model.contrastContentColor
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private fun iconForPage(page: AppPage): ImageVector = when (page) {
    AppPage.SETTINGS -> Icons.Rounded.Settings
    AppPage.CLOCK -> Icons.Rounded.Schedule
    AppPage.POMODORO -> Icons.Rounded.Timelapse
    AppPage.TIMER -> Icons.Rounded.HourglassTop
    AppPage.STOPWATCH -> Icons.Rounded.Timer
    AppPage.ALARM -> Icons.Rounded.Alarm
    AppPage.CALENDAR -> Icons.Rounded.CalendarMonth
    AppPage.WORLD_CLOCK -> Icons.Rounded.Public
}

/**
 * Auto-hiding Right-Edge Thumb Scrubber for Flaply's 8 screens.
 *
 * - Hidden at rest; whenever [wakeTrigger] increments (page swipe or any screen tap),
 *   a sleek glowing accent-colored indicator line (3×52dp) peeks on the right edge for 2.2s.
 * - Dragging vertically expands the slim 8-screen Bottom-Glow Ghost rail with floating
 *   page badge and haptic detents; auto-hides 600ms after release.
 * - Protected by systemGestureExclusion() so Android's right-edge Back gesture doesn't hijack it.
 */
@Composable
fun RightEdgeThumbScrubber(
    currentPageIndex: Int,
    wakeTrigger: Int,
    accentColor: Color,
    cardColor: Color,
    textColor: Color,
    hapticsEnabled: Boolean,
    enabled: Boolean,
    onJumpToPage: (AppPage) -> Unit,
    modifier: Modifier = Modifier
) {
    if (!enabled) return

    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val pages = AppPage.entries
    val onAccent = remember(accentColor) { contrastContentColor(accentColor) }

    var isExpanded by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var indicatorVisible by remember { mutableStateOf(false) }
    var activeIndex by remember { mutableIntStateOf(currentPageIndex.coerceIn(0, pages.lastIndex)) }
    var hideToken by remember { mutableIntStateOf(0) }

    LaunchedEffect(currentPageIndex, isDragging) {
        if (!isDragging) {
            activeIndex = currentPageIndex.coerceIn(0, pages.lastIndex)
        }
    }

    // Wake the glowing accent indicator line whenever user swipes pages or taps anywhere
    LaunchedEffect(wakeTrigger) {
        if (wakeTrigger > 0) {
            indicatorVisible = true
            delay(2200L)
            if (!isExpanded && !isDragging) {
                indicatorVisible = false
            }
        }
    }

    // Auto-hide 600ms after release when not actively dragging
    LaunchedEffect(hideToken, isDragging, isExpanded) {
        if (isExpanded && !isDragging) {
            delay(600L)
            isExpanded = false
            delay(1600L)
            if (!isExpanded && !isDragging) {
                indicatorVisible = false
            }
        }
    }

    val railWidth by animateDpAsState(
        targetValue = if (isExpanded) 42.dp else 28.dp,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "scrubberRailWidth"
    )
    val railAlpha by animateFloatAsState(
        targetValue = if (isExpanded) 1f else 0f,
        animationSpec = tween(durationMillis = if (isExpanded) 140 else 220),
        label = "scrubberRailAlpha"
    )
    val indicatorAlpha by animateFloatAsState(
        targetValue = if (!isExpanded && indicatorVisible) 0.96f else 0f,
        animationSpec = tween(durationMillis = if (indicatorVisible) 180 else 360),
        label = "scrubberIndicatorAlpha"
    )

    val stripHeightDp = 200.dp
    val stripHeightPx = with(density) { stripHeightDp.toPx() }
    val itemStepPx = stripHeightPx / pages.size.toFloat()

    Box(
        modifier = modifier
            .safeDrawingPadding()
            .padding(end = 4.dp),
        contentAlignment = Alignment.CenterEnd
    ) {
        // Floating Bottom-Glow Ghost page badge to the left of the rail while scrubbing
        AnimatedVisibility(
            visible = isExpanded,
            enter = fadeIn(tween(110)) + scaleIn(initialScale = 0.9f, animationSpec = tween(120)),
            exit = fadeOut(tween(160)) + scaleOut(targetScale = 0.92f, animationSpec = tween(160)),
            modifier = Modifier
                .padding(end = 52.dp)
                .offset {
                    val yCenter = ((activeIndex + 0.5f) * itemStepPx) - (stripHeightPx * 0.5f)
                    IntOffset(x = 0, y = yCenter.roundToInt())
                }
        ) {
            val activePage = pages[activeIndex]
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .bottomGlowGhost(
                        accentColor = accentColor,
                        isActive = true,
                        cornerRadius = 14.dp,
                        surfaceColor = cardColor,
                        surfaceAlpha = 0.94f
                    )
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Icon(
                    imageVector = iconForPage(activePage),
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = activePage.label,
                    color = textColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
                Text(
                    text = "${activeIndex + 1}/${pages.size}",
                    color = textColor.copy(alpha = 0.55f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }

        // Right-edge thumb strip (100% within Android's 200dp systemGestureExclusion cap)
        Box(
            modifier = Modifier
                .width(railWidth)
                .height(stripHeightDp)
                .systemGestureExclusion()
                .pointerInput(pages.size) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        isDragging = true
                        isExpanded = true
                        indicatorVisible = true
                        val initialIdx = ((down.position.y / size.height.coerceAtLeast(1)) * pages.size)
                            .toInt()
                            .coerceIn(0, pages.lastIndex)
                        if (initialIdx != activeIndex) {
                            activeIndex = initialIdx
                            if (hapticsEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onJumpToPage(pages[initialIdx])
                        }
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            change.consume()
                            val nextIdx = ((change.position.y / size.height.coerceAtLeast(1)) * pages.size)
                                .toInt()
                                .coerceIn(0, pages.lastIndex)
                            if (nextIdx != activeIndex) {
                                activeIndex = nextIdx
                                if (hapticsEnabled) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onJumpToPage(pages[nextIdx])
                            }
                        }
                        isDragging = false
                        hideToken++
                    }
                },
            contentAlignment = Alignment.CenterEnd
        ) {
            // Glowing accent indicator line (follows active UI accentColor like the progress strip)
            if (indicatorAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 2.dp)
                        .width(3.dp)
                        .height(54.dp)
                        .alpha(indicatorAlpha)
                        .drawBehind {
                            val glowW = 12.dp.toPx()
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        accentColor.copy(alpha = 0.42f)
                                    ),
                                    startX = size.width - glowW,
                                    endX = size.width
                                ),
                                topLeft = Offset(size.width - glowW, -6.dp.toPx()),
                                size = Size(glowW, size.height + 12.dp.toPx()),
                                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                            )
                        }
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.verticalGradient(
                                0f to accentColor.copy(alpha = 0.35f),
                                0.25f to accentColor,
                                0.75f to accentColor,
                                1f to accentColor.copy(alpha = 0.35f)
                            )
                        )
                )
            }

            if (railAlpha > 0.01f) {
                Column(
                    modifier = Modifier
                        .matchParentSize()
                        .alpha(railAlpha)
                        .bottomGlowGhost(
                            accentColor = accentColor,
                            isActive = true,
                            cornerRadius = 50.dp,
                            surfaceColor = cardColor,
                            surfaceAlpha = 0.90f,
                            borderAlpha = 0.20f,
                            glowStrength = 0.8f
                        )
                        .padding(vertical = 6.dp),
                    verticalArrangement = Arrangement.SpaceEvenly,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    pages.forEachIndexed { idx, page ->
                        val selected = idx == activeIndex
                        Box(
                            modifier = Modifier
                                .size(if (selected) 26.dp else 22.dp)
                                .clip(CircleShape)
                                .background(if (selected) accentColor else Color.Transparent)
                                .clickable {
                                    if (hapticsEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    activeIndex = idx
                                    onJumpToPage(page)
                                    hideToken++
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = iconForPage(page),
                                contentDescription = page.label,
                                tint = if (selected) onAccent else textColor.copy(alpha = 0.62f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
