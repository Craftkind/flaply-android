package com.flaply.focus

import com.flaply.focus.model.SolarTimes
import com.flaply.focus.model.WorldCity
import com.flaply.focus.model.WorldCityCatalog
import com.flaply.focus.model.WorldClockSolarHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class WorldClockHelperTest {

    @Test
    fun cityCatalog_includesKsaAliasesAndCustomCities() {
        val ksa = WorldCityCatalog.filterCities("KSA")
        assertTrue("Expected KSA cities including Riyadh/Jeddah/Makkah", ksa.size >= 5)
        assertTrue(ksa.any { it.id == "ruh" })
        assertTrue(ksa.any { it.id == "jed" })
        assertTrue(ksa.any { it.id == "mak" })

        val byCode = WorldCityCatalog.filterCities("TYO")
        assertTrue(byCode.any { it.id == "tyo" })

        val custom = WorldCity("custom_1", "ABH", "Abha", "Saudi Arabia", "Asia/Riyadh", 18.2164f, 42.5053f, isCustom = true)
        val merged = WorldCityCatalog.filterCities("abha", listOf(custom))
        assertEquals(1, merged.size)
        assertEquals("custom_1", merged.first().id)

        val local = WorldCityCatalog.resolveLocalCity("", "Asia/Kolkata")
        assertEquals("bom", local.id)

        val remoteDefault = WorldCityCatalog.resolveRemoteCity("", local)
        assertEquals("ruh", remoteDefault.id)

        val localRiyadh = WorldCityCatalog.resolveLocalCity("ruh", "Asia/Riyadh")
        val remoteWhenRiyadh = WorldCityCatalog.resolveRemoteCity("", localRiyadh)
        assertEquals("lhr", remoteWhenRiyadh.id)
    }

    @Test
    fun solarFallback_matchesMumbaiDecemberReasonably() {
        val solar = WorldClockSolarHelper.computeJvmFallback(
            year = 2026,
            monthOneBased = 12,
            day = 27,
            latDeg = 19.0760f,
            lonDeg = 72.8777f,
            tzOffsetMinutes = 330
        )
        assertEquals(SolarTimes.STATUS_NORMAL, solar.status)
        assertTrue("Sunrise out of range: ${solar.sunriseMin}", solar.sunriseMin in 400..460)
        assertTrue("Sunset out of range: ${solar.sunsetMin}", solar.sunsetMin in 1050..1120)
        assertTrue(solar.isDaylightAt(12 * 60))
        assertFalse(solar.isDaylightAt(2 * 60))
        assertNotNull(solar.sunFractionAt(12 * 60))
        assertNull(solar.sunFractionAt(2 * 60))
    }

    @Test
    fun offsetAndDayShiftFormatting() {
        assertEquals("SAME TIME", WorldClockSolarHelper.formatOffsetDiff(0))
        assertEquals("+3H 30M", WorldClockSolarHelper.formatOffsetDiff(210))
        assertEquals("−10H 30M", WorldClockSolarHelper.formatOffsetDiff(-630))
        assertEquals("+5H", WorldClockSolarHelper.formatOffsetDiff(300))
        assertEquals("07:05", WorldClockSolarHelper.formatMinutesOfDay(425, use24Hour = true))
        assertEquals("7:05a", WorldClockSolarHelper.formatMinutesOfDay(425, use24Hour = false))
        assertEquals("6:05p", WorldClockSolarHelper.formatMinutesOfDay(18 * 60 + 5, use24Hour = false))

        val c1 = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { set(2026, Calendar.DECEMBER, 27, 23, 0) }
        val c2 = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { set(2026, Calendar.DECEMBER, 28, 1, 0) }
        assertEquals("TOMORROW", WorldClockSolarHelper.formatDayShift(c1, c2))
        assertEquals("YESTERDAY", WorldClockSolarHelper.formatDayShift(c2, c1))
        assertEquals("TODAY", WorldClockSolarHelper.formatDayShift(c1, c1))
    }
}
