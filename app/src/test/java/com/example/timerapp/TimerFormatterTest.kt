package com.example.timerapp

import com.example.timerapp.alarm.AlarmScheduler
import com.example.timerapp.model.AlarmEntry
import com.example.timerapp.model.TimerFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class TimerFormatterTest {

    @Test
    fun splitCountdown_underOneHour_showsMinutesAndSeconds() {
        val (left, right, extra) = TimerFormatter.splitCountdown(25 * 60L + 7L)
        assertEquals("25", left)
        assertEquals("07", right)
        assertEquals("", extra)
    }

    @Test
    fun splitCountdown_overOneHour_showsHoursMinutesAndExtraSeconds() {
        val (left, right, extra) = TimerFormatter.splitCountdown(3665L)
        assertEquals("01", left)
        assertEquals("01", right)
        assertEquals("05", extra)
    }

    @Test
    fun formatDurationReadable_formatsCleanly() {
        assertEquals("25m", TimerFormatter.formatDurationReadable(25 * 60))
        assertEquals("1h 5m 30s", TimerFormatter.formatDurationReadable(3600 + 300 + 30))
        assertEquals("0s", TimerFormatter.formatDurationReadable(0))
    }

    @Test
    fun formatClockDisplay_12hAnd24h() {
        val sampleEpoch = 1_700_000_000_000L
        val display24 = TimerFormatter.formatClockDisplay(
            epochMillis = sampleEpoch,
            use24Hour = true,
            showSeconds = true,
            locale = Locale.US
        )
        assertEquals("24H", display24.bottomLeftText)
        assertEquals(2, display24.leftDigits.length)
        assertEquals(2, display24.rightDigits.length)
        assertEquals(2, display24.bottomRightText.length)
    }

    @Test
    fun computeNextTriggerMillis_rollsToTomorrowIfPast() {
        val base = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 5, 10, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val alarm = AlarmEntry(id = "a1", hour = 9, minute = 0)
        val next = AlarmScheduler.computeNextTriggerMillis(alarm, base.timeInMillis)
        val resultCal = Calendar.getInstance().apply { timeInMillis = next }
        assertTrue(next > base.timeInMillis)
        assertEquals(6, resultCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(9, resultCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, resultCal.get(Calendar.MINUTE))
    }

    @Test
    fun computeNextTriggerMillis_respectsRepeatDays() {
        // 2026-12-05 is Saturday
        val base = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 5, 10, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val alarm = AlarmEntry(
            id = "a2",
            hour = 7,
            minute = 15,
            repeatDays = setOf(Calendar.MONDAY)
        )
        val next = AlarmScheduler.computeNextTriggerMillis(alarm, base.timeInMillis)
        val resultCal = Calendar.getInstance().apply { timeInMillis = next }
        assertEquals(Calendar.MONDAY, resultCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(7, resultCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(15, resultCal.get(Calendar.MINUTE))
    }

    @Test
    fun splitStopwatch_underAndOverOneHour_formatsCorrectly() {
        val (m, s, c) = TimerFormatter.splitStopwatch(65_430L)
        assertEquals("01", m)
        assertEquals("05", s)
        assertEquals(".43", c)

        val (h, m2, s2) = TimerFormatter.splitStopwatch(3_665_120L)
        assertEquals("01", h)
        assertEquals("01", m2)
        assertEquals(":05", s2)
    }

    @Test
    fun formatStopwatchCompact_formatsCleanly() {
        assertEquals("00:12.45", TimerFormatter.formatStopwatchCompact(12_450L))
        assertEquals("1:01:05", TimerFormatter.formatStopwatchCompact(3_665_000L))
    }
}
