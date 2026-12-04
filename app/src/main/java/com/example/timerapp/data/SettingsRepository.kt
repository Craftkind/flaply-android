package com.example.timerapp.data

import android.content.Context
import android.net.Uri
import com.example.timerapp.model.AppearanceSettings
import com.example.timerapp.model.BackgroundStyleType
import com.example.timerapp.model.DefaultPresets
import com.example.timerapp.model.PomodoroPreset
import com.example.timerapp.model.TimerFormatter
import com.example.timerapp.model.TimerPreset
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class SettingsRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences("timer_app_prefs", Context.MODE_PRIVATE)

    fun loadAppearance(): AppearanceSettings {
        val styleName = prefs.getString("style_type", BackgroundStyleType.SOLID.name)
        val styleType = runCatching { BackgroundStyleType.valueOf(styleName ?: "") }
            .getOrDefault(BackgroundStyleType.SOLID)

        val imagePath = prefs.getString("custom_image_path", null)?.takeIf { File(it).exists() }

        return AppearanceSettings(
            selectedThemeId = prefs.getString("theme_id", "amoled_flip") ?: "amoled_flip",
            styleType = if (styleType == BackgroundStyleType.CUSTOM_IMAGE && imagePath == null) {
                BackgroundStyleType.SOLID
            } else {
                styleType
            },
            customBgColorHex = prefs.getLong("bg_color", 0xFF000000),
            customBgSecondaryHex = prefs.getLong("bg_secondary", 0xFF0A0A0A),
            customCardColorHex = prefs.getLong("card_color", 0xFF141414),
            customDigitColorHex = prefs.getLong("digit_color", 0xFFF5F5F7),
            customAccentColorHex = prefs.getLong("accent_color", 0xFFFF6B4A),
            customImagePath = imagePath,
            imageDimAlpha = prefs.getFloat("image_dim", 0.45f),
            cardOpacity = prefs.getFloat("card_opacity", 0.92f),
            animateBackground = prefs.getBoolean("animate_bg", true),
            use24HourClock = prefs.getBoolean("use_24h", false),
            showSeconds = prefs.getBoolean("show_seconds", true),
            keepScreenOn = prefs.getBoolean("keep_screen_on", true),
            soundEnabled = prefs.getBoolean("sound_enabled", true),
            vibrationEnabled = prefs.getBoolean("vibration_enabled", true),
            autoStartNextPhase = prefs.getBoolean("auto_start_next", false)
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
            .putString("custom_image_path", settings.customImagePath)
            .putFloat("image_dim", settings.imageDimAlpha)
            .putFloat("card_opacity", settings.cardOpacity)
            .putBoolean("animate_bg", settings.animateBackground)
            .putBoolean("use_24h", settings.use24HourClock)
            .putBoolean("show_seconds", settings.showSeconds)
            .putBoolean("keep_screen_on", settings.keepScreenOn)
            .putBoolean("sound_enabled", settings.soundEnabled)
            .putBoolean("vibration_enabled", settings.vibrationEnabled)
            .putBoolean("auto_start_next", settings.autoStartNextPhase)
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

    fun getAllPomodoroPresets(): List<PomodoroPreset> =
        DefaultPresets.pomodoroPresets + loadCustomPomodoroPresets()

    fun getAllTimerPresets(): List<TimerPreset> =
        DefaultPresets.timerPresets + loadCustomTimerPresets()
}
