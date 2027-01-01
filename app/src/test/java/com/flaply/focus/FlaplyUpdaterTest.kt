package com.flaply.focus

import com.flaply.focus.update.FlaplyUpdateManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlaplyUpdaterTest {
    @Test
    fun detectsNewerSemverVersions() {
        assertTrue(FlaplyUpdateManager.isNewerVersion("v1.3.4", "1.3.3"))
        assertTrue(FlaplyUpdateManager.isNewerVersion("1.4", "1.3.9"))
        assertTrue(FlaplyUpdateManager.isNewerVersion("V2.0.0", "1.9.9"))
        assertTrue(FlaplyUpdateManager.isNewerVersion("1.3.4-beta", "1.3.3"))
    }

    @Test
    fun rejectsSameOrOlderVersions() {
        assertFalse(FlaplyUpdateManager.isNewerVersion("v1.3.3", "1.3.3"))
        assertFalse(FlaplyUpdateManager.isNewerVersion("1.3.2", "1.3.3"))
        assertFalse(FlaplyUpdateManager.isNewerVersion("1.3", "1.3.0"))
        assertFalse(FlaplyUpdateManager.isNewerVersion("0.9.9", "1.0.0"))
    }
}
