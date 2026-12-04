package com.example.timerapp.alarm

import kotlinx.coroutines.flow.MutableSharedFlow

object OverlayAlertBridge {
    @Volatile
    var isAppVisible: Boolean = true

    @Volatile
    var activeAlarmHelper: AlarmHelper? = null

    val dismissEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val snoozeEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 4)

    fun requestStopFromOverlay() {
        activeAlarmHelper?.stopAll()
        dismissEvents.tryEmit(Unit)
    }

    fun requestSnoozeFromOverlay() {
        activeAlarmHelper?.stopAll()
        snoozeEvents.tryEmit(Unit)
    }
}
