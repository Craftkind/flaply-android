package com.flaply.focus.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.flaply.focus.MainActivity
import com.flaply.focus.model.AlarmEntry
import com.flaply.focus.nativecore.FlaplyNative
import java.util.Calendar
import java.util.TimeZone

object AlarmScheduler {

    const val EXTRA_ALARM_ID = "extra_alarm_id"
    const val EXTRA_ALARM_LABEL = "extra_alarm_label"
    const val EXTRA_SOUND_URI = "extra_sound_uri"
    const val EXTRA_VIBRATE = "extra_vibrate"
    const val EXTRA_ONE_TIME = "extra_one_time"
    const val EXTRA_IS_SNOOZE = "extra_is_snooze"
    const val EXTRA_HOUR = "extra_hour"
    const val EXTRA_MINUTE = "extra_minute"
    const val EXTRA_ALERT_SOURCE = "extra_alert_source"

    fun computeNextTriggerMillis(alarm: AlarmEntry, nowMs: Long = System.currentTimeMillis()): Long {
        val tz = TimeZone.getDefault()
        val initialOffsetMinutes = tz.getOffset(nowMs) / 60_000
        FlaplyNative.nextAlarmTriggerMs(
            hour = alarm.hour,
            minute = alarm.minute,
            repeatDays = alarm.repeatDays,
            nowUtcMs = nowMs,
            tzOffsetMinutes = initialOffsetMinutes
        )?.let { firstPass ->
            val targetOffsetMinutes = tz.getOffset(firstPass) / 60_000
            return if (targetOffsetMinutes == initialOffsetMinutes) {
                firstPass
            } else {
                FlaplyNative.nextAlarmTriggerMs(
                    hour = alarm.hour,
                    minute = alarm.minute,
                    repeatDays = alarm.repeatDays,
                    nowUtcMs = nowMs,
                    tzOffsetMinutes = targetOffsetMinutes
                ) ?: firstPass
            }
        }

        val candidate = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, alarm.hour)
            set(Calendar.MINUTE, alarm.minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        if (alarm.repeatDays.isEmpty()) {
            if (candidate.timeInMillis <= nowMs) {
                candidate.add(Calendar.DAY_OF_YEAR, 1)
            }
            return candidate.timeInMillis
        }

        for (offset in 0..7) {
            val check = (candidate.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, offset)
            }
            val dow = check.get(Calendar.DAY_OF_WEEK)
            if (dow in alarm.repeatDays && check.timeInMillis > nowMs) {
                return check.timeInMillis
            }
        }
        candidate.add(Calendar.DAY_OF_YEAR, 1)
        return candidate.timeInMillis
    }

    fun syncAllAlarms(context: Context, alarms: List<AlarmEntry>) {
        alarms.forEach { alarm ->
            if (alarm.enabled) {
                scheduleAlarm(context, alarm)
            } else {
                cancelAlarm(context, alarm.id)
            }
        }
    }

    fun scheduleAlarm(context: Context, alarm: AlarmEntry) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAt = computeNextTriggerMillis(alarm)
        val pending = buildAlarmPendingIntent(
            context = context,
            requestCode = alarm.id.hashCode(),
            alarmId = alarm.id,
            label = alarm.label,
            soundUri = alarm.soundUri,
            vibrate = alarm.vibrate,
            isOneTime = alarm.repeatDays.isEmpty(),
            isSnooze = false,
            hour = alarm.hour,
            minute = alarm.minute
        )
        scheduleExactClock(context, am, triggerAt, pending)
    }

    fun scheduleCalendarReminder(context: Context, reminder: com.flaply.focus.model.CalendarReminder) {
        if (!reminder.enabled) {
            cancelCalendarReminder(context, reminder.id)
            return
        }
        val parts = reminder.dateKey.split("-")
        if (parts.size != 3) return
        val year = parts[0].toIntOrNull() ?: return
        val month0 = (parts[1].toIntOrNull() ?: return) - 1
        val day = parts[2].toIntOrNull() ?: return
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month0)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, reminder.hour.coerceIn(0, 23))
            set(Calendar.MINUTE, reminder.minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val triggerAt = cal.timeInMillis
        if (triggerAt <= System.currentTimeMillis()) return
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pending = buildAlarmPendingIntent(
            context = context,
            requestCode = ("cal_rem_${reminder.id}").hashCode(),
            alarmId = "cal_rem_${reminder.id}",
            label = reminder.title,
            soundUri = null,
            vibrate = true,
            isOneTime = true,
            isSnooze = false,
            hour = reminder.hour,
            minute = reminder.minute,
            alertSource = "ALARM"
        )
        scheduleExactClock(context, am, triggerAt, pending)
    }

    fun cancelCalendarReminder(context: Context, reminderId: String) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, AlarmReceiver::class.java)
        val flags = PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        PendingIntent.getBroadcast(context, ("cal_rem_$reminderId").hashCode(), intent, flags)?.let {
            am.cancel(it)
            it.cancel()
        }
    }

    fun syncAllReminders(context: Context, reminders: List<com.flaply.focus.model.CalendarReminder>) {
        reminders.forEach { reminder ->
            if (reminder.enabled) scheduleCalendarReminder(context, reminder)
            else cancelCalendarReminder(context, reminder.id)
        }
    }

    fun scheduleSnooze(
        context: Context,
        alarmId: String,
        label: String,
        soundUri: String?,
        vibrate: Boolean,
        minutes: Int = 5,
        alertSource: String = "ALARM"
    ) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAt = System.currentTimeMillis() + minutes * 60_000L
        val cal = Calendar.getInstance().apply { timeInMillis = triggerAt }
        val pending = buildAlarmPendingIntent(
            context = context,
            requestCode = ("snooze_$alarmId").hashCode(),
            alarmId = alarmId,
            label = label,
            soundUri = soundUri,
            vibrate = vibrate,
            isOneTime = true,
            isSnooze = true,
            hour = cal.get(Calendar.HOUR_OF_DAY),
            minute = cal.get(Calendar.MINUTE),
            alertSource = alertSource
        )
        scheduleExactClock(context, am, triggerAt, pending)
    }

    fun cancelAlarm(context: Context, alarmId: String) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, AlarmReceiver::class.java)
        val flags = PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        PendingIntent.getBroadcast(context, alarmId.hashCode(), intent, flags)?.let {
            am.cancel(it)
            it.cancel()
        }
        PendingIntent.getBroadcast(context, ("snooze_$alarmId").hashCode(), intent, flags)?.let {
            am.cancel(it)
            it.cancel()
        }
    }

    /**
     * Schedules a Doze-proof AlarmManager wake backup for an active Timer or Pomodoro so
     * locked phones wake immediately at completion instead of waiting for coroutine throttling.
     */
    fun scheduleCountdownWake(
        context: Context,
        requestCode: Int,
        triggerAtEpochMs: Long,
        alertId: String,
        label: String,
        alertSource: String,
        soundUri: String?,
        vibrate: Boolean
    ) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val cal = Calendar.getInstance().apply { timeInMillis = triggerAtEpochMs }
        val pending = buildAlarmPendingIntent(
            context = context,
            requestCode = requestCode,
            alarmId = alertId,
            label = label,
            soundUri = soundUri,
            vibrate = vibrate,
            isOneTime = true,
            isSnooze = true,
            hour = cal.get(Calendar.HOUR_OF_DAY),
            minute = cal.get(Calendar.MINUTE),
            alertSource = alertSource
        )
        scheduleExactClock(context, am, triggerAtEpochMs, pending)
    }

    fun cancelCountdownWake(context: Context, requestCode: Int) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, AlarmReceiver::class.java)
        val flags = PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        PendingIntent.getBroadcast(context, requestCode, intent, flags)?.let {
            am.cancel(it)
            it.cancel()
        }
    }

    const val REQ_POMODORO_WAKE = 9001
    const val REQ_TIMER_WAKE = 9002

    private fun scheduleExactClock(
        context: Context,
        am: AlarmManager,
        triggerAtMs: Long,
        operation: PendingIntent
    ) {
        val showIntent = PendingIntent.getActivity(
            context,
            901,
            Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else {
            true
        }

        if (canExact) {
            runCatching {
                val info = AlarmManager.AlarmClockInfo(triggerAtMs, showIntent)
                am.setAlarmClock(info, operation)
            }.onFailure {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, operation)
            }
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, operation)
        }
    }

    private fun buildAlarmPendingIntent(
        context: Context,
        requestCode: Int,
        alarmId: String,
        label: String,
        soundUri: String?,
        vibrate: Boolean,
        isOneTime: Boolean,
        isSnooze: Boolean,
        hour: Int,
        minute: Int,
        alertSource: String = "ALARM"
    ): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(EXTRA_ALARM_ID, alarmId)
            putExtra(EXTRA_ALARM_LABEL, label)
            putExtra(EXTRA_SOUND_URI, soundUri)
            putExtra(EXTRA_VIBRATE, vibrate)
            putExtra(EXTRA_ONE_TIME, isOneTime)
            putExtra(EXTRA_IS_SNOOZE, isSnooze)
            putExtra(EXTRA_HOUR, hour)
            putExtra(EXTRA_MINUTE, minute)
            putExtra(EXTRA_ALERT_SOURCE, alertSource)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
