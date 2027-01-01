package com.flaply.focus.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.flaply.focus.data.SettingsRepository
import com.flaply.focus.widget.FlaplyWidgetUpdater

class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val repo = SettingsRepository(context)
                AlarmScheduler.syncAllAlarms(context, repo.loadAlarms())
                AlarmScheduler.syncAllReminders(context, repo.loadCalendarReminders())
                FlaplyWidgetUpdater.refreshAllWidgets(context)
            }
        }
    }
}
