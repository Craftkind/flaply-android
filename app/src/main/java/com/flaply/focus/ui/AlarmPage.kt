package com.flaply.focus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flaply.focus.model.AlarmEntry
import com.flaply.focus.model.AlarmRepeatPreset
import com.flaply.focus.model.SystemSoundItem
import com.flaply.focus.model.TimerFormatter
import com.flaply.focus.model.hour12To24
import com.flaply.focus.model.hour24To12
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

            FlaplyGhostButton(
                onClick = {
                    editingAlarm = null
                    showEditor = true
                },
                accentColor = accent,
                isPrimary = true,
                textColor = accent,
                cornerRadius = 14.dp,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(
                    text = "Add",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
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
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = suffix,
                                    color = if (alarm.enabled) accent else textColor.copy(alpha = 0.4f),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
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
                        FlaplyGhostSwitch(
                            checked = alarm.enabled,
                            onCheckedChange = { onToggleAlarm(alarm.id, it) },
                            accentColor = accent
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
            use24Hour = appearance.use24HourClock,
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
    use24Hour: Boolean,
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
    // "Only once" is the default for a new alarm, and any saved empty repeat set reopens as Only once.
    var onlyOnce by remember { mutableStateOf(initialAlarm?.repeatDays.isNullOrEmpty()) }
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
                if (use24Hour) {
                    WheelRollerPicker(
                        label = "Hour",
                        value = hour,
                        range = 0..23,
                        accentColor = accentColor,
                        width = 92.dp,
                        itemHeight = 44.dp
                    ) { hour = it }
                } else {
                    val hour12 = hour24To12(hour)
                    WheelRollerPicker(
                        label = "Hour",
                        value = hour12.hour,
                        range = 1..12,
                        accentColor = accentColor,
                        width = 92.dp,
                        itemHeight = 44.dp
                    ) { pickedHour ->
                        hour = hour12To24(pickedHour, hour >= 12)
                    }
                }
                Text(
                    text = ":",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
                )
                WheelRollerPicker(
                    label = "Minute",
                    value = minute,
                    range = 0..59,
                    accentColor = accentColor,
                    width = 92.dp,
                    itemHeight = 44.dp
                ) { minute = it }
                if (!use24Hour) {
                    AmPmSelector(
                        isPm = hour >= 12,
                        accentColor = accentColor,
                        modifier = Modifier.padding(top = 22.dp, start = 10.dp)
                    ) { pm ->
                        hour = hour12To24(hour24To12(hour).hour, pm)
                    }
                }
            }

            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                label = { Text("Alarm label") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("Repeat", fontWeight = FontWeight.SemiBold)
            RepeatModeSelector(
                onlyOnce = onlyOnce,
                accentColor = accentColor,
                onOnlyOnce = {
                    onlyOnce = true
                    repeatDays = emptySet()
                },
                onRepeatDays = { onlyOnce = false }
            )
            if (!onlyOnce && repeatDays.isEmpty()) {
                Text(
                    text = "Tap the days you want it to repeat",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val chipGap = 4.dp
                val chipWidth = ((maxWidth - chipGap * 6f) / 7f).coerceAtMost(48.dp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    dayChips.forEach { (calDay, short) ->
                        val selected = !onlyOnce && calDay in repeatDays
                        val chipShape = CircleShape
                        Box(
                            modifier = Modifier
                                .size(width = chipWidth, height = 48.dp)
                                .clickable(enabled = !onlyOnce) {
                                    repeatDays = if (selected) repeatDays - calDay else repeatDays + calDay
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(chipShape)
                                    .background(
                                        when {
                                            onlyOnce -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                            selected -> accentColor
                                            else -> MaterialTheme.colorScheme.surfaceVariant
                                        }
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (selected) accentColor else Color.Transparent,
                                        shape = chipShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = short,
                                    color = when {
                                        onlyOnce -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)
                                        selected -> Color.Black
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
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
                FlaplyGhostSwitch(checked = vibrate, onCheckedChange = { vibrate = it }, accentColor = accentColor)
            }

            FlaplyGhostButton(
                onClick = {
                    onSave(
                        AlarmEntry(
                            id = initialAlarm?.id ?: "alarm_${System.currentTimeMillis()}",
                            hour = hour,
                            minute = minute,
                            label = label.trim().ifEmpty { "Alarm" },
                            enabled = true,
                            // Repeat on days with no day tapped falls back to Only once.
                            repeatDays = if (onlyOnce || repeatDays.isEmpty()) emptySet() else repeatDays,
                            soundUri = soundUri,
                            soundTitle = soundTitle,
                            vibrate = vibrate
                        )
                    )
                },
                accentColor = accentColor,
                isPrimary = true,
                textColor = accentColor,
                cornerRadius = 14.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Alarm", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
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

@Composable
private fun AmPmSelector(
    isPm: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onSelect: (Boolean) -> Unit
) {
    val options = listOf(false to "AM", true to "PM")
    Column(
        modifier = modifier
            .height(132.dp)
            .selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        options.forEach { (pm, label) ->
            val selected = pm == isPm
            val shape = RoundedCornerShape(14.dp)
            Box(
                modifier = Modifier
                    .width(56.dp)
                    .height(48.dp)
                    .clip(shape)
                    .background(
                        if (selected) accentColor else MaterialTheme.colorScheme.surfaceVariant
                    )
                    .border(
                        width = 1.dp,
                        color = if (selected) accentColor
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
                        shape = shape
                    )
                    .selectable(
                        selected = selected,
                        role = Role.RadioButton,
                        onClick = { onSelect(pm) }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = if (selected) Color.Black else MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.6.sp
                )
            }
        }
    }
}

@Composable
private fun RepeatModeSelector(
    onlyOnce: Boolean,
    accentColor: Color,
    onOnlyOnce: () -> Unit,
    onRepeatDays: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        RepeatModeSegment(
            label = "Only once",
            selected = onlyOnce,
            accentColor = accentColor,
            modifier = Modifier.weight(1f),
            onClick = onOnlyOnce
        )
        RepeatModeSegment(
            label = "Repeat on days",
            selected = !onlyOnce,
            accentColor = accentColor,
            modifier = Modifier.weight(1f),
            onClick = onRepeatDays
        )
    }
}

@Composable
private fun RepeatModeSegment(
    label: String,
    selected: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .background(
                if (selected) accentColor else MaterialTheme.colorScheme.surfaceVariant
            )
            .border(
                width = 1.dp,
                color = if (selected) accentColor else Color.Transparent,
                shape = shape
            )
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) Color.Black else MaterialTheme.colorScheme.onSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false
        )
    }
}
