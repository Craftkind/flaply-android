package com.example.timerapp.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.timerapp.model.AlertSource
import com.example.timerapp.model.AppPage
import com.example.timerapp.model.PomodoroPreset
import com.example.timerapp.model.TimerFormatter
import com.example.timerapp.model.TimerPreset
import com.example.timerapp.model.TimerRunState
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

@Composable
fun TimerScreen(
    viewModel: TimerViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val pagerState = rememberPagerState(
        initialPage = AppPage.CLOCK.index,
        pageCount = { AppPage.entries.size }
    )

    var showPomodoroIntro by remember { mutableStateOf(false) }
    var showPomodoroPresetsSheet by remember { mutableStateOf(false) }
    var showTimerPresetsSheet by remember { mutableStateOf(false) }
    var showAudioAndTagSheet by remember { mutableStateOf(false) }

    fun performHaptic() {
        if (state.appearance.hapticsEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        val page = AppPage.entries[pagerState.currentPage]
        viewModel.onPageChanged(page)
        if (page == AppPage.POMODORO && !state.appearance.hasSeenPomodoroIntro) {
            showPomodoroIntro = true
        }
    }

    val isRinging = state.ringingSource != null

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedBackgroundLayer(
            appearance = state.appearance,
            isFinished = isRinging
        )

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1
        ) { pageIndex ->
            val pageOffset = ((pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction)
                .absoluteValue.coerceIn(0f, 1f)
            val pageScale = 1f - (0.05f * pageOffset)
            val pageAlpha = 1f - (0.35f * pageOffset)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = pageScale
                        scaleY = pageScale
                        alpha = pageAlpha
                    }
            ) {
                when (AppPage.entries[pageIndex]) {
                    AppPage.SETTINGS -> {
                        FullScreenSettingsPage(
                            state = state,
                            onApplyTheme = viewModel::applyThemePreset,
                            onPickImage = viewModel::setCustomBackgroundImage,
                            onClearImage = viewModel::clearCustomBackgroundImage,
                            onUpdateAppearance = viewModel::updateAppearance,
                            onSelectAmbientSound = viewModel::updateAmbientSound,
                            onAmbientVolumeChange = viewModel::updateAmbientVolume,
                            onPreviewSound = viewModel::previewSystemSound,
                            onStopSoundPreview = viewModel::stopSoundPreview,
                            onSelectAlertSound = viewModel::setAlertSound,
                            onBackToClock = {
                                scope.launch { pagerState.animateScrollToPage(AppPage.CLOCK.index) }
                            }
                        )
                    }

                    AppPage.CLOCK -> {
                        FullScreenClockPage(
                            state = state,
                            onDigitFlip = viewModel::onDigitFlip,
                            onToggleControls = viewModel::toggleControlsVisibility,
                            onJumpToPage = { target ->
                                performHaptic()
                                scope.launch { pagerState.animateScrollToPage(target.index) }
                            }
                        )
                    }

                    AppPage.POMODORO -> {
                        FullScreenPomodoroPage(
                            state = state,
                            onDigitFlip = viewModel::onDigitFlip,
                            onToggleControls = viewModel::toggleControlsVisibility,
                            onSelectPreset = {
                                performHaptic()
                                viewModel.selectPomodoroPreset(it)
                            },
                            onStartOrResume = {
                                performHaptic()
                                viewModel.startOrResumePomodoro()
                            },
                            onPause = {
                                performHaptic()
                                viewModel.pausePomodoro()
                            },
                            onReset = {
                                performHaptic()
                                viewModel.resetPomodoro()
                            },
                            onAddOneMinute = {
                                performHaptic()
                                viewModel.addOneMinutePomodoro()
                            },
                            onSkipPhase = {
                                performHaptic()
                                viewModel.skipPomodoroPhase()
                            },
                            onOpenPresets = {
                                performHaptic()
                                showPomodoroPresetsSheet = true
                            },
                            onOpenTagAndSound = {
                                performHaptic()
                                showAudioAndTagSheet = true
                            },
                            onOpenHelp = {
                                performHaptic()
                                showPomodoroIntro = true
                            }
                        )
                    }

                    AppPage.TIMER -> {
                        FullScreenTimerPage(
                            state = state,
                            onDigitFlip = viewModel::onDigitFlip,
                            onToggleControls = viewModel::toggleControlsVisibility,
                            onSelectPreset = {
                                performHaptic()
                                viewModel.selectTimerPreset(it)
                            },
                            onStartOrResume = {
                                performHaptic()
                                viewModel.startOrResumeTimer()
                            },
                            onPause = {
                                performHaptic()
                                viewModel.pauseTimer()
                            },
                            onReset = {
                                performHaptic()
                                viewModel.resetTimer()
                            },
                            onAddOneMinute = {
                                performHaptic()
                                viewModel.addOneMinuteTimer()
                            },
                            onOpenCustom = {
                                performHaptic()
                                showTimerPresetsSheet = true
                            }
                        )
                    }

                    AppPage.ALARM -> {
                        FullScreenAlarmPage(
                            state = state,
                            onSaveAlarm = viewModel::saveAlarm,
                            onToggleAlarm = viewModel::toggleAlarm,
                            onDeleteAlarm = viewModel::deleteAlarm,
                            onPreviewSound = viewModel::previewSystemSound,
                            onStopSoundPreview = viewModel::stopSoundPreview
                        )
                    }
                }
            }
        }

        // Subtle top page indicator dots (Settings · Clock · Pomodoro · Timer · Alarm)
        val showDots = state.currentPage != AppPage.CLOCK || state.controlsVisible || pagerState.isScrollInProgress
        AnimatedVisibility(
            visible = showDots && !isRinging,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(220)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .safeDrawingPadding()
                .padding(top = 8.dp)
        ) {
            PageDotsIndicator(
                currentPageIndex = pagerState.currentPage,
                accentColor = state.appearance.accentColor,
                dotInactiveColor = state.appearance.digitColor.copy(alpha = 0.25f),
                onTapPage = { idx ->
                    performHaptic()
                    scope.launch { pagerState.animateScrollToPage(idx) }
                }
            )
        }

        // Global Ringing Alert Overlay (works across all pages!)
        AnimatedVisibility(
            visible = isRinging,
            enter = fadeIn(tween(220)) + slideInVertically { -it / 2 },
            exit = fadeOut(tween(200)) + slideOutVertically { -it / 2 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            ActiveAlertBanner(
                source = state.ringingSource,
                alarmLabel = state.ringingAlarm?.label,
                accentColor = state.appearance.accentColor,
                cardColor = state.appearance.cardColor,
                textColor = state.appearance.digitColor,
                onSnooze = {
                    performHaptic()
                    viewModel.snoozeRingingAlarm(5)
                },
                onDismiss = {
                    performHaptic()
                    viewModel.dismissActiveAlert()
                }
            )
        }
    }

    if (showPomodoroIntro) {
        PomodoroIntroDialog(
            accentColor = state.appearance.accentColor,
            onDismiss = {
                viewModel.markPomodoroIntroSeen()
                showPomodoroIntro = false
            }
        )
    }

    if (showPomodoroPresetsSheet) {
        PresetsBottomSheet(
            mode = AppPage.POMODORO,
            pomodoroPresets = state.pomodoro.presets,
            selectedPomodoro = state.pomodoro.selectedPreset,
            timerPresets = state.timer.presets,
            selectedTimer = state.timer.selectedPreset,
            onSelectPomodoro = viewModel::selectPomodoroPreset,
            onAddPomodoro = viewModel::addCustomPomodoroPreset,
            onDeletePomodoro = viewModel::deleteCustomPomodoroPreset,
            onSelectTimer = viewModel::selectTimerPreset,
            onSetCustomTimer = viewModel::setCustomTimerDuration,
            onDeleteTimer = viewModel::deleteCustomTimerPreset,
            onDismiss = { showPomodoroPresetsSheet = false }
        )
    }

    if (showTimerPresetsSheet) {
        PresetsBottomSheet(
            mode = AppPage.TIMER,
            pomodoroPresets = state.pomodoro.presets,
            selectedPomodoro = state.pomodoro.selectedPreset,
            timerPresets = state.timer.presets,
            selectedTimer = state.timer.selectedPreset,
            onSelectPomodoro = viewModel::selectPomodoroPreset,
            onAddPomodoro = viewModel::addCustomPomodoroPreset,
            onDeletePomodoro = viewModel::deleteCustomPomodoroPreset,
            onSelectTimer = viewModel::selectTimerPreset,
            onSetCustomTimer = viewModel::setCustomTimerDuration,
            onDeleteTimer = viewModel::deleteCustomTimerPreset,
            onDismiss = { showTimerPresetsSheet = false }
        )
    }

    if (showAudioAndTagSheet) {
        FocusAudioAndTagSheet(
            currentTag = state.focusTag,
            currentSound = state.appearance.ambientSound,
            volume = state.appearance.ambientVolume,
            accentColor = state.appearance.accentColor,
            onSelectTag = viewModel::setFocusTag,
            onSelectSound = viewModel::updateAmbientSound,
            onVolumeChange = viewModel::updateAmbientVolume,
            onDismiss = { showAudioAndTagSheet = false }
        )
    }
}

@Composable
private fun FullScreenClockPage(
    state: TimerUiState,
    onDigitFlip: () -> Unit,
    onToggleControls: () -> Unit,
    onJumpToPage: (AppPage) -> Unit
) {
    val display = remember(
        state.clockEpochMs,
        state.appearance.use24HourClock,
        state.appearance.showSeconds
    ) {
        state.clockFlipDisplay()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onToggleControls
            )
            .safeDrawingPadding()
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        FlipClockBoard(
            display = display,
            appearance = state.appearance,
            progress = null,
            isFinished = false,
            isFastTicking = false,
            onDigitFlip = onDigitFlip,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 18.dp)
        )

        // Show tiny unobtrusive live badge if Pomodoro or Timer is running in background!
        val pomoRunning = state.pomodoro.runState == TimerRunState.RUNNING
        val timerRunning = state.timer.runState == TimerRunState.RUNNING
        if (pomoRunning || timerRunning) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (pomoRunning) {
                    val (l, r, _) = TimerFormatter.splitCountdown(state.pomodoro.remainingSeconds)
                    RunningBackgroundPill(
                        label = "POMO $l:$r",
                        accentColor = state.appearance.accentColor,
                        cardColor = state.appearance.cardColor,
                        textColor = state.appearance.digitColor,
                        onClick = { onJumpToPage(AppPage.POMODORO) }
                    )
                }
                if (timerRunning) {
                    val (l, r, _) = TimerFormatter.splitCountdown(state.timer.remainingSeconds)
                    RunningBackgroundPill(
                        label = "TIMER $l:$r",
                        accentColor = state.appearance.accentColor,
                        cardColor = state.appearance.cardColor,
                        textColor = state.appearance.digitColor,
                        onClick = { onJumpToPage(AppPage.TIMER) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FullScreenPomodoroPage(
    state: TimerUiState,
    onDigitFlip: () -> Unit,
    onToggleControls: () -> Unit,
    onSelectPreset: (PomodoroPreset) -> Unit,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onReset: () -> Unit,
    onAddOneMinute: () -> Unit,
    onSkipPhase: () -> Unit,
    onOpenPresets: () -> Unit,
    onOpenTagAndSound: () -> Unit,
    onOpenHelp: () -> Unit
) {
    val display = remember(
        state.pomodoro,
        state.todayFocus,
        state.focusTag,
        state.appearance.dailyGoalSessions
    ) {
        state.pomodoroFlipDisplay()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onToggleControls
            )
            .safeDrawingPadding()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        AnimatedVisibility(
            visible = state.controlsVisible || state.pomodoro.runState == TimerRunState.FINISHED,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(200))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(state.appearance.cardColor.copy(alpha = 0.85f))
                        .clickable(onClick = onOpenTagAndSound)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.Tag,
                        contentDescription = null,
                        tint = state.appearance.accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = state.focusTag,
                        color = state.appearance.digitColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(
                        onClick = onOpenHelp,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(state.appearance.cardColor.copy(alpha = 0.85f))
                    ) {
                        Icon(
                            Icons.Rounded.Info,
                            contentDescription = "How Pomodoro works",
                            tint = state.appearance.digitColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onOpenPresets,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(state.appearance.cardColor.copy(alpha = 0.85f))
                    ) {
                        Icon(
                            Icons.Rounded.Tune,
                            contentDescription = "Pomodoro presets",
                            tint = state.appearance.digitColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        FlipClockBoard(
            display = display,
            appearance = state.appearance,
            progress = state.pomodoro.progress,
            isFinished = state.pomodoro.runState == TimerRunState.FINISHED,
            isFastTicking = state.pomodoro.totalSeconds < 3600L,
            onDigitFlip = onDigitFlip,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = 8.dp)
        )

        AnimatedVisibility(
            visible = state.controlsVisible || state.pomodoro.runState == TimerRunState.FINISHED,
            enter = fadeIn(tween(240)) + slideInVertically { it / 2 },
            exit = fadeOut(tween(200)) + slideOutVertically { it / 2 }
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state.pomodoro.runState == TimerRunState.IDLE) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                    ) {
                        state.pomodoro.presets.forEach { preset ->
                            QuickChip(
                                label = preset.name,
                                selected = preset.id == state.pomodoro.selectedPreset.id,
                                accentColor = state.appearance.accentColor,
                                cardColor = state.appearance.cardColor,
                                textColor = state.appearance.digitColor,
                                onClick = { onSelectPreset(preset) }
                            )
                        }
                        QuickChip(
                            label = "+ Custom",
                            selected = false,
                            accentColor = state.appearance.accentColor,
                            cardColor = state.appearance.cardColor,
                            textColor = state.appearance.digitColor,
                            onClick = onOpenPresets
                        )
                    }
                }

                CountdownButtonsRow(
                    runState = state.pomodoro.runState,
                    accentColor = state.appearance.accentColor,
                    cardColor = state.appearance.cardColor,
                    textColor = state.appearance.digitColor,
                    onStartOrResume = onStartOrResume,
                    onPause = onPause,
                    onReset = onReset,
                    onAddOneMinute = onAddOneMinute,
                    extraAction = {
                        FilledTonalButton(
                            onClick = onSkipPhase,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = state.appearance.cardColor.copy(alpha = 0.85f),
                                contentColor = state.appearance.digitColor
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Skip phase")
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun FullScreenTimerPage(
    state: TimerUiState,
    onDigitFlip: () -> Unit,
    onToggleControls: () -> Unit,
    onSelectPreset: (TimerPreset) -> Unit,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onReset: () -> Unit,
    onAddOneMinute: () -> Unit,
    onOpenCustom: () -> Unit
) {
    val display = remember(
        state.timer,
        state.clockEpochMs,
        state.appearance.use24HourClock
    ) {
        state.timerFlipDisplay()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onToggleControls
            )
            .safeDrawingPadding()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(Modifier.height(20.dp))

        FlipClockBoard(
            display = display,
            appearance = state.appearance,
            progress = state.timer.progress,
            isFinished = state.timer.runState == TimerRunState.FINISHED,
            isFastTicking = state.timer.totalSeconds < 3600L,
            onDigitFlip = onDigitFlip,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = 8.dp)
        )

        AnimatedVisibility(
            visible = state.controlsVisible || state.timer.runState == TimerRunState.FINISHED,
            enter = fadeIn(tween(240)) + slideInVertically { it / 2 },
            exit = fadeOut(tween(200)) + slideOutVertically { it / 2 }
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state.timer.runState == TimerRunState.IDLE) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                    ) {
                        state.timer.presets.forEach { preset ->
                            QuickChip(
                                label = preset.label,
                                selected = preset.id == state.timer.selectedPreset.id,
                                accentColor = state.appearance.accentColor,
                                cardColor = state.appearance.cardColor,
                                textColor = state.appearance.digitColor,
                                onClick = { onSelectPreset(preset) }
                            )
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

                CountdownButtonsRow(
                    runState = state.timer.runState,
                    accentColor = state.appearance.accentColor,
                    cardColor = state.appearance.cardColor,
                    textColor = state.appearance.digitColor,
                    onStartOrResume = onStartOrResume,
                    onPause = onPause,
                    onReset = onReset,
                    onAddOneMinute = onAddOneMinute,
                    extraAction = {
                        FilledTonalButton(
                            onClick = onOpenCustom,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = state.appearance.cardColor.copy(alpha = 0.85f),
                                contentColor = state.appearance.digitColor
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text("Custom", fontWeight = FontWeight.SemiBold)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun CountdownButtonsRow(
    runState: TimerRunState,
    accentColor: Color,
    cardColor: Color,
    textColor: Color,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onReset: () -> Unit,
    onAddOneMinute: () -> Unit,
    extraAction: @Composable () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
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
        extraAction()
    }
}

@Composable
private fun PageDotsIndicator(
    currentPageIndex: Int,
    accentColor: Color,
    dotInactiveColor: Color,
    onTapPage: (Int) -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppPage.entries.forEach { page ->
            val selected = page.index == currentPageIndex
            val width by animateDpAsState(
                targetValue = if (selected) 20.dp else 7.dp,
                animationSpec = tween(220),
                label = "dotWidth"
            )
            val color by animateColorAsState(
                targetValue = if (selected) accentColor else dotInactiveColor,
                animationSpec = tween(220),
                label = "dotColor"
            )
            Box(
                modifier = Modifier
                    .height(7.dp)
                    .width(width)
                    .clip(CircleShape)
                    .background(color)
                    .clickable { onTapPage(page.index) }
            )
        }
    }
}

@Composable
private fun RunningBackgroundPill(
    label: String,
    accentColor: Color,
    cardColor: Color,
    textColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(cardColor.copy(alpha = 0.86f))
            .border(1.dp, accentColor.copy(alpha = 0.5f), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(accentColor)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun ActiveAlertBanner(
    source: AlertSource?,
    alarmLabel: String?,
    accentColor: Color,
    cardColor: Color,
    textColor: Color,
    onSnooze: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        tonalElevation = 10.dp,
        color = cardColor,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, accentColor, RoundedCornerShape(20.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = accentColor)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = when (source) {
                        AlertSource.ALARM -> alarmLabel ?: "Alarm"
                        AlertSource.POMODORO -> "Pomodoro Complete!"
                        AlertSource.TIMER -> "Timer Complete!"
                        null -> ""
                    },
                    color = textColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (source == AlertSource.ALARM) {
                    FilledTonalButton(onClick = onSnooze) {
                        Icon(Icons.Rounded.Snooze, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("5m")
                    }
                }
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = Color.Black
                    )
                ) {
                    Icon(Icons.Rounded.NotificationsOff, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Stop", fontWeight = FontWeight.Bold)
                }
            }
        }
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
