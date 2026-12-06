package com.example.timerapp

import androidx.compose.ui.graphics.Color
import com.example.timerapp.model.DefaultPresets
import com.example.timerapp.model.PomodoroPreset
import com.example.timerapp.model.PresetCatalogLogic
import com.example.timerapp.model.TimerPreset
import com.example.timerapp.model.contrastContentColor
import com.example.timerapp.model.readableAccentOnSurface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetCatalogTest {

    @Test
    fun buildPresets_appliesColorOverridesToBuiltInAndCustomPresets() {
        val customTimer = TimerPreset(
            id = "custom_t1",
            label = "Tea",
            durationSeconds = 240,
            isCustom = true,
            colorHex = 0xFF34D399L
        )
        val builtInOverride = 0xFF38BDF8L
        val timerList = PresetCatalogLogic.buildTimerPresets(
            builtIns = DefaultPresets.timerPresets,
            custom = listOf(customTimer),
            removedBuiltInIds = emptySet(),
            colorOverrides = mapOf("5m" to builtInOverride),
            savedOrder = emptyList()
        )
        assertEquals(0xFF34D399L, timerList.first { it.id == "custom_t1" }.colorHex)
        assertEquals(builtInOverride, timerList.first { it.id == "5m" }.colorHex)
        assertNull(timerList.first { it.id == "10m" }.colorHex)

        val customPomo = PomodoroPreset(
            id = "custom_p1",
            name = "Thesis",
            focusMinutes = 40,
            shortBreakMinutes = 10,
            longBreakMinutes = 20,
            isCustom = true,
            colorHex = 0xFFA78BFAL
        )
        val pomoList = PresetCatalogLogic.buildPomodoroPresets(
            builtIns = DefaultPresets.pomodoroPresets,
            custom = listOf(customPomo),
            removedBuiltInIds = emptySet(),
            colorOverrides = mapOf("classic" to 0xFFFBBF24L),
            savedOrder = emptyList()
        )
        assertEquals(0xFFA78BFAL, pomoList.first { it.id == "custom_p1" }.colorHex)
        assertEquals(0xFFFBBF24L, pomoList.first { it.id == "classic" }.colorHex)
    }

    @Test
    fun buildPresets_excludesRemovedBuiltInsAndRestoresThemWhenCleared() {
        val removed = setOf("1m", "3m", "60m")
        val afterDelete = PresetCatalogLogic.buildTimerPresets(
            builtIns = DefaultPresets.timerPresets,
            custom = emptyList(),
            removedBuiltInIds = removed,
            colorOverrides = mapOf("5m" to 0xFFF472B6L),
            savedOrder = emptyList()
        )
        assertEquals(DefaultPresets.timerPresets.size - 3, afterDelete.size)
        assertTrue(afterDelete.none { it.id in removed })

        val afterRestore = PresetCatalogLogic.buildTimerPresets(
            builtIns = DefaultPresets.timerPresets,
            custom = emptyList(),
            removedBuiltInIds = emptySet(),
            colorOverrides = mapOf("5m" to 0xFFF472B6L),
            savedOrder = emptyList()
        )
        assertEquals(DefaultPresets.timerPresets.size, afterRestore.size)
        assertEquals(0xFFF472B6L, afterRestore.first { it.id == "5m" }.colorHex)
    }

    @Test
    fun deletingSelectedOrAllPresets_resolvesSafeFallbacksWithoutCrashing() {
        val allBuiltInPomoIds = DefaultPresets.pomodoroPresets.map { it.id }.toSet()
        val emptyPomo = PresetCatalogLogic.buildPomodoroPresets(
            builtIns = DefaultPresets.pomodoroPresets,
            custom = emptyList(),
            removedBuiltInIds = allBuiltInPomoIds,
            colorOverrides = emptyMap(),
            savedOrder = emptyList()
        )
        assertTrue(emptyPomo.isEmpty())

        val initialPomo = PresetCatalogLogic.resolveInitialPomodoroPreset(emptyPomo, "classic")
        assertEquals("custom_inline", initialPomo.id)

        val selectedPomo = DefaultPresets.pomodoroPresets.first()
        val afterDeleteSelected = PresetCatalogLogic.resolvePomodoroAfterDelete(
            remaining = DefaultPresets.pomodoroPresets.drop(1),
            currentSelected = selectedPomo,
            deletedId = selectedPomo.id
        )
        assertEquals(DefaultPresets.pomodoroPresets[1].id, afterDeleteSelected.id)

        val afterDeleteLast = PresetCatalogLogic.resolvePomodoroAfterDelete(
            remaining = emptyList(),
            currentSelected = selectedPomo,
            deletedId = selectedPomo.id
        )
        assertEquals("custom_inline", afterDeleteLast.id)
        assertEquals(selectedPomo.focusMinutes, afterDeleteLast.focusMinutes)

        val emptyTimers = PresetCatalogLogic.buildTimerPresets(
            builtIns = DefaultPresets.timerPresets,
            custom = emptyList(),
            removedBuiltInIds = DefaultPresets.timerPresets.map { it.id }.toSet(),
            colorOverrides = emptyMap(),
            savedOrder = emptyList()
        )
        assertTrue(emptyTimers.isEmpty())
        val initialTimer = PresetCatalogLogic.resolveInitialTimerPreset(emptyTimers, "15m")
        assertEquals("custom_inline", initialTimer.id)
        val afterDeleteLastTimer = PresetCatalogLogic.resolveTimerAfterDelete(
            remaining = emptyList(),
            currentSelected = DefaultPresets.timerPresets[2],
            deletedId = DefaultPresets.timerPresets[2].id
        )
        assertEquals("custom_inline", afterDeleteLastTimer.id)
        assertEquals(DefaultPresets.timerPresets[2].durationSeconds, afterDeleteLastTimer.durationSeconds)
    }

    @Test
    fun contrastHelpers_pickReadableColorsOnLightAndDarkBackgrounds() {
        assertEquals(Color.White, contrastContentColor(Color(0xFF111827)))
        assertEquals(Color.Black, contrastContentColor(Color(0xFFFBBF24)))
        val darkenedOnLight = readableAccentOnSurface(Color(0xFFFBBF24), isLightSurface = true)
        assertTrue(darkenedOnLight != Color(0xFFFBBF24))
    }
}
