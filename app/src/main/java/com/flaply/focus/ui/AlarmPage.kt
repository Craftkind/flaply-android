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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import com.flaply.focus.ui.theme.JetBrainsMonoFontFamily
import com.flaply.focus.ui.theme.SpaceGroteskFontFamily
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
                    text = if (activeCount == 0) "No active alarms. Rest easy."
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
                    AnimatedDeleteContainer(
                        itemKey = alarm.id,
                        promptText = "Delete alarm?",
                        iconTint = textColor.copy(alpha = 0.58f),
                        hapticsEnabled = appearance.hapticsEnabled,
                        onConfirmedDelete = { onDeleteAlarm(alarm.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(cardBg)
                            .border(1.dp, textColor.copy(alpha = 0.08f), RoundedCornerShape(20.dp))
                            .clickable {
                                editingAlarm = alarm
                                showEditor = true
                            }
                            .padding(horizontal = 18.dp, vertical = 14.dp)
                    ) { deleteBtn ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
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

                            deleteBtn()
                            Spacer(Modifier.width(10.dp))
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
    var label by remember { mutableStateOf(initialAlarm?.label ?: "Morning Wake") }
    var repeatDays by remember { mutableStateOf(initialAlarm?.repeatDays ?: emptySet()) }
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

    val countdownText = remember(hour, minute, onlyOnce, repeatDays) {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (onlyOnce || repeatDays.isEmpty()) {
            if (!target.after(now)) target.add(Calendar.DAY_OF_YEAR, 1)
        } else {
            var checked = 0
            while (checked < 8 && (!target.after(now) || target.get(Calendar.DAY_OF_WEEK) !in repeatDays)) {
                target.add(Calendar.DAY_OF_YEAR, 1)
                checked++
            }
        }
        val diffMin = ((target.timeInMillis - now.timeInMillis).coerceAtLeast(0L) + 59_999L) / 60_000L
        val d = diffMin / (24 * 60)
        val h = (diffMin % (24 * 60)) / 60
        val m = diffMin % 60
        when {
            d > 0 -> "IN ${d}D ${h}H"
            h > 0 -> "IN ${h}H ${m.toString().padStart(2, '0')}M"
            else -> "IN ${m}M"
        }
    }

    val displayHourText = if (use24Hour) {
        hour.toString().padStart(2, '0')
    } else {
        hour24To12(hour).hour.toString().padStart(2, '0')
    }
    val displayMinText = minute.toString().padStart(2, '0')
    val displaySuffix = if (hour >= 12) "PM" else "AM"

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF070C12),
        contentColor = Color(0xFFF4F6FA),
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top bar: Cancel + live countdown
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "CANCEL",
                    color = Color.White.copy(alpha = 0.48f),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                )
                Text(
                    text = countdownText,
                    color = accentColor,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp
                )
            }

            // Hero readout
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "$displayHourText:$displayMinText",
                        color = Color(0xFFF4F6FA),
                        fontFamily = SpaceGroteskFontFamily,
                        fontSize = 42.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-1).sp,
                        lineHeight = 42.sp
                    )
                    if (!use24Hour) {
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = displaySuffix,
                            color = accentColor,
                            fontFamily = SpaceGroteskFontFamily,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(bottom = 5.dp)
                        )
                    }
                }
                Text(
                    text = if (initialAlarm == null) "NEW ALARM" else "EDIT ALARM",
                    color = Color.White.copy(alpha = 0.40f),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 9.5.sp,
                    letterSpacing = 1.6.sp
                )
            }

            // 3-Column Roller Drum: Hour : Minute | AM/PM Roller
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (use24Hour) {
                    WheelRollerPicker(
                        label = "",
                        value = hour,
                        range = 0..23,
                        accentColor = accentColor,
                        width = 86.dp,
                        itemHeight = 42.dp
                    ) { hour = it }
                } else {
                    val hour12 = hour24To12(hour)
                    WheelRollerPicker(
                        label = "",
                        value = hour12.hour,
                        range = 1..12,
                        accentColor = accentColor,
                        width = 82.dp,
                        itemHeight = 42.dp
                    ) { pickedHour ->
                        hour = hour12To24(pickedHour, hour >= 12)
                    }
                }
                Text(
                    text = ":",
                    color = accentColor,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                WheelRollerPicker(
                    label = "",
                    value = minute,
                    range = 0..59,
                    accentColor = accentColor,
                    width = 82.dp,
                    itemHeight = 42.dp
                ) { minute = it }
                if (!use24Hour) {
                    Spacer(Modifier.width(10.dp))
                    WheelRollerPicker(
                        label = "",
                        value = if (hour >= 12) 1 else 0,
                        range = 0..1,
                        labels = listOf("AM", "PM"),
                        accentColor = accentColor,
                        width = 68.dp,
                        itemHeight = 42.dp
                    ) { idx ->
                        hour = hour12To24(hour24To12(hour).hour, idx == 1)
                    }
                }
            }

            // Sleek capsule label input
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.045f))
                    .border(1.dp, Color.White.copy(alpha = 0.11f), RoundedCornerShape(50))
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                if (label.isEmpty()) {
                    Text(
                        text = "Alarm label",
                        color = Color.White.copy(alpha = 0.34f),
                        fontSize = 13.5.sp
                    )
                }
                BasicTextField(
                    value = label,
                    onValueChange = { label = it },
                    singleLine = true,
                    cursorBrush = SolidColor(accentColor),
                    textStyle = androidx.compose.ui.text.TextStyle(
                        color = Color(0xFFF4F6FA),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Floating segmented Once / Repeat capsule
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.04f))
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(50))
                    .padding(4.dp)
            ) {
                listOf(true to "Once", false to "Repeat").forEach { (isOnceOption, text) ->
                    val active = onlyOnce == isOnceOption
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .background(if (active) accentColor.copy(alpha = 0.16f) else Color.Transparent)
                            .border(
                                width = 1.dp,
                                color = if (active) accentColor.copy(alpha = 0.45f) else Color.Transparent,
                                shape = RoundedCornerShape(50)
                            )
                            .clickable {
                                onlyOnce = isOnceOption
                                if (isOnceOption) repeatDays = emptySet()
                            }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = text,
                            color = if (active) accentColor else Color.White.copy(alpha = 0.44f),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Hairline circular day stamps
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val chipGap = 4.dp
                val chipSize = ((maxWidth - chipGap * 6f) / 7f).coerceAtMost(40.dp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    dayChips.forEach { (calDay, short) ->
                        val selected = !onlyOnce && calDay in repeatDays
                        Box(
                            modifier = Modifier
                                .size(chipSize)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        selected -> accentColor.copy(alpha = 0.16f)
                                        else -> Color.White.copy(alpha = 0.03f)
                                    }
                                )
                                .border(
                                    width = 1.dp,
                                    color = when {
                                        selected -> accentColor.copy(alpha = 0.56f)
                                        else -> Color.White.copy(alpha = 0.10f)
                                    },
                                    shape = CircleShape
                                )
                                .clickable {
                                    if (onlyOnce) onlyOnce = false
                                    repeatDays = if (selected) repeatDays - calDay else repeatDays + calDay
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = short,
                                color = when {
                                    selected -> accentColor
                                    onlyOnce -> Color.White.copy(alpha = 0.28f)
                                    else -> Color.White.copy(alpha = 0.55f)
                                },
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Combined Sound + Vibrate floating capsule dock
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.04f))
                    .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(50))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showSoundPicker = true }
                        .padding(end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = soundTitle,
                        color = Color.White.copy(alpha = 0.84f),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Vibrate",
                        color = Color.White.copy(alpha = 0.50f),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.5.sp
                    )
                    FlaplyGhostSwitch(checked = vibrate, onCheckedChange = { vibrate = it }, accentColor = accentColor)
                }
            }

            // Bottom-Glow Save Alarm pill
            FlaplyGhostButton(
                onClick = {
                    onSave(
                        AlarmEntry(
                            id = initialAlarm?.id ?: "alarm_${System.currentTimeMillis()}",
                            hour = hour,
                            minute = minute,
                            label = label.trim().ifEmpty { "Alarm" },
                            enabled = true,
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
                cornerRadius = 50.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Save Alarm",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(8.dp))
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
