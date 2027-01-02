package com.flaply.focus.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flaply.focus.ui.theme.JetBrainsMonoFontFamily
import com.flaply.focus.ui.theme.SpaceGroteskFontFamily
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * A13 · Constellation Line streak indicator.
 * Shows 7 glowing connected nodes with a calm traveling light pulse.
 */
@Composable
fun StreakConstellationPill(
    streakDays: Int,
    accentColor: Color,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onClick: () -> Unit
) {
    val activeNodes = streakDays.coerceIn(0, 7)
    val inf = rememberInfiniteTransition(label = "streakConstellation")
    val pulsePos by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "streakPulsePos"
    )

    val hPad = if (compact) 8.dp else 10.dp
    val vPad = if (compact) 5.dp else 6.dp
    val lineW: Dp = if (compact) 46.dp else 62.dp

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.055f))
            .border(
                width = 1.dp,
                color = if (activeNodes > 0) accentColor.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.12f),
                shape = RoundedCornerShape(50)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = hPad, vertical = vPad),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp)
    ) {
        StreakConstellationCanvas(
            activeNodes = activeNodes,
            accentColor = accentColor,
            pulsePos = pulsePos,
            modifier = Modifier
                .width(lineW)
                .height(14.dp)
        )
        Text(
            text = streakDays.toString().padStart(2, '0'),
            color = if (activeNodes > 0) accentColor else Color.White.copy(alpha = 0.45f),
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = if (compact) 10.sp else 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun StreakConstellationCanvas(
    activeNodes: Int,
    accentColor: Color,
    pulsePos: Float,
    modifier: Modifier = Modifier,
    nodeRadiusDp: Dp = 2.6.dp
) {
    val nodeCount = 7
    Canvas(modifier = modifier) {
        val r = nodeRadiusDp.toPx()
        val usableW = (size.width - r * 2f).coerceAtLeast(1f)
        val step = usableW / (nodeCount - 1)
        val cy = size.height / 2f

        // Base dim hairline
        drawLine(
            color = Color.White.copy(alpha = 0.14f),
            start = Offset(r, cy),
            end = Offset(r + usableW, cy),
            strokeWidth = 1.4.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Active glowing span
        if (activeNodes >= 2) {
            val endX = r + step * (activeNodes - 1)
            drawLine(
                color = accentColor.copy(alpha = 0.55f),
                start = Offset(r, cy),
                end = Offset(endX, cy),
                strokeWidth = 1.8.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Traveling light bead along active segment
            val beadX = r + (endX - r) * pulsePos
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accentColor.copy(alpha = 0.85f), Color.Transparent),
                    center = Offset(beadX, cy),
                    radius = r * 3.8f
                ),
                radius = r * 3.8f,
                center = Offset(beadX, cy)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.92f),
                radius = r * 0.72f,
                center = Offset(beadX, cy)
            )
        }

        // 7 constellation star nodes
        for (i in 0 until nodeCount) {
            val cx = r + step * i
            val on = i < activeNodes
            if (on) {
                val dist = if (activeNodes >= 2) {
                    val norm = i.toFloat() / (activeNodes - 1).toFloat()
                    kotlin.math.abs(norm - pulsePos)
                } else 1f
                val boost = (1f - dist * 2.8f).coerceIn(0f, 1f)
                drawCircle(
                    color = accentColor.copy(alpha = 0.25f + 0.30f * boost),
                    radius = r * (1.8f + 0.65f * boost),
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = if (boost > 0.45f) Color.White else accentColor,
                    radius = r * (1f + 0.16f * boost),
                    center = Offset(cx, cy)
                )
            } else {
                drawCircle(
                    color = Color.White.copy(alpha = 0.22f),
                    radius = r * 0.82f,
                    center = Offset(cx, cy)
                )
            }
        }
    }
}

/**
 * SD4 · Monolith Poster Streak Dialog.
 */
@Composable
fun StreakMonolithDialog(
    visible: Boolean,
    streakDays: Int,
    appOpenDays: Set<String>,
    accentColor: Color,
    onDismiss: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(200)) + scaleIn(tween(240), initialScale = 0.94f),
        exit = fadeOut(tween(170)) + scaleOut(tween(180), targetScale = 0.96f)
    ) {
        val inf = rememberInfiniteTransition(label = "streakPosterPulse")
        val pulsePos by inf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "posterPulsePos"
        )

        val dayFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
        val letterFormat = remember { SimpleDateFormat("EEEEE", Locale.US) }
        val last7 = remember(appOpenDays) {
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, -6)
            (0 until 7).map {
                val key = dayFormat.format(cal.time)
                val letter = letterFormat.format(cal.time).uppercase(Locale.US)
                val opened = key in appOpenDays
                cal.add(Calendar.DAY_OF_YEAR, 1)
                letter to opened
            }
        }
        val activeTotal = appOpenDays.size
        val bestStreak = remember(appOpenDays, streakDays) {
            if (appOpenDays.isEmpty()) streakDays
            else {
                val sorted = appOpenDays.sorted()
                var best = 1
                var run = 1
                val calA = Calendar.getInstance()
                val calB = Calendar.getInstance()
                for (i in 1 until sorted.size) {
                    runCatching {
                        calA.time = dayFormat.parse(sorted[i - 1])!!
                        calB.time = dayFormat.parse(sorted[i])!!
                        calA.add(Calendar.DAY_OF_YEAR, 1)
                        val nextKey = dayFormat.format(calA.time)
                        if (nextKey == sorted[i]) {
                            run++
                            if (run > best) best = run
                        } else {
                            run = 1
                        }
                    }
                }
                maxOf(best, streakDays)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF030407).copy(alpha = 0.80f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .fillMaxWidth()
                    .bottomGlowGhost(
                        accentColor = accentColor,
                        isActive = true,
                        cornerRadius = 28.dp,
                        surfaceColor = Color(0xFF0C1016),
                        surfaceAlpha = 0.98f,
                        borderAlpha = 0.22f,
                        glowStrength = 0.9f
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(24.dp)
            ) {
                // Oversized background ghost numeral
                Text(
                    text = streakDays.toString().padStart(2, '0'),
                    color = accentColor.copy(alpha = 0.09f),
                    fontFamily = SpaceGroteskFontFamily,
                    fontSize = 132.sp,
                    fontWeight = FontWeight.Black,
                    lineHeight = 120.sp,
                    modifier = Modifier.align(Alignment.TopEnd)
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "DAILY RHYTHM",
                            color = accentColor,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.6.sp
                        )
                        Text(
                            text = if (streakDays == 1) "1 day in a row" else "$streakDays days in a row",
                            color = Color(0xFFF5F6FA),
                            fontFamily = SpaceGroteskFontFamily,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp
                        )
                        Text(
                            text = if (streakDays > 0) "Showing up quietly builds real momentum." else "Open your calendar daily to light the line.",
                            color = Color.White.copy(alpha = 0.62f),
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp
                        )
                    }

                    // Hero A13 Constellation line
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.035f))
                            .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        StreakConstellationCanvas(
                            activeNodes = streakDays.coerceIn(0, 7),
                            accentColor = accentColor,
                            pulsePos = pulsePos,
                            nodeRadiusDp = 4.2.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(22.dp)
                        )
                    }

                    // Hairline week strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        last7.forEach { (letter, opened) ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (opened) accentColor.copy(alpha = 0.16f)
                                            else Color.White.copy(alpha = 0.04f)
                                        )
                                        .border(
                                            width = 1.dp,
                                            color = if (opened) accentColor.copy(alpha = 0.58f)
                                            else Color.White.copy(alpha = 0.10f),
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = letter,
                                        color = if (opened) accentColor else Color.White.copy(alpha = 0.36f),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // Minimal stats row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.03f))
                            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "BEST",
                                color = Color.White.copy(alpha = 0.44f),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 9.5.sp,
                                letterSpacing = 1.4.sp
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "$bestStreak",
                                color = Color(0xFFF5F6FA),
                                fontFamily = SpaceGroteskFontFamily,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(32.dp)
                                .background(Color.White.copy(alpha = 0.09f))
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "ACTIVE",
                                color = Color.White.copy(alpha = 0.44f),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 9.5.sp,
                                letterSpacing = 1.4.sp
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "$activeTotal",
                                color = Color(0xFFF5F6FA),
                                fontFamily = SpaceGroteskFontFamily,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    FlaplyGhostButton(
                        onClick = onDismiss,
                        accentColor = accentColor,
                        isPrimary = true,
                        textColor = accentColor,
                        cornerRadius = 50.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Keep Going",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
