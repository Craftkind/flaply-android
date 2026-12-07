package com.example.timerapp

import com.example.timerapp.model.AppearanceSettings
import com.example.timerapp.model.BackgroundStyleType
import com.example.timerapp.model.DefaultPresets
import com.example.timerapp.ui.wallpaperDrawableId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperCatalogTest {

    @Test
    fun minimalistWallpapers_haveUniqueIdsAndDistinctNonZeroDrawables() {
        val wallpapers = DefaultPresets.minimalistWallpapers
        assertEquals(10, wallpapers.size)
        assertEquals(wallpapers.size, wallpapers.map { it.id }.toSet().size)
        assertEquals(wallpapers.size, wallpapers.map { it.drawableName }.toSet().size)

        val resolvedIds = wallpapers.map { wallpaperDrawableId(it.drawableName) }
        assertTrue(resolvedIds.all { it != 0 })
        assertEquals(wallpapers.size, resolvedIds.toSet().size)
    }

    @Test
    fun gradientThemes_areRestoredAndAnimated() {
        val gradients = DefaultPresets.backgroundThemes.filter {
            it.styleType == BackgroundStyleType.GRADIENT
        }
        assertEquals(4, gradients.size)
        assertEquals(gradients.size, gradients.map { it.id }.toSet().size)
        assertTrue(AppearanceSettings().animateBackground)
    }

    @Test
    fun defaultAppearance_opensCrescentTideWithLockedDimAndOpacity() {
        assertEquals(7, DefaultPresets.backgroundThemes.size)
        val defaults = AppearanceSettings()
        assertEquals(DefaultPresets.DEFAULT_WALLPAPER_ID, defaults.selectedThemeId)
        assertEquals(DefaultPresets.DEFAULT_WALLPAPER_ID, defaults.wallpaperId)
        assertEquals(BackgroundStyleType.WALLPAPER, defaults.styleType)
        assertEquals(0.30f, defaults.imageDimAlpha, 0.0001f)
        assertEquals(0.40f, defaults.cardOpacity, 0.0001f)

        val switched = defaults.withWallpaperLocked(DefaultPresets.minimalistWallpapers.first())
        assertEquals(0.30f, switched.imageDimAlpha, 0.0001f)
        assertEquals(0.40f, switched.cardOpacity, 0.0001f)
    }
}
