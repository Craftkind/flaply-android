package com.flaply.focus.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontFamily
import java.util.Calendar

enum class AppPage(val index: Int, val label: String) {
    SETTINGS(0, "Settings"),
    CLOCK(1, "Clock"),
    POMODORO(2, "Pomodoro"),
    TIMER(3, "Timer"),
    STOPWATCH(4, "Stopwatch"),
    ALARM(5, "Alarm"),
    CALENDAR(6, "Calendar"),
    WORLD_CLOCK(7, "World")
}

@Immutable
data class StopwatchLap(
    val index: Int,
    val lapMillis: Long,
    val totalMillis: Long
)

enum class PomodoroPhase(val label: String) {
    FOCUS("FOCUS"),
    SHORT_BREAK("SHORT BREAK"),
    LONG_BREAK("LONG BREAK")
}

enum class TimerRunState {
    IDLE,
    RUNNING,
    PAUSED,
    FINISHED
}

enum class AlertSource {
    POMODORO,
    TIMER,
    ALARM
}

enum class AmbientSoundType(val label: String) {
    NONE("Off"),
    RAIN("Soft Rain"),
    DEEP_BROWN("Deep Cabin"),
    WHITE_NOISE("Air"),
    FOCUS_PAD("Ambient Drone")
}

enum class FlipFontStyle(val label: String) {
    OUTFIT("Outfit"),
    PLUS_JAKARTA("Jakarta"),
    SPACE_GROTESK("Space"),
    INSTRUMENT_SERIF("Editorial"),
    JETBRAINS_MONO("Mono")
}

enum class ClockVisualStyle(val label: String) {
    SPLIT_FLAP("Split-Flap"),
    FROSTED_GLASS("Glass"),
    LIQUID_GLASS("Liquid Glass"),
    BRUTALIST("Brutalist"),
    AIRY_MINIMAL("Minimal"),
    HERITAGE_IVORY("Ivory")
}

enum class RotationMode(val label: String) {
    AUTO("Auto-Rotate"),
    LANDSCAPE("Landscape"),
    PORTRAIT("Portrait")
}

enum class TimerProgressStyle(val label: String) {
    BORDER_SHIMMER("Border Shimmer"),
    LIQUID("Liquid Fill"),
    SAND("Sand Fill"),
    NONE("None")
}

enum class SoundCategory(val label: String) {
    ALARM("Alarms"),
    NOTIFICATION("Notifications"),
    RINGTONE("Ringtones")
}

@Immutable
data class SystemSoundItem(
    val title: String,
    val uriString: String,
    val category: SoundCategory
)

@Immutable
data class AlarmEntry(
    val id: String,
    val hour: Int,
    val minute: Int,
    val label: String = "Alarm",
    val enabled: Boolean = true,
    val repeatDays: Set<Int> = emptySet(),
    val soundUri: String? = null,
    val soundTitle: String = "Default System Alarm",
    val vibrate: Boolean = true
) {
    fun formattedTime(use24Hour: Boolean): Pair<String, String> {
        return if (use24Hour) {
            val hh = hour.toString().padStart(2, '0')
            val mm = minute.toString().padStart(2, '0')
            "$hh:$mm" to "24H"
        } else {
            val h12 = when {
                hour == 0 -> 12
                hour > 12 -> hour - 12
                else -> hour
            }
            val amPm = if (hour < 12) "AM" else "PM"
            val hh = h12.toString().padStart(2, '0')
            val mm = minute.toString().padStart(2, '0')
            "$hh:$mm" to amPm
        }
    }

    fun repeatSummary(): String {
        val preset = AlarmRepeatPreset.forDays(repeatDays)
        if (preset != AlarmRepeatPreset.CUSTOM) return preset.label
        val ordered = listOf(
            Calendar.SUNDAY to "Sun",
            Calendar.MONDAY to "Mon",
            Calendar.TUESDAY to "Tue",
            Calendar.WEDNESDAY to "Wed",
            Calendar.THURSDAY to "Thu",
            Calendar.FRIDAY to "Fri",
            Calendar.SATURDAY to "Sat"
        )
        return ordered.filter { it.first in repeatDays }.joinToString(" ") { it.second }
    }

    companion object {
        val WEEKDAYS: Set<Int> = setOf(
            Calendar.MONDAY,
            Calendar.TUESDAY,
            Calendar.WEDNESDAY,
            Calendar.THURSDAY,
            Calendar.FRIDAY
        )
        val WEEKEND_DAYS: Set<Int> = setOf(Calendar.SATURDAY, Calendar.SUNDAY)
        val ALL_DAYS: Set<Int> = WEEKDAYS + WEEKEND_DAYS
    }
}

/**
 * Repeat choices shown in the alarm editor.
 * An empty repeat-day set means the alarm rings once, at its next occurrence.
 */
enum class AlarmRepeatPreset(val label: String) {
    ONCE("Only once"),
    EVERY_DAY("Every day"),
    WEEKDAYS("Weekdays"),
    WEEKENDS("Weekends"),
    CUSTOM("Custom");

    val days: Set<Int>
        get() = when (this) {
            ONCE -> emptySet()
            EVERY_DAY -> AlarmEntry.ALL_DAYS
            WEEKDAYS -> AlarmEntry.WEEKDAYS
            WEEKENDS -> AlarmEntry.WEEKEND_DAYS
            CUSTOM -> emptySet()
        }

    companion object {
        val selectable: List<AlarmRepeatPreset> = listOf(ONCE, EVERY_DAY, WEEKDAYS, WEEKENDS)

        fun forDays(days: Set<Int>): AlarmRepeatPreset = when {
            days.isEmpty() -> ONCE
            days == AlarmEntry.ALL_DAYS -> EVERY_DAY
            days == AlarmEntry.WEEKDAYS -> WEEKDAYS
            days == AlarmEntry.WEEKEND_DAYS -> WEEKENDS
            else -> CUSTOM
        }
    }
}

/** A 12-hour clock reading: [hour] is 1..12, [isPm] distinguishes AM from PM. */
data class Hour12(val hour: Int, val isPm: Boolean)

fun hour24To12(hour24: Int): Hour12 {
    val normalized = ((hour24 % 24) + 24) % 24
    val hour12 = (normalized % 12).let { if (it == 0) 12 else it }
    return Hour12(hour12, normalized >= 12)
}

fun hour12To24(hour12: Int, isPm: Boolean): Int {
    val wrapped = hour12.coerceIn(1, 12) % 12
    return wrapped + if (isPm) 12 else 0
}

@Immutable
data class PomodoroPreset(
    val id: String,
    val name: String,
    val focusMinutes: Int,
    val shortBreakMinutes: Int,
    val longBreakMinutes: Int,
    val cyclesBeforeLongBreak: Int = 4,
    val isCustom: Boolean = false,
    val colorHex: Long? = null
)

@Immutable
data class TimerPreset(
    val id: String,
    val label: String,
    val durationSeconds: Int,
    val isCustom: Boolean = false,
    val colorHex: Long? = null
)

enum class BackgroundStyleType {
    SOLID,
    GRADIENT,
    WALLPAPER,
    CUSTOM_IMAGE
}

@Immutable
data class WallpaperPreset(
    val id: String,
    val name: String,
    val drawableName: String,
    val primaryColorHex: Long,
    val secondaryColorHex: Long,
    val cardColorHex: Long,
    val digitColorHex: Long,
    val accentColorHex: Long
)

@Immutable
data class BackgroundThemePreset(
    val id: String,
    val name: String,
    val styleType: BackgroundStyleType,
    val primaryColorHex: Long,
    val secondaryColorHex: Long,
    val cardColorHex: Long,
    val digitColorHex: Long,
    val accentColorHex: Long
)

@Immutable
data class CustomThemeEntry(
    val id: String,
    val name: String,
    val styleType: BackgroundStyleType,
    val primaryColorHex: Long,
    val secondaryColorHex: Long,
    val cardColorHex: Long,
    val digitColorHex: Long,
    val accentColorHex: Long,
    val imagePath: String? = null,
    val imageDimAlpha: Float = 0.40f,
    val cardOpacity: Float = 0.90f
)

@Immutable
data class DailyFocusDay(
    val dateKey: String,
    val shortLabel: String,
    val focusMinutes: Int,
    val completedSessions: Int
)

@Immutable
data class CalendarReminder(
    val id: String,
    val title: String,
    val dateKey: String, // yyyy-MM-dd
    val hour: Int = 9,
    val minute: Int = 0,
    val enabled: Boolean = true
)

@Immutable
data class CalendarNote(
    val id: String,
    val text: String,
    val dateKey: String, // yyyy-MM-dd
    val createdAtMs: Long = 0L
)

@Immutable
data class AppearanceSettings(
    val selectedThemeId: String = "wall_crescent_tide",
    val styleType: BackgroundStyleType = BackgroundStyleType.WALLPAPER,
    val customBgColorHex: Long = 0xFF05080D,
    val customBgSecondaryHex: Long = 0xFF0B1A2B,
    val customCardColorHex: Long = 0xFF0B131E,
    val customDigitColorHex: Long = 0xFFEEFAFF,
    val customAccentColorHex: Long = 0xFF3EE0E8,
    val wallpaperId: String? = "wall_crescent_tide",
    val customImagePath: String? = null,
    val imageDimAlpha: Float = DefaultPresets.LOCKED_WALLPAPER_DIM,
    val cardOpacity: Float = DefaultPresets.LOCKED_WALLPAPER_CARD_OPACITY,
    val autoCycleThemes: Boolean = false,
    val clockScale: Float = 1.0f,
    val screenBrightness: Float = -1f,
    val animateBackground: Boolean = true,
    val ambientOrbsEnabled: Boolean = true,
    val showFlipCrease: Boolean = true,
    val visualStyle: ClockVisualStyle = ClockVisualStyle.SPLIT_FLAP,
    val fontStyle: FlipFontStyle = FlipFontStyle.OUTFIT,
    val rotationMode: RotationMode = RotationMode.PORTRAIT,
    val use24HourClock: Boolean = false,
    val showSeconds: Boolean = true,
    val progressStyle: TimerProgressStyle = TimerProgressStyle.BORDER_SHIMMER,
    val progressGyroEnabled: Boolean = true,
    val keepScreenOn: Boolean = true,
    val oledPixelShift: Boolean = true,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val flipSoundEnabled: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val autoStartNextPhase: Boolean = false,
    val alertSoundUri: String? = null,
    val alertSoundTitle: String = "Default System Alarm",
    val ambientSound: AmbientSoundType = AmbientSoundType.NONE,
    val ambientVolume: Float = 0.45f,
    val dailyGoalSessions: Int = 4,
    val dayLeftEnabled: Boolean = true,
    val dayLeftStartHour: Int = 9,
    val dayLeftStartMinute: Int = 0,
    val dayLeftEndHour: Int = 18,
    val dayLeftEndMinute: Int = 0,
    val hasSeenPomodoroIntro: Boolean = false,
    val hasSeenOverlayPrompt: Boolean = false,
    val hasSeenGestureGuide: Boolean = false
) {
    val backgroundPrimary: Color get() = Color(customBgColorHex)
    val backgroundSecondary: Color get() = Color(customBgSecondaryHex)
    val cardColor: Color get() = Color(customCardColorHex)
    val digitColor: Color get() = Color(customDigitColorHex)
    val accentColor: Color get() = Color(customAccentColorHex)

    fun withWallpaperLocked(wp: WallpaperPreset): AppearanceSettings = copy(
        selectedThemeId = wp.id,
        styleType = BackgroundStyleType.WALLPAPER,
        wallpaperId = wp.id,
        customBgColorHex = wp.primaryColorHex,
        customBgSecondaryHex = wp.secondaryColorHex,
        customCardColorHex = wp.cardColorHex,
        customDigitColorHex = wp.digitColorHex,
        customAccentColorHex = wp.accentColorHex,
        imageDimAlpha = DefaultPresets.LOCKED_WALLPAPER_DIM,
        cardOpacity = DefaultPresets.LOCKED_WALLPAPER_CARD_OPACITY
    )
}

fun contrastContentColor(background: Color): Color =
    if (background.luminance() > 0.28f) Color.Black else Color.White

fun readableAccentOnSurface(accent: Color, isLightSurface: Boolean): Color = when {
    isLightSurface && accent.luminance() > 0.48f -> lerp(accent, Color.Black, 0.34f)
    !isLightSurface && accent.luminance() < 0.16f -> lerp(accent, Color.White, 0.35f)
    else -> accent
}

object PresetCatalogLogic {
    val fallbackPomodoroPreset = PomodoroPreset(
        id = "custom_inline",
        name = "Focus 25/5",
        focusMinutes = 25,
        shortBreakMinutes = 5,
        longBreakMinutes = 15,
        cyclesBeforeLongBreak = 4
    )

    val fallbackTimerPreset = TimerPreset(
        id = "custom_inline",
        label = "15m",
        durationSeconds = 15 * 60
    )

    fun buildPomodoroPresets(
        builtIns: List<PomodoroPreset>,
        custom: List<PomodoroPreset>,
        removedBuiltInIds: Set<String>,
        colorOverrides: Map<String, Long>,
        savedOrder: List<String>
    ): List<PomodoroPreset> {
        val visibleBuiltIns = builtIns.filterNot { it.id in removedBuiltInIds }
        val merged = (custom.reversed() + visibleBuiltIns).map { preset ->
            val overrideColor = colorOverrides[preset.id]
            if (overrideColor != null) preset.copy(colorHex = overrideColor) else preset
        }
        return applyOrder(merged, savedOrder) { it.id }
    }

    fun buildTimerPresets(
        builtIns: List<TimerPreset>,
        custom: List<TimerPreset>,
        removedBuiltInIds: Set<String>,
        colorOverrides: Map<String, Long>,
        savedOrder: List<String>
    ): List<TimerPreset> {
        val visibleBuiltIns = builtIns.filterNot { it.id in removedBuiltInIds }
        val merged = (custom.reversed() + visibleBuiltIns).map { preset ->
            val overrideColor = colorOverrides[preset.id]
            if (overrideColor != null) preset.copy(colorHex = overrideColor) else preset
        }
        return applyOrder(merged, savedOrder) { it.id }
    }

    fun resolveInitialPomodoroPreset(
        presets: List<PomodoroPreset>,
        preferredId: String?
    ): PomodoroPreset =
        presets.firstOrNull { it.id == preferredId }
            ?: presets.firstOrNull()
            ?: fallbackPomodoroPreset

    fun resolveInitialTimerPreset(
        presets: List<TimerPreset>,
        preferredId: String?
    ): TimerPreset =
        presets.firstOrNull { it.id == preferredId }
            ?: presets.firstOrNull { it.id == "15m" }
            ?: presets.firstOrNull()
            ?: fallbackTimerPreset

    fun resolvePomodoroAfterDelete(
        remaining: List<PomodoroPreset>,
        currentSelected: PomodoroPreset,
        deletedId: String
    ): PomodoroPreset = when {
        currentSelected.id != deletedId -> currentSelected
        remaining.isNotEmpty() -> remaining.first()
        else -> currentSelected.copy(id = "custom_inline", isCustom = false)
    }

    fun resolveTimerAfterDelete(
        remaining: List<TimerPreset>,
        currentSelected: TimerPreset,
        deletedId: String
    ): TimerPreset = when {
        currentSelected.id != deletedId -> currentSelected
        remaining.isNotEmpty() -> remaining.first()
        else -> currentSelected.copy(id = "custom_inline", isCustom = false)
    }

    fun <T> applyOrder(items: List<T>, savedOrder: List<String>, idOf: (T) -> String): List<T> {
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

object DefaultPresets {
    val presetColorChoices = listOf(
        0xFFFF6B4AL, // Coral
        0xFF38BDF8L, // Sky Blue
        0xFF34D399L, // Emerald
        0xFFFBBF24L, // Amber
        0xFFA78BFAL, // Lavender
        0xFFF472B6L, // Rose
        0xFFFB7185L, // Crimson
        0xFF2DD4BFL  // Teal
    )
    val focusTags = listOf(
        "Deep Work",
        "Coding",
        "Studying",
        "Reading",
        "Design",
        "Writing"
    )

    val pomodoroPresets = listOf(
        PomodoroPreset(
            id = "classic",
            name = "Classic 25/5",
            focusMinutes = 25,
            shortBreakMinutes = 5,
            longBreakMinutes = 15,
            cyclesBeforeLongBreak = 4
        ),
        PomodoroPreset(
            id = "deep_work",
            name = "Deep 50/10",
            focusMinutes = 50,
            shortBreakMinutes = 10,
            longBreakMinutes = 20,
            cyclesBeforeLongBreak = 3
        ),
        PomodoroPreset(
            id = "sprint",
            name = "Sprint 15/3",
            focusMinutes = 15,
            shortBreakMinutes = 3,
            longBreakMinutes = 10,
            cyclesBeforeLongBreak = 4
        ),
        PomodoroPreset(
            id = "ultra",
            name = "Ultra 90/20",
            focusMinutes = 90,
            shortBreakMinutes = 20,
            longBreakMinutes = 30,
            cyclesBeforeLongBreak = 2
        )
    )

    val timerPresets = listOf(
        TimerPreset("1m", "1m", 60),
        TimerPreset("3m", "3m", 3 * 60),
        TimerPreset("5m", "5m", 5 * 60),
        TimerPreset("10m", "10m", 10 * 60),
        TimerPreset("15m", "15m", 15 * 60),
        TimerPreset("25m", "25m", 25 * 60),
        TimerPreset("30m", "30m", 30 * 60),
        TimerPreset("45m", "45m", 45 * 60),
        TimerPreset("60m", "60m", 60 * 60)
    )

    const val LOCKED_WALLPAPER_DIM = 0.30f
    const val LOCKED_WALLPAPER_CARD_OPACITY = 0.40f
    const val DEFAULT_WALLPAPER_ID = "wall_crescent_tide"

    val backgroundThemes = listOf(
        BackgroundThemePreset(
            id = "amoled_flip",
            name = "AMOLED Flip",
            styleType = BackgroundStyleType.SOLID,
            primaryColorHex = 0xFF000000,
            secondaryColorHex = 0xFF0A0A0A,
            cardColorHex = 0xFF141414,
            digitColorHex = 0xFFF5F5F7,
            accentColorHex = 0xFFFF6B4A
        ),
        BackgroundThemePreset(
            id = "slate_desk",
            name = "Matte Slate",
            styleType = BackgroundStyleType.SOLID,
            primaryColorHex = 0xFF11141B,
            secondaryColorHex = 0xFF1A1F2B,
            cardColorHex = 0xFF1E2430,
            digitColorHex = 0xFFEFF3FA,
            accentColorHex = 0xFF56CCF2
        ),
        BackgroundThemePreset(
            id = "warm_espresso",
            name = "Espresso",
            styleType = BackgroundStyleType.GRADIENT,
            primaryColorHex = 0xFF19110E,
            secondaryColorHex = 0xFF332018,
            cardColorHex = 0xFF251914,
            digitColorHex = 0xFFF9EFE6,
            accentColorHex = 0xFFF2994A
        ),
        BackgroundThemePreset(
            id = "aurora_night",
            name = "Aurora Night",
            styleType = BackgroundStyleType.GRADIENT,
            primaryColorHex = 0xFF0B132B,
            secondaryColorHex = 0xFF1C2541,
            cardColorHex = 0xFF162038,
            digitColorHex = 0xFFEAF4FF,
            accentColorHex = 0xFF5CE1E6
        ),
        BackgroundThemePreset(
            id = "sunset_dusk",
            name = "Sunset Dusk",
            styleType = BackgroundStyleType.GRADIENT,
            primaryColorHex = 0xFF240B36,
            secondaryColorHex = 0xFF6B1D4A,
            cardColorHex = 0xFF2E1437,
            digitColorHex = 0xFFFFF3F0,
            accentColorHex = 0xFFFF8A65
        ),
        BackgroundThemePreset(
            id = "forest_moss",
            name = "Forest Calm",
            styleType = BackgroundStyleType.GRADIENT,
            primaryColorHex = 0xFF0C1B15,
            secondaryColorHex = 0xFF1B3B2B,
            cardColorHex = 0xFF142A20,
            digitColorHex = 0xFFEBF7EF,
            accentColorHex = 0xFF6FCF97
        ),
        BackgroundThemePreset(
            id = "nordic_light",
            name = "Paper Light",
            styleType = BackgroundStyleType.SOLID,
            primaryColorHex = 0xFFF2EFE9,
            secondaryColorHex = 0xFFE6E1D8,
            cardColorHex = 0xFFFFFFFF,
            digitColorHex = 0xFF18181B,
            accentColorHex = 0xFFE05A3A
        )
    )

    val minimalistWallpapers = listOf(
        WallpaperPreset(
            id = "wall_stone_lotus",
            name = "Stone Lotus",
            drawableName = "wall_stone_lotus",
            primaryColorHex = 0xFF060C0E,
            secondaryColorHex = 0xFF0E2326,
            cardColorHex = 0xFF0E1A1D,
            digitColorHex = 0xFFECF9F6,
            accentColorHex = 0xFFFF7A70
        ),
        WallpaperPreset(
            id = "wall_breakwater_swell",
            name = "Breakwater",
            drawableName = "wall_breakwater_swell",
            primaryColorHex = 0xFF050C0B,
            secondaryColorHex = 0xFF0D2520,
            cardColorHex = 0xFF0C1A18,
            digitColorHex = 0xFFE9FFF8,
            accentColorHex = 0xFF3CE0A3
        ),
        WallpaperPreset(
            id = "wall_nordic_fjord",
            name = "Nordic Fjord",
            drawableName = "wall_nordic_fjord",
            primaryColorHex = 0xFF070C09,
            secondaryColorHex = 0xFF12231B,
            cardColorHex = 0xFF101B16,
            digitColorHex = 0xFFFBF7EC,
            accentColorHex = 0xFFE3A43B
        ),
        WallpaperPreset(
            id = "wall_amethyst_gorge",
            name = "Amethyst",
            drawableName = "wall_amethyst_gorge",
            primaryColorHex = 0xFF090A12,
            secondaryColorHex = 0xFF15182B,
            cardColorHex = 0xFF131524,
            digitColorHex = 0xFFF5F0FF,
            accentColorHex = 0xFFC56BFF
        ),
        WallpaperPreset(
            id = "wall_slot_canyon",
            name = "Slot Canyon",
            drawableName = "wall_slot_canyon",
            primaryColorHex = 0xFF120B08,
            secondaryColorHex = 0xFF28160E,
            cardColorHex = 0xFF1D120D,
            digitColorHex = 0xFFFFF5EE,
            accentColorHex = 0xFF39D9D2
        ),
        WallpaperPreset(
            id = "wall_mineral_dunes",
            name = "Mineral Dunes",
            drawableName = "wall_mineral_dunes",
            primaryColorHex = 0xFF110C08,
            secondaryColorHex = 0xFF261910,
            cardColorHex = 0xFF1B130E,
            digitColorHex = 0xFFFFF6EC,
            accentColorHex = 0xFFF0984B
        ),
        WallpaperPreset(
            id = "wall_emerald_cliffs",
            name = "Emerald Cliffs",
            drawableName = "wall_emerald_cliffs",
            primaryColorHex = 0xFF060E0C,
            secondaryColorHex = 0xFF0D231E,
            cardColorHex = 0xFF0B1A17,
            digitColorHex = 0xFFECFFF8,
            accentColorHex = 0xFF3BD6A7
        ),
        WallpaperPreset(
            id = "wall_kelp_beams",
            name = "Kelp Grove",
            drawableName = "wall_kelp_beams",
            primaryColorHex = 0xFF050B0C,
            secondaryColorHex = 0xFF0C2022,
            cardColorHex = 0xFF0A1719,
            digitColorHex = 0xFFEBF9FA,
            accentColorHex = 0xFF7AD6D2
        ),
        WallpaperPreset(
            id = "wall_glacial_cavern",
            name = "Glacial Night",
            drawableName = "wall_glacial_cavern",
            primaryColorHex = 0xFF060B15,
            secondaryColorHex = 0xFF0E1E38,
            cardColorHex = 0xFF0C172B,
            digitColorHex = 0xFFECF6FF,
            accentColorHex = 0xFF5EC8FF
        ),
        WallpaperPreset(
            id = "wall_crescent_tide",
            name = "Crescent Tide",
            drawableName = "wall_crescent_tide",
            primaryColorHex = 0xFF05080D,
            secondaryColorHex = 0xFF0B1A2B,
            cardColorHex = 0xFF0B131E,
            digitColorHex = 0xFFEEFAFF,
            accentColorHex = 0xFF3EE0E8
        )
    )

    val defaultWallpaper: WallpaperPreset
        get() = minimalistWallpapers.first { it.id == DEFAULT_WALLPAPER_ID }
}
