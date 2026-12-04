package com.example.timerapp.ui

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.timerapp.alarm.AlarmHelper
import com.example.timerapp.alarm.FocusAudioEngine
import com.example.timerapp.data.SettingsRepository
import com.example.timerapp.model.AmbientSoundType
import com.example.timerapp.model.AppMode
import com.example.timerapp.model.AppearanceSettings
import com.example.timerapp.model.BackgroundStyleType
import com.example.timerapp.model.BackgroundThemePreset
import com.example.timerapp.model.DailyFocusDay
import com.example.timerapp.model.DefaultPresets
import com.example.timerapp.model.FlipClockDisplay
import com.example.timerapp.model.PomodoroPhase
import com.example.timerapp.model.PomodoroPreset
import com.example.timerapp.model.TimerFormatter
import com.example.timerapp.model.TimerPreset
import com.example.timerapp.model.TimerRunState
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
import java.util.Date
import java.util.Locale

data class TimerUiState(
    val mode: AppMode = AppMode.CLOCK,
    val clockEpochMs: Long = System.currentTimeMillis(),
    val pomodoroPresets: List<PomodoroPreset> = DefaultPresets.pomodoroPresets,
    val selectedPomodoroPreset: PomodoroPreset = DefaultPresets.pomodoroPresets.first(),
    val pomodoroPhase: PomodoroPhase = PomodoroPhase.FOCUS,
    val pomodoroCycleIndex: Int = 1,
    val completedPomodoros: Int = 0,
    val focusTag: String = "Deep Work",
    val todayFocus: DailyFocusDay = DailyFocusDay("", "", 0, 0),
    val last7DaysFocus: List<DailyFocusDay> = emptyList(),
    val streakDays: Int = 0,
    val timerPresets: List<TimerPreset> = DefaultPresets.timerPresets,
    val selectedTimerPreset: TimerPreset = DefaultPresets.timerPresets[4], // 15m
    val totalDurationSeconds: Long = 25 * 60L,
    val remainingSeconds: Long = 25 * 60L,
    val runState: TimerRunState = TimerRunState.IDLE,
    val appearance: AppearanceSettings = AppearanceSettings(),
    val controlsVisible: Boolean = true
) {
    val progress: Float
        get() = if (totalDurationSeconds <= 0L) 0f
        else ((totalDurationSeconds - remainingSeconds).toFloat() / totalDurationSeconds.toFloat())
            .coerceIn(0f, 1f)

    fun toFlipDisplay(): FlipClockDisplay {
        return when (mode) {
            AppMode.CLOCK -> TimerFormatter.formatClockDisplay(
                epochMillis = clockEpochMs,
                use24Hour = appearance.use24HourClock,
                showSeconds = appearance.showSeconds
            )
            AppMode.POMODORO -> {
                val (left, right, extraSec) = TimerFormatter.splitCountdown(remainingSeconds)
                val statusLabel = when (runState) {
                    TimerRunState.IDLE -> selectedPomodoroPreset.name
                    TimerRunState.RUNNING -> focusTag.uppercase(Locale.getDefault())
                    TimerRunState.PAUSED -> "PAUSED"
                    TimerRunState.FINISHED -> "TIME'S UP"
                }
                val bottomRight = if (extraSec.isNotEmpty()) {
                    extraSec
                } else {
                    "${todayFocus.completedSessions}/${appearance.dailyGoalSessions} today"
                }
                FlipClockDisplay(
                    leftDigits = left,
                    rightDigits = right,
                    topLeftText = pomodoroPhase.label,
                    topRightText = "Session $pomodoroCycleIndex/${selectedPomodoroPreset.cyclesBeforeLongBreak}",
                    bottomLeftText = statusLabel,
                    bottomRightText = bottomRight
                )
            }
            AppMode.TIMER -> {
                val (left, right, extraSec) = TimerFormatter.splitCountdown(remainingSeconds)
                val endTimeText = if (runState == TimerRunState.RUNNING) {
                    val endMillis = clockEpochMs + remainingSeconds * 1000L
                    val pattern = if (appearance.use24HourClock) "HH:mm" else "hh:mm a"
                    "Ends ${SimpleDateFormat(pattern, Locale.getDefault()).format(Date(endMillis))}"
                } else {
                    TimerFormatter.formatDurationReadable(totalDurationSeconds.toInt())
                }
                val statusLabel = when (runState) {
                    TimerRunState.IDLE -> "READY"
                    TimerRunState.RUNNING -> "RUNNING"
                    TimerRunState.PAUSED -> "PAUSED"
                    TimerRunState.FINISHED -> "DONE"
                }
                FlipClockDisplay(
                    leftDigits = left,
                    rightDigits = right,
                    topLeftText = selectedTimerPreset.label.uppercase(Locale.getDefault()),
                    topRightText = endTimeText,
                    bottomLeftText = statusLabel,
                    bottomRightText = extraSec
                )
            }
        }
    }
}

class TimerViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = SettingsRepository(application)
    private val alarmHelper = AlarmHelper(application)
    private val audioEngine = FocusAudioEngine(viewModelScope)

    private val _uiState = MutableStateFlow(loadInitialState())
    val uiState: StateFlow<TimerUiState> = _uiState.asStateFlow()

    private var countdownJob: Job? = null
    private var targetEndElapsedMs: Long = 0L

    init {
        startClockTicker()
        syncAmbientAudio()
    }

    private fun loadInitialState(): TimerUiState {
        val appearance = repo.loadAppearance()
        val pomoPresets = repo.getAllPomodoroPresets()
        val timerPresets = repo.getAllTimerPresets()
        val defaultTimer = timerPresets.getOrElse(4) { timerPresets.first() }
        return TimerUiState(
            mode = AppMode.CLOCK,
            pomodoroPresets = pomoPresets,
            selectedPomodoroPreset = pomoPresets.first(),
            timerPresets = timerPresets,
            selectedTimerPreset = defaultTimer,
            totalDurationSeconds = defaultTimer.durationSeconds.toLong(),
            remainingSeconds = defaultTimer.durationSeconds.toLong(),
            completedPomodoros = repo.loadCompletedPomodoros(),
            focusTag = repo.loadFocusTag(),
            todayFocus = repo.loadTodayStats(),
            last7DaysFocus = repo.loadLast7DaysStats(),
            streakDays = repo.calculateStreakDays(),
            appearance = appearance
        )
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

    fun onDigitFlip() {
        if (_uiState.value.appearance.flipSoundEnabled) {
            audioEngine.playFlipTick()
        }
    }

    fun toggleControlsVisibility() {
        _uiState.update { it.copy(controlsVisible = !it.controlsVisible) }
    }

    fun selectMode(mode: AppMode) {
        val current = _uiState.value
        if (current.mode == mode) return

        stopTickerAndAlarm()

        _uiState.update { state ->
            when (mode) {
                AppMode.CLOCK -> state.copy(mode = mode, runState = TimerRunState.IDLE)
                AppMode.POMODORO -> {
                    val dur = durationForPhase(state.selectedPomodoroPreset, state.pomodoroPhase)
                    state.copy(
                        mode = mode,
                        totalDurationSeconds = dur,
                        remainingSeconds = dur,
                        runState = TimerRunState.IDLE
                    )
                }
                AppMode.TIMER -> {
                    val dur = state.selectedTimerPreset.durationSeconds.toLong()
                    state.copy(
                        mode = mode,
                        totalDurationSeconds = dur,
                        remainingSeconds = dur,
                        runState = TimerRunState.IDLE
                    )
                }
            }
        }
        syncAmbientAudio()
    }

    fun cycleMode(forward: Boolean) {
        val modes = AppMode.entries
        val idx = modes.indexOf(_uiState.value.mode)
        val next = if (forward) (idx + 1) % modes.size else (idx - 1 + modes.size) % modes.size
        selectMode(modes[next])
    }

    fun setFocusTag(tag: String) {
        val clean = tag.trim().ifEmpty { "Deep Work" }
        repo.saveFocusTag(clean)
        _uiState.update { it.copy(focusTag = clean) }
    }

    fun selectPomodoroPreset(preset: PomodoroPreset) {
        stopTickerAndAlarm()
        val dur = preset.focusMinutes * 60L
        _uiState.update {
            it.copy(
                mode = AppMode.POMODORO,
                selectedPomodoroPreset = preset,
                pomodoroPhase = PomodoroPhase.FOCUS,
                pomodoroCycleIndex = 1,
                totalDurationSeconds = dur,
                remainingSeconds = dur,
                runState = TimerRunState.IDLE
            )
        }
    }

    fun addCustomPomodoroPreset(
        name: String,
        focusMinutes: Int,
        shortBreakMinutes: Int,
        longBreakMinutes: Int,
        cycles: Int
    ) {
        val cleanName = name.trim().ifEmpty { "Custom $focusMinutes/$shortBreakMinutes" }
        val preset = PomodoroPreset(
            id = "custom_pomo_${System.currentTimeMillis()}",
            name = cleanName,
            focusMinutes = focusMinutes.coerceIn(1, 180),
            shortBreakMinutes = shortBreakMinutes.coerceIn(1, 60),
            longBreakMinutes = longBreakMinutes.coerceIn(1, 90),
            cyclesBeforeLongBreak = cycles.coerceIn(1, 10),
            isCustom = true
        )
        val updated = _uiState.value.pomodoroPresets + preset
        repo.saveCustomPomodoroPresets(updated)
        _uiState.update { it.copy(pomodoroPresets = updated) }
        selectPomodoroPreset(preset)
    }

    fun deleteCustomPomodoroPreset(presetId: String) {
        val current = _uiState.value
        val updated = current.pomodoroPresets.filterNot { it.id == presetId && it.isCustom }
        repo.saveCustomPomodoroPresets(updated)
        val nextSelected = if (current.selectedPomodoroPreset.id == presetId) {
            updated.first()
        } else {
            current.selectedPomodoroPreset
        }
        _uiState.update { it.copy(pomodoroPresets = updated) }
        if (current.selectedPomodoroPreset.id == presetId) {
            selectPomodoroPreset(nextSelected)
        }
    }

    fun selectTimerPreset(preset: TimerPreset) {
        stopTickerAndAlarm()
        val dur = preset.durationSeconds.toLong()
        _uiState.update {
            it.copy(
                mode = AppMode.TIMER,
                selectedTimerPreset = preset,
                totalDurationSeconds = dur,
                remainingSeconds = dur,
                runState = TimerRunState.IDLE
            )
        }
    }

    fun setCustomTimerDuration(hours: Int, minutes: Int, seconds: Int, saveAsPresetName: String? = null) {
        val total = (hours.coerceIn(0, 99) * 3600) +
            (minutes.coerceIn(0, 59) * 60) +
            seconds.coerceIn(0, 59)
        if (total <= 0) return

        stopTickerAndAlarm()
        val label = saveAsPresetName?.trim()?.takeIf { it.isNotEmpty() }
            ?: TimerFormatter.formatDurationReadable(total)
        val customPreset = TimerPreset(
            id = if (saveAsPresetName != null) "custom_timer_${System.currentTimeMillis()}" else "custom_inline",
            label = label,
            durationSeconds = total,
            isCustom = saveAsPresetName != null
        )

        val updatedPresets = if (saveAsPresetName != null) {
            val list = _uiState.value.timerPresets + customPreset
            repo.saveCustomTimerPresets(list)
            list
        } else {
            _uiState.value.timerPresets
        }

        _uiState.update {
            it.copy(
                mode = AppMode.TIMER,
                timerPresets = updatedPresets,
                selectedTimerPreset = customPreset,
                totalDurationSeconds = total.toLong(),
                remainingSeconds = total.toLong(),
                runState = TimerRunState.IDLE
            )
        }
    }

    fun deleteCustomTimerPreset(presetId: String) {
        val current = _uiState.value
        val updated = current.timerPresets.filterNot { it.id == presetId && it.isCustom }
        repo.saveCustomTimerPresets(updated)
        _uiState.update { it.copy(timerPresets = updated) }
        if (current.selectedTimerPreset.id == presetId) {
            selectTimerPreset(updated.first())
        }
    }

    fun startOrResume() {
        val state = _uiState.value
        if (state.mode == AppMode.CLOCK) return
        if (state.runState == TimerRunState.RUNNING) return

        alarmHelper.stopAll()

        val startRemaining = if (state.runState == TimerRunState.FINISHED || state.remainingSeconds <= 0L) {
            state.totalDurationSeconds
        } else {
            state.remainingSeconds
        }

        if (startRemaining <= 0L) return

        targetEndElapsedMs = SystemClock.elapsedRealtime() + startRemaining * 1000L
        _uiState.update {
            it.copy(
                remainingSeconds = startRemaining,
                runState = TimerRunState.RUNNING
            )
        }
        syncAmbientAudio()
        launchCountdownTicker()
    }

    fun pause() {
        if (_uiState.value.runState != TimerRunState.RUNNING) return
        countdownJob?.cancel()
        val leftMs = (targetEndElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        val leftSeconds = ((leftMs + 999L) / 1000L).coerceAtLeast(0L)
        _uiState.update {
            it.copy(
                remainingSeconds = leftSeconds,
                runState = TimerRunState.PAUSED
            )
        }
        syncAmbientAudio()
    }

    fun reset() {
        stopTickerAndAlarm()
        _uiState.update { state ->
            val dur = when (state.mode) {
                AppMode.POMODORO -> durationForPhase(state.selectedPomodoroPreset, state.pomodoroPhase)
                AppMode.TIMER -> state.selectedTimerPreset.durationSeconds.toLong()
                AppMode.CLOCK -> 0L
            }
            state.copy(
                totalDurationSeconds = dur,
                remainingSeconds = dur,
                runState = TimerRunState.IDLE
            )
        }
        syncAmbientAudio()
    }

    fun addOneMinute() {
        val state = _uiState.value
        if (state.mode == AppMode.CLOCK) return
        if (state.runState == TimerRunState.RUNNING) {
            targetEndElapsedMs += 60_000L
        }
        _uiState.update {
            it.copy(
                totalDurationSeconds = it.totalDurationSeconds + 60L,
                remainingSeconds = it.remainingSeconds + 60L
            )
        }
    }

    fun skipPomodoroPhase() {
        if (_uiState.value.mode != AppMode.POMODORO) return
        stopTickerAndAlarm()
        advancePomodoroPhase(autoStart = false)
        syncAmbientAudio()
    }

    fun dismissAlarm() {
        alarmHelper.stopAll()
        val state = _uiState.value
        if (state.mode == AppMode.POMODORO && state.runState == TimerRunState.FINISHED) {
            advancePomodoroPhase(autoStart = false)
        } else {
            reset()
        }
        syncAmbientAudio()
    }

    private fun launchCountdownTicker() {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            while (isActive) {
                val remainingMs = targetEndElapsedMs - SystemClock.elapsedRealtime()
                if (remainingMs <= 0L) {
                    onCountdownFinished()
                    break
                }
                val wholeSec = ((remainingMs + 999L) / 1000L)
                _uiState.update { current ->
                    if (current.remainingSeconds != wholeSec) {
                        current.copy(remainingSeconds = wholeSec)
                    } else {
                        current
                    }
                }
                delay(100L)
            }
        }
    }

    private fun onCountdownFinished() {
        val state = _uiState.value
        audioEngine.stopAmbient()
        alarmHelper.triggerAlert(
            playSound = state.appearance.soundEnabled,
            vibrate = state.appearance.vibrationEnabled
        )

        if (state.mode == AppMode.POMODORO) {
            val wasFocus = state.pomodoroPhase == PomodoroPhase.FOCUS
            val newCompleted = if (wasFocus) state.completedPomodoros + 1 else state.completedPomodoros
            if (wasFocus) {
                repo.saveCompletedPomodoros(newCompleted)
                repo.recordFocusSession(state.selectedPomodoroPreset.focusMinutes)
            }

            if (state.appearance.autoStartNextPhase) {
                _uiState.update {
                    it.copy(
                        completedPomodoros = newCompleted,
                        todayFocus = repo.loadTodayStats(),
                        last7DaysFocus = repo.loadLast7DaysStats(),
                        streakDays = repo.calculateStreakDays()
                    )
                }
                advancePomodoroPhase(autoStart = true)
            } else {
                _uiState.update {
                    it.copy(
                        remainingSeconds = 0L,
                        runState = TimerRunState.FINISHED,
                        completedPomodoros = newCompleted,
                        todayFocus = repo.loadTodayStats(),
                        last7DaysFocus = repo.loadLast7DaysStats(),
                        streakDays = repo.calculateStreakDays()
                    )
                }
            }
        } else {
            if (state.totalDurationSeconds >= 300L) {
                repo.recordFocusSession((state.totalDurationSeconds / 60L).toInt())
            }
            _uiState.update {
                it.copy(
                    remainingSeconds = 0L,
                    runState = TimerRunState.FINISHED,
                    todayFocus = repo.loadTodayStats(),
                    last7DaysFocus = repo.loadLast7DaysStats(),
                    streakDays = repo.calculateStreakDays()
                )
            }
        }
    }

    private fun advancePomodoroPhase(autoStart: Boolean) {
        _uiState.update { state ->
            val preset = state.selectedPomodoroPreset
            val (nextPhase, nextCycle) = when (state.pomodoroPhase) {
                PomodoroPhase.FOCUS -> {
                    if (state.pomodoroCycleIndex >= preset.cyclesBeforeLongBreak) {
                        PomodoroPhase.LONG_BREAK to state.pomodoroCycleIndex
                    } else {
                        PomodoroPhase.SHORT_BREAK to state.pomodoroCycleIndex
                    }
                }
                PomodoroPhase.SHORT_BREAK -> {
                    PomodoroPhase.FOCUS to (state.pomodoroCycleIndex + 1)
                }
                PomodoroPhase.LONG_BREAK -> {
                    PomodoroPhase.FOCUS to 1
                }
            }
            val nextDur = durationForPhase(preset, nextPhase)
            state.copy(
                pomodoroPhase = nextPhase,
                pomodoroCycleIndex = nextCycle,
                totalDurationSeconds = nextDur,
                remainingSeconds = nextDur,
                runState = if (autoStart) TimerRunState.RUNNING else TimerRunState.IDLE
            )
        }
        if (autoStart) {
            targetEndElapsedMs = SystemClock.elapsedRealtime() + _uiState.value.remainingSeconds * 1000L
            launchCountdownTicker()
            syncAmbientAudio()
        }
    }

    private fun durationForPhase(preset: PomodoroPreset, phase: PomodoroPhase): Long =
        when (phase) {
            PomodoroPhase.FOCUS -> preset.focusMinutes * 60L
            PomodoroPhase.SHORT_BREAK -> preset.shortBreakMinutes * 60L
            PomodoroPhase.LONG_BREAK -> preset.longBreakMinutes * 60L
        }

    fun applyThemePreset(preset: BackgroundThemePreset) {
        updateAppearance {
            it.copy(
                selectedThemeId = preset.id,
                styleType = preset.styleType,
                customBgColorHex = preset.primaryColorHex,
                customBgSecondaryHex = preset.secondaryColorHex,
                customCardColorHex = preset.cardColorHex,
                customDigitColorHex = preset.digitColorHex,
                customAccentColorHex = preset.accentColorHex
            )
        }
    }

    fun setCustomBackgroundImage(uri: Uri) {
        viewModelScope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                repo.copyBackgroundImage(uri)
            }
            if (savedPath != null) {
                updateAppearance {
                    it.copy(
                        selectedThemeId = "custom_photo",
                        styleType = BackgroundStyleType.CUSTOM_IMAGE,
                        customImagePath = savedPath
                    )
                }
            }
        }
    }

    fun clearCustomBackgroundImage() {
        val oldPath = _uiState.value.appearance.customImagePath
        repo.clearBackgroundImage(oldPath)
        val fallback = DefaultPresets.backgroundThemes.first()
        applyThemePreset(fallback)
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
    }

    private fun syncAmbientAudio() {
        val state = _uiState.value
        val sound = state.appearance.ambientSound
        if (sound == AmbientSoundType.NONE || state.runState == TimerRunState.FINISHED) {
            audioEngine.stopAmbient()
            return
        }
        // In Clock mode, play ambient audio as desk-ambience; in Timer/Pomodoro, play when active or idle preview if toggled
        val shouldPlay = when (state.mode) {
            AppMode.CLOCK -> true
            AppMode.POMODORO, AppMode.TIMER -> state.runState != TimerRunState.PAUSED
        }
        if (shouldPlay) {
            audioEngine.updateAmbient(sound, state.appearance.ambientVolume)
        } else {
            audioEngine.stopAmbient()
        }
    }

    private fun stopTickerAndAlarm() {
        countdownJob?.cancel()
        alarmHelper.stopAll()
    }

    override fun onCleared() {
        stopTickerAndAlarm()
        audioEngine.release()
        super.onCleared()
    }
}
