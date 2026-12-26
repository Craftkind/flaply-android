package com.flaply.focus.alarm

import com.flaply.focus.model.AlarmEntry
import kotlinx.coroutines.flow.MutableSharedFlow

data class SnoozeEvent(
    val minutes: Int,
    val source: String,
    val alertId: String
)

object OverlayAlertBridge {
    @Volatile
    var isAppVisible: Boolean = false

    @Volatile
    var activeAlarmHelper: AlarmHelper? = null

    /** Emits the alert source ("ALARM", "TIMER", "POMODORO") when stopped from lock screen or overlay. */
    val dismissEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)

    /** Emits exact snooze duration and source when +5m/+10m is tapped from lock screen or overlay. */
    val snoozeEvents = MutableSharedFlow<SnoozeEvent>(extraBufferCapacity = 4)

    val alarmTriggeredEvents = MutableSharedFlow<AlarmEntry>(extraBufferCapacity = 4)

    fun requestStopFromOverlay(source: String = "ALARM") {
        activeAlarmHelper?.stopAll()
        dismissEvents.tryEmit(source)
    }

    fun requestSnoozeFromOverlay(
        minutes: Int = 5,
        source: String = "ALARM",
        alertId: String = "alert_snooze"
    ) {
        activeAlarmHelper?.stopAll()
        snoozeEvents.tryEmit(SnoozeEvent(minutes = minutes, source = source, alertId = alertId))
    }

    fun notifyAlarmFired(alarm: AlarmEntry) {
        alarmTriggeredEvents.tryEmit(alarm)
    }
}
