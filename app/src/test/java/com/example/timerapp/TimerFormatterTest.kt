package com.example.timerapp

import com.example.timerapp.model.TimerFormatter
import org.junit.Assert.assertEquals
import org.junit.Test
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
}
