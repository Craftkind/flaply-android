package com.example.timerapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.timerapp.model.AlarmEntry
import com.example.timerapp.model.SystemSoundItem
import com.example.timerapp.model.TimerFormatter
import java.util.Calendar

@Composable
fun FullScreenAlarmPage(
    state: TimerUiState,
    onSaveAlarm: (AlarmEntry) -> Unit,
    onToggleAlarm: (String, Boolean) -> Unit,
    onDeleteAlarm: (String) -> Unit,
    onPreviewSound: (String?) -> Unit,
    onStopSoundPreview: () -> Unit
) {
    val appearance = state.appearance
    val textColor = appearance.digitColor
    val cardBg = appearance.cardColor.copy(alpha = 0.88f)
    val accent = appearance.accentColor

    var editingAlarm by remember { mutableStateOf<AlarmEntry?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 680.dp)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Alarms",
                    color = textColor,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Black
                )
                val activeCount = state.alarms.count { it.enabled }
                Text(
                    text = if (activeCount == 0) "No active alarms — rest easy"
                    else "$activeCount armed • rings even when closed",
                    color = textColor.copy(alpha = 0.68f),
                    fontSize = 12.sp
                )
            }

            Button(
                onClick = {
                    editingAlarm = null
                    showEditor = true
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = Color.Black
                ),
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Add",
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        if (state.alarms.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Rounded.Alarm,
                        contentDescription = null,
                        tint = textColor.copy(alpha = 0.4f),
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "All quiet here. Tap + Add to set a wake-up.",
                        color = textColor.copy(alpha = 0.68f),
                        fontSize = 15.sp
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(state.alarms, key = { it.id }) { alarm ->
                    val (timeText, suffix) = alarm.formattedTime(appearance.use24HourClock)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(cardBg)
                            .clickable {
                                editingAlarm = alarm
                                showEditor = true
                            }
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = timeText,
                                    color = if (alarm.enabled) textColor else textColor.copy(alpha = 0.45f),
                                    fontSize = 36.sp,
                                    fontWeight = FontWeight.Black
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = suffix,
                                    color = if (alarm.enabled) accent else textColor.copy(alpha = 0.4f),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(bottom = 5.dp)
                                )
                            }
                            Text(
                                text = "${alarm.label} • ${alarm.repeatSummary()}",
                                color = textColor.copy(alpha = 0.78f),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = alarm.soundTitle,
                                color = textColor.copy(alpha = 0.55f),
                                fontSize = 11.sp
                            )
                        }

                        IconButton(onClick = { onDeleteAlarm(alarm.id) }) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete alarm",
                                tint = textColor.copy(alpha = 0.55f)
                            )
                        }
                        Switch(
                            checked = alarm.enabled,
                            onCheckedChange = { onToggleAlarm(alarm.id, it) }
                        )
                    }
                }
            }
        }
    }
    }

    if (showEditor) {
        AlarmEditorBottomSheet(
            initialAlarm = editingAlarm,
            systemSounds = state.systemSounds,
            accentColor = accent,
            onPreviewSound = onPreviewSound,
            onStopSoundPreview = onStopSoundPreview,
            onSave = {
                onSaveAlarm(it)
                showEditor = false
            },
            onDismiss = { showEditor = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AlarmEditorBottomSheet(
    initialAlarm: AlarmEntry?,
    systemSounds: List<SystemSoundItem>,
    accentColor: Color,
    onPreviewSound: (String?) -> Unit,
    onStopSoundPreview: () -> Unit,
    onSave: (AlarmEntry) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var hour by remember { mutableIntStateOf(initialAlarm?.hour ?: 7) }
    var minute by remember { mutableIntStateOf(initialAlarm?.minute ?: 0) }
    var label by remember { mutableStateOf(initialAlarm?.label ?: "Alarm") }
    var repeatDays by remember { mutableStateOf(initialAlarm?.repeatDays ?: emptySet()) }
    var soundUri by remember { mutableStateOf(initialAlarm?.soundUri) }
    var soundTitle by remember { mutableStateOf(initialAlarm?.soundTitle ?: "Default System Alarm") }
    var vibrate by remember { mutableStateOf(initialAlarm?.vibrate ?: true) }
    var showSoundPicker by remember { mutableStateOf(false) }

    val dayChips = listOf(
        Calendar.SUNDAY to "S",
        Calendar.MONDAY to "M",
        Calendar.TUESDAY to "T",
        Calendar.WEDNESDAY to "W",
        Calendar.THURSDAY to "T",
        Calendar.FRIDAY to "F",
        Calendar.SATURDAY to "S"
    )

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
            Text(
                text = if (initialAlarm == null) "New Alarm" else "Edit Alarm",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                WheelRollerPicker(
                    label = "Hour",
                    value = hour,
                    range = 0..23,
                    accentColor = accentColor,
                    width = 92.dp,
                    itemHeight = 44.dp
                ) { hour = it }
                Text(
                    text = ":",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                )
                WheelRollerPicker(
                    label = "Minute",
                    value = minute,
                    range = 0..59,
                    accentColor = accentColor,
                    width = 92.dp,
                    itemHeight = 44.dp
                ) { minute = it }
            }

            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                label = { Text("Alarm label") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("Repeat Days", fontWeight = FontWeight.SemiBold)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                dayChips.forEach { (calDay, short) ->
                    val selected = calDay in repeatDays
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) accentColor
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .border(
                                width = 1.dp,
                                color = if (selected) accentColor else Color.Transparent,
                                shape = CircleShape
                            )
                            .clickable {
                                repeatDays = if (selected) repeatDays - calDay else repeatDays + calDay
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = short,
                            color = if (selected) Color.Black else MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                    .clickable { showSoundPicker = true }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = accentColor)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Alarm Sound", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text(soundTitle, style = MaterialTheme.typography.bodySmall)
                }
                Text("Pick", color = accentColor, fontWeight = FontWeight.Bold)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Vibrate", fontWeight = FontWeight.Medium)
                Switch(checked = vibrate, onCheckedChange = { vibrate = it })
            }

            Button(
                onClick = {
                    onSave(
                        AlarmEntry(
                            id = initialAlarm?.id ?: "alarm_${System.currentTimeMillis()}",
                            hour = hour,
                            minute = minute,
                            label = label.trim().ifEmpty { "Alarm" },
                            enabled = true,
                            repeatDays = repeatDays,
                            soundUri = soundUri,
                            soundTitle = soundTitle,
                            vibrate = vibrate
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = Color.Black
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Alarm", fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (showSoundPicker) {
        SystemSoundPickerSheet(
            title = "Alarm Sound",
            currentUri = soundUri,
            systemSounds = systemSounds,
            accentColor = accentColor,
            onPreview = onPreviewSound,
            onStopPreview = onStopSoundPreview,
            onSelectSound = { uri, title ->
                soundUri = uri
                soundTitle = title ?: "System Sound"
            },
            onDismiss = { showSoundPicker = false }
        )
    }
}
