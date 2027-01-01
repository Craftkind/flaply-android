package com.flaply.focus.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import com.flaply.focus.MainActivity
import com.flaply.focus.R
import com.flaply.focus.data.SettingsRepository
import com.flaply.focus.model.AppPage
import com.flaply.focus.model.AppearanceSettings
import com.flaply.focus.model.WorldCity
import com.flaply.focus.model.WorldCityCatalog
import com.flaply.focus.model.WorldClockSolarHelper
import com.flaply.focus.ui.DayLeftHelper
import java.text.DateFormatSymbols
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

object FlaplyWidgetUpdater {
    const val EXTRA_OPEN_PAGE = "com.flaply.focus.extra.OPEN_PAGE"

    fun refreshAllWidgets(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val repo = SettingsRepository(appContext)
        val appearance = repo.loadAppearance()
        val nowMs = System.currentTimeMillis()
        val customCities = repo.loadCustomWorldCities()

        val clockIds = manager.getAppWidgetIds(ComponentName(appContext, FlaplyClockWidgetProvider::class.java))
        if (clockIds.isNotEmpty()) {
            val views = buildClockViews(appContext, appearance, nowMs)
            clockIds.forEach { id -> manager.updateAppWidget(id, views) }
        }

        val worldIds = manager.getAppWidgetIds(ComponentName(appContext, FlaplyWorldWidgetProvider::class.java))
        if (worldIds.isNotEmpty()) {
            val views = buildWorldViews(
                context = appContext,
                appearance = appearance,
                savedLocalCityId = repo.loadWorldClockLocalCityId(),
                savedRemoteCityId = repo.loadWorldClockCityId(),
                customCities = customCities,
                nowMs = nowMs
            )
            worldIds.forEach { id -> manager.updateAppWidget(id, views) }
        }

        val dayIds = manager.getAppWidgetIds(ComponentName(appContext, FlaplyDayWidgetProvider::class.java))
        if (dayIds.isNotEmpty()) {
            val today = repo.loadTodayStats()
            val views = buildDayViews(
                context = appContext,
                appearance = appearance,
                todaySessions = today.completedSessions,
                todayMinutes = today.focusMinutes,
                streakDays = repo.calculateAppOpenStreakDays(),
                nowMs = nowMs
            )
            dayIds.forEach { id -> manager.updateAppWidget(id, views) }
        }
    }

    internal fun buildClockViews(
        context: Context,
        appearance: AppearanceSettings,
        nowMs: Long
    ): RemoteViews {
        val palette = resolvePalette(appearance)
        val views = RemoteViews(context.packageName, R.layout.widget_flip_clock)

        views.setInt(R.id.widget_clock_bg, "setColorFilter", palette.outerBg)
        views.setInt(R.id.widget_clock_bg, "setImageAlpha", palette.outerAlpha)
        views.setInt(R.id.widget_clock_card_left, "setColorFilter", palette.innerCard)
        views.setInt(R.id.widget_clock_card_right, "setColorFilter", palette.innerCard)
        views.setInt(R.id.widget_clock_hinge_left, "setColorFilter", palette.hinge)
        views.setInt(R.id.widget_clock_hinge_right, "setColorFilter", palette.hinge)

        views.setTextColor(R.id.widget_clock_hours, palette.text)
        views.setTextColor(R.id.widget_clock_minutes, palette.text)
        views.setTextColor(R.id.widget_clock_meridiem, palette.mutedText)
        views.setTextColor(R.id.widget_clock_date_short, palette.mutedText)
        views.setTextColor(R.id.widget_clock_brand, palette.mutedText)
        views.setTextColor(R.id.widget_clock_day_left, palette.accent)

        val hourFormat = if (appearance.use24HourClock) "HH" else "hh"
        val meridiemFormat = if (appearance.use24HourClock) "'24H'" else "a"
        views.setCharSequence(R.id.widget_clock_hours, "setFormat12Hour", hourFormat)
        views.setCharSequence(R.id.widget_clock_hours, "setFormat24Hour", hourFormat)
        views.setCharSequence(R.id.widget_clock_meridiem, "setFormat12Hour", meridiemFormat)
        views.setCharSequence(R.id.widget_clock_meridiem, "setFormat24Hour", meridiemFormat)

        if (appearance.dayLeftEnabled) {
            val snap = DayLeftHelper.compute(nowMs, appearance)
            views.setViewVisibility(R.id.widget_clock_day_left, View.VISIBLE)
            views.setTextViewText(R.id.widget_clock_day_left, DayLeftHelper.formatClockPillText(snap))
        } else {
            views.setViewVisibility(R.id.widget_clock_day_left, View.GONE)
        }

        views.setOnClickPendingIntent(R.id.widget_clock_root, openPageIntent(context, AppPage.CLOCK, 101))
        views.setOnClickPendingIntent(R.id.widget_clock_footer, openPageIntent(context, AppPage.CALENDAR, 102))
        return views
    }

    internal fun buildWorldViews(
        context: Context,
        appearance: AppearanceSettings,
        savedLocalCityId: String,
        savedRemoteCityId: String,
        customCities: List<WorldCity>,
        nowMs: Long
    ): RemoteViews {
        val palette = resolvePalette(appearance)
        val views = RemoteViews(context.packageName, R.layout.widget_world_clock)

        val localCity = WorldCityCatalog.resolveLocalCity(
            savedLocalCityId = savedLocalCityId,
            nowEpochMs = nowMs,
            customCities = customCities
        )
        val remoteCity = WorldCityCatalog.resolveRemoteCity(
            savedCityId = savedRemoteCityId,
            localCity = localCity,
            customCities = customCities
        )
        val localZone = TimeZone.getTimeZone(localCity.zoneId)
        val remoteZone = TimeZone.getTimeZone(remoteCity.zoneId)
        val localCal = Calendar.getInstance(localZone).apply { timeInMillis = nowMs }
        val remoteCal = Calendar.getInstance(remoteZone).apply { timeInMillis = nowMs }
        val diffMin = (remoteZone.getOffset(nowMs) - localZone.getOffset(nowMs)) / 60_000
        val shift = WorldClockSolarHelper.formatDayShift(localCal, remoteCal)

        views.setInt(R.id.widget_world_bg, "setColorFilter", palette.outerBg)
        views.setInt(R.id.widget_world_bg, "setImageAlpha", palette.outerAlpha)
        views.setInt(R.id.widget_world_card_local, "setColorFilter", palette.innerCard)
        views.setInt(R.id.widget_world_card_remote, "setColorFilter", palette.innerCard)

        views.setTextColor(R.id.widget_world_local_code, palette.accent)
        views.setTextColor(R.id.widget_world_remote_code, palette.accent)
        views.setTextColor(R.id.widget_world_local_tag, palette.mutedText)
        views.setTextColor(
            R.id.widget_world_offset,
            if (shift == "TODAY") palette.mutedText else palette.accent
        )
        views.setTextColor(R.id.widget_world_local_time, palette.text)
        views.setTextColor(R.id.widget_world_remote_time, palette.text)
        views.setTextColor(R.id.widget_world_local_city, palette.mutedText)
        views.setTextColor(R.id.widget_world_remote_city, palette.mutedText)

        views.setTextViewText(R.id.widget_world_local_code, localCity.code)
        views.setTextViewText(R.id.widget_world_local_city, localCity.name.uppercase(Locale.getDefault()))
        views.setTextViewText(R.id.widget_world_remote_code, remoteCity.code)
        views.setTextViewText(R.id.widget_world_remote_city, remoteCity.name.uppercase(Locale.getDefault()))

        val offsetText = if (shift == "TODAY") {
            WorldClockSolarHelper.formatOffsetDiff(diffMin)
        } else {
            val shortShift = if (shift == "TOMORROW") "TMR" else "YDY"
            "${WorldClockSolarHelper.formatOffsetDiff(diffMin)} · $shortShift"
        }
        views.setTextViewText(R.id.widget_world_offset, offsetText)

        val timeFmt = if (appearance.use24HourClock) "HH:mm" else "h:mm a"
        views.setCharSequence(R.id.widget_world_local_time, "setFormat12Hour", timeFmt)
        views.setCharSequence(R.id.widget_world_local_time, "setFormat24Hour", timeFmt)
        views.setString(R.id.widget_world_local_time, "setTimeZone", localCity.zoneId)

        views.setCharSequence(R.id.widget_world_remote_time, "setFormat12Hour", timeFmt)
        views.setCharSequence(R.id.widget_world_remote_time, "setFormat24Hour", timeFmt)
        views.setString(R.id.widget_world_remote_time, "setTimeZone", remoteCity.zoneId)

        views.setOnClickPendingIntent(R.id.widget_world_root, openPageIntent(context, AppPage.WORLD_CLOCK, 201))
        return views
    }

    internal fun buildDayViews(
        context: Context,
        appearance: AppearanceSettings,
        todaySessions: Int,
        todayMinutes: Int,
        streakDays: Int,
        nowMs: Long
    ): RemoteViews {
        val palette = resolvePalette(appearance)
        val views = RemoteViews(context.packageName, R.layout.widget_day_focus)
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val symbols = DateFormatSymbols.getInstance(Locale.getDefault())

        views.setInt(R.id.widget_day_bg, "setColorFilter", palette.outerBg)
        views.setInt(R.id.widget_day_bg, "setImageAlpha", palette.outerAlpha)
        views.setInt(R.id.widget_day_header_bg, "setColorFilter", palette.accent)
        views.setTextColor(R.id.widget_day_month, palette.onAccent)
        views.setTextColor(R.id.widget_day_weekday, palette.mutedText)
        views.setTextColor(R.id.widget_day_number, palette.text)
        views.setTextColor(R.id.widget_day_meta, palette.accent)

        views.setTextViewText(
            R.id.widget_day_month,
            symbols.months[cal.get(Calendar.MONTH)].uppercase(Locale.getDefault())
        )
        views.setTextViewText(
            R.id.widget_day_weekday,
            symbols.weekdays[cal.get(Calendar.DAY_OF_WEEK)].uppercase(Locale.getDefault())
        )
        views.setTextViewText(
            R.id.widget_day_number,
            cal.get(Calendar.DAY_OF_MONTH).toString().padStart(2, '0')
        )

        if (appearance.dayLeftEnabled) {
            val snap = DayLeftHelper.compute(nowMs, appearance)
            views.setViewVisibility(R.id.widget_day_progress, View.VISIBLE)
            views.setProgressBar(
                R.id.widget_day_progress,
                1000,
                (snap.progress * 1000f).roundToInt().coerceIn(0, 1000),
                false
            )
            val meta = when {
                todaySessions > 0 -> "${DayLeftHelper.formatDurationHm(snap.remainingSeconds)} · ${todayMinutes}m"
                streakDays > 0 -> "${DayLeftHelper.formatDurationHm(snap.remainingSeconds)} · ${streakDays}d"
                else -> DayLeftHelper.formatSheetLabel(snap)
            }
            views.setTextViewText(R.id.widget_day_meta, meta)
        } else {
            views.setViewVisibility(R.id.widget_day_progress, View.GONE)
            val meta = when {
                todaySessions > 0 -> "$todaySessions/${appearance.dailyGoalSessions} · ${todayMinutes}m"
                streakDays > 0 -> "${streakDays}D STREAK"
                else -> "0/${appearance.dailyGoalSessions} TODAY"
            }
            views.setTextViewText(R.id.widget_day_meta, meta)
        }

        views.setOnClickPendingIntent(R.id.widget_day_root, openPageIntent(context, AppPage.CALENDAR, 301))
        return views
    }

    private data class WidgetPalette(
        val outerBg: Int,
        val outerAlpha: Int,
        val innerCard: Int,
        val hinge: Int,
        val text: Int,
        val mutedText: Int,
        val accent: Int,
        val onAccent: Int
    )

    private fun resolvePalette(appearance: AppearanceSettings): WidgetPalette {
        val bg = appearance.customBgColorHex.toInt()
        val card = appearance.customCardColorHex.toInt()
        val text = appearance.customDigitColorHex.toInt()
        val accent = appearance.customAccentColorHex.toInt()
        val isLight = luminance(card) > 0.45f
        val outerBg = blendColors(bg, card, 0.72f)
        val innerCard = blendColors(card, text, if (isLight) 0.05f else 0.08f)
        val hinge = Color.rgb(Color.red(bg), Color.green(bg), Color.blue(bg))
        val mutedText = Color.argb(175, Color.red(text), Color.green(text), Color.blue(text))
        val onAccent = if (luminance(accent) > 0.35f) Color.BLACK else Color.WHITE
        return WidgetPalette(
            outerBg = outerBg,
            outerAlpha = 240,
            innerCard = innerCard,
            hinge = hinge,
            text = text,
            mutedText = mutedText,
            accent = accent,
            onAccent = onAccent
        )
    }

    private fun blendColors(a: Int, b: Int, ratio: Float): Int {
        val t = ratio.coerceIn(0f, 1f)
        val inv = 1f - t
        return Color.rgb(
            (Color.red(a) * inv + Color.red(b) * t).roundToInt(),
            (Color.green(a) * inv + Color.green(b) * t).roundToInt(),
            (Color.blue(a) * inv + Color.blue(b) * t).roundToInt()
        )
    }

    private fun luminance(color: Int): Float {
        val r = Color.red(color) / 255f
        val g = Color.green(color) / 255f
        val b = Color.blue(color) / 255f
        return 0.2126f * r + 0.7152f * g + 0.0722f * b
    }

    private fun openPageIntent(context: Context, page: AppPage, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_PAGE, page.name)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class FlaplyClockWidgetProvider : AppWidgetProvider() {
    override fun onEnabled(context: Context) {
        runCatching { FlaplyWidgetUpdater.refreshAllWidgets(context) }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        runCatching {
            val repo = SettingsRepository(context)
            val views = FlaplyWidgetUpdater.buildClockViews(context, repo.loadAppearance(), System.currentTimeMillis())
            appWidgetIds.forEach { id -> appWidgetManager.updateAppWidget(id, views) }
        }
    }
}

class FlaplyWorldWidgetProvider : AppWidgetProvider() {
    override fun onEnabled(context: Context) {
        runCatching { FlaplyWidgetUpdater.refreshAllWidgets(context) }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        runCatching {
            val repo = SettingsRepository(context)
            val views = FlaplyWidgetUpdater.buildWorldViews(
                context = context,
                appearance = repo.loadAppearance(),
                savedLocalCityId = repo.loadWorldClockLocalCityId(),
                savedRemoteCityId = repo.loadWorldClockCityId(),
                customCities = repo.loadCustomWorldCities(),
                nowMs = System.currentTimeMillis()
            )
            appWidgetIds.forEach { id -> appWidgetManager.updateAppWidget(id, views) }
        }
    }
}

class FlaplyDayWidgetProvider : AppWidgetProvider() {
    override fun onEnabled(context: Context) {
        runCatching { FlaplyWidgetUpdater.refreshAllWidgets(context) }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        runCatching {
            val repo = SettingsRepository(context)
            val today = repo.loadTodayStats()
            val views = FlaplyWidgetUpdater.buildDayViews(
                context = context,
                appearance = repo.loadAppearance(),
                todaySessions = today.completedSessions,
                todayMinutes = today.focusMinutes,
                streakDays = repo.calculateAppOpenStreakDays(),
                nowMs = System.currentTimeMillis()
            )
            appWidgetIds.forEach { id -> appWidgetManager.updateAppWidget(id, views) }
        }
    }
}
