package com.flaply.focus.ui

import android.app.Application
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.flaply.focus.alarm.AlarmHelper
import com.flaply.focus.alarm.AlarmScheduler
import com.flaply.focus.alarm.FocusAudioEngine
import com.flaply.focus.alarm.OverlayAlertBridge
import com.flaply.focus.alarm.TimerOverlayService
import com.flaply.focus.data.SettingsRepository
import com.flaply.focus.model.AlarmEntry
import com.flaply.focus.model.AlertSource
import com.flaply.focus.model.AmbientSoundType
import com.flaply.focus.model.AppPage
import com.flaply.focus.model.AppearanceSettings
import com.flaply.focus.model.BackgroundStyleType
import com.flaply.focus.model.BackgroundThemePreset
import com.flaply.focus.model.CustomThemeEntry
import com.flaply.focus.model.DailyFocusDay
import com.flaply.focus.model.DefaultPresets
import com.flaply.focus.model.FlipClockDisplay
import com.flaply.focus.model.PomodoroPhase
import com.flaply.focus.model.PomodoroPreset
import com.flaply.focus.model.PresetCatalogLogic
import com.flaply.focus.model.StopwatchLap
import com.flaply.focus.model.SystemSoundItem
import com.flaply.focus.model.TimerFormatter
import com.flaply.focus.model.TimerPreset
import com.flaply.focus.model.TimerRunState
import com.flaply.focus.model.WallpaperPreset
import com.flaply.focus.model.CalendarReminder
import com.flaply.focus.model.WorldCity
import com.flaply.focus.widget.FlaplyWidgetUpdater
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val timerEndFmt24 = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue() = SimpleDateFormat("HH:mm", Locale.getDefault())
}
private val timerEndFmt12 = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue() = SimpleDateFormat("hh:mm a", Locale.getDefault())
}

@Immutable
data class PomodoroSessionState(
    val presets: List<PomodoroPreset> = DefaultPresets.pomodoroPresets,
    val selectedPreset: PomodoroPreset = DefaultPresets.pomodoroPresets.first(),
    val hasRemovedBuiltIns: Boolean = false,
    val phase: PomodoroPhase = PomodoroPhase.FOCUS,
    val cycleIndex: Int = 1,
    val totalSeconds: Long = 25 * 60L,
    val remainingSeconds: Long = 25 * 60L,
    val runState: TimerRunState = TimerRunState.IDLE
) {
    val progress: Float
        get() = if (totalSeconds <= 0L) 0f
        else ((totalSeconds - remainingSeconds).toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
}

@Immutable
data class TimerSessionState(
    val presets: List<TimerPreset> = DefaultPresets.timerPresets,
    val selectedPreset: TimerPreset = DefaultPresets.timerPresets[4], // 15m
    val hasRemovedBuiltIns: Boolean = false,
    val totalSeconds: Long = 15 * 60L,
    val remainingSeconds: Long = 15 * 60L,
    val runState: TimerRunState = TimerRunState.IDLE
) {
    val progress: Float
        get() = if (totalSeconds <= 0L) 0f
        else ((totalSeconds - remainingSeconds).toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
}

@Immutable
data class StopwatchSessionState(
    val running: Boolean = false,
    val elapsedMillis: Long = 0L,
    val laps: List<StopwatchLap> = emptyList()
)

@Immutable
data class ExtraTimerSlot(
    val id: String,
    val label: String,
    val selectedPreset: TimerPreset,
    val totalSeconds: Long,
    val remainingSeconds: Long,
    val runState: TimerRunState = TimerRunState.IDLE,
    val endElapsedMs: Long = 0L
) {
    val progress: Float
        get() = if (totalSeconds <= 0L) 0f
        else ((totalSeconds - remainingSeconds).toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
}

@Immutable
data class TimerUiState(
    val currentPage: AppPage = AppPage.CLOCK,
    val clockEpochMs: Long = System.currentTimeMillis(),
    val pomodoro: PomodoroSessionState = PomodoroSessionState(),
    val timer: TimerSessionState = TimerSessionState(),
    val extraTimers: List<ExtraTimerSlot> = emptyList(),
    val activeTimerIndex: Int = 0,
    val stopwatch: StopwatchSessionState = StopwatchSessionState(),
    val alarms: List<AlarmEntry> = emptyList(),
    val completedPomodoros: Int = 0,
    val focusTag: String = "Deep Work",
    val todayFocus: DailyFocusDay = DailyFocusDay("", "", 0, 0),
    val last7DaysFocus: List<DailyFocusDay> = emptyList(),
    val focusHistory: Map<String, DailyFocusDay> = emptyMap(),
    val streakDays: Int = 0,
    val appearance: AppearanceSettings = AppearanceSettings(),
    val customThemes: List<CustomThemeEntry> = emptyList(),
    val systemSounds: List<SystemSoundItem> = emptyList(),
    val ringingSource: AlertSource? = null,
    val ringingAlarm: AlarmEntry? = null,
    val controlsVisible: Boolean = true,
    val showLaunchSplash: Boolean = true,
    val lastCalendarTearDayKey: String = "",
    val worldClockCityId: String = "",
    val worldClockLocalCityId: String = "",
    val customWorldCities: List<WorldCity> = emptyList(),
    val appOpenDays: Set<String> = emptySet(),
    val appOpenStreakDays: Int = 0,
    val calendarReminders: List<CalendarReminder> = emptyList(),
    val calendarNotes: List<com.flaply.focus.model.CalendarNote> = emptyList()
) {
    fun clockFlipDisplay(): FlipClockDisplay =
        TimerFormatter.formatClockDisplay(
            epochMillis = clockEpochMs,
            use24Hour = appearance.use24HourClock,
            showSeconds = appearance.showSeconds
        )

    fun pomodoroFlipDisplay(): FlipClockDisplay {
        val (left, right, extraSec) = TimerFormatter.splitCountdown(pomodoro.remainingSeconds)
        val phaseTitle = when (pomodoro.phase) {
            PomodoroPhase.FOCUS -> "DEEP FOCUS"
            PomodoroPhase.SHORT_BREAK -> "QUICK BREATHER"
            PomodoroPhase.LONG_BREAK -> "LONG RECHARGE"
        }
        val topLeft = when (pomodoro.runState) {
            TimerRunState.IDLE -> phaseTitle
            TimerRunState.RUNNING -> "$phaseTitle · ${focusTag.uppercase(Locale.getDefault())}"
            TimerRunState.PAUSED -> "$phaseTitle · PAUSED"
            TimerRunState.FINISHED -> "DONE!"
        }
        val bottomRight = if (extraSec.isNotEmpty()) {
            extraSec
        } else {
            "${todayFocus.completedSessions}/${appearance.dailyGoalSessions} today"
        }
        return FlipClockDisplay(
            leftDigits = left,
            rightDigits = right,
            topLeftText = topLeft,
            topRightText = "Round ${pomodoro.cycleIndex}/${pomodoro.selectedPreset.cyclesBeforeLongBreak}",
            bottomLeftText = pomodoro.selectedPreset.name,
            bottomRightText = bottomRight
        )
    }

    fun timerFlipDisplay(): FlipClockDisplay {
        val (left, right, extraSec) = TimerFormatter.splitCountdown(timer.remainingSeconds)
        val endTimeText = if (timer.runState == TimerRunState.RUNNING) {
            val endMillis = clockEpochMs + timer.remainingSeconds * 1000L
            val fmt = if (appearance.use24HourClock) timerEndFmt24.get() else timerEndFmt12.get()
            "Done at ${fmt?.format(Date(endMillis)) ?: ""}"
        } else {
            TimerFormatter.formatDurationReadable(timer.totalSeconds.toInt())
        }
        val topLeft = when (timer.runState) {
            TimerRunState.IDLE -> "TIMER"
            TimerRunState.RUNNING -> "TICKING"
            TimerRunState.PAUSED -> "PAUSED"
            TimerRunState.FINISHED -> "TIME'S UP!"
        }
        return FlipClockDisplay(
            leftDigits = left,
            rightDigits = right,
            topLeftText = topLeft,
            topRightText = endTimeText,
            bottomLeftText = timer.selectedPreset.label,
            bottomRightText = extraSec
        )
    }

    fun extraTimerFlipDisplay(slot: ExtraTimerSlot): FlipClockDisplay {
        val (left, right, extraSec) = TimerFormatter.splitCountdown(slot.remainingSeconds)
        val endTimeText = if (slot.runState == TimerRunState.RUNNING) {
            val endMillis = clockEpochMs + slot.remainingSeconds * 1000L
            val fmt = if (appearance.use24HourClock) timerEndFmt24.get() else timerEndFmt12.get()
            "Done at ${fmt?.format(Date(endMillis)) ?: ""}"
        } else {
            slot.label.uppercase()
        }
        val topLeft = when (slot.runState) {
            TimerRunState.IDLE -> "${slot.label.uppercase()} · READY"
            TimerRunState.RUNNING -> "${slot.label.uppercase()} · RUNNING"
            TimerRunState.PAUSED -> "${slot.label.uppercase()} · PAUSED"
            TimerRunState.FINISHED -> "TIME'S UP!"
        }
        return FlipClockDisplay(
            leftDigits = left,
            rightDigits = right,
            topLeftText = topLeft,
            topRightText = endTimeText,
            bottomLeftText = slot.selectedPreset.label,
            bottomRightText = extraSec
        )
    }

    fun totalTimerCount(): Int = 1 + extraTimers.size

    fun stopwatchFlipDisplay(): FlipClockDisplay {
        val (left, right, corner) = TimerFormatter.splitStopwatch(stopwatch.elapsedMillis)
        val topLeft = when {
            stopwatch.running -> "STOPWATCH · RUNNING"
            stopwatch.elapsedMillis > 0L -> "STOPWATCH · PAUSED"
            else -> "STOPWATCH"
        }
        val topRight = when {
            stopwatch.laps.isNotEmpty() -> "LAP ${stopwatch.laps.size + if (stopwatch.running) 1 else 0}"
            stopwatch.running -> "LIVE"
            else -> "READY"
        }
        val bottomLeft = stopwatch.laps.firstOrNull()?.let { latest ->
            "L${latest.index} +${TimerFormatter.formatStopwatchCompact(latest.lapMillis)}"
        } ?: ""
        return FlipClockDisplay(
            leftDigits = left,
            rightDigits = right,
            topLeftText = topLeft,
            topRightText = topRight,
            bottomLeftText = bottomLeft,
            bottomRightText = corner
        )
    }
}

class TimerViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = SettingsRepository(application)
    private val alarmHelper = AlarmHelper.getInstance(application)
    private val audioEngine = FocusAudioEngine(viewModelScope)

    private val _uiState = MutableStateFlow(loadInitialState())
    val uiState: StateFlow<TimerUiState> = _uiState.asStateFlow()

    private var pomodoroJob: Job? = null
    private var pomodoroEndElapsedMs: Long = 0L

    private var timerJob: Job? = null
    private var timerEndElapsedMs: Long = 0L

    private var extraTimersJob: Job? = null

    private var stopwatchJob: Job? = null
    private var stopwatchStartElapsedMs: Long = 0L
    private var stopwatchAccumulatedMs: Long = 0L

    private var autoThemeCycleJob: Job? = null
    private var isAppVisible: Boolean = true

    init {
        OverlayAlertBridge.activeAlarmHelper = alarmHelper
        AlarmScheduler.syncAllAlarms(getApplication(), _uiState.value.alarms)
        startClockTicker()
        loadSystemSoundsAsync()
        syncAmbientAudio()
        syncAutoThemeCycle()
        observeOverlayActions()
        restoreActiveCountdownsIfAny()
        restorePendingSnoozeIfAny()
    }

    private fun restoreActiveCountdownsIfAny() {
        val nowEpoch = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()

        // Restore Timer session if running or paused
        repo.loadActiveTimerSession()?.let { saved ->
            val matchedPreset = _uiState.value.timer.presets.firstOrNull { it.id == saved.presetId }
                ?: _uiState.value.timer.selectedPreset
            when (saved.runState) {
                TimerRunState.RUNNING.name -> {
                    val leftMs = saved.endEpochMs - nowEpoch
                    if (leftMs > 1_000L) {
                        val leftSec = ((leftMs + 999L) / 1000L).coerceAtLeast(1L)
                        timerEndElapsedMs = nowElapsed + leftMs
                        _uiState.update {
                            it.copy(
                                timer = it.timer.copy(
                                    selectedPreset = matchedPreset,
                                    totalSeconds = saved.totalSeconds.coerceAtLeast(leftSec),
                                    remainingSeconds = leftSec,
                                    runState = TimerRunState.RUNNING
                                )
                            )
                        }
                        launchTimerTicker()
                    } else {
                        repo.clearActiveTimerSession()
                        _uiState.update {
                            it.copy(
                                timer = it.timer.copy(
                                    selectedPreset = matchedPreset,
                                    totalSeconds = saved.totalSeconds,
                                    remainingSeconds = 0L,
                                    runState = TimerRunState.FINISHED
                                )
                            )
                        }
                    }
                }
                TimerRunState.PAUSED.name -> {
                    if (saved.remainingSeconds > 0L) {
                        _uiState.update {
                            it.copy(
                                timer = it.timer.copy(
                                    selectedPreset = matchedPreset,
                                    totalSeconds = saved.totalSeconds.coerceAtLeast(saved.remainingSeconds),
                                    remainingSeconds = saved.remainingSeconds,
                                    runState = TimerRunState.PAUSED
                                )
                            )
                        }
                    } else {
                        repo.clearActiveTimerSession()
                    }
                }
                else -> repo.clearActiveTimerSession()
            }
        }

        // Restore Pomodoro session if running or paused
        repo.loadActivePomodoroSession()?.let { saved ->
            val matchedPreset = _uiState.value.pomodoro.presets.firstOrNull { it.id == saved.presetId }
                ?: _uiState.value.pomodoro.selectedPreset
            val restoredPhase = runCatching {
                PomodoroPhase.valueOf(saved.phase ?: PomodoroPhase.FOCUS.name)
            }.getOrDefault(PomodoroPhase.FOCUS)
            when (saved.runState) {
                TimerRunState.RUNNING.name -> {
                    val leftMs = saved.endEpochMs - nowEpoch
                    if (leftMs > 1_000L) {
                        val leftSec = ((leftMs + 999L) / 1000L).coerceAtLeast(1L)
                        pomodoroEndElapsedMs = nowElapsed + leftMs
                        _uiState.update {
                            it.copy(
                                pomodoro = it.pomodoro.copy(
                                    selectedPreset = matchedPreset,
                                    phase = restoredPhase,
                                    cycleIndex = saved.cycleIndex.coerceAtLeast(1),
                                    totalSeconds = saved.totalSeconds.coerceAtLeast(leftSec),
                                    remainingSeconds = leftSec,
                                    runState = TimerRunState.RUNNING
                                )
                            )
                        }
                        launchPomodoroTicker()
                    } else {
                        repo.clearActivePomodoroSession()
                        _uiState.update {
                            it.copy(
                                pomodoro = it.pomodoro.copy(
                                    selectedPreset = matchedPreset,
                                    phase = restoredPhase,
                                    cycleIndex = saved.cycleIndex.coerceAtLeast(1),
                                    totalSeconds = saved.totalSeconds,
                                    remainingSeconds = 0L,
                                    runState = TimerRunState.FINISHED
                                )
                            )
                        }
                    }
                }
                TimerRunState.PAUSED.name -> {
                    if (saved.remainingSeconds > 0L) {
                        _uiState.update {
                            it.copy(
                                pomodoro = it.pomodoro.copy(
                                    selectedPreset = matchedPreset,
                                    phase = restoredPhase,
                                    cycleIndex = saved.cycleIndex.coerceAtLeast(1),
                                    totalSeconds = saved.totalSeconds.coerceAtLeast(saved.remainingSeconds),
                                    remainingSeconds = saved.remainingSeconds,
                                    runState = TimerRunState.PAUSED
                                )
                            )
                        }
                    } else {
                        repo.clearActivePomodoroSession()
                    }
                }
                else -> repo.clearActivePomodoroSession()
            }
        }
    }

    private fun restorePendingSnoozeIfAny() {
        val pending = repo.loadPendingSnooze() ?: return
        val remainingMs = pending.endEpochMs - System.currentTimeMillis()
        if (remainingMs <= 1_000L) {
            repo.clearPendingSnooze()
            return
        }
        applySnoozeToVisibleTimer(
            minutes = pending.minutes,
            remainingMs = remainingMs,
            source = pending.source,
            alertId = pending.alertId
        )
    }

    private fun observeOverlayActions() {
        viewModelScope.launch {
            OverlayAlertBridge.dismissEvents.collect { source ->
                dismissActiveAlert(sourceOverride = source, notifyService = false)
            }
        }
        viewModelScope.launch {
            OverlayAlertBridge.snoozeEvents.collect { event ->
                repo.clearPendingSnooze()
                applySnoozeToVisibleTimer(
                    minutes = event.minutes,
                    remainingMs = event.minutes * 60_000L,
                    source = event.source,
                    alertId = event.alertId
                )
            }
        }
        viewModelScope.launch {
            OverlayAlertBridge.alarmTriggeredEvents.collect { alarm ->
                audioEngine.stopAmbient()
                _uiState.update {
                    it.copy(
                        alarms = repo.loadAlarms(),
                        ringingSource = AlertSource.ALARM,
                        ringingAlarm = alarm
                    )
                }
            }
        }
    }

    private fun loadInitialState(): TimerUiState {
        val appearance = repo.loadAppearance()
        val pomoPresets = repo.getAllPomodoroPresets()
        val lastPomoId = repo.loadLastPomodoroPresetId()
        val defaultPomo = PresetCatalogLogic.resolveInitialPomodoroPreset(pomoPresets, lastPomoId)
        val timerPresets = repo.getAllTimerPresets()
        val lastTimerId = repo.loadLastTimerPresetId()
        val defaultTimer = PresetCatalogLogic.resolveInitialTimerPreset(timerPresets, lastTimerId)
        val openDays = repo.recordDailyAppOpen()
        return TimerUiState(
            currentPage = AppPage.CLOCK,
            pomodoro = PomodoroSessionState(
                presets = pomoPresets,
                selectedPreset = defaultPomo,
                hasRemovedBuiltIns = repo.loadRemovedBuiltInPomodoroIds().isNotEmpty(),
                totalSeconds = defaultPomo.focusMinutes * 60L,
                remainingSeconds = defaultPomo.focusMinutes * 60L
            ),
            timer = TimerSessionState(
                presets = timerPresets,
                selectedPreset = defaultTimer,
                hasRemovedBuiltIns = repo.loadRemovedBuiltInTimerIds().isNotEmpty(),
                totalSeconds = defaultTimer.durationSeconds.toLong(),
                remainingSeconds = defaultTimer.durationSeconds.toLong()
            ),
            alarms = repo.loadAlarms(),
            completedPomodoros = repo.loadCompletedPomodoros(),
            focusTag = repo.loadFocusTag(),
            todayFocus = repo.loadTodayStats(),
            last7DaysFocus = repo.loadLast7DaysStats(),
            focusHistory = repo.loadAllFocusHistory(),
            streakDays = repo.calculateStreakDays(),
            appearance = appearance,
            customThemes = repo.loadCustomThemes(),
            lastCalendarTearDayKey = repo.loadLastCalendarTearDay(),
            worldClockCityId = repo.loadWorldClockCityId(),
            worldClockLocalCityId = repo.loadWorldClockLocalCityId(),
            customWorldCities = repo.loadCustomWorldCities(),
            appOpenDays = openDays,
            appOpenStreakDays = repo.calculateAppOpenStreakDays(openDays),
            calendarReminders = repo.loadCalendarReminders(),
            calendarNotes = repo.loadCalendarNotes()
        )
    }

    private fun loadSystemSoundsAsync() {
        viewModelScope.launch {
            val sounds = withContext(Dispatchers.IO) {
                AlarmHelper.loadAllSystemSounds(getApplication())
            }
            _uiState.update { it.copy(systemSounds = sounds) }
        }
    }

    private fun startClockTicker() {
        viewModelScope.launch {
            while (isActive) {
                val now = System.currentTimeMillis()
                _uiState.update { it.copy(clockEpochMs = now) }
                val millisToNextSecond = 1000L - (now % 1000L)
                delay(millisToNextSecond.coerceIn(50L, 1000L))
            }
        }
    }

    fun onAppForegroundChanged(visible: Boolean) {
        isAppVisible = visible
        OverlayAlertBridge.isAppVisible = visible
        syncAutoThemeCycle()
        val state = _uiState.value
        if (visible) {
            TimerOverlayService.hideOverlayOnly(getApplication())
        } else {
            FlaplyWidgetUpdater.refreshAllWidgets(getApplication())
            if (state.ringingSource != null) {
            val title = when (state.ringingSource) {
                AlertSource.ALARM -> state.ringingAlarm?.label ?: "Alarm!"
                AlertSource.POMODORO -> "Session Complete!"
                AlertSource.TIMER -> "Time's Up!"
            }
            TimerOverlayService.showAlertOverlay(
                context = getApplication(),
                title = title,
                accentColorArgb = state.appearance.customAccentColorHex.toInt(),
                alertSource = state.ringingSource.name,
                alertId = state.ringingAlarm?.id ?: "alert_${state.ringingSource.name.lowercase()}",
                soundUri = state.ringingAlarm?.soundUri ?: state.appearance.alertSoundUri,
                vibrate = state.ringingAlarm?.vibrate ?: true
            )
            }
        }
    }

    fun markOverlayPromptSeen() {
        if (!_uiState.value.appearance.hasSeenOverlayPrompt) {
            updateAppearance { it.copy(hasSeenOverlayPrompt = true) }
        }
    }

    fun onPageChanged(page: AppPage) {
        _uiState.update { it.copy(currentPage = page) }
    }

    fun onLaunchSplashFinished() {
        _uiState.update { it.copy(showLaunchSplash = false) }
    }

    fun onDigitFlip() {
        if (_uiState.value.appearance.flipSoundEnabled) {
            audioEngine.playFlipTick()
        }
    }

    fun toggleControlsVisibility() {
        _uiState.update { it.copy(controlsVisible = !it.controlsVisible) }
    }

    fun markPomodoroIntroSeen() {
        if (!_uiState.value.appearance.hasSeenPomodoroIntro) {
            updateAppearance { it.copy(hasSeenPomodoroIntro = true) }
        }
    }

    fun markGestureGuideSeen() {
        if (!_uiState.value.appearance.hasSeenGestureGuide) {
            updateAppearance { it.copy(hasSeenGestureGuide = true) }
        }
    }

    fun setAutoCycleThemes(enabled: Boolean) {
        updateAppearance { it.copy(autoCycleThemes = enabled) }
        syncAutoThemeCycle()
    }

    fun setClockScale(scale: Float) {
        val clamped = scale.coerceIn(0.70f, 1.18f)
        updateAppearance { it.copy(clockScale = clamped) }
    }

    fun setScreenBrightness(brightness: Float) {
        val normalized = if (brightness < 0f) -1f else brightness.coerceIn(0.02f, 1.0f)
        updateAppearance { it.copy(screenBrightness = normalized) }
    }

    private fun syncAutoThemeCycle() {
        autoThemeCycleJob?.cancel()
        val shouldCycle = isAppVisible && _uiState.value.appearance.autoCycleThemes
        if (!shouldCycle) return
        autoThemeCycleJob = viewModelScope.launch {
            while (isActive) {
                delay(30_000L)
                val wallpapers = DefaultPresets.minimalistWallpapers
                if (wallpapers.isEmpty()) continue
                val currentId = _uiState.value.appearance.wallpaperId
                val curIdx = wallpapers.indexOfFirst { it.id == currentId }
                val next = wallpapers[(curIdx + 1) % wallpapers.size]
                applyWallpaperPreset(next)
            }
        }
    }

    fun setFocusTag(tag: String) {
        val clean = tag.trim().ifEmpty { "Deep Work" }
        repo.saveFocusTag(clean)
        _uiState.update { it.copy(focusTag = clean) }
    }

    // --- Independent Pomodoro Engine ---

    fun selectPomodoroPreset(preset: PomodoroPreset) {
        pomodoroJob?.cancel()
        if (_uiState.value.ringingSource == AlertSource.POMODORO) {
            alarmHelper.stopAll()
        }
        repo.saveLastPomodoroPresetId(preset.id)
        val dur = preset.focusMinutes * 60L
        _uiState.update {
            it.copy(
                pomodoro = it.pomodoro.copy(
                    selectedPreset = preset,
                    phase = PomodoroPhase.FOCUS,
                    cycleIndex = 1,
                    totalSeconds = dur,
                    remainingSeconds = dur,
                    runState = TimerRunState.IDLE
                ),
                ringingSource = if (it.ringingSource == AlertSource.POMODORO) null else it.ringingSource
            )
        }
        syncAmbientAudio()
    }

    fun addCustomPomodoroPreset(
        name: String,
        focusMinutes: Int,
        shortBreakMinutes: Int,
        longBreakMinutes: Int,
        cycles: Int,
        colorHex: Long? = null
    ) {
        val cleanName = name.trim().ifEmpty { "Custom $focusMinutes/$shortBreakMinutes" }
        val preset = PomodoroPreset(
            id = "custom_pomo_${System.currentTimeMillis()}",
            name = cleanName,
            focusMinutes = focusMinutes.coerceIn(1, 180),
            shortBreakMinutes = shortBreakMinutes.coerceIn(1, 60),
            longBreakMinutes = longBreakMinutes.coerceIn(1, 90),
            cyclesBeforeLongBreak = cycles.coerceIn(1, 10),
            isCustom = true,
            colorHex = colorHex
        )
        val updated = listOf(preset) + repo.loadCustomPomodoroPresets()
        repo.saveCustomPomodoroPresets(updated)
        if (colorHex != null) {
            repo.savePomodoroPresetColor(preset.id, colorHex)
        }
        repo.prependToPomodoroOrder(preset.id)
        val ordered = repo.getAllPomodoroPresets()
        _uiState.update { it.copy(pomodoro = it.pomodoro.copy(presets = ordered)) }
        selectPomodoroPreset(preset)
    }

    fun setPomodoroPresetColor(presetId: String, colorHex: Long?) {
        repo.savePomodoroPresetColor(presetId, colorHex)
        val ordered = repo.getAllPomodoroPresets()
        _uiState.update { state ->
            val updatedSelected = if (state.pomodoro.selectedPreset.id == presetId) {
                ordered.firstOrNull { it.id == presetId }
                    ?: state.pomodoro.selectedPreset.copy(colorHex = colorHex)
            } else {
                state.pomodoro.selectedPreset
            }
            state.copy(
                pomodoro = state.pomodoro.copy(
                    presets = ordered,
                    selectedPreset = updatedSelected
                )
            )
        }
    }

    fun reorderPomodoroPresets(ids: List<String>) {
        repo.savePomodoroPresetOrder(ids)
        val ordered = repo.getAllPomodoroPresets()
        _uiState.update { it.copy(pomodoro = it.pomodoro.copy(presets = ordered)) }
    }

    fun deletePomodoroPreset(presetId: String) {
        val current = _uiState.value.pomodoro
        val target = current.presets.firstOrNull { it.id == presetId }
            ?: DefaultPresets.pomodoroPresets.firstOrNull { it.id == presetId }
            ?: return
        repo.deletePomodoroPreset(target)
        val updated = repo.getAllPomodoroPresets()
        val removedAny = repo.loadRemovedBuiltInPomodoroIds().isNotEmpty()
        _uiState.update {
            it.copy(
                pomodoro = it.pomodoro.copy(
                    presets = updated,
                    hasRemovedBuiltIns = removedAny
                )
            )
        }
        if (current.selectedPreset.id == presetId) {
            if (updated.isNotEmpty()) {
                selectPomodoroPreset(updated.first())
            } else {
                repo.clearLastPomodoroPresetId()
                val fallback = PresetCatalogLogic.resolvePomodoroAfterDelete(
                    remaining = updated,
                    currentSelected = current.selectedPreset,
                    deletedId = presetId
                )
                _uiState.update {
                    it.copy(pomodoro = it.pomodoro.copy(selectedPreset = fallback))
                }
            }
        }
    }

    fun restoreDefaultPomodoroPresets() {
        repo.restoreDefaultPomodoroPresets()
        val ordered = repo.getAllPomodoroPresets()
        _uiState.update {
            it.copy(
                pomodoro = it.pomodoro.copy(
                    presets = ordered,
                    hasRemovedBuiltIns = false
                )
            )
        }
    }

    fun startOrResumePomodoro() {
        val pomo = _uiState.value.pomodoro
        if (pomo.runState == TimerRunState.RUNNING) return
        alarmHelper.stopAll()

        val startRemaining = if (pomo.runState == TimerRunState.FINISHED || pomo.remainingSeconds <= 0L) {
            pomo.totalSeconds
        } else {
            pomo.remainingSeconds
        }
        if (startRemaining <= 0L) return

        pomodoroEndElapsedMs = SystemClock.elapsedRealtime() + startRemaining * 1000L
        _uiState.update {
            it.copy(
                pomodoro = it.pomodoro.copy(
                    remainingSeconds = startRemaining,
                    runState = TimerRunState.RUNNING
                ),
                ringingSource = if (it.ringingSource == AlertSource.POMODORO) null else it.ringingSource
            )
        }
        syncAmbientAudio()
        syncForegroundService()
        launchPomodoroTicker()
    }

    fun pausePomodoro() {
        if (_uiState.value.pomodoro.runState != TimerRunState.RUNNING) return
        pomodoroJob?.cancel()
        val leftMs = (pomodoroEndElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        val leftSec = ((leftMs + 999L) / 1000L).coerceAtLeast(0L)
        _uiState.update {
            it.copy(
                pomodoro = it.pomodoro.copy(
                    remainingSeconds = leftSec,
                    runState = TimerRunState.PAUSED
                )
            )
        }
        syncAmbientAudio()
        syncForegroundService()
    }

    fun resetPomodoro() {
        if (_uiState.value.pomodoro.runState == TimerRunState.RUNNING) return
        pomodoroJob?.cancel()
        if (_uiState.value.ringingSource == AlertSource.POMODORO) {
            alarmHelper.stopAll()
        }
        _uiState.update { state ->
            val dur = durationForPhase(state.pomodoro.selectedPreset, state.pomodoro.phase)
            state.copy(
                pomodoro = state.pomodoro.copy(
                    totalSeconds = dur,
                    remainingSeconds = dur,
                    runState = TimerRunState.IDLE
                ),
                ringingSource = if (state.ringingSource == AlertSource.POMODORO) null else state.ringingSource
            )
        }
        syncAmbientAudio()
        syncForegroundService()
    }

    fun addOneMinutePomodoro() {
        if (_uiState.value.pomodoro.runState == TimerRunState.RUNNING) {
            pomodoroEndElapsedMs += 60_000L
        }
        _uiState.update {
            it.copy(
                pomodoro = it.pomodoro.copy(
                    totalSeconds = it.pomodoro.totalSeconds + 60L,
                    remainingSeconds = it.pomodoro.remainingSeconds + 60L
                )
            )
        }
        syncForegroundService()
    }

    fun skipPomodoroPhase() {
        pomodoroJob?.cancel()
        if (_uiState.value.ringingSource == AlertSource.POMODORO) {
            alarmHelper.stopAll()
        }
        advancePomodoroPhase(autoStart = false)
        syncAmbientAudio()
    }

    private fun launchPomodoroTicker() {
        pomodoroJob?.cancel()
        pomodoroJob = viewModelScope.launch {
            while (isActive) {
                val remainingMs = pomodoroEndElapsedMs - SystemClock.elapsedRealtime()
                if (remainingMs <= 0L) {
                    onPomodoroFinished()
                    break
                }
                val wholeSec = ((remainingMs + 999L) / 1000L)
                _uiState.update { current ->
                    if (current.pomodoro.remainingSeconds != wholeSec) {
                        current.copy(pomodoro = current.pomodoro.copy(remainingSeconds = wholeSec))
                    } else current
                }
                delay(100L)
            }
        }
    }

    private fun onPomodoroFinished() {
        repo.clearActivePomodoroSession()
        AlarmScheduler.cancelCountdownWake(getApplication(), AlarmScheduler.REQ_POMODORO_WAKE)
        val state = _uiState.value
        audioEngine.stopAmbient()
        alarmHelper.triggerAlert(
            playSound = state.appearance.soundEnabled,
            vibrate = state.appearance.vibrationEnabled,
            soundUriString = state.appearance.alertSoundUri
        )

        val wasFocus = state.pomodoro.phase == PomodoroPhase.FOCUS
        val newCompleted = if (wasFocus) state.completedPomodoros + 1 else state.completedPomodoros
        if (wasFocus) {
            repo.saveCompletedPomodoros(newCompleted)
            repo.recordFocusSession(state.pomodoro.selectedPreset.focusMinutes)
        }

        if (state.appearance.autoStartNextPhase) {
            _uiState.update {
                it.copy(
                    completedPomodoros = newCompleted,
                    todayFocus = repo.loadTodayStats(),
                    last7DaysFocus = repo.loadLast7DaysStats(),
                    focusHistory = repo.loadAllFocusHistory(),
                    streakDays = repo.calculateStreakDays()
                )
            }
            advancePomodoroPhase(autoStart = true)
        } else {
            _uiState.update {
                it.copy(
                    pomodoro = it.pomodoro.copy(
                        remainingSeconds = 0L,
                        runState = TimerRunState.FINISHED
                    ),
                    completedPomodoros = newCompleted,
                    todayFocus = repo.loadTodayStats(),
                    last7DaysFocus = repo.loadLast7DaysStats(),
                    focusHistory = repo.loadAllFocusHistory(),
                    streakDays = repo.calculateStreakDays(),
                    ringingSource = AlertSource.POMODORO
                )
            }
            TimerOverlayService.showAlertOverlay(
                context = getApplication(),
                title = "Pomodoro Complete!",
                accentColorArgb = state.appearance.customAccentColorHex.toInt(),
                alertSource = "POMODORO",
                alertId = "alert_pomodoro",
                soundUri = state.appearance.alertSoundUri,
                vibrate = true
            )
        }
    }

    private fun advancePomodoroPhase(autoStart: Boolean) {
        _uiState.update { state ->
            val pomo = state.pomodoro
            val preset = pomo.selectedPreset
            val (nextPhase, nextCycle) = when (pomo.phase) {
                PomodoroPhase.FOCUS -> {
                    if (pomo.cycleIndex >= preset.cyclesBeforeLongBreak) {
                        PomodoroPhase.LONG_BREAK to pomo.cycleIndex
                    } else {
                        PomodoroPhase.SHORT_BREAK to pomo.cycleIndex
                    }
                }
                PomodoroPhase.SHORT_BREAK -> PomodoroPhase.FOCUS to (pomo.cycleIndex + 1)
                PomodoroPhase.LONG_BREAK -> PomodoroPhase.FOCUS to 1
            }
            val nextDur = durationForPhase(preset, nextPhase)
            state.copy(
                pomodoro = pomo.copy(
                    phase = nextPhase,
                    cycleIndex = nextCycle,
                    totalSeconds = nextDur,
                    remainingSeconds = nextDur,
                    runState = if (autoStart) TimerRunState.RUNNING else TimerRunState.IDLE
                ),
                ringingSource = if (state.ringingSource == AlertSource.POMODORO) null else state.ringingSource
            )
        }
        if (autoStart) {
            pomodoroEndElapsedMs = SystemClock.elapsedRealtime() + _uiState.value.pomodoro.remainingSeconds * 1000L
            launchPomodoroTicker()
            syncAmbientAudio()
        }
    }

    private fun durationForPhase(preset: PomodoroPreset, phase: PomodoroPhase): Long =
        when (phase) {
            PomodoroPhase.FOCUS -> preset.focusMinutes * 60L
            PomodoroPhase.SHORT_BREAK -> preset.shortBreakMinutes * 60L
            PomodoroPhase.LONG_BREAK -> preset.longBreakMinutes * 60L
        }

    // --- Independent Timer Engine ---

    fun selectTimerPreset(preset: TimerPreset) {
        timerJob?.cancel()
        if (_uiState.value.ringingSource == AlertSource.TIMER) {
            alarmHelper.stopAll()
        }
        repo.saveLastTimerPresetId(preset.id)
        val dur = preset.durationSeconds.toLong()
        _uiState.update {
            it.copy(
                timer = it.timer.copy(
                    selectedPreset = preset,
                    totalSeconds = dur,
                    remainingSeconds = dur,
                    runState = TimerRunState.IDLE
                ),
                ringingSource = if (it.ringingSource == AlertSource.TIMER) null else it.ringingSource
            )
        }
        syncAmbientAudio()
    }

    fun setCustomTimerDuration(
        hours: Int,
        minutes: Int,
        seconds: Int,
        saveAsPresetName: String? = null,
        colorHex: Long? = null
    ) {
        val total = (hours.coerceIn(0, 99) * 3600) +
            (minutes.coerceIn(0, 59) * 60) +
            seconds.coerceIn(0, 59)
        if (total <= 0) return

        timerJob?.cancel()
        if (_uiState.value.ringingSource == AlertSource.TIMER) {
            alarmHelper.stopAll()
        }

        val label = saveAsPresetName?.trim()?.takeIf { it.isNotEmpty() }
            ?: TimerFormatter.formatDurationReadable(total)
        val isSaved = saveAsPresetName != null
        val customPreset = TimerPreset(
            id = if (isSaved) "custom_timer_${System.currentTimeMillis()}" else "custom_inline",
            label = label,
            durationSeconds = total,
            isCustom = isSaved,
            colorHex = if (isSaved) colorHex else null
        )

        val updatedPresets = if (isSaved) {
            val list = listOf(customPreset) + repo.loadCustomTimerPresets()
            repo.saveCustomTimerPresets(list)
            if (colorHex != null) {
                repo.saveTimerPresetColor(customPreset.id, colorHex)
            }
            repo.prependToTimerOrder(customPreset.id)
            repo.saveLastTimerPresetId(customPreset.id)
            repo.getAllTimerPresets()
        } else {
            _uiState.value.timer.presets
        }

        _uiState.update {
            it.copy(
                timer = it.timer.copy(
                    presets = updatedPresets,
                    selectedPreset = customPreset,
                    totalSeconds = total.toLong(),
                    remainingSeconds = total.toLong(),
                    runState = TimerRunState.IDLE
                ),
                ringingSource = if (it.ringingSource == AlertSource.TIMER) null else it.ringingSource
            )
        }
        syncAmbientAudio()
    }

    fun setTimerPresetColor(presetId: String, colorHex: Long?) {
        repo.saveTimerPresetColor(presetId, colorHex)
        val ordered = repo.getAllTimerPresets()
        _uiState.update { state ->
            val updatedSelected = if (state.timer.selectedPreset.id == presetId) {
                ordered.firstOrNull { it.id == presetId }
                    ?: state.timer.selectedPreset.copy(colorHex = colorHex)
            } else {
                state.timer.selectedPreset
            }
            state.copy(
                timer = state.timer.copy(
                    presets = ordered,
                    selectedPreset = updatedSelected
                )
            )
        }
    }

    fun reorderTimerPresets(ids: List<String>) {
        repo.saveTimerPresetOrder(ids)
        val ordered = repo.getAllTimerPresets()
        _uiState.update { it.copy(timer = it.timer.copy(presets = ordered)) }
    }

    fun deleteTimerPreset(presetId: String) {
        val current = _uiState.value.timer
        val target = current.presets.firstOrNull { it.id == presetId }
            ?: DefaultPresets.timerPresets.firstOrNull { it.id == presetId }
            ?: return
        repo.deleteTimerPreset(target)
        val updated = repo.getAllTimerPresets()
        val removedAny = repo.loadRemovedBuiltInTimerIds().isNotEmpty()
        _uiState.update {
            it.copy(
                timer = it.timer.copy(
                    presets = updated,
                    hasRemovedBuiltIns = removedAny
                )
            )
        }
        if (current.selectedPreset.id == presetId) {
            if (updated.isNotEmpty()) {
                selectTimerPreset(updated.first())
            } else {
                repo.clearLastTimerPresetId()
                val fallback = PresetCatalogLogic.resolveTimerAfterDelete(
                    remaining = updated,
                    currentSelected = current.selectedPreset,
                    deletedId = presetId
                )
                _uiState.update {
                    it.copy(timer = it.timer.copy(selectedPreset = fallback))
                }
            }
        }
    }

    fun restoreDefaultTimerPresets() {
        repo.restoreDefaultTimerPresets()
        val ordered = repo.getAllTimerPresets()
        _uiState.update {
            it.copy(
                timer = it.timer.copy(
                    presets = ordered,
                    hasRemovedBuiltIns = false
                )
            )
        }
    }

    fun startOrResumeTimer() {
        val t = _uiState.value.timer
        if (t.runState == TimerRunState.RUNNING) return
        alarmHelper.stopAll()

        val startRemaining = if (t.runState == TimerRunState.FINISHED || t.remainingSeconds <= 0L) {
            t.totalSeconds
        } else {
            t.remainingSeconds
        }
        if (startRemaining <= 0L) return

        timerEndElapsedMs = SystemClock.elapsedRealtime() + startRemaining * 1000L
        _uiState.update {
            it.copy(
                timer = it.timer.copy(
                    remainingSeconds = startRemaining,
                    runState = TimerRunState.RUNNING
                ),
                ringingSource = if (it.ringingSource == AlertSource.TIMER) null else it.ringingSource
            )
        }
        syncAmbientAudio()
        syncForegroundService()
        launchTimerTicker()
    }

    fun pauseTimer() {
        if (_uiState.value.timer.runState != TimerRunState.RUNNING) return
        timerJob?.cancel()
        val leftMs = (timerEndElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        val leftSec = ((leftMs + 999L) / 1000L).coerceAtLeast(0L)
        _uiState.update {
            it.copy(
                timer = it.timer.copy(
                    remainingSeconds = leftSec,
                    runState = TimerRunState.PAUSED
                )
            )
        }
        syncAmbientAudio()
        syncForegroundService()
    }

    fun resetTimer() {
        if (_uiState.value.timer.runState == TimerRunState.RUNNING) return
        timerJob?.cancel()
        if (_uiState.value.ringingSource == AlertSource.TIMER) {
            alarmHelper.stopAll()
        }
        _uiState.update { state ->
            val dur = state.timer.selectedPreset.durationSeconds.toLong()
            state.copy(
                timer = state.timer.copy(
                    totalSeconds = dur,
                    remainingSeconds = dur,
                    runState = TimerRunState.IDLE
                ),
                ringingSource = if (state.ringingSource == AlertSource.TIMER) null else state.ringingSource
            )
        }
        syncAmbientAudio()
        syncForegroundService()
    }

    fun addOneMinuteTimer() {
        if (_uiState.value.timer.runState == TimerRunState.RUNNING) {
            timerEndElapsedMs += 60_000L
        }
        _uiState.update {
            it.copy(
                timer = it.timer.copy(
                    totalSeconds = it.timer.totalSeconds + 60L,
                    remainingSeconds = it.timer.remainingSeconds + 60L
                )
            )
        }
        syncForegroundService()
    }

    private fun launchTimerTicker() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                val remainingMs = timerEndElapsedMs - SystemClock.elapsedRealtime()
                if (remainingMs <= 0L) {
                    onTimerFinished()
                    break
                }
                val wholeSec = ((remainingMs + 999L) / 1000L)
                _uiState.update { current ->
                    if (current.timer.remainingSeconds != wholeSec) {
                        current.copy(timer = current.timer.copy(remainingSeconds = wholeSec))
                    } else current
                }
                delay(100L)
            }
        }
    }

    private fun onTimerFinished() {
        repo.clearActiveTimerSession()
        AlarmScheduler.cancelCountdownWake(getApplication(), AlarmScheduler.REQ_TIMER_WAKE)
        val state = _uiState.value
        audioEngine.stopAmbient()
        alarmHelper.triggerAlert(
            playSound = state.appearance.soundEnabled,
            vibrate = state.appearance.vibrationEnabled,
            soundUriString = state.appearance.alertSoundUri
        )
        if (state.timer.totalSeconds >= 300L) {
            repo.recordFocusSession((state.timer.totalSeconds / 60L).toInt())
        }
        _uiState.update {
            it.copy(
                timer = it.timer.copy(
                    remainingSeconds = 0L,
                    runState = TimerRunState.FINISHED
                ),
                todayFocus = repo.loadTodayStats(),
                last7DaysFocus = repo.loadLast7DaysStats(),
                focusHistory = repo.loadAllFocusHistory(),
                streakDays = repo.calculateStreakDays(),
                ringingSource = AlertSource.TIMER
            )
        }
        TimerOverlayService.showAlertOverlay(
            context = getApplication(),
            title = "Time's Up!",
            accentColorArgb = state.appearance.customAccentColorHex.toInt(),
            alertSource = "TIMER",
            alertId = "alert_timer",
            soundUri = state.appearance.alertSoundUri,
            vibrate = true
        )
    }

    // --- Unlimited Multi-Timer Stack ---

    fun addExtraTimer() {
        val current = _uiState.value
        val nextNum = current.extraTimers.size + 2
        val preset = current.timer.presets.firstOrNull { it.durationSeconds == 300 }
            ?: current.timer.presets.firstOrNull()
            ?: current.timer.selectedPreset
        val dur = preset.durationSeconds.toLong().coerceAtLeast(60L)
        val slot = ExtraTimerSlot(
            id = "extra_timer_${System.currentTimeMillis()}_$nextNum",
            label = "Timer $nextNum",
            selectedPreset = preset,
            totalSeconds = dur,
            remainingSeconds = dur,
            runState = TimerRunState.IDLE
        )
        _uiState.update { state ->
            val updated = state.extraTimers + slot
            state.copy(
                extraTimers = updated,
                activeTimerIndex = updated.size // focus newly created timer immediately
            )
        }
    }

    fun removeExtraTimer(id: String) {
        _uiState.update { state ->
            val idx = state.extraTimers.indexOfFirst { it.id == id }
            if (idx < 0) return@update state
            val updated = state.extraTimers.filterNot { it.id == id }
            val renumbered = updated.mapIndexed { i, slot ->
                slot.copy(label = "Timer ${i + 2}")
            }
            val newActive = state.activeTimerIndex.coerceIn(0, renumbered.size)
            state.copy(extraTimers = renumbered, activeTimerIndex = newActive)
        }
        syncExtraTimersTicker()
    }

    fun switchActiveTimer(delta: Int) {
        _uiState.update { state ->
            val total = state.totalTimerCount()
            if (total <= 1) return@update state
            val next = Math.floorMod(state.activeTimerIndex + delta, total)
            state.copy(activeTimerIndex = next)
        }
    }

    fun setActiveTimerIndex(index: Int) {
        _uiState.update { state ->
            val clamped = index.coerceIn(0, state.extraTimers.size)
            state.copy(activeTimerIndex = clamped)
        }
    }

    fun selectPresetForActiveTimer(preset: TimerPreset) {
        val activeIdx = _uiState.value.activeTimerIndex
        if (activeIdx == 0) {
            selectTimerPreset(preset)
            return
        }
        val extraIdx = activeIdx - 1
        _uiState.update { state ->
            val list = state.extraTimers.toMutableList()
            val slot = list.getOrNull(extraIdx) ?: return@update state
            val dur = preset.durationSeconds.toLong()
            list[extraIdx] = slot.copy(
                selectedPreset = preset,
                totalSeconds = dur,
                remainingSeconds = dur,
                runState = TimerRunState.IDLE,
                endElapsedMs = 0L
            )
            state.copy(extraTimers = list)
        }
        syncExtraTimersTicker()
    }

    fun startOrPauseActiveTimer() {
        val state = _uiState.value
        val activeIdx = state.activeTimerIndex
        if (activeIdx == 0) {
            if (state.timer.runState == TimerRunState.RUNNING) pauseTimer()
            else startOrResumeTimer()
            return
        }
        val extraIdx = activeIdx - 1
        val slot = state.extraTimers.getOrNull(extraIdx) ?: return
        if (slot.runState == TimerRunState.RUNNING) {
            val leftMs = (slot.endElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
            val leftSec = ((leftMs + 999L) / 1000L).coerceAtLeast(0L)
            _uiState.update { s ->
                val list = s.extraTimers.toMutableList()
                val cur = list.getOrNull(extraIdx) ?: return@update s
                list[extraIdx] = cur.copy(
                    remainingSeconds = leftSec,
                    runState = TimerRunState.PAUSED,
                    endElapsedMs = 0L
                )
                s.copy(extraTimers = list)
            }
        } else {
            val startRem = if (slot.runState == TimerRunState.FINISHED || slot.remainingSeconds <= 0L) {
                slot.totalSeconds
            } else slot.remainingSeconds
            if (startRem <= 0L) return
            val endMs = SystemClock.elapsedRealtime() + startRem * 1000L
            _uiState.update { s ->
                val list = s.extraTimers.toMutableList()
                val cur = list.getOrNull(extraIdx) ?: return@update s
                list[extraIdx] = cur.copy(
                    remainingSeconds = startRem,
                    runState = TimerRunState.RUNNING,
                    endElapsedMs = endMs
                )
                s.copy(
                    extraTimers = list,
                    ringingSource = if (s.ringingSource == AlertSource.TIMER) null else s.ringingSource
                )
            }
        }
        syncExtraTimersTicker()
    }

    fun resetActiveTimer() {
        val state = _uiState.value
        val activeIdx = state.activeTimerIndex
        if (activeIdx == 0) {
            resetTimer()
            return
        }
        val extraIdx = activeIdx - 1
        val slot = state.extraTimers.getOrNull(extraIdx) ?: return
        // Disallow reset while actively running to avoid accidental touches
        if (slot.runState == TimerRunState.RUNNING) return
        val dur = slot.selectedPreset.durationSeconds.toLong()
        _uiState.update { s ->
            val list = s.extraTimers.toMutableList()
            val cur = list.getOrNull(extraIdx) ?: return@update s
            list[extraIdx] = cur.copy(
                totalSeconds = dur,
                remainingSeconds = dur,
                runState = TimerRunState.IDLE,
                endElapsedMs = 0L
            )
            s.copy(extraTimers = list)
        }
        syncExtraTimersTicker()
    }

    private fun syncExtraTimersTicker() {
        val hasRunning = _uiState.value.extraTimers.any { it.runState == TimerRunState.RUNNING }
        if (!hasRunning) {
            extraTimersJob?.cancel()
            extraTimersJob = null
            return
        }
        if (extraTimersJob?.isActive == true) return
        extraTimersJob = viewModelScope.launch {
            while (isActive) {
                val now = SystemClock.elapsedRealtime()
                val finishedLabels = mutableListOf<String>()
                var changed = false
                var anyStillRunning = false
                _uiState.update { state ->
                    if (state.extraTimers.none { it.runState == TimerRunState.RUNNING }) return@update state
                    val updated = state.extraTimers.map { slot ->
                        if (slot.runState != TimerRunState.RUNNING) slot
                        else {
                            val remMs = slot.endElapsedMs - now
                            if (remMs <= 0L) {
                                finishedLabels.add(slot.label)
                                changed = true
                                slot.copy(remainingSeconds = 0L, runState = TimerRunState.FINISHED, endElapsedMs = 0L)
                            } else {
                                anyStillRunning = true
                                val wholeSec = ((remMs + 999L) / 1000L)
                                if (wholeSec != slot.remainingSeconds) {
                                    changed = true
                                    slot.copy(remainingSeconds = wholeSec)
                                } else slot
                            }
                        }
                    }
                    if (!changed) state
                    else state.copy(
                        extraTimers = updated,
                        ringingSource = if (finishedLabels.isNotEmpty()) AlertSource.TIMER else state.ringingSource
                    )
                }
                if (finishedLabels.isNotEmpty()) {
                    val s = _uiState.value
                    alarmHelper.triggerAlert(
                        playSound = s.appearance.soundEnabled,
                        vibrate = s.appearance.vibrationEnabled,
                        soundUriString = s.appearance.alertSoundUri
                    )
                    TimerOverlayService.showAlertOverlay(
                        context = getApplication(),
                        title = "${finishedLabels.first()} is up!",
                        accentColorArgb = s.appearance.customAccentColorHex.toInt(),
                        alertSource = "TIMER",
                        alertId = "alert_extra_timer",
                        soundUri = s.appearance.alertSoundUri,
                        vibrate = true
                    )
                }
                if (!anyStillRunning) break
                delay(220L)
            }
            extraTimersJob = null
        }
    }

    // --- Alarms ---

    fun saveAlarm(alarm: AlarmEntry) {
        val current = _uiState.value.alarms
        val exists = current.any { it.id == alarm.id }
        val updated = (if (exists) {
            current.map { if (it.id == alarm.id) alarm else it }
        } else {
            current + alarm
        }).sortedWith(compareBy({ it.hour }, { it.minute }))
        repo.saveAlarms(updated)
        AlarmScheduler.syncAllAlarms(getApplication(), updated)
        _uiState.update { it.copy(alarms = updated) }
    }

    fun toggleAlarm(id: String, enabled: Boolean) {
        val updated = _uiState.value.alarms.map {
            if (it.id == id) it.copy(enabled = enabled) else it
        }
        repo.saveAlarms(updated)
        AlarmScheduler.syncAllAlarms(getApplication(), updated)
        _uiState.update { it.copy(alarms = updated) }
    }

    fun deleteAlarm(id: String) {
        val updated = _uiState.value.alarms.filterNot { it.id == id }
        repo.saveAlarms(updated)
        AlarmScheduler.cancelAlarm(getApplication(), id)
        _uiState.update { it.copy(alarms = updated) }
    }

    fun snoozeRingingAlarm(minutes: Int = 5) {
        val alarm = _uiState.value.ringingAlarm
        alarmHelper.stopAll()
        if (alarm != null) {
            AlarmScheduler.scheduleSnooze(
                context = getApplication(),
                alarmId = alarm.id,
                label = alarm.label,
                soundUri = alarm.soundUri ?: _uiState.value.appearance.alertSoundUri,
                vibrate = alarm.vibrate,
                minutes = minutes
            )
        }
        _uiState.update { it.copy(ringingSource = null, ringingAlarm = null) }
        syncAmbientAudio()
        syncForegroundService()
    }

    private fun applySnoozeToVisibleTimer(
        minutes: Int,
        remainingMs: Long,
        source: String,
        alertId: String
    ) {
        alarmHelper.stopAll()
        val totalSec = (minutes * 60L).coerceAtLeast(1L)
        val remainingSec = ((remainingMs + 999L) / 1000L).coerceAtLeast(1L)
        val ctx = getApplication<Application>()

        when (source) {
            "TIMER" -> {
                // Cancel the separate AlarmManager snooze; syncForegroundService() keeps
                // the live timer's Doze wake backup aligned instead.
                AlarmScheduler.cancelAlarm(ctx, alertId)
                timerJob?.cancel()
                timerEndElapsedMs = SystemClock.elapsedRealtime() + remainingMs
                _uiState.update { state ->
                    state.copy(
                        currentPage = AppPage.TIMER,
                        timer = state.timer.copy(
                            totalSeconds = maxOf(totalSec, remainingSec),
                            remainingSeconds = remainingSec,
                            runState = TimerRunState.RUNNING
                        ),
                        ringingSource = null,
                        ringingAlarm = null
                    )
                }
                launchTimerTicker()
            }
            "POMODORO" -> {
                AlarmScheduler.cancelAlarm(ctx, alertId)
                pomodoroJob?.cancel()
                pomodoroEndElapsedMs = SystemClock.elapsedRealtime() + remainingMs
                _uiState.update { state ->
                    state.copy(
                        currentPage = AppPage.POMODORO,
                        pomodoro = state.pomodoro.copy(
                            totalSeconds = maxOf(totalSec, remainingSec),
                            remainingSeconds = remainingSec,
                            runState = TimerRunState.RUNNING
                        ),
                        ringingSource = null,
                        ringingAlarm = null
                    )
                }
                launchPomodoroTicker()
            }
            else -> {
                // For Alarms: leave the AlarmManager snooze armed with the chosen minutes
                // and clear the ringing banner cleanly.
                _uiState.update { it.copy(ringingSource = null, ringingAlarm = null) }
            }
        }
        syncAmbientAudio()
        syncForegroundService()
    }

    @Volatile
    private var isDismissingAlert: Boolean = false

    fun dismissActiveAlert(sourceOverride: String? = null, notifyService: Boolean = true) {
        if (isDismissingAlert) return
        isDismissingAlert = true
        try {
            val ctx = getApplication<Application>()
            alarmHelper.stopAll()
            AlarmScheduler.cancelCountdownWake(ctx, AlarmScheduler.REQ_POMODORO_WAKE)
            AlarmScheduler.cancelCountdownWake(ctx, AlarmScheduler.REQ_TIMER_WAKE)
            if (notifyService) {
                TimerOverlayService.stopAlertOnly(ctx)
            }
            repo.clearPendingSnooze()
            val state = _uiState.value
            val resolvedSource = state.ringingSource ?: when (sourceOverride) {
                "POMODORO" -> AlertSource.POMODORO
                "TIMER" -> AlertSource.TIMER
                "ALARM" -> AlertSource.ALARM
                else -> null
            }

            if (resolvedSource == AlertSource.POMODORO || state.pomodoro.runState == TimerRunState.FINISHED) {
                advancePomodoroPhase(autoStart = false)
            }
            if (resolvedSource == AlertSource.TIMER || state.timer.runState == TimerRunState.FINISHED) {
                resetTimer()
            }
            if (state.extraTimers.any { it.runState == TimerRunState.FINISHED }) {
                _uiState.update { s ->
                    s.copy(
                        extraTimers = s.extraTimers.map { slot ->
                            if (slot.runState == TimerRunState.FINISHED) {
                                val dur = slot.selectedPreset.durationSeconds.toLong()
                                slot.copy(totalSeconds = dur, remainingSeconds = dur, runState = TimerRunState.IDLE, endElapsedMs = 0L)
                            } else slot
                        }
                    )
                }
            }
            _uiState.update { it.copy(ringingSource = null, ringingAlarm = null) }
            syncAmbientAudio()
            syncForegroundService()
        } finally {
            isDismissingAlert = false
        }
    }

    fun snoozeActiveAlertInApp(minutes: Int = 5) {
        val state = _uiState.value
        val src = when {
            state.pomodoro.runState == TimerRunState.FINISHED -> "POMODORO"
            state.timer.runState == TimerRunState.FINISHED -> "TIMER"
            state.ringingSource == AlertSource.ALARM -> "ALARM"
            else -> "TIMER"
        }
        if (src == "ALARM") {
            snoozeRingingAlarm(minutes)
            return
        }
        alarmHelper.stopAll()
        TimerOverlayService.stopAlertOnly(getApplication())
        repo.clearPendingSnooze()
        applySnoozeToVisibleTimer(
            minutes = minutes,
            remainingMs = minutes * 60_000L,
            source = src,
            alertId = "alert_${src.lowercase()}"
        )
    }

    private fun syncForegroundService() {
        val ctx = getApplication<Application>()
        val state = _uiState.value
        val pomoRunning = state.pomodoro.runState == TimerRunState.RUNNING
        val timerRunning = state.timer.runState == TimerRunState.RUNNING
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowEpoch = System.currentTimeMillis()

        if (pomoRunning) {
            val leftMs = (pomodoroEndElapsedMs - nowElapsed).coerceAtLeast(1_000L)
            val endEpoch = nowEpoch + leftMs
            repo.saveActivePomodoroSession(
                runState = TimerRunState.RUNNING.name,
                totalSeconds = state.pomodoro.totalSeconds,
                remainingSeconds = state.pomodoro.remainingSeconds,
                endEpochMs = endEpoch,
                presetId = state.pomodoro.selectedPreset.id,
                phase = state.pomodoro.phase.name,
                cycleIndex = state.pomodoro.cycleIndex
            )
            AlarmScheduler.scheduleCountdownWake(
                context = ctx,
                requestCode = AlarmScheduler.REQ_POMODORO_WAKE,
                triggerAtEpochMs = endEpoch,
                alertId = "wake_pomodoro",
                label = "Pomodoro Complete!",
                alertSource = "POMODORO",
                soundUri = state.appearance.alertSoundUri,
                vibrate = state.appearance.vibrationEnabled
            )
        } else {
            if (state.pomodoro.runState == TimerRunState.PAUSED) {
                repo.saveActivePomodoroSession(
                    runState = TimerRunState.PAUSED.name,
                    totalSeconds = state.pomodoro.totalSeconds,
                    remainingSeconds = state.pomodoro.remainingSeconds,
                    endEpochMs = 0L,
                    presetId = state.pomodoro.selectedPreset.id,
                    phase = state.pomodoro.phase.name,
                    cycleIndex = state.pomodoro.cycleIndex
                )
            } else {
                repo.clearActivePomodoroSession()
            }
            AlarmScheduler.cancelCountdownWake(ctx, AlarmScheduler.REQ_POMODORO_WAKE)
        }

        if (timerRunning) {
            val leftMs = (timerEndElapsedMs - nowElapsed).coerceAtLeast(1_000L)
            val endEpoch = nowEpoch + leftMs
            repo.saveActiveTimerSession(
                runState = TimerRunState.RUNNING.name,
                totalSeconds = state.timer.totalSeconds,
                remainingSeconds = state.timer.remainingSeconds,
                endEpochMs = endEpoch,
                presetId = state.timer.selectedPreset.id
            )
            AlarmScheduler.scheduleCountdownWake(
                context = ctx,
                requestCode = AlarmScheduler.REQ_TIMER_WAKE,
                triggerAtEpochMs = endEpoch,
                alertId = "wake_timer",
                label = "Time's Up!",
                alertSource = "TIMER",
                soundUri = state.appearance.alertSoundUri,
                vibrate = state.appearance.vibrationEnabled
            )
        } else {
            if (state.timer.runState == TimerRunState.PAUSED) {
                repo.saveActiveTimerSession(
                    runState = TimerRunState.PAUSED.name,
                    totalSeconds = state.timer.totalSeconds,
                    remainingSeconds = state.timer.remainingSeconds,
                    endEpochMs = 0L,
                    presetId = state.timer.selectedPreset.id
                )
            } else {
                repo.clearActiveTimerSession()
            }
            AlarmScheduler.cancelCountdownWake(ctx, AlarmScheduler.REQ_TIMER_WAKE)
        }

        if (state.ringingSource != null) return
        when {
            pomoRunning -> TimerOverlayService.startKeepAlive(
                context = ctx,
                title = "Flaply • Pomodoro running",
                subtitle = "Focus timer active in background"
            )
            timerRunning -> TimerOverlayService.startKeepAlive(
                context = ctx,
                title = "Flaply • Timer running",
                subtitle = "Countdown active in background"
            )
            else -> TimerOverlayService.stopAll(ctx)
        }
    }

    // --- System Sounds & Appearance ---

    fun previewSystemSound(uriString: String?) {
        alarmHelper.previewSound(uriString)
    }

    fun stopSoundPreview() {
        alarmHelper.stopPreview()
    }

    fun setAlertSound(uriString: String?, title: String? = null) {
        val resolvedTitle = title ?: AlarmHelper.resolveSoundTitle(getApplication(), uriString)
        updateAppearance {
            it.copy(
                alertSoundUri = uriString,
                alertSoundTitle = resolvedTitle
            )
        }
    }

    fun applyThemePreset(preset: BackgroundThemePreset) {
        updateAppearance {
            it.copy(
                selectedThemeId = preset.id,
                styleType = preset.styleType,
                wallpaperId = null,
                customBgColorHex = preset.primaryColorHex,
                customBgSecondaryHex = preset.secondaryColorHex,
                customCardColorHex = preset.cardColorHex,
                customDigitColorHex = preset.digitColorHex,
                customAccentColorHex = preset.accentColorHex,
                animateBackground = if (preset.styleType == BackgroundStyleType.GRADIENT) true else it.animateBackground,
                ambientOrbsEnabled = if (preset.styleType == BackgroundStyleType.GRADIENT) true else it.ambientOrbsEnabled,
                cardOpacity = if (it.styleType == BackgroundStyleType.WALLPAPER) 0.92f else it.cardOpacity
            )
        }
    }

    fun deleteCustomTheme(themeId: String) {
        val target = _uiState.value.customThemes.firstOrNull { it.id == themeId }
        repo.deleteThemeImage(target?.imagePath)
        val updated = _uiState.value.customThemes.filterNot { it.id == themeId }
        repo.saveCustomThemes(updated)
        _uiState.update { it.copy(customThemes = updated) }
        if (_uiState.value.appearance.selectedThemeId == themeId) {
            applyWallpaperPreset(DefaultPresets.defaultWallpaper)
        }
    }

    fun applyWallpaperPreset(wallpaper: WallpaperPreset) {
        updateAppearance { it.withWallpaperLocked(wallpaper) }
    }

    fun setCustomBackgroundImage(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val savedPath = repo.copyBackgroundImage(uri) ?: return@withContext null
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(savedPath, bounds)
                var sampleSize = 1
                val maxEdge = maxOf(bounds.outWidth, bounds.outHeight)
                while (maxEdge / sampleSize > 256 && sampleSize < 64) {
                    sampleSize *= 2
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
                }
                val bmp = BitmapFactory.decodeFile(savedPath, opts)
                val palette = bmp?.let {
                    try {
                        BackgroundColorExtractor.extractPalette(it)
                    } finally {
                        it.recycle()
                    }
                }
                savedPath to palette
            }
            if (result != null) {
                val (savedPath, palette) = result
                updateAppearance { current ->
                    current.copy(
                        selectedThemeId = "custom_photo",
                        styleType = BackgroundStyleType.CUSTOM_IMAGE,
                        wallpaperId = null,
                        customImagePath = savedPath,
                        customBgColorHex = palette?.primaryBgHex ?: current.customBgColorHex,
                        customBgSecondaryHex = palette?.secondaryBgHex ?: current.customBgSecondaryHex,
                        customCardColorHex = palette?.cardColorHex ?: current.customCardColorHex,
                        customDigitColorHex = palette?.digitColorHex ?: current.customDigitColorHex,
                        customAccentColorHex = palette?.accentColorHex ?: current.customAccentColorHex,
                        cardOpacity = current.cardOpacity.coerceAtMost(0.88f)
                    )
                }
            }
        }
    }

    fun saveCurrentAsCustomTheme(name: String) {
        val cleanName = name.trim().ifEmpty { "My Theme" }
        val current = _uiState.value.appearance
        val themeId = "user_theme_${System.currentTimeMillis()}"
        viewModelScope.launch {
            val copiedImg = withContext(Dispatchers.IO) {
                if (current.styleType == BackgroundStyleType.CUSTOM_IMAGE) {
                    repo.duplicateImageForTheme(current.customImagePath, themeId)
                } else null
            }
            val newTheme = CustomThemeEntry(
                id = themeId,
                name = cleanName,
                styleType = if (copiedImg != null) BackgroundStyleType.CUSTOM_IMAGE else current.styleType,
                primaryColorHex = current.customBgColorHex,
                secondaryColorHex = current.customBgSecondaryHex,
                cardColorHex = current.customCardColorHex,
                digitColorHex = current.customDigitColorHex,
                accentColorHex = current.customAccentColorHex,
                imagePath = copiedImg,
                imageDimAlpha = current.imageDimAlpha,
                cardOpacity = current.cardOpacity
            )
            val updatedList = listOf(newTheme) + _uiState.value.customThemes
            repo.saveCustomThemes(updatedList)
            _uiState.update { it.copy(customThemes = updatedList) }
            updateAppearance { it.copy(selectedThemeId = themeId) }
        }
    }

    fun applyCustomTheme(theme: CustomThemeEntry) {
        updateAppearance {
            it.copy(
                selectedThemeId = theme.id,
                styleType = theme.styleType,
                wallpaperId = null,
                customBgColorHex = theme.primaryColorHex,
                customBgSecondaryHex = theme.secondaryColorHex,
                customCardColorHex = theme.cardColorHex,
                customDigitColorHex = theme.digitColorHex,
                customAccentColorHex = theme.accentColorHex,
                customImagePath = theme.imagePath,
                imageDimAlpha = theme.imageDimAlpha,
                cardOpacity = theme.cardOpacity
            )
        }
    }

    fun clearCustomBackgroundImage() {
        val oldPath = _uiState.value.appearance.customImagePath
        repo.clearBackgroundImage(oldPath)
        applyWallpaperPreset(DefaultPresets.defaultWallpaper)
    }

    fun updateAmbientSound(type: AmbientSoundType) {
        updateAppearance { it.copy(ambientSound = type) }
    }

    fun updateAmbientVolume(volume: Float) {
        audioEngine.setVolume(volume)
        updateAppearance { it.copy(ambientVolume = volume) }
    }

    fun updateAppearance(transform: (AppearanceSettings) -> AppearanceSettings) {
        _uiState.update { state ->
            val updated = transform(state.appearance)
            repo.saveAppearance(updated)
            state.copy(appearance = updated)
        }
        syncAmbientAudio()
        FlaplyWidgetUpdater.refreshAllWidgets(getApplication())
    }

    fun markCalendarTornForDay(dayKey: String) {
        if (_uiState.value.lastCalendarTearDayKey == dayKey) return
        repo.saveLastCalendarTearDay(dayKey)
        _uiState.update { it.copy(lastCalendarTearDayKey = dayKey) }
    }

    fun setWorldClockCity(cityId: String) {
        if (_uiState.value.worldClockCityId == cityId) return
        repo.saveWorldClockCityId(cityId)
        _uiState.update { it.copy(worldClockCityId = cityId) }
        FlaplyWidgetUpdater.refreshAllWidgets(getApplication())
    }

    fun setWorldClockLocalCity(cityId: String) {
        if (_uiState.value.worldClockLocalCityId == cityId) return
        repo.saveWorldClockLocalCityId(cityId)
        _uiState.update { it.copy(worldClockLocalCityId = cityId) }
        FlaplyWidgetUpdater.refreshAllWidgets(getApplication())
    }

    fun addCustomWorldCity(city: WorldCity, selectAsLocal: Boolean) {
        val existing = _uiState.value.customWorldCities
        val updated = (listOf(city) + existing.filterNot { it.id == city.id }).take(40)
        repo.saveCustomWorldCities(updated)
        if (selectAsLocal) {
            repo.saveWorldClockLocalCityId(city.id)
            _uiState.update { it.copy(customWorldCities = updated, worldClockLocalCityId = city.id) }
        } else {
            repo.saveWorldClockCityId(city.id)
            _uiState.update { it.copy(customWorldCities = updated, worldClockCityId = city.id) }
        }
        FlaplyWidgetUpdater.refreshAllWidgets(getApplication())
    }

    fun removeCustomWorldCity(cityId: String) {
        val updated = _uiState.value.customWorldCities.filterNot { it.id == cityId }
        repo.saveCustomWorldCities(updated)
        _uiState.update { state ->
            val nextRemote = if (state.worldClockCityId == cityId) "" else state.worldClockCityId
            val nextLocal = if (state.worldClockLocalCityId == cityId) "" else state.worldClockLocalCityId
            if (nextRemote != state.worldClockCityId) repo.saveWorldClockCityId(nextRemote)
            if (nextLocal != state.worldClockLocalCityId) repo.saveWorldClockLocalCityId(nextLocal)
            state.copy(
                customWorldCities = updated,
                worldClockCityId = nextRemote,
                worldClockLocalCityId = nextLocal
            )
        }
        FlaplyWidgetUpdater.refreshAllWidgets(getApplication())
    }

    fun addCalendarReminder(title: String, dateKey: String, hour: Int, minute: Int) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty() || dateKey.isEmpty()) return
        val reminder = CalendarReminder(
            id = "r_${System.currentTimeMillis()}",
            title = cleanTitle,
            dateKey = dateKey,
            hour = hour.coerceIn(0, 23),
            minute = minute.coerceIn(0, 59),
            enabled = true
        )
        val updated = (_uiState.value.calendarReminders + reminder).sortedWith(
            compareBy({ it.dateKey }, { it.hour }, { it.minute })
        )
        repo.saveCalendarReminders(updated)
        AlarmScheduler.scheduleCalendarReminder(getApplication(), reminder)
        _uiState.update { it.copy(calendarReminders = updated) }
    }

    fun toggleCalendarReminder(reminderId: String) {
        var toggled: CalendarReminder? = null
        val updated = _uiState.value.calendarReminders.map { r ->
            if (r.id == reminderId) {
                r.copy(enabled = !r.enabled).also { toggled = it }
            } else r
        }
        repo.saveCalendarReminders(updated)
        toggled?.let { AlarmScheduler.scheduleCalendarReminder(getApplication(), it) }
        _uiState.update { it.copy(calendarReminders = updated) }
    }

    fun deleteCalendarReminder(reminderId: String) {
        val updated = _uiState.value.calendarReminders.filterNot { it.id == reminderId }
        repo.saveCalendarReminders(updated)
        AlarmScheduler.cancelCalendarReminder(getApplication(), reminderId)
        _uiState.update { it.copy(calendarReminders = updated) }
    }

    fun addCalendarNote(text: String, dateKey: String) {
        val cleanText = text.trim()
        if (cleanText.isEmpty() || dateKey.isEmpty()) return
        val note = com.flaply.focus.model.CalendarNote(
            id = "n_${System.currentTimeMillis()}",
            text = cleanText,
            dateKey = dateKey,
            createdAtMs = System.currentTimeMillis()
        )
        val updated = (_uiState.value.calendarNotes + note).sortedWith(
            compareBy({ it.dateKey }, { it.createdAtMs })
        )
        repo.saveCalendarNotes(updated)
        _uiState.update { it.copy(calendarNotes = updated) }
    }

    fun deleteCalendarNote(noteId: String) {
        val updated = _uiState.value.calendarNotes.filterNot { it.id == noteId }
        repo.saveCalendarNotes(updated)
        _uiState.update { it.copy(calendarNotes = updated) }
    }

    fun onCalendarTearOff() {
        if (_uiState.value.appearance.soundEnabled) {
            audioEngine.playSoftCottonSlip(level = 0.35f)
        }
    }

    private fun syncAmbientAudio() {
        val state = _uiState.value
        val sound = state.appearance.ambientSound
        if (sound == AmbientSoundType.NONE || state.ringingSource != null) {
            audioEngine.stopAmbient()
            return
        }
        val anyRunning = state.pomodoro.runState == TimerRunState.RUNNING ||
            state.timer.runState == TimerRunState.RUNNING
        val shouldPlay = when (state.currentPage) {
            AppPage.CLOCK, AppPage.SETTINGS, AppPage.ALARM, AppPage.STOPWATCH, AppPage.CALENDAR, AppPage.WORLD_CLOCK -> true
            AppPage.POMODORO -> state.pomodoro.runState != TimerRunState.PAUSED || anyRunning
            AppPage.TIMER -> state.timer.runState != TimerRunState.PAUSED || anyRunning
        }
        if (shouldPlay) {
            audioEngine.updateAmbient(sound, state.appearance.ambientVolume)
        } else {
            audioEngine.stopAmbient()
        }
    }

    fun startOrPauseStopwatch() {
        val sw = _uiState.value.stopwatch
        if (sw.running) {
            val nowElapsed = SystemClock.elapsedRealtime()
            val total = stopwatchAccumulatedMs + (nowElapsed - stopwatchStartElapsedMs).coerceAtLeast(0L)
            stopwatchAccumulatedMs = total
            stopwatchJob?.cancel()
            stopwatchJob = null
            _uiState.update {
                it.copy(stopwatch = it.stopwatch.copy(running = false, elapsedMillis = total))
            }
        } else {
            stopwatchStartElapsedMs = SystemClock.elapsedRealtime()
            _uiState.update {
                it.copy(stopwatch = it.stopwatch.copy(running = true))
            }
            stopwatchJob?.cancel()
            stopwatchJob = viewModelScope.launch {
                while (isActive) {
                    val total = stopwatchAccumulatedMs +
                        (SystemClock.elapsedRealtime() - stopwatchStartElapsedMs).coerceAtLeast(0L)
                    _uiState.update {
                        it.copy(stopwatch = it.stopwatch.copy(elapsedMillis = total))
                    }
                    delay(33L)
                }
            }
        }
    }

    fun lapStopwatch() {
        val sw = _uiState.value.stopwatch
        val total = if (sw.running) {
            stopwatchAccumulatedMs + (SystemClock.elapsedRealtime() - stopwatchStartElapsedMs).coerceAtLeast(0L)
        } else {
            sw.elapsedMillis
        }
        if (total <= 0L) return
        val prevTotal = sw.laps.firstOrNull()?.totalMillis ?: 0L
        val lapDelta = (total - prevTotal).coerceAtLeast(0L)
        val newLap = StopwatchLap(
            index = sw.laps.size + 1,
            lapMillis = lapDelta,
            totalMillis = total
        )
        _uiState.update {
            it.copy(
                stopwatch = it.stopwatch.copy(
                    elapsedMillis = total,
                    laps = listOf(newLap) + it.stopwatch.laps
                )
            )
        }
    }

    fun resetStopwatch() {
        stopwatchJob?.cancel()
        stopwatchJob = null
        stopwatchStartElapsedMs = 0L
        stopwatchAccumulatedMs = 0L
        _uiState.update {
            it.copy(stopwatch = StopwatchSessionState())
        }
    }

    override fun onCleared() {
        val state = _uiState.value
        val hasActiveBackgroundWork =
            state.ringingSource != null ||
                state.timer.runState == TimerRunState.RUNNING ||
                state.pomodoro.runState == TimerRunState.RUNNING
        pomodoroJob?.cancel()
        timerJob?.cancel()
        stopwatchJob?.cancel()
        autoThemeCycleJob?.cancel()
        if (!hasActiveBackgroundWork) {
            alarmHelper.stopAll()
        }
        audioEngine.release()
        super.onCleared()
    }
}
