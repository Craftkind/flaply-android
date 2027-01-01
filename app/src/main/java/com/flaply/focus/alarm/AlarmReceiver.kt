package com.flaply.focus.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import com.flaply.focus.data.SettingsRepository

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val wakeLock = pm?.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "Flaply:AlarmTriggerWakeLock"
        )
        runCatching { wakeLock?.acquire(15_000L) }

        val alarmId = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_ID) ?: "alarm"
        val label = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_LABEL) ?: "Alarm"
        val soundUri = intent.getStringExtra(AlarmScheduler.EXTRA_SOUND_URI)
        val vibrate = intent.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATE, true)
        val isOneTime = intent.getBooleanExtra(AlarmScheduler.EXTRA_ONE_TIME, false)
        val isSnooze = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_SNOOZE, false)
        val alertSource = intent.getStringExtra(AlarmScheduler.EXTRA_ALERT_SOURCE) ?: "ALARM"

        // If a Timer or Pomodoro Doze wake backup fires while Flaply is visibly open,
        // the ViewModel ticker handles the foreground UI/sound directly.
        if (alertSource != "ALARM" && OverlayAlertBridge.isAppVisible &&
            (alarmId == "wake_pomodoro" || alarmId == "wake_timer")
        ) {
            return
        }

        val repo = SettingsRepository(context)
        val alarms = repo.loadAlarms()
        val matched = alarms.firstOrNull { it.id == alarmId }
        val resolvedSoundUri = soundUri ?: repo.loadAppearance().alertSoundUri

        if (!isSnooze && isOneTime && matched != null) {
            val updated = alarms.map {
                if (it.id == alarmId) it.copy(enabled = false) else it
            }
            repo.saveAlarms(updated)
        } else if (!isSnooze && alarmId.startsWith("cal_rem_")) {
            val remId = alarmId.removePrefix("cal_rem_")
            val reminders = repo.loadCalendarReminders()
            if (reminders.any { it.id == remId }) {
                repo.saveCalendarReminders(
                    reminders.map { if (it.id == remId) it.copy(enabled = false) else it }
                )
            }
        } else if (!isSnooze && matched != null && matched.enabled) {
            AlarmScheduler.scheduleAlarm(context, matched)
        }

        val accentArgb = repo.loadAppearance().customAccentColorHex.toInt()
        TimerOverlayService.triggerBackgroundAlarm(
            context = context,
            alarmId = alarmId,
            title = label,
            soundUri = resolvedSoundUri,
            vibrate = vibrate,
            accentColorArgb = accentArgb,
            alertSource = alertSource
        )

        matched?.let { OverlayAlertBridge.notifyAlarmFired(it) }
            ?: OverlayAlertBridge.notifyAlarmFired(
                com.flaply.focus.model.AlarmEntry(
                    id = alarmId,
                    hour = intent.getIntExtra(AlarmScheduler.EXTRA_HOUR, 7),
                    minute = intent.getIntExtra(AlarmScheduler.EXTRA_MINUTE, 0),
                    label = label,
                    soundUri = resolvedSoundUri,
                    vibrate = vibrate
                )
            )
    }
}
