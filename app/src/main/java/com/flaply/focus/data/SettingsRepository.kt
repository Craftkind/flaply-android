package com.flaply.focus.data

import android.content.Context
import android.net.Uri
import com.flaply.focus.model.AlarmEntry
import com.flaply.focus.model.AmbientSoundType
import com.flaply.focus.model.AppearanceSettings
import com.flaply.focus.model.BackgroundStyleType
import com.flaply.focus.model.CalendarReminder
import com.flaply.focus.model.ClockVisualStyle
import com.flaply.focus.model.CustomThemeEntry
import com.flaply.focus.model.DailyFocusDay
import com.flaply.focus.model.FlipFontStyle
import com.flaply.focus.model.PomodoroPreset
import com.flaply.focus.model.PresetCatalogLogic
import com.flaply.focus.model.RotationMode
import com.flaply.focus.model.TimerFormatter
import com.flaply.focus.model.TimerPreset
import com.flaply.focus.model.TimerProgressStyle
import com.flaply.focus.model.DefaultPresets
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class SettingsRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences("timer_app_prefs", Context.MODE_PRIVATE)
    private val dayKeyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val dayLabelFormat = SimpleDateFormat("EEE", Locale.getDefault())

    fun loadAppearance(): AppearanceSettings {
        val defaultWp = DefaultPresets.defaultWallpaper
        val styleName = prefs.getString("style_type", BackgroundStyleType.WALLPAPER.name)
        val rawStyleType = runCatching { BackgroundStyleType.valueOf(styleName ?: "") }
            .getOrDefault(BackgroundStyleType.WALLPAPER)

        val fontName = prefs.getString("font_style", FlipFontStyle.OUTFIT.name)
        val fontStyle = when (fontName) {
            "MODERN_SANS" -> FlipFontStyle.OUTFIT
            "CLASSIC_SERIF" -> FlipFontStyle.INSTRUMENT_SERIF
            "TECH_MONO" -> FlipFontStyle.JETBRAINS_MONO
            else -> runCatching { FlipFontStyle.valueOf(fontName ?: "") }
                .getOrDefault(FlipFontStyle.OUTFIT)
        }

        val visualName = prefs.getString("visual_style", ClockVisualStyle.SPLIT_FLAP.name)
        val visualStyle = when (visualName) {
            "E_INK", "NIXIE_GLOW" -> ClockVisualStyle.SPLIT_FLAP
            else -> runCatching { ClockVisualStyle.valueOf(visualName ?: "") }
                .getOrDefault(ClockVisualStyle.SPLIT_FLAP)
        }

        val rotationName = prefs.getString("rotation_mode", RotationMode.PORTRAIT.name)
        val rotationMode = runCatching { RotationMode.valueOf(rotationName ?: "") }
            .getOrDefault(RotationMode.PORTRAIT)

        val ambientName = prefs.getString("ambient_sound", AmbientSoundType.NONE.name)
        val ambientSound = runCatching { AmbientSoundType.valueOf(ambientName ?: "") }
            .getOrDefault(AmbientSoundType.NONE)

        val progressStyleName = prefs.getString("progress_style", TimerProgressStyle.BORDER_SHIMMER.name)
        val progressStyle = runCatching { TimerProgressStyle.valueOf(progressStyleName ?: "") }
            .getOrDefault(TimerProgressStyle.BORDER_SHIMMER)

        val imagePath = prefs.getString("custom_image_path", null)?.takeIf { File(it).exists() }
        val savedThemeId = prefs.getString("theme_id", defaultWp.id) ?: defaultWp.id
        val savedWallpaperId = prefs.getString("wallpaper_id", defaultWp.id)
        val isValidCustomPhoto = rawStyleType == BackgroundStyleType.CUSTOM_IMAGE && imagePath != null
        val isGradientOrSolid = rawStyleType == BackgroundStyleType.SOLID || rawStyleType == BackgroundStyleType.GRADIENT
        val savedBrightness = prefs.getFloat("screen_brightness", -1f)

        val base = AppearanceSettings(
            selectedThemeId = savedThemeId,
            styleType = when {
                isValidCustomPhoto -> BackgroundStyleType.CUSTOM_IMAGE
                isGradientOrSolid -> rawStyleType
                else -> BackgroundStyleType.WALLPAPER
            },
            customBgColorHex = prefs.getLong("bg_color", defaultWp.primaryColorHex),
            customBgSecondaryHex = prefs.getLong("bg_secondary", defaultWp.secondaryColorHex),
            customCardColorHex = prefs.getLong("card_color", defaultWp.cardColorHex),
            customDigitColorHex = prefs.getLong("digit_color", defaultWp.digitColorHex),
            customAccentColorHex = prefs.getLong("accent_color", defaultWp.accentColorHex),
            wallpaperId = savedWallpaperId,
            customImagePath = imagePath,
            imageDimAlpha = prefs.getFloat("image_dim", DefaultPresets.LOCKED_WALLPAPER_DIM),
            cardOpacity = prefs.getFloat("card_opacity", DefaultPresets.LOCKED_WALLPAPER_CARD_OPACITY),
            autoCycleThemes = prefs.getBoolean("auto_cycle_themes", false),
            clockScale = prefs.getFloat("clock_scale", 1.0f).coerceIn(0.70f, 1.18f),
            screenBrightness = if (savedBrightness < 0f) -1f else savedBrightness.coerceIn(0.02f, 1.0f),
            animateBackground = prefs.getBoolean("animate_bg", true),
            ambientOrbsEnabled = prefs.getBoolean("ambient_orbs", true),
            showFlipCrease = prefs.getBoolean("show_crease", true),
            visualStyle = visualStyle,
            fontStyle = fontStyle,
            rotationMode = rotationMode,
            use24HourClock = prefs.getBoolean("use_24h", false),
            showSeconds = prefs.getBoolean("show_seconds", true),
            progressStyle = progressStyle,
            progressGyroEnabled = prefs.getBoolean("progress_gyro", true),
            keepScreenOn = prefs.getBoolean("keep_screen_on", true),
            oledPixelShift = prefs.getBoolean("oled_shift", true),
            soundEnabled = prefs.getBoolean("sound_enabled", true),
            vibrationEnabled = prefs.getBoolean("vibration_enabled", true),
            flipSoundEnabled = prefs.getBoolean("flip_sound", false),
            hapticsEnabled = prefs.getBoolean("haptics_enabled", true),
            autoStartNextPhase = prefs.getBoolean("auto_start_next", false),
            alertSoundUri = prefs.getString("alert_sound_uri", null),
            alertSoundTitle = prefs.getString("alert_sound_title", "Default System Alarm")
                ?: "Default System Alarm",
            ambientSound = ambientSound,
            ambientVolume = prefs.getFloat("ambient_volume", 0.45f),
            dailyGoalSessions = prefs.getInt("daily_goal", 4),
            dayLeftEnabled = prefs.getBoolean("day_left_enabled", true),
            dayLeftStartHour = prefs.getInt("day_left_start_h", 9).coerceIn(0, 23),
            dayLeftStartMinute = prefs.getInt("day_left_start_m", 0).coerceIn(0, 59),
            dayLeftEndHour = prefs.getInt("day_left_end_h", 18).coerceIn(0, 23),
            dayLeftEndMinute = prefs.getInt("day_left_end_m", 0).coerceIn(0, 59),
            hasSeenPomodoroIntro = prefs.getBoolean("seen_pomo_intro", false),
            hasSeenOverlayPrompt = prefs.getBoolean("seen_overlay_prompt", false),
            hasSeenGestureGuide = prefs.getBoolean("seen_gesture_guide", false)
        )

        if (isValidCustomPhoto || isGradientOrSolid) {
            return base
        }

        // Built-in image wallpapers are locked at 30% dimness and 40% card opacity,
        // defaulting to Crescent Tide on fresh install or when migrating removed old wallpapers.
        val resolvedWp = DefaultPresets.minimalistWallpapers.firstOrNull { it.id == savedWallpaperId }
            ?: DefaultPresets.minimalistWallpapers.firstOrNull { it.id == savedThemeId }
            ?: defaultWp
        return base.withWallpaperLocked(resolvedWp)
    }

    fun saveAppearance(settings: AppearanceSettings) {
        prefs.edit()
            .putString("theme_id", settings.selectedThemeId)
            .putString("style_type", settings.styleType.name)
            .putLong("bg_color", settings.customBgColorHex)
            .putLong("bg_secondary", settings.customBgSecondaryHex)
            .putLong("card_color", settings.customCardColorHex)
            .putLong("digit_color", settings.customDigitColorHex)
            .putLong("accent_color", settings.customAccentColorHex)
            .putString("wallpaper_id", settings.wallpaperId)
            .putString("custom_image_path", settings.customImagePath)
            .putFloat("image_dim", settings.imageDimAlpha)
            .putFloat("card_opacity", settings.cardOpacity)
            .putBoolean("auto_cycle_themes", settings.autoCycleThemes)
            .putFloat("clock_scale", settings.clockScale)
            .putFloat("screen_brightness", settings.screenBrightness)
            .putBoolean("animate_bg", settings.animateBackground)
            .putBoolean("ambient_orbs", settings.ambientOrbsEnabled)
            .putBoolean("show_crease", settings.showFlipCrease)
            .putString("visual_style", settings.visualStyle.name)
            .putString("font_style", settings.fontStyle.name)
            .putString("rotation_mode", settings.rotationMode.name)
            .putBoolean("use_24h", settings.use24HourClock)
            .putBoolean("show_seconds", settings.showSeconds)
            .putString("progress_style", settings.progressStyle.name)
            .putBoolean("progress_gyro", settings.progressGyroEnabled)
            .putBoolean("keep_screen_on", settings.keepScreenOn)
            .putBoolean("oled_shift", settings.oledPixelShift)
            .putBoolean("sound_enabled", settings.soundEnabled)
            .putBoolean("vibration_enabled", settings.vibrationEnabled)
            .putBoolean("flip_sound", settings.flipSoundEnabled)
            .putBoolean("haptics_enabled", settings.hapticsEnabled)
            .putBoolean("auto_start_next", settings.autoStartNextPhase)
            .putString("alert_sound_uri", settings.alertSoundUri)
            .putString("alert_sound_title", settings.alertSoundTitle)
            .putString("ambient_sound", settings.ambientSound.name)
            .putFloat("ambient_volume", settings.ambientVolume)
            .putInt("daily_goal", settings.dailyGoalSessions)
            .putBoolean("day_left_enabled", settings.dayLeftEnabled)
            .putInt("day_left_start_h", settings.dayLeftStartHour)
            .putInt("day_left_start_m", settings.dayLeftStartMinute)
            .putInt("day_left_end_h", settings.dayLeftEndHour)
            .putInt("day_left_end_m", settings.dayLeftEndMinute)
            .putBoolean("seen_pomo_intro", settings.hasSeenPomodoroIntro)
            .putBoolean("seen_overlay_prompt", settings.hasSeenOverlayPrompt)
            .putBoolean("seen_gesture_guide", settings.hasSeenGestureGuide)
            .apply()
    }

    fun loadLastCalendarTearDay(): String = prefs.getString("last_calendar_tear_day", "") ?: ""

    fun saveLastCalendarTearDay(dayKey: String) {
        prefs.edit().putString("last_calendar_tear_day", dayKey).apply()
    }

    fun loadWorldClockCityId(): String = prefs.getString("world_clock_city_id", "") ?: ""

    fun saveWorldClockCityId(cityId: String) {
        prefs.edit().putString("world_clock_city_id", cityId).apply()
    }

    fun loadWorldClockLocalCityId(): String = prefs.getString("world_clock_local_city_id", "") ?: ""

    fun saveWorldClockLocalCityId(cityId: String) {
        prefs.edit().putString("world_clock_local_city_id", cityId).apply()
    }

    fun loadCustomWorldCities(): List<com.flaply.focus.model.WorldCity> {
        val raw = prefs.getString("custom_world_cities_json", null) ?: return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id", "")
                    val name = o.optString("name", "")
                    val tz = o.optString("zoneId", "")
                    if (id.isEmpty() || name.isEmpty() || tz.isEmpty()) continue
                    add(
                        com.flaply.focus.model.WorldCity(
                            id = id,
                            code = o.optString("code", com.flaply.focus.model.WorldCityCatalog.makeCityCode(name)),
                            name = name,
                            country = o.optString("country", ""),
                            zoneId = tz,
                            latDeg = o.optDouble("latDeg", 0.0).toFloat(),
                            lonDeg = o.optDouble("lonDeg", 0.0).toFloat(),
                            isCustom = true
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveCustomWorldCities(cities: List<com.flaply.focus.model.WorldCity>) {
        val arr = org.json.JSONArray()
        cities.forEach { c ->
            arr.put(
                JSONObject()
                    .put("id", c.id)
                    .put("code", c.code)
                    .put("name", c.name)
                    .put("country", c.country)
                    .put("zoneId", c.zoneId)
                    .put("latDeg", c.latDeg.toDouble())
                    .put("lonDeg", c.lonDeg.toDouble())
            )
        }
        prefs.edit().putString("custom_world_cities_json", arr.toString()).apply()
    }

    fun recordDailyAppOpen(): Set<String> {
        val days = loadAppOpenDays().toMutableSet()
        val todayKey = dayKeyFormat.format(Date())
        if (days.add(todayKey)) {
            val arr = org.json.JSONArray()
            days.sorted().takeLast(366).forEach { arr.put(it) }
            prefs.edit().putString("app_open_days_json", arr.toString()).apply()
        }
        return days
    }

    fun loadAppOpenDays(): Set<String> {
        val raw = prefs.getString("app_open_days_json", null) ?: return emptySet()
        return runCatching {
            val arr = org.json.JSONArray(raw)
            buildSet {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i, "")
                    if (v.isNotEmpty()) add(v)
                }
            }
        }.getOrDefault(emptySet())
    }

    fun calculateAppOpenStreakDays(openDays: Set<String> = loadAppOpenDays()): Int {
        if (openDays.isEmpty()) return 0
        if (com.flaply.focus.nativecore.FlaplyNative.isLoaded) {
            val todayIdx = epochDayForLocal(System.currentTimeMillis())
            val active = openDays.mapNotNull { parseEpochDay(it) }.toLongArray()
            com.flaply.focus.nativecore.FlaplyNative.calculateStreakDays(active, todayIdx)?.let { return it }
        }
        val cal = Calendar.getInstance()
        if (dayKeyFormat.format(cal.time) !in openDays) {
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        var streak = 0
        while (dayKeyFormat.format(cal.time) in openDays) {
            streak++
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        return streak
    }

    fun loadCalendarReminders(): List<CalendarReminder> {
        val raw = prefs.getString("calendar_reminders_json", null) ?: return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id", "")
                    val title = o.optString("title", "")
                    val dateKey = o.optString("dateKey", "")
                    if (id.isEmpty() || title.isEmpty() || dateKey.isEmpty()) continue
                    add(
                        CalendarReminder(
                            id = id,
                            title = title,
                            dateKey = dateKey,
                            hour = o.optInt("hour", 9).coerceIn(0, 23),
                            minute = o.optInt("minute", 0).coerceIn(0, 59),
                            enabled = o.optBoolean("enabled", true)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveCalendarReminders(reminders: List<CalendarReminder>) {
        val arr = org.json.JSONArray()
        reminders.forEach { r ->
            arr.put(
                JSONObject()
                    .put("id", r.id)
                    .put("title", r.title)
                    .put("dateKey", r.dateKey)
                    .put("hour", r.hour)
                    .put("minute", r.minute)
                    .put("enabled", r.enabled)
            )
        }
        prefs.edit().putString("calendar_reminders_json", arr.toString()).apply()
    }

    fun loadCalendarNotes(): List<com.flaply.focus.model.CalendarNote> {
        val raw = prefs.getString("calendar_notes_json", null) ?: return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id", "")
                    val text = o.optString("text", "")
                    val dateKey = o.optString("dateKey", "")
                    if (id.isEmpty() || text.isEmpty() || dateKey.isEmpty()) continue
                    add(
                        com.flaply.focus.model.CalendarNote(
                            id = id,
                            text = text,
                            dateKey = dateKey,
                            createdAtMs = o.optLong("createdAtMs", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveCalendarNotes(notes: List<com.flaply.focus.model.CalendarNote>) {
        val arr = org.json.JSONArray()
        notes.forEach { n ->
            arr.put(
                JSONObject()
                    .put("id", n.id)
                    .put("text", n.text)
                    .put("dateKey", n.dateKey)
                    .put("createdAtMs", n.createdAtMs)
            )
        }
        prefs.edit().putString("calendar_notes_json", arr.toString()).apply()
    }

    fun copyBackgroundImage(uri: Uri): String? {
        return runCatching {
            val outFile = File(context.filesDir, "custom_background_${System.currentTimeMillis()}.jpg")
            context.filesDir.listFiles()?.forEach { file ->
                if (file.name.startsWith("custom_background_") && file != outFile) {
                    file.delete()
                }
            }
            context.contentResolver.openInputStream(uri)?.use { input ->
                outFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            if (outFile.exists() && outFile.length() > 0L) outFile.absolutePath else null
        }.getOrNull()
    }

    fun clearBackgroundImage(path: String?) {
        if (path != null) {
            runCatching { File(path).delete() }
        }
    }

    fun loadAlarms(): List<AlarmEntry> {
        val raw = prefs.getString("alarms_json", null)
        if (raw == null) {
            return listOf(
                AlarmEntry(
                    id = "default_wake",
                    hour = 7,
                    minute = 0,
                    label = "Morning Wake",
                    enabled = false,
                    repeatDays = setOf(
                        Calendar.MONDAY,
                        Calendar.TUESDAY,
                        Calendar.WEDNESDAY,
                        Calendar.THURSDAY,
                        Calendar.FRIDAY
                    )
                )
            )
        }
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { idx ->
                val obj = arr.getJSONObject(idx)
                val daysArr = obj.optJSONArray("repeatDays") ?: JSONArray()
                val days = buildSet {
                    for (i in 0 until daysArr.length()) {
                        add(daysArr.getInt(i))
                    }
                }
                AlarmEntry(
                    id = obj.getString("id"),
                    hour = obj.getInt("hour"),
                    minute = obj.getInt("minute"),
                    label = obj.optString("label", "Alarm"),
                    enabled = obj.optBoolean("enabled", true),
                    repeatDays = days,
                    soundUri = obj.optString("soundUri", "").takeIf { it.isNotEmpty() },
                    soundTitle = obj.optString("soundTitle", "Default System Alarm"),
                    vibrate = obj.optBoolean("vibrate", true)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveAlarms(alarms: List<AlarmEntry>) {
        val arr = JSONArray()
        alarms.forEach { alarm ->
            val daysArr = JSONArray()
            alarm.repeatDays.forEach { daysArr.put(it) }
            arr.put(
                JSONObject()
                    .put("id", alarm.id)
                    .put("hour", alarm.hour)
                    .put("minute", alarm.minute)
                    .put("label", alarm.label)
                    .put("enabled", alarm.enabled)
                    .put("repeatDays", daysArr)
                    .put("soundUri", alarm.soundUri ?: "")
                    .put("soundTitle", alarm.soundTitle)
                    .put("vibrate", alarm.vibrate)
            )
        }
        prefs.edit().putString("alarms_json", arr.toString()).apply()
    }

    fun loadFocusTag(): String = prefs.getString("focus_tag", "Deep Work") ?: "Deep Work"

    fun saveFocusTag(tag: String) {
        prefs.edit().putString("focus_tag", tag).apply()
    }

    fun loadCustomTimerPresets(): List<TimerPreset> {
        val raw = prefs.getString("custom_timer_presets", null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            List(array.length()) { idx ->
                val obj = array.getJSONObject(idx)
                val sec = obj.getInt("durationSeconds")
                val colorHex = if (obj.has("colorHex") && !obj.isNull("colorHex")) {
                    obj.getLong("colorHex")
                } else null
                TimerPreset(
                    id = obj.getString("id"),
                    label = obj.optString("label", TimerFormatter.formatDurationReadable(sec)),
                    durationSeconds = sec,
                    isCustom = true,
                    colorHex = colorHex
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveCustomTimerPresets(presets: List<TimerPreset>) {
        val array = JSONArray()
        presets.filter { it.isCustom }.forEach { preset ->
            val obj = JSONObject()
                .put("id", preset.id)
                .put("label", preset.label)
                .put("durationSeconds", preset.durationSeconds)
            if (preset.colorHex != null) {
                obj.put("colorHex", preset.colorHex)
            }
            array.put(obj)
        }
        prefs.edit().putString("custom_timer_presets", array.toString()).apply()
    }

    fun loadCustomPomodoroPresets(): List<PomodoroPreset> {
        val raw = prefs.getString("custom_pomo_presets", null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            List(array.length()) { idx ->
                val obj = array.getJSONObject(idx)
                val colorHex = if (obj.has("colorHex") && !obj.isNull("colorHex")) {
                    obj.getLong("colorHex")
                } else null
                PomodoroPreset(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    focusMinutes = obj.getInt("focusMinutes"),
                    shortBreakMinutes = obj.getInt("shortBreakMinutes"),
                    longBreakMinutes = obj.getInt("longBreakMinutes"),
                    cyclesBeforeLongBreak = obj.optInt("cyclesBeforeLongBreak", 4),
                    isCustom = true,
                    colorHex = colorHex
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveCustomPomodoroPresets(presets: List<PomodoroPreset>) {
        val array = JSONArray()
        presets.filter { it.isCustom }.forEach { preset ->
            val obj = JSONObject()
                .put("id", preset.id)
                .put("name", preset.name)
                .put("focusMinutes", preset.focusMinutes)
                .put("shortBreakMinutes", preset.shortBreakMinutes)
                .put("longBreakMinutes", preset.longBreakMinutes)
                .put("cyclesBeforeLongBreak", preset.cyclesBeforeLongBreak)
            if (preset.colorHex != null) {
                obj.put("colorHex", preset.colorHex)
            }
            array.put(obj)
        }
        prefs.edit().putString("custom_pomo_presets", array.toString()).apply()
    }

    fun loadCompletedPomodoros(): Int = prefs.getInt("completed_pomodoros", 0)

    fun saveCompletedPomodoros(count: Int) {
        prefs.edit().putInt("completed_pomodoros", count).apply()
    }

    fun recordFocusSession(minutes: Int) {
        val map = loadFocusHistoryMap()
        val key = dayKeyFormat.format(Date())
        val existing = map.optJSONObject(key) ?: JSONObject()
        val newMin = existing.optInt("minutes", 0) + minutes.coerceAtLeast(1)
        val newSessions = existing.optInt("sessions", 0) + 1
        map.put(key, JSONObject().put("minutes", newMin).put("sessions", newSessions))
        prefs.edit().putString("focus_history_json", map.toString()).apply()
    }

    fun loadLast7DaysStats(): List<DailyFocusDay> {
        val map = loadFocusHistoryMap()
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -6)
        return List(7) {
            val date = cal.time
            val key = dayKeyFormat.format(date)
            val label = dayLabelFormat.format(date)
            val obj = map.optJSONObject(key)
            val day = DailyFocusDay(
                dateKey = key,
                shortLabel = label,
                focusMinutes = obj?.optInt("minutes", 0) ?: 0,
                completedSessions = obj?.optInt("sessions", 0) ?: 0
            )
            cal.add(Calendar.DAY_OF_YEAR, 1)
            day
        }
    }

    fun loadTodayStats(): DailyFocusDay {
        val map = loadFocusHistoryMap()
        val today = Date()
        val key = dayKeyFormat.format(today)
        val obj = map.optJSONObject(key)
        return DailyFocusDay(
            dateKey = key,
            shortLabel = dayLabelFormat.format(today),
            focusMinutes = obj?.optInt("minutes", 0) ?: 0,
            completedSessions = obj?.optInt("sessions", 0) ?: 0
        )
    }

    fun loadAllFocusHistory(): Map<String, DailyFocusDay> {
        val map = loadFocusHistoryMap()
        val result = LinkedHashMap<String, DailyFocusDay>()
        val keys = map.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val obj = map.optJSONObject(key) ?: continue
            val minutes = obj.optInt("minutes", 0)
            val sessions = obj.optInt("sessions", 0)
            if (minutes > 0 || sessions > 0) {
                result[key] = DailyFocusDay(
                    dateKey = key,
                    shortLabel = key,
                    focusMinutes = minutes,
                    completedSessions = sessions
                )
            }
        }
        return result
    }

    fun calculateStreakDays(): Int {
        val map = loadFocusHistoryMap()
        if (com.flaply.focus.nativecore.FlaplyNative.isLoaded) {
            val todayIdx = epochDayForLocal(System.currentTimeMillis())
            val activeList = mutableListOf<Long>()
            val keys = map.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val sessions = map.optJSONObject(key)?.optInt("sessions", 0) ?: 0
                if (sessions > 0) {
                    parseEpochDay(key)?.let { activeList.add(it) }
                }
            }
            com.flaply.focus.nativecore.FlaplyNative.calculateStreakDays(
                activeDays = activeList.toLongArray(),
                todayDayIndex = todayIdx
            )?.let { return it }
        }
        val cal = Calendar.getInstance()
        var streak = 0
        val todayKey = dayKeyFormat.format(cal.time)
        if ((map.optJSONObject(todayKey)?.optInt("sessions", 0) ?: 0) == 0) {
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        while (true) {
            val key = dayKeyFormat.format(cal.time)
            val sessions = map.optJSONObject(key)?.optInt("sessions", 0) ?: 0
            if (sessions > 0) {
                streak++
                cal.add(Calendar.DAY_OF_YEAR, -1)
            } else {
                break
            }
        }
        return streak
    }

    private fun epochDayForLocal(nowMs: Long): Long {
        val offsetMs = java.util.TimeZone.getDefault().getOffset(nowMs).toLong()
        return Math.floorDiv(nowMs + offsetMs, 86_400_000L)
    }

    private fun parseEpochDay(yyyyMmDd: String): Long? {
        if (yyyyMmDd.length != 10) return null
        val y = yyyyMmDd.substring(0, 4).toIntOrNull() ?: return null
        val m = yyyyMmDd.substring(5, 7).toIntOrNull() ?: return null
        val d = yyyyMmDd.substring(8, 10).toIntOrNull() ?: return null
        // Howard Hinnant days_from_civil matching Rust scheduler.rs
        val yy = (y - if (m <= 2) 1 else 0).toLong()
        val era = Math.floorDiv(yy, 400L)
        val yoe = yy - era * 400L
        val mp = if (m > 2) m - 3 else m + 9
        val doy = (153L * mp + 2L) / 5L + d - 1L
        val doe = yoe * 365L + yoe / 4L - yoe / 100L + doy
        return era * 146_097L + doe - 719_468L
    }

    private fun loadFocusHistoryMap(): JSONObject {
        val raw = prefs.getString("focus_history_json", null) ?: return JSONObject()
        return runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
    }

    fun getAllPomodoroPresets(): List<PomodoroPreset> =
        PresetCatalogLogic.buildPomodoroPresets(
            builtIns = DefaultPresets.pomodoroPresets,
            custom = loadCustomPomodoroPresets(),
            removedBuiltInIds = loadRemovedBuiltInPomodoroIds(),
            colorOverrides = loadPresetColorMap("pomo_preset_colors"),
            savedOrder = loadOrderList("pomo_preset_order")
        )

    fun getAllTimerPresets(): List<TimerPreset> =
        PresetCatalogLogic.buildTimerPresets(
            builtIns = DefaultPresets.timerPresets,
            custom = loadCustomTimerPresets(),
            removedBuiltInIds = loadRemovedBuiltInTimerIds(),
            colorOverrides = loadPresetColorMap("timer_preset_colors"),
            savedOrder = loadOrderList("timer_preset_order")
        )

    fun loadRemovedBuiltInPomodoroIds(): Set<String> =
        loadOrderList("removed_builtin_pomo_ids").toSet()

    fun loadRemovedBuiltInTimerIds(): Set<String> =
        loadOrderList("removed_builtin_timer_ids").toSet()

    fun deletePomodoroPreset(preset: PomodoroPreset) {
        if (preset.isCustom) {
            val updatedCustom = loadCustomPomodoroPresets().filterNot { it.id == preset.id }
            saveCustomPomodoroPresets(updatedCustom)
        } else {
            val removed = loadRemovedBuiltInPomodoroIds() + preset.id
            saveOrderList("removed_builtin_pomo_ids", removed.toList())
        }
        savePomodoroPresetColor(preset.id, null)
        savePomodoroPresetOrder(loadOrderList("pomo_preset_order").filterNot { it == preset.id })
    }

    fun deleteTimerPreset(preset: TimerPreset) {
        if (preset.isCustom) {
            val updatedCustom = loadCustomTimerPresets().filterNot { it.id == preset.id }
            saveCustomTimerPresets(updatedCustom)
        } else {
            val removed = loadRemovedBuiltInTimerIds() + preset.id
            saveOrderList("removed_builtin_timer_ids", removed.toList())
        }
        saveTimerPresetColor(preset.id, null)
        saveTimerPresetOrder(loadOrderList("timer_preset_order").filterNot { it == preset.id })
    }

    fun restoreDefaultPomodoroPresets() {
        prefs.edit().remove("removed_builtin_pomo_ids").apply()
    }

    fun restoreDefaultTimerPresets() {
        prefs.edit().remove("removed_builtin_timer_ids").apply()
    }

    fun savePomodoroPresetColor(presetId: String, colorHex: Long?) {
        savePresetColorEntry("pomo_preset_colors", presetId, colorHex)
        val custom = loadCustomPomodoroPresets()
        if (custom.any { it.id == presetId }) {
            saveCustomPomodoroPresets(custom.map {
                if (it.id == presetId) it.copy(colorHex = colorHex) else it
            })
        }
    }

    fun saveTimerPresetColor(presetId: String, colorHex: Long?) {
        savePresetColorEntry("timer_preset_colors", presetId, colorHex)
        val custom = loadCustomTimerPresets()
        if (custom.any { it.id == presetId }) {
            saveCustomTimerPresets(custom.map {
                if (it.id == presetId) it.copy(colorHex = colorHex) else it
            })
        }
    }

    fun savePomodoroPresetOrder(ids: List<String>) {
        saveOrderList("pomo_preset_order", ids)
    }

    fun saveTimerPresetOrder(ids: List<String>) {
        saveOrderList("timer_preset_order", ids)
    }

    fun loadLastPomodoroPresetId(): String? = prefs.getString("last_pomo_preset_id", null)

    fun saveLastPomodoroPresetId(id: String) {
        prefs.edit().putString("last_pomo_preset_id", id).apply()
    }

    fun clearLastPomodoroPresetId() {
        prefs.edit().remove("last_pomo_preset_id").apply()
    }

    fun loadLastTimerPresetId(): String? = prefs.getString("last_timer_preset_id", null)

    fun saveLastTimerPresetId(id: String) {
        prefs.edit().putString("last_timer_preset_id", id).apply()
    }

    fun clearLastTimerPresetId() {
        prefs.edit().remove("last_timer_preset_id").apply()
    }

    fun loadCustomThemes(): List<CustomThemeEntry> {
        val raw = prefs.getString("custom_themes_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { idx ->
                val obj = arr.getJSONObject(idx)
                val styleName = obj.optString("styleType", BackgroundStyleType.SOLID.name)
                val styleType = runCatching { BackgroundStyleType.valueOf(styleName) }
                    .getOrDefault(BackgroundStyleType.SOLID)
                val imgPath = obj.optString("imagePath", "").takeIf { it.isNotEmpty() && File(it).exists() }
                CustomThemeEntry(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    styleType = if (styleType == BackgroundStyleType.CUSTOM_IMAGE && imgPath == null) {
                        BackgroundStyleType.SOLID
                    } else styleType,
                    primaryColorHex = obj.getLong("primaryColorHex"),
                    secondaryColorHex = obj.getLong("secondaryColorHex"),
                    cardColorHex = obj.getLong("cardColorHex"),
                    digitColorHex = obj.getLong("digitColorHex"),
                    accentColorHex = obj.getLong("accentColorHex"),
                    imagePath = imgPath,
                    imageDimAlpha = obj.optDouble("imageDimAlpha", 0.40).toFloat(),
                    cardOpacity = obj.optDouble("cardOpacity", 0.90).toFloat()
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveCustomThemes(themes: List<CustomThemeEntry>) {
        val arr = JSONArray()
        themes.forEach { t ->
            arr.put(
                JSONObject()
                    .put("id", t.id)
                    .put("name", t.name)
                    .put("styleType", t.styleType.name)
                    .put("primaryColorHex", t.primaryColorHex)
                    .put("secondaryColorHex", t.secondaryColorHex)
                    .put("cardColorHex", t.cardColorHex)
                    .put("digitColorHex", t.digitColorHex)
                    .put("accentColorHex", t.accentColorHex)
                    .put("imagePath", t.imagePath ?: "")
                    .put("imageDimAlpha", t.imageDimAlpha.toDouble())
                    .put("cardOpacity", t.cardOpacity.toDouble())
            )
        }
        prefs.edit().putString("custom_themes_json", arr.toString()).apply()
    }

    fun duplicateImageForTheme(sourcePath: String?, themeId: String): String? {
        if (sourcePath.isNullOrBlank()) return null
        val src = File(sourcePath)
        if (!src.exists()) return null
        return runCatching {
            val dest = File(context.filesDir, "saved_theme_${themeId}.jpg")
            src.copyTo(dest, overwrite = true)
            dest.absolutePath
        }.getOrNull()
    }

    fun deleteThemeImage(path: String?) {
        if (!path.isNullOrBlank() && path.contains("saved_theme_")) {
            runCatching { File(path).delete() }
        }
    }

    fun prependToPomodoroOrder(id: String) {
        val current = getAllPomodoroPresets().map { it.id }.filterNot { it == id }
        savePomodoroPresetOrder(listOf(id) + current)
    }

    fun prependToTimerOrder(id: String) {
        val current = getAllTimerPresets().map { it.id }.filterNot { it == id }
        saveTimerPresetOrder(listOf(id) + current)
    }

    private fun loadPresetColorMap(key: String): Map<String, Long> {
        val raw = prefs.getString(key, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val id = keys.next()
                    if (!obj.isNull(id)) {
                        put(id, obj.getLong(id))
                    }
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun savePresetColorEntry(key: String, presetId: String, colorHex: Long?) {
        val obj = runCatching {
            JSONObject(prefs.getString(key, null) ?: "{}")
        }.getOrDefault(JSONObject())
        if (colorHex == null) {
            obj.remove(presetId)
        } else {
            obj.put(presetId, colorHex)
        }
        prefs.edit().putString(key, obj.toString()).apply()
    }

    private fun loadOrderList(key: String): List<String> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { idx -> arr.getString(idx) }
        }.getOrDefault(emptyList())
    }

    private fun saveOrderList(key: String, ids: List<String>) {
        val arr = JSONArray()
        ids.forEach { arr.put(it) }
        prefs.edit().putString(key, arr.toString()).apply()
    }

    data class PendingSnooze(
        val source: String,
        val endEpochMs: Long,
        val minutes: Int,
        val alertId: String
    )

    fun savePendingSnooze(source: String, endEpochMs: Long, minutes: Int, alertId: String) {
        prefs.edit()
            .putString("pending_snooze_source", source)
            .putLong("pending_snooze_end_ms", endEpochMs)
            .putInt("pending_snooze_minutes", minutes)
            .putString("pending_snooze_alert_id", alertId)
            .apply()
    }

    fun loadPendingSnooze(): PendingSnooze? {
        val endMs = prefs.getLong("pending_snooze_end_ms", 0L)
        if (endMs <= 0L) return null
        val source = prefs.getString("pending_snooze_source", null) ?: return null
        val minutes = prefs.getInt("pending_snooze_minutes", 5).coerceAtLeast(1)
        val alertId = prefs.getString("pending_snooze_alert_id", "alert_snooze") ?: "alert_snooze"
        return PendingSnooze(source = source, endEpochMs = endMs, minutes = minutes, alertId = alertId)
    }

    fun clearPendingSnooze() {
        prefs.edit()
            .remove("pending_snooze_source")
            .remove("pending_snooze_end_ms")
            .remove("pending_snooze_minutes")
            .remove("pending_snooze_alert_id")
            .apply()
    }

    data class ActiveCountdownSession(
        val runState: String,
        val totalSeconds: Long,
        val remainingSeconds: Long,
        val endEpochMs: Long,
        val presetId: String? = null,
        val phase: String? = null,
        val cycleIndex: Int = 1
    )

    fun saveActiveTimerSession(
        runState: String,
        totalSeconds: Long,
        remainingSeconds: Long,
        endEpochMs: Long,
        presetId: String
    ) {
        prefs.edit()
            .putString("active_timer_state", runState)
            .putLong("active_timer_total", totalSeconds)
            .putLong("active_timer_remaining", remainingSeconds)
            .putLong("active_timer_end_ms", endEpochMs)
            .putString("active_timer_preset_id", presetId)
            .apply()
    }

    fun loadActiveTimerSession(): ActiveCountdownSession? {
        val state = prefs.getString("active_timer_state", null) ?: return null
        val total = prefs.getLong("active_timer_total", 0L)
        if (total <= 0L) return null
        return ActiveCountdownSession(
            runState = state,
            totalSeconds = total,
            remainingSeconds = prefs.getLong("active_timer_remaining", total),
            endEpochMs = prefs.getLong("active_timer_end_ms", 0L),
            presetId = prefs.getString("active_timer_preset_id", null)
        )
    }

    fun clearActiveTimerSession() {
        prefs.edit()
            .remove("active_timer_state")
            .remove("active_timer_total")
            .remove("active_timer_remaining")
            .remove("active_timer_end_ms")
            .remove("active_timer_preset_id")
            .apply()
    }

    fun saveActivePomodoroSession(
        runState: String,
        totalSeconds: Long,
        remainingSeconds: Long,
        endEpochMs: Long,
        presetId: String,
        phase: String,
        cycleIndex: Int
    ) {
        prefs.edit()
            .putString("active_pomo_state", runState)
            .putLong("active_pomo_total", totalSeconds)
            .putLong("active_pomo_remaining", remainingSeconds)
            .putLong("active_pomo_end_ms", endEpochMs)
            .putString("active_pomo_preset_id", presetId)
            .putString("active_pomo_phase", phase)
            .putInt("active_pomo_cycle", cycleIndex)
            .apply()
    }

    fun loadActivePomodoroSession(): ActiveCountdownSession? {
        val state = prefs.getString("active_pomo_state", null) ?: return null
        val total = prefs.getLong("active_pomo_total", 0L)
        if (total <= 0L) return null
        return ActiveCountdownSession(
            runState = state,
            totalSeconds = total,
            remainingSeconds = prefs.getLong("active_pomo_remaining", total),
            endEpochMs = prefs.getLong("active_pomo_end_ms", 0L),
            presetId = prefs.getString("active_pomo_preset_id", null),
            phase = prefs.getString("active_pomo_phase", null),
            cycleIndex = prefs.getInt("active_pomo_cycle", 1)
        )
    }

    fun clearActivePomodoroSession() {
        prefs.edit()
            .remove("active_pomo_state")
            .remove("active_pomo_total")
            .remove("active_pomo_remaining")
            .remove("active_pomo_end_ms")
            .remove("active_pomo_preset_id")
            .remove("active_pomo_phase")
            .remove("active_pomo_cycle")
            .apply()
    }
}
