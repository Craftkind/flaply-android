package com.example.timerapp.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.timerapp.model.AmbientSoundType
import com.example.timerapp.model.AppMode
import com.example.timerapp.model.TimerRunState

@Composable
fun TimerScreen(
    viewModel: TimerViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val haptic = LocalHapticFeedback.current

    var showPresetsSheet by remember { mutableStateOf(false) }
    var showCustomizeSheet by remember { mutableStateOf(false) }
    var showStatsSheet by remember { mutableStateOf(false) }
    var showAudioSheet by remember { mutableStateOf(false) }

    fun performHaptic() {
        if (state.appearance.hapticsEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    val isFinished = state.runState == TimerRunState.FINISHED
    val display = remember(
        state.mode,
        state.clockEpochMs,
        state.remainingSeconds,
        state.runState,
        state.pomodoroPhase,
        state.pomodoroCycleIndex,
        state.todayFocus,
        state.focusTag,
        state.selectedPomodoroPreset,
        state.selectedTimerPreset,
        state.appearance.use24HourClock,
        state.appearance.showSeconds,
        state.appearance.dailyGoalSessions
    ) {
        state.toFlipDisplay()
    }

    var dragAccumulator by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { dragAccumulator = 0f },
                    onDragEnd = {
                        if (dragAccumulator < -90f) {
                            performHaptic()
                            viewModel.cycleMode(forward = true)
                        } else if (dragAccumulator > 90f) {
                            performHaptic()
                            viewModel.cycleMode(forward = false)
                        }
                        dragAccumulator = 0f
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        dragAccumulator += dragAmount
                    }
                )
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                viewModel.toggleControlsVisibility()
            }
    ) {
        AnimatedBackgroundLayer(
            appearance = state.appearance,
            isFinished = isFinished
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar: Mode Switcher + Soundscape, Stats, Presets, Theme buttons
            AnimatedVisibility(
                visible = state.controlsVisible || isFinished,
                enter = fadeIn(tween(260)) + slideInVertically { -it / 2 },
                exit = fadeOut(tween(220)) + slideOutVertically { -it / 2 }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ModePillSwitcher(
                        selectedMode = state.mode,
                        accentColor = state.appearance.accentColor,
                        cardColor = state.appearance.cardColor,
                        textColor = state.appearance.digitColor,
                        onSelectMode = {
                            performHaptic()
                            viewModel.selectMode(it)
                        }
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val audioActive = state.appearance.ambientSound != AmbientSoundType.NONE
                        IconButton(
                            onClick = {
                                performHaptic()
                                showAudioSheet = true
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    if (audioActive) state.appearance.accentColor
                                    else state.appearance.cardColor.copy(alpha = 0.85f)
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = "Soundscapes & Task",
                                tint = if (audioActive) Color.Black else state.appearance.digitColor
                            )
                        }

                        IconButton(
                            onClick = {
                                performHaptic()
                                showStatsSheet = true
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(state.appearance.cardColor.copy(alpha = 0.85f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BarChart,
                                contentDescription = "Focus Stats",
                                tint = state.appearance.digitColor
                            )
                        }

                        if (state.mode != AppMode.CLOCK) {
                            IconButton(
                                onClick = {
                                    performHaptic()
                                    showPresetsSheet = true
                                },
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(state.appearance.cardColor.copy(alpha = 0.85f))
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = "Presets",
                                    tint = state.appearance.digitColor
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                performHaptic()
                                showCustomizeSheet = true
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(state.appearance.cardColor.copy(alpha = 0.85f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = "Customize background",
                                tint = state.appearance.digitColor
                            )
                        }
                    }
                }
            }

            // Center Flip-Clock Board with smooth transition between modes
            AnimatedContent(
                targetState = state.mode,
                transitionSpec = {
                    (fadeIn(tween(320)) + scaleIn(initialScale = 0.95f, animationSpec = tween(320)))
                        .togetherWith(
                            fadeOut(tween(220)) + scaleOut(targetScale = 0.95f, animationSpec = tween(220))
                        )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 8.dp),
                label = "modeBoardTransition"
            ) { mode ->
                FlipClockBoard(
                    display = display,
                    appearance = state.appearance,
                    progress = if (mode == AppMode.CLOCK) null else state.progress,
                    isFinished = isFinished,
                    isFastTicking = mode != AppMode.CLOCK && state.totalDurationSeconds < 3600L,
                    onDigitFlip = viewModel::onDigitFlip
                )
            }

            // Quick presets strip + Bottom Action Controls
            AnimatedVisibility(
                visible = state.mode != AppMode.CLOCK && (state.controlsVisible || isFinished),
                enter = fadeIn(tween(260)) + slideInVertically { it / 2 },
                exit = fadeOut(tween(220)) + slideOutVertically { it / 2 }
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (state.runState == TimerRunState.IDLE) {
                        QuickPresetStrip(
                            mode = state.mode,
                            state = state,
                            onSelectPomodoro = {
                                performHaptic()
                                viewModel.selectPomodoroPreset(it)
                            },
                            onSelectTimer = {
                                performHaptic()
                                viewModel.selectTimerPreset(it)
                            },
                            onOpenCustom = {
                                performHaptic()
                                showPresetsSheet = true
                            }
                        )
                    }

                    TimerControlBar(
                        mode = state.mode,
                        runState = state.runState,
                        accentColor = state.appearance.accentColor,
                        cardColor = state.appearance.cardColor,
                        textColor = state.appearance.digitColor,
                        onStartOrResume = {
                            performHaptic()
                            viewModel.startOrResume()
                        },
                        onPause = {
                            performHaptic()
                            viewModel.pause()
                        },
                        onReset = {
                            performHaptic()
                            viewModel.reset()
                        },
                        onAddOneMinute = {
                            performHaptic()
                            viewModel.addOneMinute()
                        },
                        onSkipPhase = {
                            performHaptic()
                            viewModel.skipPomodoroPhase()
                        },
                        onDismissAlarm = {
                            performHaptic()
                            viewModel.dismissAlarm()
                        },
                        onOpenPresets = {
                            performHaptic()
                            showPresetsSheet = true
                        }
                    )
                }
            }
        }
    }

    if (showPresetsSheet && state.mode != AppMode.CLOCK) {
        PresetsBottomSheet(
            mode = state.mode,
            pomodoroPresets = state.pomodoroPresets,
            selectedPomodoro = state.selectedPomodoroPreset,
            timerPresets = state.timerPresets,
            selectedTimer = state.selectedTimerPreset,
            onSelectPomodoro = viewModel::selectPomodoroPreset,
            onAddPomodoro = viewModel::addCustomPomodoroPreset,
            onDeletePomodoro = viewModel::deleteCustomPomodoroPreset,
            onSelectTimer = viewModel::selectTimerPreset,
            onSetCustomTimer = viewModel::setCustomTimerDuration,
            onDeleteTimer = viewModel::deleteCustomTimerPreset,
            onDismiss = { showPresetsSheet = false }
        )
    }

    if (showCustomizeSheet) {
        CustomizationBottomSheet(
            appearance = state.appearance,
            onApplyTheme = viewModel::applyThemePreset,
            onPickImage = viewModel::setCustomBackgroundImage,
            onClearImage = viewModel::clearCustomBackgroundImage,
            onUpdateAppearance = viewModel::updateAppearance,
            onDismiss = { showCustomizeSheet = false }
        )
    }

    if (showAudioSheet) {
        FocusAudioAndTagSheet(
            currentTag = state.focusTag,
            currentSound = state.appearance.ambientSound,
            volume = state.appearance.ambientVolume,
            accentColor = state.appearance.accentColor,
            onSelectTag = viewModel::setFocusTag,
            onSelectSound = viewModel::updateAmbientSound,
            onVolumeChange = viewModel::updateAmbientVolume,
            onDismiss = { showAudioSheet = false }
        )
    }

    if (showStatsSheet) {
        FocusStatsBottomSheet(
            today = state.todayFocus,
            last7Days = state.last7DaysFocus,
            streakDays = state.streakDays,
            dailyGoalSessions = state.appearance.dailyGoalSessions,
            totalCompleted = state.completedPomodoros,
            accentColor = state.appearance.accentColor,
            onChangeGoal = { goal ->
                viewModel.updateAppearance { it.copy(dailyGoalSessions = goal) }
            },
            onDismiss = { showStatsSheet = false }
        )
    }
}

@Composable
private fun QuickPresetStrip(
    mode: AppMode,
    state: TimerUiState,
    onSelectPomodoro: (com.example.timerapp.model.PomodoroPreset) -> Unit,
    onSelectTimer: (com.example.timerapp.model.TimerPreset) -> Unit,
    onOpenCustom: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        if (mode == AppMode.POMODORO) {
            state.pomodoroPresets.forEach { preset ->
                QuickChip(
                    label = preset.name,
                    selected = preset.id == state.selectedPomodoroPreset.id,
                    accentColor = state.appearance.accentColor,
                    cardColor = state.appearance.cardColor,
                    textColor = state.appearance.digitColor,
                    onClick = { onSelectPomodoro(preset) }
                )
            }
        } else {
            state.timerPresets.forEach { preset ->
                QuickChip(
                    label = preset.label,
                    selected = preset.id == state.selectedTimerPreset.id,
                    accentColor = state.appearance.accentColor,
                    cardColor = state.appearance.cardColor,
                    textColor = state.appearance.digitColor,
                    onClick = { onSelectTimer(preset) }
                )
            }
        }
        QuickChip(
            label = "+ Custom",
            selected = false,
            accentColor = state.appearance.accentColor,
            cardColor = state.appearance.cardColor,
            textColor = state.appearance.digitColor,
            onClick = onOpenCustom
        )
    }
}

@Composable
private fun QuickChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    cardColor: Color,
    textColor: Color,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (selected) accentColor else cardColor.copy(alpha = 0.85f),
        animationSpec = tween(220),
        label = "chipBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) Color.Black else textColor.copy(alpha = 0.86f),
        animationSpec = tween(220),
        label = "chipFg"
    )
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(
                width = 1.dp,
                color = if (selected) accentColor else textColor.copy(alpha = 0.14f),
                shape = RoundedCornerShape(50)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun ModePillSwitcher(
    selectedMode: AppMode,
    accentColor: Color,
    cardColor: Color,
    textColor: Color,
    onSelectMode: (AppMode) -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(cardColor.copy(alpha = 0.85f))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AppMode.entries.forEach { mode ->
            val selected = mode == selectedMode
            val bg by animateColorAsState(
                targetValue = if (selected) accentColor else Color.Transparent,
                animationSpec = tween(240),
                label = "modeBg"
            )
            val fg by animateColorAsState(
                targetValue = if (selected) Color.Black else textColor.copy(alpha = 0.78f),
                animationSpec = tween(240),
                label = "modeFg"
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(bg)
                    .clickable { onSelectMode(mode) }
                    .padding(horizontal = 13.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = mode.label,
                    color = fg,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun TimerControlBar(
    mode: AppMode,
    runState: TimerRunState,
    accentColor: Color,
    cardColor: Color,
    textColor: Color,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onReset: () -> Unit,
    onAddOneMinute: () -> Unit,
    onSkipPhase: () -> Unit,
    onDismissAlarm: () -> Unit,
    onOpenPresets: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (runState == TimerRunState.FINISHED) {
            SpringActionButton(
                onClick = onDismissAlarm,
                containerColor = accentColor,
                contentColor = Color.Black
            ) {
                Icon(Icons.Rounded.NotificationsOff, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Stop Alarm", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(12.dp))
            FilledTonalButton(
                onClick = onReset,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = cardColor.copy(alpha = 0.85f),
                    contentColor = textColor
                )
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Reset")
                Spacer(Modifier.width(6.dp))
                Text("Reset")
            }
        } else {
            FilledTonalButton(
                onClick = onReset,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = cardColor.copy(alpha = 0.85f),
                    contentColor = textColor
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Reset")
            }

            Spacer(Modifier.width(10.dp))

            val isRunning = runState == TimerRunState.RUNNING
            SpringActionButton(
                onClick = if (isRunning) onPause else onStartOrResume,
                containerColor = accentColor,
                contentColor = Color.Black
            ) {
                Icon(
                    imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isRunning) "Pause" else "Start"
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = when (runState) {
                        TimerRunState.RUNNING -> "Pause"
                        TimerRunState.PAUSED -> "Resume"
                        else -> "Start"
                    },
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.width(10.dp))

            FilledTonalButton(
                onClick = onAddOneMinute,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = cardColor.copy(alpha = 0.85f),
                    contentColor = textColor
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("1m", fontWeight = FontWeight.SemiBold)
            }

            Spacer(Modifier.width(8.dp))

            if (mode == AppMode.POMODORO) {
                FilledTonalButton(
                    onClick = onSkipPhase,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = cardColor.copy(alpha = 0.85f),
                        contentColor = textColor
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Skip phase")
                }
            } else {
                FilledTonalButton(
                    onClick = onOpenPresets,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = cardColor.copy(alpha = 0.85f),
                        contentColor = textColor
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text("Custom", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun SpringActionButton(
    onClick: () -> Unit,
    containerColor: Color,
    contentColor: Color,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "buttonSpring"
    )

    Button(
        onClick = onClick,
        interactionSource = interactionSource,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        shape = RoundedCornerShape(50),
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 12.dp),
        modifier = Modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
    ) {
        content()
    }
}
