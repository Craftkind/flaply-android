package com.flaply.focus.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Flaply's OLED Bottom-Glow Ghost design system (zero FBO / zero blur shader).
 *
 * Renders a deep translucent obsidian surface, razor hairline border, crisp bottom
 * accent beam, and soft upward/downward edge glow using pure Canvas gradients.
 */
fun Modifier.bottomGlowGhost(
    accentColor: Color,
    isActive: Boolean = true,
    cornerRadius: Dp = 14.dp,
    surfaceColor: Color = Color(0xFF10131A),
    surfaceAlpha: Float = 0.84f,
    borderAlpha: Float = if (isActive) 0.22f else 0.09f,
    glowStrength: Float = if (isActive) 1f else 0.16f
): Modifier = this
    .clip(RoundedCornerShape(cornerRadius))
    .background(surfaceColor.copy(alpha = surfaceAlpha))
    .border(
        width = 1.dp,
        color = if (isActive) accentColor.copy(alpha = borderAlpha) else Color.White.copy(alpha = borderAlpha),
        shape = RoundedCornerShape(cornerRadius)
    )
    .drawWithContent {
        drawContent()
        if (glowStrength > 0.01f) {
            val h = size.height
            val w = size.width
            val glowH = (h * 0.42f).coerceIn(10.dp.toPx(), 26.dp.toPx())
            val lineH = (if (isActive) 2.dp else 1.dp).toPx()
            val insetX = cornerRadius.toPx().coerceAtMost(w * 0.24f) * 0.45f

            // Subtle upward inner OLED bloom rising from the bottom seam
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        accentColor.copy(alpha = 0.18f * glowStrength)
                    ),
                    startY = h - glowH,
                    endY = h
                ),
                topLeft = Offset(0f, h - glowH),
                size = Size(w, glowH)
            )
            // Crisp glowing razor beam along bottom edge
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    0f to Color.Transparent,
                    0.18f to accentColor.copy(alpha = 0.92f * glowStrength),
                    0.82f to accentColor.copy(alpha = 0.92f * glowStrength),
                    1f to Color.Transparent
                ),
                topLeft = Offset(insetX, h - lineH),
                size = Size((w - insetX * 2f).coerceAtLeast(1f), lineH),
                cornerRadius = CornerRadius(lineH, lineH)
            )
        }
    }

@Composable
fun FlaplyGhostButton(
    onClick: () -> Unit,
    accentColor: Color,
    modifier: Modifier = Modifier,
    isPrimary: Boolean = true,
    enabled: Boolean = true,
    textColor: Color = Color(0xFFF3F5FA),
    cornerRadius: Dp = 14.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 11.dp),
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.96f else 1f,
        animationSpec = tween(durationMillis = 90),
        label = "ghostBtnScale"
    )
    val glowColor = if (isPrimary) accentColor else textColor.copy(alpha = 0.70f)
    val contentCol = if (!enabled) {
        textColor.copy(alpha = 0.35f)
    } else if (isPrimary) {
        textColor
    } else {
        textColor.copy(alpha = 0.84f)
    }

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .heightIn(min = 42.dp)
            .bottomGlowGhost(
                accentColor = glowColor,
                isActive = enabled && isPrimary,
                cornerRadius = cornerRadius,
                surfaceAlpha = if (isPrimary) 0.88f else 0.72f,
                borderAlpha = if (isPrimary) 0.28f else 0.12f,
                glowStrength = if (!enabled) 0f else if (isPrimary) 1f else 0.35f
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(LocalContentColor provides contentCol) {
            content()
        }
    }
}

@Composable
fun FlaplyGhostChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    textColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = tween(durationMillis = 90),
        label = "ghostChipScale"
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .heightIn(min = 34.dp)
            .bottomGlowGhost(
                accentColor = accentColor,
                isActive = selected,
                cornerRadius = 11.dp,
                surfaceAlpha = if (selected) 0.90f else 0.62f,
                borderAlpha = if (selected) 0.32f else 0.10f,
                glowStrength = if (selected) 0.95f else 0f
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) accentColor else textColor.copy(alpha = 0.70f),
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Sleek OLED Bottom-Glow Ghost toggle switch replacing default chunky Material 3 Switches.
 */
@Composable
fun FlaplyGhostSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    accentColor: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    val thumbOffset by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(durationMillis = 160),
        label = "ghostSwitchThumb"
    )
    Box(
        modifier = modifier
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .heightIn(min = 28.dp)
            .bottomGlowGhost(
                accentColor = accentColor,
                isActive = checked,
                cornerRadius = 50.dp,
                surfaceColor = Color(0xFF0E1117),
                surfaceAlpha = if (checked) 0.94f else 0.72f,
                borderAlpha = if (checked) 0.42f else 0.14f,
                glowStrength = if (checked) 0.95f else 0f
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = { onCheckedChange(!checked) }
            )
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .padding(end = 22.dp)
                .graphicsLayer {
                    translationX = thumbOffset * 22.dp.toPx()
                }
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(if (checked) accentColor else Color.White.copy(alpha = 0.48f))
                .heightIn(min = 18.dp)
                .padding(9.dp)
        )
    }
}
