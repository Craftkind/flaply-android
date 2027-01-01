package com.flaply.focus.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flaply.focus.model.AmbientSoundType
import com.flaply.focus.model.DailyFocusDay
import com.flaply.focus.model.DefaultPresets

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusAudioAndTagSheet(
    currentTag: String,
    currentSound: AmbientSoundType,
    volume: Float,
    accentColor: Color,
    onSelectTag: (String) -> Unit,
    onSelectSound: (AmbientSoundType) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var customTag by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = accentColor)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Ambient Focus Soundscapes",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = "Built-in offline soundscapes play smoothly in the background.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AmbientSoundType.entries.forEach { sound ->
                    FlaplyGhostChip(
                        label = sound.label,
                        selected = sound == currentSound,
                        accentColor = accentColor,
                        textColor = MaterialTheme.colorScheme.onSurface,
                        onClick = { onSelectSound(sound) }
                    )
                }
            }

            if (currentSound != AmbientSoundType.NONE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.VolumeUp, contentDescription = null)
                    Spacer(Modifier.width(10.dp))
                    Slider(
                        value = volume,
                        onValueChange = onVolumeChange,
                        valueRange = 0.05f..1.0f,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("${(volume * 100).toInt()}%", fontWeight = FontWeight.SemiBold)
                }
            }

            HorizontalDivider()

            Text(
                text = "Focus Task Tag",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DefaultPresets.focusTags.forEach { tag ->
                    FlaplyGhostChip(
                        label = tag,
                        selected = tag.equals(currentTag, ignoreCase = true),
                        accentColor = accentColor,
                        textColor = MaterialTheme.colorScheme.onSurface,
                        onClick = { onSelectTag(tag) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = customTag,
                    onValueChange = { customTag = it },
                    label = { Text("Custom focus label") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                FlaplyGhostButton(
                    onClick = {
                        if (customTag.isNotBlank()) {
                            onSelectTag(customTag)
                            customTag = ""
                        }
                    },
                    enabled = customTag.isNotBlank(),
                    accentColor = accentColor,
                    isPrimary = true,
                    textColor = accentColor
                ) {
                    Text("Set", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusStatsBottomSheet(
    today: DailyFocusDay,
    last7Days: List<DailyFocusDay>,
    streakDays: Int,
    dailyGoalSessions: Int,
    totalCompleted: Int,
    accentColor: Color,
    onChangeGoal: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val goalProgress = if (dailyGoalSessions <= 0) 0f
    else (today.completedSessions.toFloat() / dailyGoalSessions.toFloat()).coerceIn(0f, 1f)
    val animatedGoal by animateFloatAsState(
        targetValue = goalProgress,
        animationSpec = tween(700, easing = FastOutSlowInEasing),
        label = "goalRing"
    )
    val maxMinutes = (last7Days.maxOfOrNull { it.focusMinutes } ?: 0).coerceAtLeast(30)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Focus Insights",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(accentColor.copy(alpha = 0.16f))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "$streakDays day streak",
                        color = accentColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }

            // Today's goal ring + key numbers
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Box(
                    modifier = Modifier.size(86.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
                    Canvas(modifier = Modifier.size(86.dp)) {
                        drawArc(
                            color = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = accentColor,
                            startAngle = -90f,
                            sweepAngle = 360f * animatedGoal,
                            useCenter = false,
                            style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    Text(
                        text = "${today.completedSessions}/$dailyGoalSessions",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "${today.focusMinutes} min focused today",
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                    Text(
                        text = "Lifetime sessions: $totalCompleted",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Text("Daily goal:", style = MaterialTheme.typography.labelMedium)
                        FlaplyGhostButton(
                            onClick = { if (dailyGoalSessions > 1) onChangeGoal(dailyGoalSessions - 1) },
                            accentColor = accentColor,
                            isPrimary = false,
                            textColor = MaterialTheme.colorScheme.onSurface,
                            cornerRadius = 10.dp,
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                            modifier = Modifier.size(32.dp)
                        ) { Text("-", fontWeight = FontWeight.Bold) }
                        Text("$dailyGoalSessions", fontWeight = FontWeight.Bold)
                        FlaplyGhostButton(
                            onClick = { if (dailyGoalSessions < 20) onChangeGoal(dailyGoalSessions + 1) },
                            accentColor = accentColor,
                            isPrimary = false,
                            textColor = MaterialTheme.colorScheme.onSurface,
                            cornerRadius = 10.dp,
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                            modifier = Modifier.size(32.dp)
                        ) { Text("+", fontWeight = FontWeight.Bold) }
                    }
                }
            }

            // 7-day bar chart
            Text("Last 7 Days (minutes)", fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom
            ) {
                last7Days.forEach { day ->
                    val fraction = (day.focusMinutes.toFloat() / maxMinutes.toFloat()).coerceIn(0.05f, 1f)
                    val animHeight by animateFloatAsState(
                        targetValue = if (day.focusMinutes == 0) 0.06f else fraction,
                        animationSpec = tween(600, easing = FastOutSlowInEasing),
                        label = "bar_${day.dateKey}"
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        if (day.focusMinutes > 0) {
                            Text(
                                text = "${day.focusMinutes}",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .width(18.dp)
                                .fillMaxHeight(animHeight * 0.72f)
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                .background(
                                    if (day.focusMinutes > 0) accentColor
                                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
                                )
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = day.shortLabel.take(3),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
