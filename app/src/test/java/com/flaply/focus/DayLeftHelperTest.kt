package com.flaply.focus

import com.flaply.focus.ui.DayLeftHelper
import com.flaply.focus.ui.DayLeftSnapshot
import org.junit.Assert.assertEquals
import org.junit.Test

class DayLeftHelperTest {

    @Test
    fun normalWindow_beforeActiveAndDone() {
        val before = DayLeftHelper.computeJvmFallback(
            nowSec = 7 * 3600L,
            startSec = 9 * 3600L,
            endSec = 18 * 3600L
        )
        assertEquals(DayLeftSnapshot.STATUS_BEFORE, before.status)
        assertEquals(2 * 3600L, before.remainingSeconds)
        assertEquals(0f, before.progress, 0.001f)

        val mid = DayLeftHelper.computeJvmFallback(
            nowSec = 13 * 3600L + 30 * 60L,
            startSec = 9 * 3600L,
            endSec = 18 * 3600L
        )
        assertEquals(DayLeftSnapshot.STATUS_ACTIVE, mid.status)
        assertEquals(4 * 3600L + 30 * 60L, mid.remainingSeconds)
        assertEquals(0.5f, mid.progress, 0.001f)
        assertEquals("DAY LEFT · 04H 30M", DayLeftHelper.formatClockPillText(mid))

        val done = DayLeftHelper.computeJvmFallback(
            nowSec = 20 * 3600L,
            startSec = 9 * 3600L,
            endSec = 18 * 3600L
        )
        assertEquals(DayLeftSnapshot.STATUS_DONE, done.status)
        assertEquals(0L, done.remainingSeconds)
        assertEquals(1f, done.progress, 0.001f)
        assertEquals("DAY COMPLETE", DayLeftHelper.formatClockPillText(done))
    }

    @Test
    fun overnightWindow_andFormattingCeil() {
        val night = DayLeftHelper.computeJvmFallback(
            nowSec = 2 * 3600L,
            startSec = 22 * 3600L,
            endSec = 6 * 3600L
        )
        assertEquals(DayLeftSnapshot.STATUS_ACTIVE, night.status)
        assertEquals(4 * 3600L, night.remainingSeconds)
        assertEquals(0.5f, night.progress, 0.001f)
        assertEquals("00H 01M", DayLeftHelper.formatDurationHm(1L))
        assertEquals("00H 00M", DayLeftHelper.formatDurationHm(0L))
    }
}
