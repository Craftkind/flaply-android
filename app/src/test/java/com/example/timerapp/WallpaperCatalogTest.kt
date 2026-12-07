package com.example.timerapp

import com.example.timerapp.model.DefaultPresets
import com.example.timerapp.ui.wallpaperDrawableId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperCatalogTest {

    @Test
    fun minimalistWallpapers_haveUniqueIdsAndDistinctNonZeroDrawables() {
        val wallpapers = DefaultPresets.minimalistWallpapers
        assertEquals(15, wallpapers.size)
        assertEquals(wallpapers.size, wallpapers.map { it.id }.toSet().size)
        assertEquals(wallpapers.size, wallpapers.map { it.drawableName }.toSet().size)

        val resolvedIds = wallpapers.map { wallpaperDrawableId(it.drawableName) }
        assertTrue(resolvedIds.all { it != 0 })
        assertEquals(wallpapers.size, resolvedIds.toSet().size)
    }
}
