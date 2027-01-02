package com.flaply.focus.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.animation.core.Animatable
import com.flaply.focus.ui.theme.JetBrainsMonoFontFamily
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flaply.focus.alarm.TimerOverlayService
import com.flaply.focus.model.AlertSource
import com.flaply.focus.model.AppPage
import com.flaply.focus.model.PomodoroPreset
import com.flaply.focus.model.TimerFormatter
import com.flaply.focus.model.TimerPreset
import com.flaply.focus.model.TimerRunState
import com.flaply.focus.model.contrastContentColor
import com.flaply.focus.update.FlaplyUpdateManager
import com.flaply.focus.update.RisingLiquidUpdateCapsule
import com.flaply.focus.update.UpdateState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.absoluteValue

@Composable
fun TimerScreen(
    viewModel: TimerViewModel = viewModel(),
    requestedPage: AppPage? = null,
    onConsumeRequestedPage: () -> Unit = {},
    onGuideVisibilityChanged: (Boolean) -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val pagerState = rememberPagerState(
        initialPage = AppPage.CLOCK.index,
        pageCount = { AppPage.entries.size }
    )

    val jumpAlpha = remember { androidx.compose.animation.core.Animatable(1f) }
    val quickJumpToPage: (AppPage) -> Unit = { target ->
        scope.launch {
            val delta = abs(target.index - pagerState.currentPage)
            if (delta == 0) return@launch
            if (delta > 1) {
                jumpAlpha.snapTo(0.66f)
                pagerState.scrollToPage(target.index)
                jumpAlpha.animateTo(1f, tween(durationMillis = 140, easing = FastOutSlowInEasing))
            } else {
                pagerState.animateScrollToPage(target.index)
            }
        }
    }

    LaunchedEffect(requestedPage) {
        val target = requestedPage ?: return@LaunchedEffect
        quickJumpToPage(target)
        onConsumeRequestedPage()
    }

    var showPomodoroIntro by remember { mutableStateOf(false) }
    var showOverlayPrompt by remember { mutableStateOf(false) }
    var showPomodoroPresetsSheet by remember { mutableStateOf(false) }
    var showTimerPresetsSheet by remember { mutableStateOf(false) }
    var showAudioAndTagSheet by remember { mutableStateOf(false) }
    var replayGestureGuide by remember { mutableStateOf(false) }

    // HUD triggers are shared flows so per-frame pinch updates never recompose TimerScreen.
    val brightnessHudTrigger = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 8) }
    val scaleHudTrigger = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 8) }

    val liveScaleState = remember { mutableFloatStateOf(state.appearance.clockScale) }
    val liveBrightnessState = remember { mutableFloatStateOf(state.appearance.screenBrightness) }
    var isTwoFingerActive by remember { mutableStateOf(false) }

    LaunchedEffect(state.appearance.clockScale, isTwoFingerActive) {
        if (!isTwoFingerActive) {
            liveScaleState.floatValue = state.appearance.clockScale
        }
    }

    LaunchedEffect(state.appearance.screenBrightness, isTwoFingerActive) {
        if (!isTwoFingerActive) {
            liveBrightnessState.floatValue = state.appearance.screenBrightness
        }
    }

    fun applyLiveWindowBrightness(value: Float) {
        val window = (context as? Activity)?.window ?: return
        val resolved = if (value < 0f) {
            WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        } else {
            value.coerceIn(0.02f, 1.0f)
        }
        window.attributes = window.attributes.apply {
            screenBrightness = resolved
        }
    }

    fun maybePromptOverlayPermission() {
        if (!state.appearance.hasSeenOverlayPrompt && !TimerOverlayService.canDrawOverlays(context)) {
            showOverlayPrompt = true
        }
    }

    fun performTapHaptic() {
        if (state.appearance.hapticsEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    fun performLongPressHaptic() {
        if (state.appearance.hapticsEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    var scrubberWakeTrigger by remember { mutableIntStateOf(0) }
    var showWhatsNew by remember { mutableStateOf(false) }

    LaunchedEffect(pagerState.currentPage, pagerState.isScrollInProgress) {
        val page = AppPage.entries[pagerState.currentPage]
        viewModel.onPageChanged(page)
        scrubberWakeTrigger++
        if (!pagerState.isScrollInProgress &&
            page == AppPage.POMODORO &&
            !state.appearance.hasSeenPomodoroIntro
        ) {
            delay(160L)
            showPomodoroIntro = true
        }
    }

    val isRinging = state.ringingSource != null
    val updateState by FlaplyUpdateManager.state.collectAsState()
    LaunchedEffect(Unit) {
        FlaplyUpdateManager.checkForUpdate(context, scope, force = false)
    }
    var revealContent by remember { mutableStateOf(!state.showLaunchSplash) }
    val contentScale by animateFloatAsState(
        targetValue = if (revealContent) 1f else 0.94f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "launchContentScale"
    )
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    val backdropState = rememberClockBackdropState(
        appearance = state.appearance,
        isFinished = isRinging,
        rootSize = rootSize
    )

    val isClockBoardPage by remember {
        androidx.compose.runtime.derivedStateOf {
            when (AppPage.entries[pagerState.currentPage]) {
                AppPage.CLOCK, AppPage.POMODORO, AppPage.TIMER, AppPage.STOPWATCH -> true
                AppPage.SETTINGS, AppPage.ALARM, AppPage.CALENDAR, AppPage.WORLD_CLOCK -> false
            }
        }
    }
    val guideVisible = !state.showLaunchSplash &&
        (!state.appearance.hasSeenGestureGuide || replayGestureGuide)

    LaunchedEffect(guideVisible) {
        onGuideVisibilityChanged(guideVisible)
    }

    LaunchedEffect(state.showLaunchSplash, guideVisible) {
        if (!state.showLaunchSplash && !guideVisible && WhatsNewPrefs.shouldShowOnLaunch(context)) {
            delay(320L)
            showWhatsNew = true
        }
    }

    val currentAppPage = AppPage.entries[pagerState.currentPage]
    val viewingFinishedCountdown =
        (currentAppPage == AppPage.POMODORO && state.pomodoro.runState == TimerRunState.FINISHED && state.ringingSource == AlertSource.POMODORO) ||
            (currentAppPage == AppPage.TIMER && state.timer.runState == TimerRunState.FINISHED && state.ringingSource == AlertSource.TIMER)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { rootSize = it }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                        if (event.changes.any { it.changedToDownIgnoreConsumed() }) {
                            scrubberWakeTrigger++
                        }
                    }
                }
            }
            .twoFingerBrightnessAndPinch(
                enabled = isClockBoardPage && !guideVisible,
                currentBrightness = state.appearance.screenBrightness,
                currentScale = state.appearance.clockScale,
                onGestureActiveChanged = { active -> isTwoFingerActive = active },
                onBrightnessChange = { value ->
                    liveBrightnessState.floatValue = value
                    applyLiveWindowBrightness(value)
                    brightnessHudTrigger.tryEmit(Unit)
                },
                onBrightnessCommit = { value ->
                    viewModel.setScreenBrightness(value)
                },
                onScaleChange = { value ->
                    val prev = liveScaleState.floatValue
                    if ((prev < 1.0f && value >= 1.0f) || (prev > 1.0f && value <= 1.0f)) {
                        performTapHaptic()
                    }
                    liveScaleState.floatValue = value
                    scaleHudTrigger.tryEmit(Unit)
                },
                onScaleCommit = { value ->
                    viewModel.setClockScale(value)
                }
            )
    ) {
        AnimatedBackgroundLayer(backdrop = backdropState)

        CompositionLocalProvider(LocalClockBackdrop provides backdropState) {
            HorizontalPager(
                state = pagerState,
                flingBehavior = PagerDefaults.flingBehavior(
                    state = pagerState,
                    snapPositionalThreshold = 0.10f,
                    snapAnimationSpec = spring(
                        dampingRatio = 1f,
                        stiffness = 460f
                    )
                ),
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = contentScale
                        scaleY = contentScale
                        alpha = jumpAlpha.value
                    },
                beyondViewportPageCount = 1
            ) { pageIndex ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val signedOffset = (pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction
                        val smooth = 1f - signedOffset.absoluteValue.coerceIn(0f, 1f)
                        val s = 0.96f + 0.04f * smooth
                        scaleX = s
                        scaleY = s
                        alpha = 0.65f + 0.35f * smooth
                    }
            ) {
                when (AppPage.entries[pageIndex]) {
                    AppPage.SETTINGS -> {
                        FullScreenSettingsPage(
                            state = state,
                            onApplyTheme = viewModel::applyThemePreset,
                            onApplyWallpaper = viewModel::applyWallpaperPreset,
                            onApplyCustomTheme = viewModel::applyCustomTheme,
                            onSaveCustomTheme = viewModel::saveCurrentAsCustomTheme,
                            onDeleteCustomTheme = viewModel::deleteCustomTheme,
                            onPickImage = viewModel::setCustomBackgroundImage,
                            onClearImage = viewModel::clearCustomBackgroundImage,
                            onUpdateAppearance = viewModel::updateAppearance,
                            onToggleAutoCycleThemes = viewModel::setAutoCycleThemes,
                            onResetClockScale = {
                                performTapHaptic()
                                liveScaleState.floatValue = 1.0f
                                viewModel.setClockScale(1.0f)
                            },
                            onResetBrightness = {
                                performTapHaptic()
                                liveBrightnessState.floatValue = -1f
                                applyLiveWindowBrightness(-1f)
                                viewModel.setScreenBrightness(-1f)
                            },
                            onReplayGestureGuide = {
                                performTapHaptic()
                                replayGestureGuide = true
                                scope.launch { pagerState.animateScrollToPage(AppPage.CLOCK.index) }
                            },
                            onSelectAmbientSound = viewModel::updateAmbientSound,
                            onAmbientVolumeChange = viewModel::updateAmbientVolume,
                            onPreviewSound = viewModel::previewSystemSound,
                            onStopSoundPreview = viewModel::stopSoundPreview,
                            onSelectAlertSound = viewModel::setAlertSound,
                            onBackToClock = {
                                quickJumpToPage(AppPage.CLOCK)
                            },
                            updateState = updateState,
                            onCheckForUpdates = {
                                when (val s = updateState) {
                                    is UpdateState.ReadyToInstall -> FlaplyUpdateManager.installDownloadedApk(context, s.apkFile)
                                    is UpdateState.Available -> FlaplyUpdateManager.startDownload(context, scope, s.info)
                                    else -> FlaplyUpdateManager.checkForUpdate(context, scope, force = true)
                                }
                            },
                            onOpenWhatsNew = {
                                performTapHaptic()
                                showWhatsNew = true
                            }
                        )
                    }

                    AppPage.CLOCK -> {
                        FullScreenClockPage(
                            state = state,
                            clockScaleProvider = { liveScaleState.floatValue },
                            onDigitFlip = viewModel::onDigitFlip,
                            onToggleControls = viewModel::toggleControlsVisibility,
                            onJumpToPage = { target ->
                                performTapHaptic()
                                quickJumpToPage(target)
                            }
                        )
                    }

                    AppPage.POMODORO -> {
                        FullScreenPomodoroPage(
                            state = state,
                            clockScaleProvider = { liveScaleState.floatValue },
                            onDigitFlip = viewModel::onDigitFlip,
                            onToggleControls = viewModel::toggleControlsVisibility,
                            onToggleStartPause = {
                                performTapHaptic()
                                when (state.pomodoro.runState) {
                                    TimerRunState.RUNNING -> viewModel.pausePomodoro()
                                    TimerRunState.FINISHED -> viewModel.dismissActiveAlert()
                                    else -> {
                                        viewModel.startOrResumePomodoro()
                                        maybePromptOverlayPermission()
                                    }
                                }
                            },
                            onPeelStop = { viewModel.dismissActiveAlert() },
                            onSnooze5m = { viewModel.snoozeActiveAlertInApp(5) },
                            onLongPressPresets = {
                                performLongPressHaptic()
                                showPomodoroPresetsSheet = true
                            },
                            onSelectPreset = {
                                performTapHaptic()
                                viewModel.selectPomodoroPreset(it)
                            },
                            onReorderPresets = viewModel::reorderPomodoroPresets,
                            onReset = {
                                performTapHaptic()
                                viewModel.resetPomodoro()
                            },
                            onSkipPhase = {
                                performTapHaptic()
                                viewModel.skipPomodoroPhase()
                            },
                            onOpenTagAndSound = {
                                performTapHaptic()
                                showAudioAndTagSheet = true
                            },
                            onOpenHelp = {
                                performTapHaptic()
                                showPomodoroIntro = true
                            }
                        )
                    }

                    AppPage.TIMER -> {
                        val activeExtra = if (state.activeTimerIndex > 0) {
                            state.extraTimers.getOrNull(state.activeTimerIndex - 1)
                        } else null
                        val activeState = activeExtra?.runState ?: state.timer.runState
                        FullScreenTimerPage(
                            state = state,
                            clockScaleProvider = { liveScaleState.floatValue },
                            onDigitFlip = viewModel::onDigitFlip,
                            onToggleControls = viewModel::toggleControlsVisibility,
                            onToggleStartPause = {
                                performTapHaptic()
                                when (activeState) {
                                    TimerRunState.RUNNING -> viewModel.startOrPauseActiveTimer()
                                    TimerRunState.FINISHED -> viewModel.dismissActiveAlert()
                                    else -> {
                                        viewModel.startOrPauseActiveTimer()
                                        if (state.activeTimerIndex == 0) maybePromptOverlayPermission()
                                    }
                                }
                            },
                            onPeelStop = { viewModel.dismissActiveAlert() },
                            onSnooze5m = { viewModel.snoozeActiveAlertInApp(5) },
                            onLongPressPresets = {
                                performLongPressHaptic()
                                showTimerPresetsSheet = true
                            },
                            onSelectPreset = {
                                performTapHaptic()
                                viewModel.selectPresetForActiveTimer(it)
                            },
                            onReorderPresets = viewModel::reorderTimerPresets,
                            onReset = {
                                performTapHaptic()
                                viewModel.resetActiveTimer()
                            },
                            onAddExtraTimer = {
                                performLongPressHaptic()
                                viewModel.addExtraTimer()
                            },
                            onRemoveExtraTimer = { id ->
                                viewModel.removeExtraTimer(id)
                            },
                            onSwitchTimer = { delta ->
                                performTapHaptic()
                                viewModel.switchActiveTimer(delta)
                            }
                        )
                    }

                    AppPage.STOPWATCH -> {
                        FullScreenStopwatchPage(
                            state = state,
                            clockScaleProvider = { liveScaleState.floatValue },
                            onDigitFlip = viewModel::onDigitFlip,
                            onToggleControls = viewModel::toggleControlsVisibility,
                            onToggleStartPause = {
                                performTapHaptic()
                                viewModel.startOrPauseStopwatch()
                            },
                            onLapOrReset = {
                                performTapHaptic()
                                if (state.stopwatch.running) {
                                    viewModel.lapStopwatch()
                                } else if (state.stopwatch.elapsedMillis > 0L) {
                                    viewModel.resetStopwatch()
                                }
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

                    AppPage.CALENDAR -> {
                        FullScreenCalendarPage(
                            state = state,
                            isActivePage = pagerState.currentPage == AppPage.CALENDAR.index,
                            onMarkTornToday = viewModel::markCalendarTornForDay,
                            onUpdateAppearance = viewModel::updateAppearance,
                            onAddReminder = viewModel::addCalendarReminder,
                            onToggleReminder = viewModel::toggleCalendarReminder,
                            onDeleteReminder = viewModel::deleteCalendarReminder,
                            onAddNote = viewModel::addCalendarNote,
                            onDeleteNote = viewModel::deleteCalendarNote,
                            onTearOff = viewModel::onCalendarTearOff
                        )
                    }

                    AppPage.WORLD_CLOCK -> {
                        FullScreenWorldClockPage(
                            state = state,
                            onSelectRemoteCity = viewModel::setWorldClockCity,
                            onSelectLocalCity = viewModel::setWorldClockLocalCity,
                            onAddCustomCity = viewModel::addCustomWorldCity,
                            onRemoveCustomCity = viewModel::removeCustomWorldCity,
                            onDigitFlip = viewModel::onDigitFlip
                        )
                    }
                }
            }
        }
        }

        // Global Ringing Alert Overlay (hidden when viewing finished Timer/Pomodoro directly so Dog-Ear Peel Stop owns the screen)
        AnimatedVisibility(
            visible = isRinging && !viewingFinishedCountdown,
            enter = fadeIn(tween(220)) + slideInVertically { -it / 2 },
            exit = fadeOut(tween(200)) + slideOutVertically { -it / 2 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .zIndex(9f)
        ) {
            ActiveAlertBanner(
                source = state.ringingSource,
                alarmLabel = state.ringingAlarm?.label,
                accentColor = state.appearance.accentColor,
                cardColor = state.appearance.cardColor,
                textColor = state.appearance.digitColor,
                onSnooze = {
                    performTapHaptic()
                    viewModel.snoozeRingingAlarm(5)
                },
                onDismiss = {
                    performTapHaptic()
                    viewModel.dismissActiveAlert()
                }
            )
        }

        // Approved Option B #2 — Rising Liquid Tide Floating Top Update Capsule
        if (!isRinging && !state.showLaunchSplash && !guideVisible) {
            RisingLiquidUpdateCapsule(
                state = updateState,
                accentColor = state.appearance.accentColor,
                cardColor = state.appearance.cardColor,
                textColor = state.appearance.digitColor,
                hapticsEnabled = state.appearance.hapticsEnabled,
                onStartDownload = { info -> FlaplyUpdateManager.startDownload(context, scope, info) },
                onCancelDownload = { FlaplyUpdateManager.cancelDownload() },
                onInstall = { apkFile -> FlaplyUpdateManager.installDownloadedApk(context, apkFile) },
                onRetry = { info ->
                    if (info != null) {
                        FlaplyUpdateManager.startDownload(context, scope, info)
                    } else {
                        FlaplyUpdateManager.checkForUpdate(context, scope, force = true)
                    }
                },
                onDismiss = { FlaplyUpdateManager.dismiss() },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .zIndex(10f)
            )
        }

        RightEdgeThumbScrubber(
            currentPageIndex = pagerState.currentPage,
            wakeTrigger = scrubberWakeTrigger,
            accentColor = state.appearance.accentColor,
            cardColor = state.appearance.cardColor,
            textColor = state.appearance.digitColor,
            hapticsEnabled = state.appearance.hapticsEnabled,
            enabled = !state.showLaunchSplash &&
                !guideVisible &&
                !isRinging &&
                !isTwoFingerActive &&
                !viewingFinishedCountdown &&
                !showWhatsNew,
            onJumpToPage = quickJumpToPage,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .zIndex(8f)
        )

        BrightnessHudCapsule(
            trigger = brightnessHudTrigger,
            brightnessProvider = { liveBrightnessState.floatValue },
            accentColor = state.appearance.accentColor,
            cardColor = state.appearance.cardColor,
            textColor = state.appearance.digitColor,
            onResetAuto = {
                performTapHaptic()
                liveBrightnessState.floatValue = -1f
                applyLiveWindowBrightness(-1f)
                viewModel.setScreenBrightness(-1f)
                brightnessHudTrigger.tryEmit(Unit)
            },
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .safeDrawingPadding()
                .padding(end = 18.dp)
        )

        ClockScaleHudPill(
            trigger = scaleHudTrigger,
            scaleProvider = { liveScaleState.floatValue },
            accentColor = state.appearance.accentColor,
            cardColor = state.appearance.cardColor,
            textColor = state.appearance.digitColor,
            onResetScale = {
                performTapHaptic()
                liveScaleState.floatValue = 1.0f
                viewModel.setClockScale(1.0f)
                scaleHudTrigger.tryEmit(Unit)
            },
            modifier = Modifier
                .align(Alignment.Center)
                .safeDrawingPadding()
        )

        FirstTimeGestureGuideOverlay(
            visible = guideVisible,
            accentColor = state.appearance.accentColor,
            selectedRotationMode = state.appearance.rotationMode,
            onSelectRotationMode = { mode ->
                viewModel.updateAppearance { it.copy(rotationMode = mode) }
            },
            hapticsEnabled = state.appearance.hapticsEnabled,
            onDismiss = {
                replayGestureGuide = false
                viewModel.markGestureGuideSeen()
            }
        )

        WhatsNewStoryOverlay(
            visible = showWhatsNew && !state.showLaunchSplash && !guideVisible,
            accentColor = state.appearance.accentColor,
            hapticsEnabled = state.appearance.hapticsEnabled,
            onDismiss = {
                showWhatsNew = false
                WhatsNewPrefs.markCurrentVersionSeen(context)
            }
        )

        if (state.showLaunchSplash) {
            FlaplySplashOverlay(
                onRevealContent = { revealContent = true },
                onFinished = viewModel::onLaunchSplashFinished,
                hapticsEnabled = state.appearance.hapticsEnabled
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

    if (showOverlayPrompt) {
        OverlayPermissionDialog(
            accentColor = state.appearance.accentColor,
            onAllow = {
                viewModel.markOverlayPromptSeen()
                showOverlayPrompt = false
                val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}")
                    )
                } else {
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:${context.packageName}")
                    )
                }
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(intent) }
            },
            onDismiss = {
                viewModel.markOverlayPromptSeen()
                showOverlayPrompt = false
            }
        )
    }

    if (showPomodoroPresetsSheet) {
        PresetsBottomSheet(
            mode = AppPage.POMODORO,
            accentColor = state.appearance.accentColor,
            pomodoroPresets = state.pomodoro.presets,
            selectedPomodoro = state.pomodoro.selectedPreset,
            hasRemovedBuiltInPomodoro = state.pomodoro.hasRemovedBuiltIns,
            timerPresets = state.timer.presets,
            selectedTimer = state.timer.selectedPreset,
            hasRemovedBuiltInTimer = state.timer.hasRemovedBuiltIns,
            onSelectPomodoro = viewModel::selectPomodoroPreset,
            onAddPomodoro = viewModel::addCustomPomodoroPreset,
            onUpdatePomodoroColor = viewModel::setPomodoroPresetColor,
            onDeletePomodoro = viewModel::deletePomodoroPreset,
            onRestoreDefaultPomodoro = viewModel::restoreDefaultPomodoroPresets,
            onReorderPomodoro = viewModel::reorderPomodoroPresets,
            onSelectTimer = viewModel::selectTimerPreset,
            onSetCustomTimer = viewModel::setCustomTimerDuration,
            onUpdateTimerColor = viewModel::setTimerPresetColor,
            onDeleteTimer = viewModel::deleteTimerPreset,
            onRestoreDefaultTimer = viewModel::restoreDefaultTimerPresets,
            onReorderTimer = viewModel::reorderTimerPresets,
            onDismiss = { showPomodoroPresetsSheet = false }
        )
    }

    if (showTimerPresetsSheet) {
        PresetsBottomSheet(
            mode = AppPage.TIMER,
            accentColor = state.appearance.accentColor,
            pomodoroPresets = state.pomodoro.presets,
            selectedPomodoro = state.pomodoro.selectedPreset,
            hasRemovedBuiltInPomodoro = state.pomodoro.hasRemovedBuiltIns,
            timerPresets = state.timer.presets,
            selectedTimer = state.timer.selectedPreset,
            hasRemovedBuiltInTimer = state.timer.hasRemovedBuiltIns,
            onSelectPomodoro = viewModel::selectPomodoroPreset,
            onAddPomodoro = viewModel::addCustomPomodoroPreset,
            onUpdatePomodoroColor = viewModel::setPomodoroPresetColor,
            onDeletePomodoro = viewModel::deletePomodoroPreset,
            onRestoreDefaultPomodoro = viewModel::restoreDefaultPomodoroPresets,
            onReorderPomodoro = viewModel::reorderPomodoroPresets,
            onSelectTimer = viewModel::selectTimerPreset,
            onSetCustomTimer = viewModel::setCustomTimerDuration,
            onUpdateTimerColor = viewModel::setTimerPresetColor,
            onDeleteTimer = viewModel::deleteTimerPreset,
            onRestoreDefaultTimer = viewModel::restoreDefaultTimerPresets,
            onReorderTimer = viewModel::reorderTimerPresets,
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
    clockScaleProvider: () -> Float,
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

    val pomoRunning = state.pomodoro.runState == TimerRunState.RUNNING
    val timerRunning = state.timer.runState == TimerRunState.RUNNING
    val runningExtra = state.extraTimers.firstOrNull { it.runState == TimerRunState.RUNNING }
    val runningExtraCount = state.extraTimers.count { it.runState == TimerRunState.RUNNING }
    val swRunning = state.stopwatch.running
    val totalRunning = (if (pomoRunning) 1 else 0) + (if (timerRunning) 1 else 0) + runningExtraCount + (if (swRunning) 1 else 0)

    val runningSlot: (@Composable () -> Unit)? = if (totalRunning > 0) {
        {
            val (badgeLabel, targetPage) = when {
                timerRunning -> {
                    val (l, r, _) = TimerFormatter.splitCountdown(state.timer.remainingSeconds)
                    (if (totalRunning > 1) "$l:$r +${totalRunning - 1}" else "Timer $l:$r") to AppPage.TIMER
                }
                runningExtra != null -> {
                    val (l, r, _) = TimerFormatter.splitCountdown(runningExtra.remainingSeconds)
                    (if (totalRunning > 1) "$l:$r +${totalRunning - 1}" else "${runningExtra.label} $l:$r") to AppPage.TIMER
                }
                pomoRunning -> {
                    val (l, r, _) = TimerFormatter.splitCountdown(state.pomodoro.remainingSeconds)
                    (if (totalRunning > 1) "$l:$r +${totalRunning - 1}" else "Focus $l:$r") to AppPage.POMODORO
                }
                else -> {
                    val (l, r, _) = TimerFormatter.splitStopwatch(state.stopwatch.elapsedMillis)
                    (if (totalRunning > 1) "$l:$r +${totalRunning - 1}" else "SW $l:$r") to AppPage.STOPWATCH
                }
            }
            RunningBackgroundPill(
                label = badgeLabel,
                accentColor = state.appearance.accentColor,
                cardColor = state.appearance.cardColor,
                textColor = state.appearance.digitColor,
                compact = true,
                onClick = { onJumpToPage(targetPage) }
            )
        }
    } else null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onToggleControls
            )
    ) {
        FlipClockBoard(
            display = display,
            appearance = state.appearance,
            progress = null,
            isFinished = false,
            isFastTicking = false,
            onDigitFlip = onDigitFlip,
            clockScaleProvider = clockScaleProvider,
            leftBottomRightSlot = runningSlot,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 10.dp)
        )

        val dayLeftSnap = remember(
            state.clockEpochMs / 15_000L,
            state.appearance.dayLeftEnabled,
            state.appearance.dayLeftStartHour,
            state.appearance.dayLeftStartMinute,
            state.appearance.dayLeftEndHour,
            state.appearance.dayLeftEndMinute
        ) {
            if (state.appearance.dayLeftEnabled) {
                DayLeftHelper.compute(state.clockEpochMs, state.appearance)
            } else {
                null
            }
        }
        AnimatedVisibility(
            visible = state.controlsVisible && dayLeftSnap != null,
            enter = fadeIn(tween(220)) + slideInVertically { -it / 2 },
            exit = fadeOut(tween(180)) + slideOutVertically { -it / 2 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                    )
                )
                .padding(top = 8.dp)
        ) {
            if (dayLeftSnap != null) {
                Row(
                    modifier = Modifier
                        .heightIn(min = 30.dp)
                        .clip(RoundedCornerShape(50))
                        .background(state.appearance.cardColor.copy(alpha = 0.72f))
                        .border(
                            1.dp,
                            state.appearance.digitColor.copy(alpha = 0.14f),
                            RoundedCornerShape(50)
                        )
                        .clickable { onJumpToPage(AppPage.CALENDAR) }
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(state.appearance.accentColor)
                    )
                    Text(
                        text = DayLeftHelper.formatClockPillText(dayLeftSnap),
                        color = state.appearance.digitColor.copy(alpha = 0.88f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.9.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun FullScreenPomodoroPage(
    state: TimerUiState,
    clockScaleProvider: () -> Float,
    onDigitFlip: () -> Unit,
    onToggleControls: () -> Unit,
    onToggleStartPause: () -> Unit,
    onPeelStop: () -> Unit,
    onSnooze5m: () -> Unit,
    onLongPressPresets: () -> Unit,
    onSelectPreset: (PomodoroPreset) -> Unit,
    onReorderPresets: (List<String>) -> Unit,
    onReset: () -> Unit,
    onSkipPhase: () -> Unit,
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

    val isRunning = state.pomodoro.runState == TimerRunState.RUNNING
    val (showCardLabels, revealCardLabels) = rememberAutoHideLabels(isRunning = isRunning)

    val leftHint = when (state.pomodoro.runState) {
        TimerRunState.RUNNING -> "Pause to reset"
        TimerRunState.PAUSED -> "Tap min to reset"
        else -> ""
    }
    val hintText = when (state.pomodoro.runState) {
        TimerRunState.IDLE -> "Tap sec to start • Hold presets"
        TimerRunState.PAUSED -> "Tap sec to resume • Hold presets"
        else -> ""
    }
    val showBottomControls = state.controlsVisible && (
        state.pomodoro.runState == TimerRunState.IDLE ||
            state.pomodoro.runState == TimerRunState.PAUSED
        )
    val bottomControlClearance =
        WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom).asPaddingValues()
            .calculateBottomPadding()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .touchToReveal(enabled = isRunning, onTouch = revealCardLabels)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    if (isRunning) revealCardLabels() else onToggleControls()
                }
            )
    ) {
        FlipClockBoard(
            display = display,
            appearance = state.appearance,
            progress = state.pomodoro.progress,
            isProgressRunning = isRunning,
            isFinished = state.pomodoro.runState == TimerRunState.FINISHED,
            isFastTicking = state.pomodoro.totalSeconds < 3600L,
            onDigitFlip = onDigitFlip,
            clockScaleProvider = clockScaleProvider,
            onLeftCardTap = if (isRunning) null else onReset,
            onRightCardTap = onToggleStartPause,
            onRightCardLongPress = onLongPressPresets,
            onPeelStop = onPeelStop,
            onSnooze5m = onSnooze5m,
            leftBottomCenterHint = leftHint,
            rightBottomCenterHint = hintText,
            rightBottomHintExtraInset = if (showBottomControls) 42.dp + bottomControlClearance else 0.dp,
            showLabels = showCardLabels,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 10.dp)
        )

        AnimatedVisibility(
            visible = showBottomControls,
            enter = fadeIn(tween(240)) + slideInVertically { it / 2 },
            exit = fadeOut(tween(200)) + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal
                    )
                )
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            if (state.pomodoro.runState == TimerRunState.IDLE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FocusTagChip(
                        tag = state.focusTag,
                        accentColor = state.appearance.accentColor,
                        cardColor = state.appearance.cardColor,
                        textColor = state.appearance.digitColor,
                        onClick = onOpenTagAndSound
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        DraggablePresetChipRow(
                            items = state.pomodoro.presets,
                            idOf = { it.id },
                            labelOf = { it.name },
                            colorOf = { it.colorHex },
                            selectedId = state.pomodoro.selectedPreset.id,
                            accentColor = state.appearance.accentColor,
                            cardColor = state.appearance.cardColor,
                            textColor = state.appearance.digitColor,
                            onSelect = onSelectPreset,
                            onReorder = onReorderPresets
                        )
                    }
                    IconButton(
                        onClick = onOpenHelp,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(state.appearance.cardColor.copy(alpha = 0.85f))
                                .border(1.dp, state.appearance.digitColor.copy(alpha = 0.12f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Info,
                                contentDescription = "How Pomodoro works",
                                tint = state.appearance.digitColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            } else if (state.pomodoro.runState == TimerRunState.PAUSED) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FocusTagChip(
                        tag = state.focusTag,
                        accentColor = state.appearance.accentColor,
                        cardColor = state.appearance.cardColor,
                        textColor = state.appearance.digitColor,
                        onClick = onOpenTagAndSound
                    )
                    FlaplyGhostButton(
                        onClick = onSkipPhase,
                        accentColor = state.appearance.accentColor,
                        isPrimary = false,
                        textColor = state.appearance.digitColor,
                        cornerRadius = 12.dp,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("Skip", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun FullScreenTimerPage(
    state: TimerUiState,
    clockScaleProvider: () -> Float,
    onDigitFlip: () -> Unit,
    onToggleControls: () -> Unit,
    onToggleStartPause: () -> Unit,
    onPeelStop: () -> Unit,
    onSnooze5m: () -> Unit,
    onLongPressPresets: () -> Unit,
    onSelectPreset: (TimerPreset) -> Unit,
    onReorderPresets: (List<String>) -> Unit,
    onReset: () -> Unit,
    onAddExtraTimer: () -> Unit,
    onRemoveExtraTimer: (String) -> Unit,
    onSwitchTimer: (Int) -> Unit
) {
    val activeIdx = state.activeTimerIndex.coerceIn(0, state.extraTimers.size)
    val totalTimers = state.totalTimerCount()
    val activeExtra = if (activeIdx > 0) state.extraTimers.getOrNull(activeIdx - 1) else null

    val display = remember(
        activeIdx,
        state.timer,
        activeExtra,
        state.clockEpochMs,
        state.appearance.use24HourClock
    ) {
        if (activeExtra != null) state.extraTimerFlipDisplay(activeExtra)
        else state.timerFlipDisplay()
    }

    val activeRunState = activeExtra?.runState ?: state.timer.runState
    val activeProgress = activeExtra?.progress ?: state.timer.progress
    val activeTotalSec = activeExtra?.totalSeconds ?: state.timer.totalSeconds
    val activeSelectedPresetId = activeExtra?.selectedPreset?.id ?: state.timer.selectedPreset.id

    val isRunning = activeRunState == TimerRunState.RUNNING
    val (showCardLabels, revealCardLabels) = rememberAutoHideLabels(isRunning = isRunning)

    val leftHint = when (activeRunState) {
        TimerRunState.RUNNING -> "Pause to reset · Hold to add"
        TimerRunState.PAUSED -> "Tap to reset · Hold to add"
        else -> "Hold min to add timer"
    }
    val hintText = when (activeRunState) {
        TimerRunState.IDLE -> "Tap sec to start • Hold presets"
        TimerRunState.PAUSED -> "Tap sec to resume • Hold presets"
        else -> ""
    }
    val showIdleChips = state.controlsVisible &&
        activeRunState == TimerRunState.IDLE &&
        state.timer.presets.isNotEmpty()
    val bottomControlClearance =
        WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom).asPaddingValues()
            .calculateBottomPadding()

    // 3D vertical flip-over animation state
    val flipScope = rememberCoroutineScope()
    val flipAngle = remember { Animatable(0f) }
    var dragAccum by remember { mutableFloatStateOf(0f) }
    var lastTimerCount by remember { mutableIntStateOf(totalTimers) }

    LaunchedEffect(totalTimers) {
        if (totalTimers > lastTimerCount) {
            flipAngle.snapTo(-82f)
            flipAngle.animateTo(0f, tween(340, easing = FastOutSlowInEasing))
        }
        lastTimerCount = totalTimers
    }

    fun triggerFlip(delta: Int) {
        if (totalTimers <= 1) return
        val dir = if (delta > 0) 1f else -1f
        flipScope.launch {
            flipAngle.animateTo(84f * dir, tween(190, easing = FastOutSlowInEasing))
            onSwitchTimer(delta)
            flipAngle.snapTo(-84f * dir)
            flipAngle.animateTo(0f, tween(230, easing = FastOutSlowInEasing))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(totalTimers) {
                if (totalTimers <= 1) return@pointerInput
                detectVerticalDragGestures(
                    onDragStart = { dragAccum = 0f },
                    onVerticalDrag = { _, dy -> dragAccum += dy },
                    onDragEnd = {
                        if (dragAccum < -75f) triggerFlip(1)
                        else if (dragAccum > 75f) triggerFlip(-1)
                        dragAccum = 0f
                    }
                )
            }
            .touchToReveal(enabled = isRunning, onTouch = revealCardLabels)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    if (isRunning) revealCardLabels() else onToggleControls()
                }
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationX = flipAngle.value
                    cameraDistance = 14f * density
                    val scaleDown = (1f - kotlin.math.abs(flipAngle.value) / 90f * 0.06f).coerceIn(0.92f, 1f)
                    scaleX = scaleDown
                    scaleY = scaleDown
                }
        ) {
            FlipClockBoard(
                display = display,
                appearance = state.appearance,
                progress = activeProgress,
                isProgressRunning = isRunning,
                isFinished = activeRunState == TimerRunState.FINISHED,
                isFastTicking = activeTotalSec < 3600L,
                onDigitFlip = onDigitFlip,
                clockScaleProvider = clockScaleProvider,
                onLeftCardTap = if (isRunning) null else onReset,
                onLeftCardLongPress = {
                    onAddExtraTimer()
                },
                onRightCardTap = onToggleStartPause,
                onRightCardLongPress = onLongPressPresets,
                onPeelStop = onPeelStop,
                onSnooze5m = onSnooze5m,
                leftBottomCenterHint = leftHint,
                rightBottomCenterHint = hintText,
                rightBottomHintExtraInset = if (showIdleChips) 42.dp + bottomControlClearance else 0.dp,
                showLabels = showCardLabels,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 10.dp)
            )
        }

        // Top Multi-Timer Stack Pill (visible when 2+ timers exist)
        if (totalTimers > 1) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                        )
                    )
                    .padding(top = 10.dp)
                    .widthIn(max = 280.dp)
            ) {
                if (activeExtra != null) {
                    AnimatedDeleteContainer(
                        itemKey = activeExtra.id,
                        promptText = "Delete ${activeExtra.label}?",
                        iconTint = state.appearance.digitColor.copy(alpha = 0.72f),
                        hapticsEnabled = state.appearance.hapticsEnabled,
                        onConfirmedDelete = { onRemoveExtraTimer(activeExtra.id) },
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(state.appearance.cardColor.copy(alpha = 0.88f))
                            .border(1.dp, state.appearance.accentColor.copy(alpha = 0.36f), RoundedCornerShape(18.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) { deleteBtn ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${activeExtra.label.uppercase()} · ${activeIdx + 1}/$totalTimers",
                                color = state.appearance.accentColor,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                repeat(totalTimers.coerceAtMost(7)) { i ->
                                    val on = i == activeIdx
                                    Box(
                                        modifier = Modifier
                                            .size(width = if (on) 12.dp else 5.dp, height = 5.dp)
                                            .clip(CircleShape)
                                            .background(if (on) state.appearance.accentColor else state.appearance.digitColor.copy(alpha = 0.25f))
                                    )
                                }
                            }
                            deleteBtn()
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(state.appearance.cardColor.copy(alpha = 0.84f))
                            .border(1.dp, state.appearance.digitColor.copy(alpha = 0.14f), RoundedCornerShape(50))
                            .clickable { triggerFlip(1) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "TIMER 1 · 1/$totalTimers",
                            color = state.appearance.accentColor,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            repeat(totalTimers.coerceAtMost(7)) { i ->
                                val on = i == activeIdx
                                Box(
                                    modifier = Modifier
                                        .size(width = if (on) 12.dp else 5.dp, height = 5.dp)
                                        .clip(CircleShape)
                                        .background(if (on) state.appearance.accentColor else state.appearance.digitColor.copy(alpha = 0.25f))
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showIdleChips,
            enter = fadeIn(tween(220)) + slideInVertically { it / 2 },
            exit = fadeOut(tween(180)) + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal
                    )
                )
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            DraggablePresetChipRow(
                items = state.timer.presets,
                idOf = { it.id },
                labelOf = { it.label },
                colorOf = { it.colorHex },
                selectedId = activeSelectedPresetId,
                accentColor = state.appearance.accentColor,
                cardColor = state.appearance.cardColor,
                textColor = state.appearance.digitColor,
                onSelect = onSelectPreset,
                onReorder = onReorderPresets
            )
        }
    }
}

@Composable
private fun FullScreenStopwatchPage(
    state: TimerUiState,
    clockScaleProvider: () -> Float,
    onDigitFlip: () -> Unit,
    onToggleControls: () -> Unit,
    onToggleStartPause: () -> Unit,
    onLapOrReset: () -> Unit
) {
    val sw = state.stopwatch
    val display = remember(sw.elapsedMillis, sw.running, sw.laps) {
        state.stopwatchFlipDisplay()
    }
    val (showCardLabels, revealCardLabels) = rememberAutoHideLabels(isRunning = sw.running)

    val leftHint = when {
        sw.running -> "Tap for lap"
        sw.elapsedMillis > 0L -> "Tap to reset"
        else -> ""
    }
    val rightHint = when {
        sw.running -> "Tap to pause"
        sw.elapsedMillis > 0L -> "Tap to resume"
        else -> "Tap to start"
    }
    val showLapStrip = sw.laps.isNotEmpty()
    val bottomControlClearance = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)
        .asPaddingValues().calculateBottomPadding()

    val fastestLapMs = remember(sw.laps) {
        if (sw.laps.size >= 3) sw.laps.minOfOrNull { it.lapMillis } else null
    }
    val slowestLapMs = remember(sw.laps) {
        if (sw.laps.size >= 3) sw.laps.maxOfOrNull { it.lapMillis } else null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .touchToReveal(enabled = sw.running, onTouch = revealCardLabels)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    if (sw.running) revealCardLabels() else onToggleControls()
                }
            )
    ) {
        FlipClockBoard(
            display = display,
            appearance = state.appearance,
            progress = null,
            isFinished = false,
            isFastTicking = true,
            onDigitFlip = onDigitFlip,
            clockScaleProvider = clockScaleProvider,
            onLeftCardTap = onLapOrReset,
            onRightCardTap = onToggleStartPause,
            leftBottomCenterHint = leftHint,
            rightBottomCenterHint = rightHint,
            rightBottomHintExtraInset = if (showLapStrip) 42.dp + bottomControlClearance else 0.dp,
            showLabels = showCardLabels,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 10.dp)
        )

        AnimatedVisibility(
            visible = showLapStrip,
            enter = fadeIn(tween(220)) + slideInVertically { it / 2 },
            exit = fadeOut(tween(180)) + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal
                    )
                )
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 4.dp)
            ) {
                items(sw.laps, key = { it.index }) { lap ->
                    val isBest = fastestLapMs != null && lap.lapMillis == fastestLapMs
                    val isWorst = slowestLapMs != null && lap.lapMillis == slowestLapMs
                    val borderCol = when {
                        isBest -> Color(0xFF6FCF97).copy(alpha = 0.72f)
                        isWorst -> Color(0xFFFF6B6B).copy(alpha = 0.65f)
                        else -> state.appearance.digitColor.copy(alpha = 0.14f)
                    }
                    val badgeCol = when {
                        isBest -> Color(0xFF6FCF97)
                        isWorst -> Color(0xFFFF6B6B)
                        else -> state.appearance.accentColor
                    }
                    Row(
                        modifier = Modifier
                            .animateItem()
                            .heightIn(min = 34.dp)
                            .clip(RoundedCornerShape(50))
                            .background(state.appearance.cardColor.copy(alpha = 0.86f))
                            .border(1.dp, borderCol, RoundedCornerShape(50))
                            .padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "L${lap.index}",
                            color = badgeCol,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "+${TimerFormatter.formatStopwatchCompact(lap.lapMillis)}",
                            color = state.appearance.digitColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = TimerFormatter.formatStopwatchCompact(lap.totalMillis),
                            color = state.appearance.digitColor.copy(alpha = 0.56f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusTagChip(
    tag: String,
    accentColor: Color,
    cardColor: Color,
    textColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .heightIn(min = 36.dp)
            .bottomGlowGhost(
                accentColor = accentColor,
                isActive = true,
                cornerRadius = 50.dp,
                surfaceColor = cardColor,
                surfaceAlpha = 0.88f,
                borderAlpha = 0.22f,
                glowStrength = 0.72f
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Rounded.Tag,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(13.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = tag,
            color = textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

private enum class TwoFingerMode {
    NONE,
    BRIGHTNESS,
    RESIZE
}

@Composable
private fun Modifier.twoFingerBrightnessAndPinch(
    enabled: Boolean,
    currentBrightness: Float,
    currentScale: Float,
    onGestureActiveChanged: (Boolean) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onBrightnessCommit: (Float) -> Unit,
    onScaleChange: (Float) -> Unit,
    onScaleCommit: (Float) -> Unit
): Modifier {
    val latestBrightness by rememberUpdatedState(currentBrightness)
    val latestScale by rememberUpdatedState(currentScale)
    if (!enabled) return this

    return pointerInput(enabled) {
        awaitPointerEventScope {
            var mode = TwoFingerMode.NONE
            var prevCentroidY: Float? = null
            var prevSpan: Float? = null
            var accumPanY = 0f
            var accumPinch = 0f
            var workingBrightness = 0.5f
            var workingScale = 1.0f
            var wasActive = false

            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val pressed = event.changes.filter { it.pressed }
                if (pressed.size == 2) {
                    val p0 = pressed[0]
                    val p1 = pressed[1]
                    val centroidY = (p0.position.y + p1.position.y) * 0.5f
                    val span = (p0.position - p1.position).getDistance()

                    val lastY = prevCentroidY
                    val lastSpan = prevSpan
                    if (lastY == null || lastSpan == null) {
                        prevCentroidY = centroidY
                        prevSpan = span
                        accumPanY = 0f
                        accumPinch = 0f
                        mode = TwoFingerMode.NONE
                        workingBrightness = if (latestBrightness < 0f) 0.5f else latestBrightness
                        workingScale = latestScale
                    } else {
                        val dy = centroidY - lastY
                        val dSpan = span - lastSpan
                        prevCentroidY = centroidY
                        prevSpan = span

                        if (mode == TwoFingerMode.NONE) {
                            accumPanY += dy
                            accumPinch += dSpan
                            if (abs(accumPanY) > 10f || abs(accumPinch) > 10f) {
                                mode = if (abs(accumPanY) > abs(accumPinch) * 1.15f) {
                                    TwoFingerMode.BRIGHTNESS
                                } else {
                                    TwoFingerMode.RESIZE
                                }
                                wasActive = true
                                onGestureActiveChanged(true)
                            }
                        }

                        if (mode != TwoFingerMode.NONE) {
                            p0.consume()
                            p1.consume()
                            if (mode == TwoFingerMode.BRIGHTNESS) {
                                val travelPx = (size.height.toFloat().coerceAtLeast(600f) * 0.45f)
                                workingBrightness = (workingBrightness - (dy / travelPx)).coerceIn(0.02f, 1.0f)
                                onBrightnessChange(workingBrightness)
                            } else if (mode == TwoFingerMode.RESIZE && lastSpan > 12f) {
                                workingScale = (workingScale * (span / lastSpan)).coerceIn(0.70f, 1.18f)
                                onScaleChange(workingScale)
                            }
                        }
                    }
                } else {
                    if (wasActive) {
                        when (mode) {
                            TwoFingerMode.BRIGHTNESS -> onBrightnessCommit(workingBrightness)
                            TwoFingerMode.RESIZE -> onScaleCommit(workingScale)
                            TwoFingerMode.NONE -> Unit
                        }
                        wasActive = false
                        onGestureActiveChanged(false)
                    }
                    mode = TwoFingerMode.NONE
                    prevCentroidY = null
                    prevSpan = null
                    accumPanY = 0f
                    accumPinch = 0f
                }
            }
        }
    }
}

private fun Modifier.touchToReveal(
    enabled: Boolean,
    onTouch: () -> Unit
): Modifier = if (!enabled) {
    this
} else {
    pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.any { it.changedToDownIgnoreConsumed() }) {
                    onTouch()
                }
            }
        }
    }
}

@Composable
private fun rememberAutoHideLabels(isRunning: Boolean): Pair<Boolean, () -> Unit> {
    var revealPulse by remember { mutableIntStateOf(0) }
    var visibleWhileRunning by remember { mutableStateOf(false) }

    LaunchedEffect(isRunning, revealPulse) {
        if (!isRunning) {
            revealPulse = 0
            visibleWhileRunning = false
            return@LaunchedEffect
        }
        if (revealPulse > 0) {
            visibleWhileRunning = true
            delay(3500L)
            visibleWhileRunning = false
        } else {
            visibleWhileRunning = false
        }
    }

    val showLabels = !isRunning || visibleWhileRunning
    return showLabels to { revealPulse++ }
}

@Composable
private fun <T> DraggablePresetChipRow(
    items: List<T>,
    idOf: (T) -> String,
    labelOf: (T) -> String,
    colorOf: (T) -> Long?,
    selectedId: String,
    accentColor: Color,
    cardColor: Color,
    textColor: Color,
    onSelect: (T) -> Unit,
    onReorder: (List<String>) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var draggedId by remember { mutableStateOf<String?>(null) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        items.forEach { item ->
            val id = idOf(item)
            val isDragging = draggedId == id
            Box(
                modifier = Modifier
                    .zIndex(if (isDragging) 1f else 0f)
                    .graphicsLayer {
                        translationX = if (isDragging) dragOffsetX else 0f
                        scaleX = if (isDragging) 1.08f else 1f
                        scaleY = if (isDragging) 1.08f else 1f
                    }
                    .pointerInput(id, items) {
                        val swapStepPx = 150f
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                draggedId = id
                                dragOffsetX = 0f
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onDragEnd = {
                                draggedId = null
                                dragOffsetX = 0f
                            },
                            onDragCancel = {
                                draggedId = null
                                dragOffsetX = 0f
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragOffsetX += dragAmount.x
                                val idx = items.indexOfFirst { idOf(it) == id }
                                if (idx >= 0) {
                                    if (dragOffsetX > swapStepPx && idx < items.lastIndex) {
                                        val mutable = items.toMutableList()
                                        val moved = mutable.removeAt(idx)
                                        mutable.add(idx + 1, moved)
                                        dragOffsetX -= swapStepPx
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onReorder(mutable.map(idOf))
                                    } else if (dragOffsetX < -swapStepPx && idx > 0) {
                                        val mutable = items.toMutableList()
                                        val moved = mutable.removeAt(idx)
                                        mutable.add(idx - 1, moved)
                                        dragOffsetX += swapStepPx
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onReorder(mutable.map(idOf))
                                    }
                                }
                            }
                        )
                    }
            ) {
                QuickChip(
                    label = labelOf(item),
                    selected = id == selectedId || isDragging,
                    presetColorHex = colorOf(item),
                    accentColor = accentColor,
                    cardColor = cardColor,
                    textColor = textColor,
                    onClick = { onSelect(item) }
                )
            }
        }
    }
}

@Composable
private fun RunningBackgroundPill(
    label: String,
    accentColor: Color,
    cardColor: Color,
    textColor: Color,
    compact: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .heightIn(min = if (compact) 24.dp else 36.dp)
            .clip(RoundedCornerShape(50))
            .background(cardColor.copy(alpha = if (compact) 0.78f else 0.86f))
            .border(1.dp, accentColor.copy(alpha = if (compact) 0.45f else 0.5f), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = if (compact) 9.dp else 12.dp, vertical = if (compact) 3.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 5.dp else 7.dp)
                .clip(CircleShape)
                .background(accentColor)
        )
        Spacer(Modifier.width(if (compact) 5.dp else 6.dp))
        Text(
            text = label,
            color = textColor,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = if (compact) 9.5.sp else 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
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
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .bottomGlowGhost(
                accentColor = accentColor,
                isActive = true,
                cornerRadius = 20.dp,
                surfaceColor = cardColor,
                surfaceAlpha = 0.94f,
                borderAlpha = 0.34f,
                glowStrength = 0.9f
            )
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
                        AlertSource.ALARM -> alarmLabel ?: "Rise & Shine!"
                        AlertSource.POMODORO -> "Session Complete. Nice work!"
                        AlertSource.TIMER -> "Time's Up!"
                        null -> ""
                    },
                    color = textColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (source == AlertSource.ALARM) {
                    FlaplyGhostButton(
                        onClick = onSnooze,
                        accentColor = accentColor,
                        isPrimary = false,
                        textColor = textColor,
                        cornerRadius = 12.dp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Rounded.Snooze, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("5m", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                FlaplyGhostButton(
                    onClick = onDismiss,
                    accentColor = accentColor,
                    isPrimary = true,
                    textColor = accentColor,
                    cornerRadius = 12.dp,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Rounded.NotificationsOff, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("Stop", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

@Composable
private fun QuickChip(
    label: String,
    selected: Boolean,
    presetColorHex: Long?,
    accentColor: Color,
    cardColor: Color,
    textColor: Color,
    onClick: () -> Unit
) {
    val presetColor = presetColorHex?.let { Color(it) }
    val resolvedAccent = presetColor ?: accentColor
    val fg by animateColorAsState(
        targetValue = if (selected) resolvedAccent else textColor.copy(alpha = 0.78f),
        animationSpec = tween(180),
        label = "chipFg"
    )
    Row(
        modifier = Modifier
            .heightIn(min = 36.dp)
            .bottomGlowGhost(
                accentColor = resolvedAccent,
                isActive = selected,
                cornerRadius = 12.dp,
                surfaceColor = cardColor,
                surfaceAlpha = if (selected) 0.92f else 0.66f,
                borderAlpha = if (selected) 0.34f else if (presetColor != null) 0.24f else 0.10f,
                glowStrength = if (selected) 0.95f else if (presetColor != null) 0.25f else 0f
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (!selected && presetColor != null) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(presetColor)
            )
        }
        Text(
            text = label,
            color = fg,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
