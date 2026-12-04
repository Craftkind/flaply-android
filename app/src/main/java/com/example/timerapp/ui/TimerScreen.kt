package com.example.timerapp.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.timerapp.model.AppMode
import com.example.timerapp.model.TimerRunState

@Composable
fun TimerScreen(
    viewModel: TimerViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    var showPresetsSheet by remember { mutableStateOf(false) }
    var showCustomizeSheet by remember { mutableStateOf(false) }

    val isFinished = state.runState == TimerRunState.FINISHED
    val display = remember(
        state.mode,
        state.clockEpochMs,
        state.remainingSeconds,
        state.runState,
        state.pomodoroPhase,
        state.pomodoroCycleIndex,
        state.completedPomodoros,
        state.selectedPomodoroPreset,
        state.selectedTimerPreset,
        state.appearance.use24HourClock,
        state.appearance.showSeconds
    ) {
        state.toFlipDisplay()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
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
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar: Mode Switcher + Customization & Presets buttons
            AnimatedVisibility(
                visible = state.controlsVisible || isFinished,
                enter = fadeIn(tween(240)) + slideInVertically { -it / 2 },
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
                        onSelectMode = viewModel::selectMode
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (state.mode != AppMode.CLOCK) {
                            IconButton(
                                onClick = { showPresetsSheet = true },
                                modifier = Modifier
                                    .size(42.dp)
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
                            onClick = { showCustomizeSheet = true },
                            modifier = Modifier
                                .size(42.dp)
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
                    (fadeIn(tween(280)) + scaleIn(initialScale = 0.96f, animationSpec = tween(280)))
                        .togetherWith(
                            fadeOut(tween(200)) + scaleOut(targetScale = 0.96f, animationSpec = tween(200))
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
                    isFinished = isFinished
                )
            }

            // Bottom Action Controls (shown for Pomodoro / Timer modes)
            AnimatedVisibility(
                visible = state.mode != AppMode.CLOCK && (state.controlsVisible || isFinished),
                enter = fadeIn(tween(240)) + slideInVertically { it / 2 },
                exit = fadeOut(tween(220)) + slideOutVertically { it / 2 }
            ) {
                TimerControlBar(
                    mode = state.mode,
                    runState = state.runState,
                    accentColor = state.appearance.accentColor,
                    cardColor = state.appearance.cardColor,
                    textColor = state.appearance.digitColor,
                    onStartOrResume = viewModel::startOrResume,
                    onPause = viewModel::pause,
                    onReset = viewModel::reset,
                    onAddOneMinute = viewModel::addOneMinute,
                    onSkipPhase = viewModel::skipPomodoroPhase,
                    onDismissAlarm = viewModel::dismissAlarm,
                    onOpenPresets = { showPresetsSheet = true }
                )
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
            val bg = if (selected) accentColor else Color.Transparent
            val fg = if (selected) Color.Black else textColor.copy(alpha = 0.78f)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(bg)
                    .clickable { onSelectMode(mode) }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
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
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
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
                    Text("Presets", fontWeight = FontWeight.SemiBold)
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
