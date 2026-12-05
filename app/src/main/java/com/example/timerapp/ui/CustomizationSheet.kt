package com.example.timerapp.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.timerapp.model.AppPage
import com.example.timerapp.model.PomodoroPreset
import com.example.timerapp.model.TimerFormatter
import com.example.timerapp.model.TimerPreset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PresetsBottomSheet(
    mode: AppPage,
    accentColor: Color,
    pomodoroPresets: List<PomodoroPreset>,
    selectedPomodoro: PomodoroPreset,
    timerPresets: List<TimerPreset>,
    selectedTimer: TimerPreset,
    onSelectPomodoro: (PomodoroPreset) -> Unit,
    onAddPomodoro: (name: String, focus: Int, shortBreak: Int, longBreak: Int, cycles: Int) -> Unit,
    onDeletePomodoro: (String) -> Unit,
    onReorderPomodoro: (List<String>) -> Unit,
    onSelectTimer: (TimerPreset) -> Unit,
    onSetCustomTimer: (hours: Int, minutes: Int, seconds: Int, saveName: String?) -> Unit,
    onDeleteTimer: (String) -> Unit,
    onReorderTimer: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current
    val onAccent = if (accentColor.luminance() > 0.45f) Color.Black else Color.White

    var editMode by remember { mutableStateOf(false) }
    var pendingDeletePomodoro by remember { mutableStateOf<PomodoroPreset?>(null) }
    var pendingDeleteTimer by remember { mutableStateOf<TimerPreset?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (mode == AppPage.POMODORO) {
                val hasCustom = pomodoroPresets.any { it.isCustom }
                PresetSheetHeader(
                    title = "Pomodoro Presets",
                    hasCustom = hasCustom,
                    editMode = editMode,
                    accentColor = accentColor,
                    onAccent = onAccent,
                    onToggleEdit = { editMode = !editMode }
                )

                // Sleek 2-column bento grid with hold-to-drag reordering
                var draggedId by remember { mutableStateOf<String?>(null) }
                var dragX by remember { mutableFloatStateOf(0f) }
                var dragY by remember { mutableFloatStateOf(0f) }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    pomodoroPresets.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { preset ->
                                val selected = preset.id == selectedPomodoro.id
                                val isDragging = draggedId == preset.id
                                val showRemove = editMode && preset.isCustom
                                val tileAlpha by animateFloatAsState(
                                    targetValue = if (editMode && !preset.isCustom) 0.52f else 1f,
                                    label = "pomoTileAlpha"
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .zIndex(if (isDragging) 2f else 0f)
                                        .graphicsLayer {
                                            translationX = if (isDragging) dragX else 0f
                                            translationY = if (isDragging) dragY else 0f
                                            scaleX = if (isDragging) 1.04f else 1f
                                            scaleY = if (isDragging) 1.04f else 1f
                                            alpha = tileAlpha
                                        }
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(
                                            when {
                                                showRemove -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.22f)
                                                selected -> accentColor.copy(alpha = 0.18f)
                                                else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                                            }
                                        )
                                        .border(
                                            width = if (selected || isDragging || showRemove) 1.5.dp else 1.dp,
                                            color = when {
                                                showRemove -> MaterialTheme.colorScheme.error.copy(alpha = 0.65f)
                                                selected || isDragging -> accentColor
                                                else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
                                            },
                                            shape = RoundedCornerShape(18.dp)
                                        )
                                        .pointerInput(preset.id, pomodoroPresets) {
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = {
                                                    draggedId = preset.id
                                                    dragX = 0f
                                                    dragY = 0f
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                },
                                                onDragEnd = {
                                                    draggedId = null
                                                    dragX = 0f
                                                    dragY = 0f
                                                },
                                                onDragCancel = {
                                                    draggedId = null
                                                    dragX = 0f
                                                    dragY = 0f
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    dragX += dragAmount.x
                                                    dragY += dragAmount.y
                                                    val idx = pomodoroPresets.indexOfFirst { it.id == preset.id }
                                                    if (idx >= 0) {
                                                        val delta = when {
                                                            dragX > 160f -> 1
                                                            dragX < -160f -> -1
                                                            dragY > 140f -> 2
                                                            dragY < -140f -> -2
                                                            else -> 0
                                                        }
                                                        val target = (idx + delta).coerceIn(0, pomodoroPresets.lastIndex)
                                                        if (delta != 0 && target != idx) {
                                                            val mutable = pomodoroPresets.toMutableList()
                                                            val moved = mutable.removeAt(idx)
                                                            mutable.add(target, moved)
                                                            if (delta == 1 || delta == -1) dragX -= delta * 160f
                                                            if (delta == 2 || delta == -2) dragY -= (delta / 2) * 140f
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            onReorderPomodoro(mutable.map { it.id })
                                                        }
                                                    }
                                                }
                                            )
                                        }
                                        .clickable {
                                            if (showRemove) {
                                                pendingDeletePomodoro = preset
                                            } else if (!editMode) {
                                                onSelectPomodoro(preset)
                                                onDismiss()
                                            }
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(end = if (showRemove) 26.dp else 0.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = preset.name,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${preset.focusMinutes}m / ${preset.shortBreakMinutes}m • ${preset.cyclesBeforeLongBreak}x",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    PresetRemoveBadge(
                                        visible = showRemove,
                                        onClick = { pendingDeletePomodoro = preset },
                                        modifier = Modifier.align(Alignment.TopEnd)
                                    )
                                }
                            }
                            if (rowItems.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                CustomPomodoroCreator(
                    accentColor = accentColor,
                    onAccent = onAccent,
                    onCreate = { name, focus, shortB, longB, cycles ->
                        onAddPomodoro(name, focus, shortB, longB, cycles)
                        onDismiss()
                    }
                )
            } else {
                val hasCustom = timerPresets.any { it.isCustom }
                PresetSheetHeader(
                    title = "Timer Presets",
                    hasCustom = hasCustom,
                    editMode = editMode,
                    accentColor = accentColor,
                    onAccent = onAccent,
                    onToggleEdit = { editMode = !editMode }
                )

                // Sleek 3-column bento pill grid with hold-to-drag reordering
                var draggedTimerId by remember { mutableStateOf<String?>(null) }
                var dragX by remember { mutableFloatStateOf(0f) }
                var dragY by remember { mutableFloatStateOf(0f) }

                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    timerPresets.chunked(3).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            rowItems.forEach { preset ->
                                val selected = preset.id == selectedTimer.id
                                val isDragging = draggedTimerId == preset.id
                                val showRemove = editMode && preset.isCustom
                                val readable = TimerFormatter.formatDurationReadable(preset.durationSeconds)
                                val tileAlpha by animateFloatAsState(
                                    targetValue = if (editMode && !preset.isCustom) 0.52f else 1f,
                                    label = "timerTileAlpha"
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .zIndex(if (isDragging) 2f else 0f)
                                        .graphicsLayer {
                                            translationX = if (isDragging) dragX else 0f
                                            translationY = if (isDragging) dragY else 0f
                                            scaleX = if (isDragging) 1.05f else 1f
                                            scaleY = if (isDragging) 1.05f else 1f
                                            alpha = tileAlpha
                                        }
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            when {
                                                showRemove -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.22f)
                                                selected -> accentColor.copy(alpha = 0.18f)
                                                else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                                            }
                                        )
                                        .border(
                                            width = if (selected || isDragging || showRemove) 1.5.dp else 1.dp,
                                            color = when {
                                                showRemove -> MaterialTheme.colorScheme.error.copy(alpha = 0.65f)
                                                selected || isDragging -> accentColor
                                                else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
                                            },
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                        .pointerInput(preset.id, timerPresets) {
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = {
                                                    draggedTimerId = preset.id
                                                    dragX = 0f
                                                    dragY = 0f
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                },
                                                onDragEnd = {
                                                    draggedTimerId = null
                                                    dragX = 0f
                                                    dragY = 0f
                                                },
                                                onDragCancel = {
                                                    draggedTimerId = null
                                                    dragX = 0f
                                                    dragY = 0f
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    dragX += dragAmount.x
                                                    dragY += dragAmount.y
                                                    val idx = timerPresets.indexOfFirst { it.id == preset.id }
                                                    if (idx >= 0) {
                                                        val delta = when {
                                                            dragX > 125f -> 1
                                                            dragX < -125f -> -1
                                                            dragY > 110f -> 3
                                                            dragY < -110f -> -3
                                                            else -> 0
                                                        }
                                                        val target = (idx + delta).coerceIn(0, timerPresets.lastIndex)
                                                        if (delta != 0 && target != idx) {
                                                            val mutable = timerPresets.toMutableList()
                                                            val moved = mutable.removeAt(idx)
                                                            mutable.add(target, moved)
                                                            if (delta == 1 || delta == -1) dragX -= delta * 125f
                                                            if (delta == 3 || delta == -3) dragY -= (delta / 3) * 110f
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            onReorderTimer(mutable.map { it.id })
                                                        }
                                                    }
                                                }
                                            )
                                        }
                                        .clickable {
                                            if (showRemove) {
                                                pendingDeleteTimer = preset
                                            } else if (!editMode) {
                                                onSelectTimer(preset)
                                                onDismiss()
                                            }
                                        }
                                        .padding(
                                            start = 10.dp,
                                            end = if (showRemove) 26.dp else 10.dp,
                                            top = 12.dp,
                                            bottom = 12.dp
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = preset.label,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = if (selected) accentColor else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (!preset.label.equals(readable, ignoreCase = true)) {
                                            Text(
                                                text = readable,
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    PresetRemoveBadge(
                                        visible = showRemove,
                                        onClick = { pendingDeleteTimer = preset },
                                        modifier = Modifier.align(Alignment.TopEnd)
                                    )
                                }
                            }
                            repeat(3 - rowItems.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                CustomTimerCreator(
                    accentColor = accentColor,
                    onAccent = onAccent,
                    onApply = { h, m, s, saveName ->
                        onSetCustomTimer(h, m, s, saveName)
                        onDismiss()
                    }
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    pendingDeletePomodoro?.let { target ->
        DeletePresetConfirmDialog(
            presetName = target.name,
            onConfirm = {
                onDeletePomodoro(target.id)
                pendingDeletePomodoro = null
                if (pomodoroPresets.count { it.isCustom && it.id != target.id } == 0) {
                    editMode = false
                }
            },
            onDismiss = { pendingDeletePomodoro = null }
        )
    }

    pendingDeleteTimer?.let { target ->
        DeletePresetConfirmDialog(
            presetName = target.label,
            onConfirm = {
                onDeleteTimer(target.id)
                pendingDeleteTimer = null
                if (timerPresets.count { it.isCustom && it.id != target.id } == 0) {
                    editMode = false
                }
            },
            onDismiss = { pendingDeleteTimer = null }
        )
    }
}

@Composable
private fun PresetSheetHeader(
    title: String,
    hasCustom: Boolean,
    editMode: Boolean,
    accentColor: Color,
    onAccent: Color,
    onToggleEdit: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        if (hasCustom) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (editMode) accentColor
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                    )
                    .clickable(onClick = onToggleEdit)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = if (editMode) Icons.Rounded.Check else Icons.Rounded.Edit,
                    contentDescription = if (editMode) "Done editing presets" else "Edit presets",
                    tint = if (editMode) onAccent else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (editMode) "Done" else "Edit",
                    color = if (editMode) onAccent else MaterialTheme.colorScheme.onSurface,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun PresetRemoveBadge(
    visible: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(
            initialScale = 0.6f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            )
        ),
        exit = fadeOut() + scaleOut(targetScale = 0.6f),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.error.copy(alpha = 0.90f))
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Delete preset",
                tint = MaterialTheme.colorScheme.onError,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}

@Composable
private fun DeletePresetConfirmDialog(
    presetName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Delete preset?",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text("Are you sure you want to delete \"$presetName\"?")
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Text("Delete", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun CustomPomodoroCreator(
    accentColor: Color,
    onAccent: Color,
    onCreate: (String, Int, Int, Int, Int) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var focus by remember { mutableIntStateOf(30) }
    var shortBreak by remember { mutableIntStateOf(5) }
    var longBreak by remember { mutableIntStateOf(15) }
    var cycles by remember { mutableIntStateOf(4) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Create Custom Pomodoro",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Preset name (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            WheelRollerPicker(
                label = "Focus",
                value = focus,
                range = 1..180,
                accentColor = accentColor,
                width = 74.dp,
                padTwoDigits = false,
                suffix = "m"
            ) { focus = it }
            WheelRollerPicker(
                label = "Short",
                value = shortBreak,
                range = 1..60,
                accentColor = accentColor,
                width = 74.dp,
                padTwoDigits = false,
                suffix = "m"
            ) { shortBreak = it }
            WheelRollerPicker(
                label = "Long",
                value = longBreak,
                range = 1..90,
                accentColor = accentColor,
                width = 74.dp,
                padTwoDigits = false,
                suffix = "m"
            ) { longBreak = it }
            WheelRollerPicker(
                label = "Rounds",
                value = cycles,
                range = 1..10,
                accentColor = accentColor,
                width = 68.dp,
                padTwoDigits = false,
                suffix = "x"
            ) { cycles = it }
        }

        Button(
            onClick = { onCreate(name, focus, shortBreak, longBreak, cycles) },
            colors = ButtonDefaults.buttonColors(
                containerColor = accentColor,
                contentColor = onAccent
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Save & Use Preset", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun CustomTimerCreator(
    accentColor: Color,
    onAccent: Color,
    onApply: (Int, Int, Int, String?) -> Unit
) {
    var hours by remember { mutableIntStateOf(0) }
    var minutes by remember { mutableIntStateOf(10) }
    var seconds by remember { mutableIntStateOf(0) }
    var saveAsPreset by remember { mutableStateOf(false) }
    var presetName by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.animateContentSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Custom Duration",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            WheelRollerPicker("Hours", hours, 0..23, accentColor) { hours = it }
            WheelRollerPicker("Minutes", minutes, 0..59, accentColor) { minutes = it }
            WheelRollerPicker("Seconds", seconds, 0..59, accentColor) { seconds = it }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Save to presets")
            Switch(checked = saveAsPreset, onCheckedChange = { saveAsPreset = it })
        }
        if (saveAsPreset) {
            OutlinedTextField(
                value = presetName,
                onValueChange = { presetName = it },
                label = { Text("Preset label (e.g., Tea 4m)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        val total = hours * 3600 + minutes * 60 + seconds
        Button(
            onClick = {
                val label = if (saveAsPreset) {
                    presetName.ifBlank { TimerFormatter.formatDurationReadable(total) }
                } else null
                onApply(hours, minutes, seconds, label)
            },
            enabled = total > 0,
            colors = ButtonDefaults.buttonColors(
                containerColor = accentColor,
                contentColor = onAccent
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (saveAsPreset) "Save & Set Timer" else "Set Timer", fontWeight = FontWeight.Bold)
        }
    }
}
