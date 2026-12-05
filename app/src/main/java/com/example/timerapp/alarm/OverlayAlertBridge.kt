package com.example.timerapp.alarm

import com.example.timerapp.model.AlarmEntry
import kotlinx.coroutines.flow.MutableSharedFlow

object OverlayAlertBridge {
    @Volatile
    var isAppVisible: Boolean = false

    @Volatile
    var activeAlarmHelper: AlarmHelper? = null

    val dismissEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val snoozeEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val alarmTriggeredEvents = MutableSharedFlow<AlarmEntry>(extraBufferCapacity = 4)

    fun requestStopFromOverlay() {
        activeAlarmHelper?.stopAll()
        dismissEvents.tryEmit(Unit)
    }

    fun requestSnoozeFromOverlay() {
        activeAlarmHelper?.stopAll()
        snoozeEvents.tryEmit(Unit)
    }

    fun notifyAlarmFired(alarm: AlarmEntry) {
        alarmTriggeredEvents.tryEmit(alarm)
    }
}
