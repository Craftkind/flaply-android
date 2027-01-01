package com.flaply.focus.ui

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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.flaply.focus.model.AppPage
import com.flaply.focus.model.DefaultPresets
import com.flaply.focus.model.PomodoroPreset
import com.flaply.focus.model.TimerFormatter
import com.flaply.focus.model.TimerPreset
import com.flaply.focus.model.contrastContentColor
import com.flaply.focus.model.readableAccentOnSurface

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PresetsBottomSheet(
    mode: AppPage,
    accentColor: Color,
    pomodoroPresets: List<PomodoroPreset>,
    selectedPomodoro: PomodoroPreset,
    hasRemovedBuiltInPomodoro: Boolean,
    timerPresets: List<TimerPreset>,
    selectedTimer: TimerPreset,
    hasRemovedBuiltInTimer: Boolean,
    onSelectPomodoro: (PomodoroPreset) -> Unit,
    onAddPomodoro: (name: String, focus: Int, shortBreak: Int, longBreak: Int, cycles: Int, colorHex: Long?) -> Unit,
    onUpdatePomodoroColor: (String, Long?) -> Unit,
    onDeletePomodoro: (String) -> Unit,
    onRestoreDefaultPomodoro: () -> Unit,
    onReorderPomodoro: (List<String>) -> Unit,
    onSelectTimer: (TimerPreset) -> Unit,
    onSetCustomTimer: (hours: Int, minutes: Int, seconds: Int, saveName: String?, colorHex: Long?) -> Unit,
    onUpdateTimerColor: (String, Long?) -> Unit,
    onDeleteTimer: (String) -> Unit,
    onRestoreDefaultTimer: () -> Unit,
    onReorderTimer: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current
    val onAccent = contrastContentColor(accentColor)
    val isLightSurface = MaterialTheme.colorScheme.surface.luminance() > 0.5f

    var editMode by remember { mutableStateOf(false) }
    var pendingDeletePomodoro by remember { mutableStateOf<PomodoroPreset?>(null) }
    var pendingDeleteTimer by remember { mutableStateOf<TimerPreset?>(null) }
    var editingColorPomodoro by remember { mutableStateOf<PomodoroPreset?>(null) }
    var editingColorTimer by remember { mutableStateOf<TimerPreset?>(null) }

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
                PresetSheetHeader(
                    title = "Pomodoro Presets",
                    hasPresets = pomodoroPresets.isNotEmpty(),
                    hasRemovedBuiltIns = hasRemovedBuiltInPomodoro,
                    editMode = editMode,
                    accentColor = accentColor,
                    onAccent = onAccent,
                    onRestoreDefaults = onRestoreDefaultPomodoro,
                    onToggleEdit = { editMode = !editMode }
                )

                if (editMode && pomodoroPresets.isNotEmpty()) {
                    Text(
                        text = "Tap a preset to pick its color • × to remove",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (pomodoroPresets.isEmpty()) {
                    EmptyPresetsCard(
                        accentColor = accentColor,
                        hasRemovedBuiltIns = hasRemovedBuiltInPomodoro,
                        onRestoreDefaults = onRestoreDefaultPomodoro
                    )
                } else {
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
                                    val showRemove = editMode
                                    val presetColor = preset.colorHex?.let { Color(it) }
                                    val tileAccent = presetColor ?: accentColor
                                    val readableAccent = readableAccentOnSurface(tileAccent, isLightSurface)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .zIndex(if (isDragging) 2f else 0f)
                                            .graphicsLayer {
                                                translationX = if (isDragging) dragX else 0f
                                                translationY = if (isDragging) dragY else 0f
                                                scaleX = if (isDragging) 1.04f else 1f
                                                scaleY = if (isDragging) 1.04f else 1f
                                            }
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(
                                                when {
                                                    selected -> tileAccent.copy(alpha = 0.20f)
                                                    presetColor != null -> presetColor.copy(alpha = 0.10f)
                                                    showRemove -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.14f)
                                                    else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                                                }
                                            )
                                            .border(
                                                width = if (selected || isDragging || showRemove) 1.5.dp else 1.dp,
                                                color = when {
                                                    selected || isDragging -> tileAccent
                                                    presetColor != null -> presetColor.copy(alpha = 0.45f)
                                                    showRemove -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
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
                                                if (editMode) {
                                                    editingColorPomodoro = preset
                                                } else {
                                                    onSelectPomodoro(preset)
                                                    onDismiss()
                                                }
                                            }
                                            .padding(horizontal = 14.dp, vertical = 12.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(end = if (showRemove) 28.dp else 0.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                                            ) {
                                                if (presetColor != null || editMode) {
                                                    PresetColorDot(
                                                        color = presetColor,
                                                        fallbackColor = accentColor,
                                                        sizeDp = 10
                                                    )
                                                }
                                                Text(
                                                    text = preset.name,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                            }
                                            Text(
                                                text = "${preset.focusMinutes}m / ${preset.shortBreakMinutes}m • ${preset.cyclesBeforeLongBreak}x",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (selected || presetColor != null) readableAccent
                                                else MaterialTheme.colorScheme.onSurfaceVariant,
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
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                CustomPomodoroCreator(
                    accentColor = accentColor,
                    onAccent = onAccent,
                    onCreate = { name, focus, shortB, longB, cycles, colorHex ->
                        onAddPomodoro(name, focus, shortB, longB, cycles, colorHex)
                        onDismiss()
                    }
                )
            } else {
                PresetSheetHeader(
                    title = "Timer Presets",
                    hasPresets = timerPresets.isNotEmpty(),
                    hasRemovedBuiltIns = hasRemovedBuiltInTimer,
                    editMode = editMode,
                    accentColor = accentColor,
                    onAccent = onAccent,
                    onRestoreDefaults = onRestoreDefaultTimer,
                    onToggleEdit = { editMode = !editMode }
                )

                if (editMode && timerPresets.isNotEmpty()) {
                    Text(
                        text = "Tap a preset to pick its color • × to remove",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (timerPresets.isEmpty()) {
                    EmptyPresetsCard(
                        accentColor = accentColor,
                        hasRemovedBuiltIns = hasRemovedBuiltInTimer,
                        onRestoreDefaults = onRestoreDefaultTimer
                    )
                } else {
                    // Split custom/named presets into roomy 2-column cards (zero truncation),
                    // and built-in plain durations into uniform single-line 42dp pill chips.
                    val savedPresets = remember(timerPresets) {
                        timerPresets.filter { preset ->
                            preset.isCustom ||
                                preset.colorHex != null ||
                                !preset.label.equals(
                                    TimerFormatter.formatDurationReadable(preset.durationSeconds),
                                    ignoreCase = true
                                )
                        }
                    }
                    val quickPresets = remember(timerPresets, savedPresets) {
                        val savedIds = savedPresets.map { it.id }.toSet()
                        timerPresets.filter { it.id !in savedIds }
                    }

                    var draggedTimerId by remember { mutableStateOf<String?>(null) }
                    var dragX by remember { mutableFloatStateOf(0f) }
                    var dragY by remember { mutableFloatStateOf(0f) }

                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (savedPresets.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Saved",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold
                                )
                                savedPresets.chunked(2).forEach { rowItems ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                                    ) {
                                        rowItems.forEach { preset ->
                                            val selected = preset.id == selectedTimer.id
                                            val isDragging = draggedTimerId == preset.id
                                            val showRemove = editMode
                                            val presetColor = preset.colorHex?.let { Color(it) }
                                            val tileAccent = presetColor ?: accentColor
                                            val readableAccent = readableAccentOnSurface(tileAccent, isLightSurface)
                                            val readable = TimerFormatter.formatDurationReadable(preset.durationSeconds)
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(58.dp)
                                                    .zIndex(if (isDragging) 2f else 0f)
                                                    .graphicsLayer {
                                                        translationX = if (isDragging) dragX else 0f
                                                        translationY = if (isDragging) dragY else 0f
                                                        scaleX = if (isDragging) 1.04f else 1f
                                                        scaleY = if (isDragging) 1.04f else 1f
                                                    }
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .background(
                                                        when {
                                                            selected -> tileAccent.copy(alpha = 0.20f)
                                                            presetColor != null -> presetColor.copy(alpha = 0.11f)
                                                            showRemove -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.14f)
                                                            else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                                                        }
                                                    )
                                                    .border(
                                                        width = if (selected || isDragging || showRemove) 1.5.dp else 1.dp,
                                                        color = when {
                                                            selected || isDragging -> tileAccent
                                                            presetColor != null -> presetColor.copy(alpha = 0.45f)
                                                            showRemove -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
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
                                                                        dragX > 150f -> 1
                                                                        dragX < -150f -> -1
                                                                        dragY > 110f -> 2
                                                                        dragY < -110f -> -2
                                                                        else -> 0
                                                                    }
                                                                    val target = (idx + delta).coerceIn(0, timerPresets.lastIndex)
                                                                    if (delta != 0 && target != idx) {
                                                                        val mutable = timerPresets.toMutableList()
                                                                        val moved = mutable.removeAt(idx)
                                                                        mutable.add(target, moved)
                                                                        if (delta == 1 || delta == -1) dragX -= delta * 150f
                                                                        if (delta == 2 || delta == -2) dragY -= (delta / 2) * 110f
                                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                        onReorderTimer(mutable.map { it.id })
                                                                    }
                                                                }
                                                            }
                                                        )
                                                    }
                                                    .clickable {
                                                        if (editMode) {
                                                            editingColorTimer = preset
                                                        } else {
                                                            onSelectTimer(preset)
                                                            onDismiss()
                                                        }
                                                    }
                                                    .padding(
                                                        start = 12.dp,
                                                        end = if (showRemove) 28.dp else 10.dp
                                                    ),
                                                contentAlignment = Alignment.CenterStart
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    if (presetColor != null || editMode) {
                                                        PresetColorDot(
                                                            color = presetColor,
                                                            fallbackColor = accentColor,
                                                            sizeDp = 8
                                                        )
                                                    }
                                                    Text(
                                                        text = preset.label,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 13.5.sp,
                                                        color = if (selected) readableAccent else MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(
                                                                if (selected) tileAccent.copy(alpha = 0.22f)
                                                                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                                                            )
                                                            .padding(horizontal = 7.dp, vertical = 3.dp)
                                                    ) {
                                                        Text(
                                                            text = readable,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = if (selected) readableAccent else MaterialTheme.colorScheme.onSurfaceVariant,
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
                                        repeat(2 - rowItems.size) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }

                        if (quickPresets.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (savedPresets.isNotEmpty()) {
                                    Text(
                                        text = "Quick Durations",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                quickPresets.chunked(3).forEach { rowItems ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        rowItems.forEach { preset ->
                                            val selected = preset.id == selectedTimer.id
                                            val showRemove = editMode
                                            val readable = TimerFormatter.formatDurationReadable(preset.durationSeconds)
                                            val readableAccent = readableAccentOnSurface(accentColor, isLightSurface)
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(42.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(
                                                        when {
                                                            selected -> accentColor.copy(alpha = 0.20f)
                                                            showRemove -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.14f)
                                                            else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                                                        }
                                                    )
                                                    .border(
                                                        width = if (selected || showRemove) 1.5.dp else 1.dp,
                                                        color = when {
                                                            selected -> accentColor
                                                            showRemove -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                                                            else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
                                                        },
                                                        shape = RoundedCornerShape(14.dp)
                                                    )
                                                    .clickable {
                                                        if (editMode) {
                                                            editingColorTimer = preset
                                                        } else {
                                                            onSelectTimer(preset)
                                                            onDismiss()
                                                        }
                                                    }
                                                    .padding(
                                                        start = 8.dp,
                                                        end = if (showRemove) 26.dp else 8.dp
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = readable,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.5.sp,
                                                    color = if (selected) readableAccent else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1
                                                )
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
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                CustomTimerCreator(
                    accentColor = accentColor,
                    onAccent = onAccent,
                    onApply = { h, m, s, saveName, colorHex ->
                        onSetCustomTimer(h, m, s, saveName, colorHex)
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
                if (pomodoroPresets.none { it.id != target.id }) {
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
                if (timerPresets.none { it.id != target.id }) {
                    editMode = false
                }
            },
            onDismiss = { pendingDeleteTimer = null }
        )
    }

    editingColorPomodoro?.let { target ->
        PresetColorPickerDialog(
            presetName = target.name,
            initialColorHex = target.colorHex,
            themeAccentColor = accentColor,
            onSave = { chosen ->
                onUpdatePomodoroColor(target.id, chosen)
                editingColorPomodoro = null
            },
            onDismiss = { editingColorPomodoro = null }
        )
    }

    editingColorTimer?.let { target ->
        PresetColorPickerDialog(
            presetName = target.label,
            initialColorHex = target.colorHex,
            themeAccentColor = accentColor,
            onSave = { chosen ->
                onUpdateTimerColor(target.id, chosen)
                editingColorTimer = null
            },
            onDismiss = { editingColorTimer = null }
        )
    }
}

@Composable
private fun PresetSheetHeader(
    title: String,
    hasPresets: Boolean,
    hasRemovedBuiltIns: Boolean,
    editMode: Boolean,
    accentColor: Color,
    onAccent: Color,
    onRestoreDefaults: () -> Unit,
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
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (hasRemovedBuiltIns && (editMode || !hasPresets)) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                        .clickable(onClick = onRestoreDefaults)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Restore,
                        contentDescription = "Restore default presets",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Restore",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            if (hasPresets) {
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
}

@Composable
private fun EmptyPresetsCard(
    accentColor: Color,
    hasRemovedBuiltIns: Boolean,
    onRestoreDefaults: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f), RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "No presets left",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Create a custom preset below or bring back the built-in defaults.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (hasRemovedBuiltIns) {
            FlaplyGhostButton(
                onClick = onRestoreDefaults,
                accentColor = accentColor,
                isPrimary = true,
                textColor = accentColor,
                cornerRadius = 12.dp,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                Text("Restore Defaults", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun PresetColorDot(
    color: Color?,
    fallbackColor: Color,
    sizeDp: Int
) {
    if (color != null) {
        Box(
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .background(color)
                .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f), CircleShape)
        )
    } else {
        Box(
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .border(1.5.dp, fallbackColor.copy(alpha = 0.65f), CircleShape)
        )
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
                .size(26.dp)
                .clip(CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.TopEnd
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.92f)),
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
}

@Composable
private fun PresetColorSwatchRow(
    selectedColorHex: Long?,
    themeAccentColor: Color,
    onSelectColor: (Long?) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val defaultSelected = selectedColorHex == null
        Box(
            modifier = Modifier
                .height(34.dp)
                .clip(RoundedCornerShape(50))
                .background(
                    if (defaultSelected) themeAccentColor.copy(alpha = 0.20f)
                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                )
                .border(
                    width = if (defaultSelected) 1.5.dp else 1.dp,
                    color = if (defaultSelected) themeAccentColor else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(50)
                )
                .clickable { onSelectColor(null) }
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Palette,
                    contentDescription = null,
                    tint = if (defaultSelected) themeAccentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Theme",
                    fontSize = 12.sp,
                    fontWeight = if (defaultSelected) FontWeight.Bold else FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        DefaultPresets.presetColorChoices.forEach { hex ->
            val swatch = Color(hex)
            val isSelected = selectedColorHex == hex
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(swatch)
                    .border(
                        width = if (isSelected) 2.5.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.22f),
                        shape = CircleShape
                    )
                    .clickable { onSelectColor(hex) },
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected color",
                        tint = contrastContentColor(swatch),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PresetColorPickerDialog(
    presetName: String,
    initialColorHex: Long?,
    themeAccentColor: Color,
    onSave: (Long?) -> Unit,
    onDismiss: () -> Unit
) {
    var chosenHex by remember(presetName, initialColorHex) { mutableStateOf(initialColorHex) }
    val previewColor = chosenHex?.let { Color(it) } ?: themeAccentColor

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Color for \"$presetName\"",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Pick a color to spot this preset at a glance, or keep Theme default.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                PresetColorSwatchRow(
                    selectedColorHex = chosenHex,
                    themeAccentColor = themeAccentColor,
                    onSelectColor = { chosenHex = it }
                )
            }
        },
        confirmButton = {
            FlaplyGhostButton(
                onClick = { onSave(chosenHex) },
                accentColor = previewColor,
                isPrimary = true,
                textColor = previewColor,
                cornerRadius = 12.dp
            ) {
                Text("Save", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
            }
        },
        dismissButton = {
            FlaplyGhostButton(
                onClick = onDismiss,
                accentColor = themeAccentColor,
                isPrimary = false,
                textColor = MaterialTheme.colorScheme.onSurface,
                cornerRadius = 12.dp
            ) {
                Text("Cancel", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    )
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
            FlaplyGhostButton(
                onClick = onConfirm,
                accentColor = MaterialTheme.colorScheme.error,
                isPrimary = true,
                textColor = MaterialTheme.colorScheme.error,
                cornerRadius = 12.dp
            ) {
                Text("Delete", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
            }
        },
        dismissButton = {
            FlaplyGhostButton(
                onClick = onDismiss,
                accentColor = MaterialTheme.colorScheme.onSurface,
                isPrimary = false,
                textColor = MaterialTheme.colorScheme.onSurface,
                cornerRadius = 12.dp
            ) {
                Text("Cancel", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
private fun CustomPomodoroCreator(
    accentColor: Color,
    onAccent: Color,
    onCreate: (String, Int, Int, Int, Int, Long?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var focus by remember { mutableIntStateOf(30) }
    var shortBreak by remember { mutableIntStateOf(5) }
    var longBreak by remember { mutableIntStateOf(15) }
    var cycles by remember { mutableIntStateOf(4) }
    var selectedColorHex by remember { mutableStateOf<Long?>(null) }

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

        Text(
            text = "Preset color",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        PresetColorSwatchRow(
            selectedColorHex = selectedColorHex,
            themeAccentColor = accentColor,
            onSelectColor = { selectedColorHex = it }
        )

        val buttonBg = selectedColorHex?.let { Color(it) } ?: accentColor
        FlaplyGhostButton(
            onClick = { onCreate(name, focus, shortBreak, longBreak, cycles, selectedColorHex) },
            accentColor = buttonBg,
            isPrimary = true,
            textColor = buttonBg,
            cornerRadius = 14.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Text("Save & Use Preset", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun CustomTimerCreator(
    accentColor: Color,
    onAccent: Color,
    onApply: (Int, Int, Int, String?, Long?) -> Unit
) {
    var hours by remember { mutableIntStateOf(0) }
    var minutes by remember { mutableIntStateOf(10) }
    var seconds by remember { mutableIntStateOf(0) }
    var saveAsPreset by remember { mutableStateOf(false) }
    var presetName by remember { mutableStateOf("") }
    var selectedColorHex by remember { mutableStateOf<Long?>(null) }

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
            FlaplyGhostSwitch(checked = saveAsPreset, onCheckedChange = { saveAsPreset = it }, accentColor = accentColor)
        }
        if (saveAsPreset) {
            OutlinedTextField(
                value = presetName,
                onValueChange = { presetName = it },
                label = { Text("Preset label (e.g., Tea 4m)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = "Preset color",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            PresetColorSwatchRow(
                selectedColorHex = selectedColorHex,
                themeAccentColor = accentColor,
                onSelectColor = { selectedColorHex = it }
            )
        }
        val total = hours * 3600 + minutes * 60 + seconds
        val buttonBg = if (saveAsPreset && selectedColorHex != null) {
            Color(selectedColorHex!!)
        } else {
            accentColor
        }
        FlaplyGhostButton(
            onClick = {
                val label = if (saveAsPreset) {
                    presetName.ifBlank { TimerFormatter.formatDurationReadable(total) }
                } else null
                onApply(hours, minutes, seconds, label, if (saveAsPreset) selectedColorHex else null)
            },
            enabled = total > 0,
            accentColor = buttonBg,
            isPrimary = true,
            textColor = buttonBg,
            cornerRadius = 14.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (saveAsPreset) "Save & Set Timer" else "Set Timer", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}
