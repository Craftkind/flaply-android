package com.flaply.focus

import com.flaply.focus.alarm.AlarmScheduler
import com.flaply.focus.model.AlarmEntry
import com.flaply.focus.model.AlarmRepeatPreset
import com.flaply.focus.model.Hour12
import com.flaply.focus.model.hour12To24
import com.flaply.focus.model.hour24To12
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class AlarmScheduleLogicTest {

    // --- 12-hour clock with AM/PM ---

    @Test
    fun hour24To12_mapsMidnightNoonAndEvening() {
        assertEquals(Hour12(12, false), hour24To12(0))
        assertEquals(Hour12(1, false), hour24To12(1))
        assertEquals(Hour12(11, false), hour24To12(11))
        assertEquals(Hour12(12, true), hour24To12(12))
        assertEquals(Hour12(1, true), hour24To12(13))
        assertEquals(Hour12(11, true), hour24To12(23))
    }

    @Test
    fun hour12To24_treats12AmAsMidnightAnd12PmAsNoon() {
        assertEquals(0, hour12To24(12, isPm = false))
        assertEquals(12, hour12To24(12, isPm = true))
        assertEquals(1, hour12To24(1, isPm = false))
        assertEquals(13, hour12To24(1, isPm = true))
        assertEquals(7, hour12To24(7, isPm = false))
        assertEquals(19, hour12To24(7, isPm = true))
        assertEquals(23, hour12To24(11, isPm = true))
    }

    @Test
    fun hourConversion_roundTripsEveryHourOfDay() {
        for (hour in 0..23) {
            val twelve = hour24To12(hour)
            assertTrue("12h hour must be 1..12 (got ${twelve.hour})", twelve.hour in 1..12)
            assertEquals(hour, hour12To24(twelve.hour, twelve.isPm))
        }
    }

    @Test
    fun formattedTime_twelveHourShowsAmPmSuffix() {
        assertEquals("12:05" to "AM", AlarmEntry(id = "a", hour = 0, minute = 5).formattedTime(false))
        assertEquals("07:00" to "AM", AlarmEntry(id = "b", hour = 7, minute = 0).formattedTime(false))
        assertEquals("12:30" to "PM", AlarmEntry(id = "c", hour = 12, minute = 30).formattedTime(false))
        assertEquals("07:45" to "PM", AlarmEntry(id = "d", hour = 19, minute = 45).formattedTime(false))
    }

    @Test
    fun formattedTime_twentyFourHourKeepsDayClock() {
        assertEquals("00:05" to "24H", AlarmEntry(id = "a", hour = 0, minute = 5).formattedTime(true))
        assertEquals("19:45" to "24H", AlarmEntry(id = "b", hour = 19, minute = 45).formattedTime(true))
    }

    // --- Repeat presets, including Only once ---

    @Test
    fun onlyOncePreset_hasNoRepeatDaysAndSummarisesAsOnlyOnce() {
        assertEquals("Only once", AlarmRepeatPreset.ONCE.label)
        assertTrue(AlarmRepeatPreset.ONCE.days.isEmpty())
        val alarm = AlarmEntry(id = "once", hour = 6, minute = 30)
        assertEquals(AlarmRepeatPreset.ONCE, AlarmRepeatPreset.forDays(alarm.repeatDays))
        assertEquals("Only once", alarm.repeatSummary())
    }

    @Test
    fun presetDays_matchTheirRepeatPatterns() {
        assertEquals(AlarmEntry.ALL_DAYS, AlarmRepeatPreset.EVERY_DAY.days)
        assertEquals(7, AlarmRepeatPreset.EVERY_DAY.days.size)
        assertEquals(
            setOf(
                Calendar.MONDAY,
                Calendar.TUESDAY,
                Calendar.WEDNESDAY,
                Calendar.THURSDAY,
                Calendar.FRIDAY
            ),
            AlarmRepeatPreset.WEEKDAYS.days
        )
        assertEquals(
            setOf(Calendar.SATURDAY, Calendar.SUNDAY),
            AlarmRepeatPreset.WEEKENDS.days
        )
    }

    @Test
    fun forDays_resolvesEachStandardPreset() {
        assertEquals(AlarmRepeatPreset.ONCE, AlarmRepeatPreset.forDays(emptySet()))
        assertEquals(AlarmRepeatPreset.EVERY_DAY, AlarmRepeatPreset.forDays(AlarmRepeatPreset.EVERY_DAY.days))
        assertEquals(AlarmRepeatPreset.WEEKDAYS, AlarmRepeatPreset.forDays(AlarmRepeatPreset.WEEKDAYS.days))
        assertEquals(AlarmRepeatPreset.WEEKENDS, AlarmRepeatPreset.forDays(AlarmRepeatPreset.WEEKENDS.days))
    }

    @Test
    fun forDays_treatsOtherCombinationsAsCustomAndSummarisesDays() {
        val mondayWednesday = setOf(Calendar.MONDAY, Calendar.WEDNESDAY)
        assertEquals(AlarmRepeatPreset.CUSTOM, AlarmRepeatPreset.forDays(mondayWednesday))
        val alarm = AlarmEntry(id = "custom", hour = 8, minute = 0, repeatDays = mondayWednesday)
        assertEquals("Mon Wed", alarm.repeatSummary())
    }

    @Test
    fun repeatSummary_matchesPresetLabels() {
        val base = AlarmEntry(id = "r", hour = 8, minute = 0)
        assertEquals("Every day", base.copy(repeatDays = AlarmRepeatPreset.EVERY_DAY.days).repeatSummary())
        assertEquals("Weekdays", base.copy(repeatDays = AlarmRepeatPreset.WEEKDAYS.days).repeatSummary())
        assertEquals("Weekends", base.copy(repeatDays = AlarmRepeatPreset.WEEKENDS.days).repeatSummary())
    }

    @Test
    fun selectablePresets_areTheFourPresetsInOrder() {
        assertEquals(
            listOf(
                AlarmRepeatPreset.ONCE,
                AlarmRepeatPreset.EVERY_DAY,
                AlarmRepeatPreset.WEEKDAYS,
                AlarmRepeatPreset.WEEKENDS
            ),
            AlarmRepeatPreset.selectable
        )
        assertFalse(AlarmRepeatPreset.selectable.contains(AlarmRepeatPreset.CUSTOM))
    }

    // --- One-time alarm scheduling ---

    @Test
    fun onlyOnceAlarm_laterToday_ringsToday() {
        val base = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 5, 6, 59, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val alarm = AlarmEntry(id = "once", hour = 7, minute = 0)
        val result = Calendar.getInstance().apply {
            timeInMillis = AlarmScheduler.computeNextTriggerMillis(alarm, base.timeInMillis)
        }
        assertEquals(5, result.get(Calendar.DAY_OF_MONTH))
        assertEquals(7, result.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, result.get(Calendar.MINUTE))
        assertEquals(0, result.get(Calendar.SECOND))
    }

    @Test
    fun onlyOnceAlarm_atExactTime_waitsUntilNextDay() {
        val base = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 5, 7, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val alarm = AlarmEntry(id = "once", hour = 7, minute = 0)
        val result = Calendar.getInstance().apply {
            timeInMillis = AlarmScheduler.computeNextTriggerMillis(alarm, base.timeInMillis)
        }
        assertEquals(6, result.get(Calendar.DAY_OF_MONTH))
        assertEquals(7, result.get(Calendar.HOUR_OF_DAY))
    }

    @Test
    fun onlyOnceAlarm_ignoresWeekdaysFromOldSelection() {
        // Saturday 10:30; a once alarm at 09:00 must fire on Sunday, not wait for Monday.
        val base = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 5, 10, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val alarm = AlarmEntry(
            id = "once-cleared",
            hour = 9,
            minute = 0,
            repeatDays = AlarmRepeatPreset.ONCE.days
        )
        val result = Calendar.getInstance().apply {
            timeInMillis = AlarmScheduler.computeNextTriggerMillis(alarm, base.timeInMillis)
        }
        assertEquals(Calendar.SUNDAY, result.get(Calendar.DAY_OF_WEEK))
        assertEquals(6, result.get(Calendar.DAY_OF_MONTH))
        assertEquals(9, result.get(Calendar.HOUR_OF_DAY))
    }
}
