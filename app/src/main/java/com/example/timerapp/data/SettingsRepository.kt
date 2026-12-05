package com.example.timerapp.data

import android.content.Context
import android.net.Uri
import com.example.timerapp.model.AlarmEntry
import com.example.timerapp.model.AmbientSoundType
import com.example.timerapp.model.AppearanceSettings
import com.example.timerapp.model.BackgroundStyleType
import com.example.timerapp.model.ClockVisualStyle
import com.example.timerapp.model.CustomThemeEntry
import com.example.timerapp.model.DailyFocusDay
import com.example.timerapp.model.FlipFontStyle
import com.example.timerapp.model.PomodoroPreset
import com.example.timerapp.model.RotationMode
import com.example.timerapp.model.TimerFormatter
import com.example.timerapp.model.TimerPreset
import com.example.timerapp.model.DefaultPresets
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
        val styleName = prefs.getString("style_type", BackgroundStyleType.SOLID.name)
        val styleType = runCatching { BackgroundStyleType.valueOf(styleName ?: "") }
            .getOrDefault(BackgroundStyleType.SOLID)

        val fontName = prefs.getString("font_style", FlipFontStyle.OUTFIT.name)
        val fontStyle = when (fontName) {
            "MODERN_SANS" -> FlipFontStyle.OUTFIT
            "CLASSIC_SERIF" -> FlipFontStyle.INSTRUMENT_SERIF
            "TECH_MONO" -> FlipFontStyle.JETBRAINS_MONO
            else -> runCatching { FlipFontStyle.valueOf(fontName ?: "") }
                .getOrDefault(FlipFontStyle.OUTFIT)
        }

        val visualName = prefs.getString("visual_style", ClockVisualStyle.SPLIT_FLAP.name)
        val visualStyle = runCatching { ClockVisualStyle.valueOf(visualName ?: "") }
            .getOrDefault(ClockVisualStyle.SPLIT_FLAP)

        val rotationName = prefs.getString("rotation_mode", RotationMode.AUTO.name)
        val rotationMode = runCatching { RotationMode.valueOf(rotationName ?: "") }
            .getOrDefault(RotationMode.AUTO)

        val ambientName = prefs.getString("ambient_sound", AmbientSoundType.NONE.name)
        val ambientSound = runCatching { AmbientSoundType.valueOf(ambientName ?: "") }
            .getOrDefault(AmbientSoundType.NONE)

        val imagePath = prefs.getString("custom_image_path", null)?.takeIf { File(it).exists() }
        val wallpaperId = prefs.getString("wallpaper_id", null)

        return AppearanceSettings(
            selectedThemeId = prefs.getString("theme_id", "amoled_flip") ?: "amoled_flip",
            styleType = when {
                styleType == BackgroundStyleType.CUSTOM_IMAGE && imagePath == null -> BackgroundStyleType.SOLID
                styleType == BackgroundStyleType.WALLPAPER && wallpaperId == null -> BackgroundStyleType.SOLID
                else -> styleType
            },
            customBgColorHex = prefs.getLong("bg_color", 0xFF000000),
            customBgSecondaryHex = prefs.getLong("bg_secondary", 0xFF0A0A0A),
            customCardColorHex = prefs.getLong("card_color", 0xFF141414),
            customDigitColorHex = prefs.getLong("digit_color", 0xFFF5F5F7),
            customAccentColorHex = prefs.getLong("accent_color", 0xFFFF6B4A),
            wallpaperId = wallpaperId,
            customImagePath = imagePath,
            imageDimAlpha = prefs.getFloat("image_dim", 0.40f),
            cardOpacity = prefs.getFloat("card_opacity", 1.0f),
            animateBackground = prefs.getBoolean("animate_bg", true),
            ambientOrbsEnabled = prefs.getBoolean("ambient_orbs", true),
            showFlipCrease = prefs.getBoolean("show_crease", true),
            visualStyle = visualStyle,
            fontStyle = fontStyle,
            rotationMode = rotationMode,
            use24HourClock = prefs.getBoolean("use_24h", false),
            showSeconds = prefs.getBoolean("show_seconds", true),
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
            hideSystemBars = prefs.getBoolean("hide_system_bars", false),
            hasSeenPomodoroIntro = prefs.getBoolean("seen_pomo_intro", false),
            hasSeenOverlayPrompt = prefs.getBoolean("seen_overlay_prompt", false)
        )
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
            .putBoolean("animate_bg", settings.animateBackground)
            .putBoolean("ambient_orbs", settings.ambientOrbsEnabled)
            .putBoolean("show_crease", settings.showFlipCrease)
            .putString("visual_style", settings.visualStyle.name)
            .putString("font_style", settings.fontStyle.name)
            .putString("rotation_mode", settings.rotationMode.name)
            .putBoolean("use_24h", settings.use24HourClock)
            .putBoolean("show_seconds", settings.showSeconds)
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
            .putBoolean("hide_system_bars", settings.hideSystemBars)
            .putBoolean("seen_pomo_intro", settings.hasSeenPomodoroIntro)
            .putBoolean("seen_overlay_prompt", settings.hasSeenOverlayPrompt)
            .apply()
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
                TimerPreset(
                    id = obj.getString("id"),
                    label = obj.optString("label", TimerFormatter.formatDurationReadable(sec)),
                    durationSeconds = sec,
                    isCustom = true
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveCustomTimerPresets(presets: List<TimerPreset>) {
        val array = JSONArray()
        presets.filter { it.isCustom }.forEach { preset ->
            array.put(
                JSONObject()
                    .put("id", preset.id)
                    .put("label", preset.label)
                    .put("durationSeconds", preset.durationSeconds)
            )
        }
        prefs.edit().putString("custom_timer_presets", array.toString()).apply()
    }

    fun loadCustomPomodoroPresets(): List<PomodoroPreset> {
        val raw = prefs.getString("custom_pomo_presets", null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            List(array.length()) { idx ->
                val obj = array.getJSONObject(idx)
                PomodoroPreset(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    focusMinutes = obj.getInt("focusMinutes"),
                    shortBreakMinutes = obj.getInt("shortBreakMinutes"),
                    longBreakMinutes = obj.getInt("longBreakMinutes"),
                    cyclesBeforeLongBreak = obj.optInt("cyclesBeforeLongBreak", 4),
                    isCustom = true
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveCustomPomodoroPresets(presets: List<PomodoroPreset>) {
        val array = JSONArray()
        presets.filter { it.isCustom }.forEach { preset ->
            array.put(
                JSONObject()
                    .put("id", preset.id)
                    .put("name", preset.name)
                    .put("focusMinutes", preset.focusMinutes)
                    .put("shortBreakMinutes", preset.shortBreakMinutes)
                    .put("longBreakMinutes", preset.longBreakMinutes)
                    .put("cyclesBeforeLongBreak", preset.cyclesBeforeLongBreak)
            )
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

    fun calculateStreakDays(): Int {
        val map = loadFocusHistoryMap()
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

    private fun loadFocusHistoryMap(): JSONObject {
        val raw = prefs.getString("focus_history_json", null) ?: return JSONObject()
        return runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
    }

    fun getAllPomodoroPresets(): List<PomodoroPreset> {
        val base = loadCustomPomodoroPresets().reversed() + DefaultPresets.pomodoroPresets
        return applyOrder(base, loadOrderList("pomo_preset_order")) { it.id }
    }

    fun getAllTimerPresets(): List<TimerPreset> {
        val base = loadCustomTimerPresets().reversed() + DefaultPresets.timerPresets
        return applyOrder(base, loadOrderList("timer_preset_order")) { it.id }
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

    fun loadLastTimerPresetId(): String? = prefs.getString("last_timer_preset_id", null)

    fun saveLastTimerPresetId(id: String) {
        prefs.edit().putString("last_timer_preset_id", id).apply()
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

    private fun <T> applyOrder(items: List<T>, savedOrder: List<String>, idOf: (T) -> String): List<T> {
        if (savedOrder.isEmpty()) return items
        val byId = items.associateBy(idOf)
        val ordered = mutableListOf<T>()
        val seen = HashSet<String>()
        savedOrder.forEach { id ->
            val item = byId[id]
            if (item != null && seen.add(id)) {
                ordered.add(item)
            }
        }
        items.forEach { item ->
            val id = idOf(item)
            if (seen.add(id)) {
                ordered.add(item)
            }
        }
        return ordered
    }
}
