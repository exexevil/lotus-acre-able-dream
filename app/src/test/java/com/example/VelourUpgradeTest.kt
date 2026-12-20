package com.example

import com.example.data.ArtworkTransitionStyle
import com.example.data.GestureSensitivity
import com.example.data.MotionIntensity
import com.example.data.NavId
import com.example.data.Settings
import com.example.data.adjustIndexAfterMove
import com.example.data.computeTargetVolumeStep
import com.example.data.resolveStartupNavId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VelourUpgradeTest {

    @Test
    fun startupTab_defaultsToHomeWhenPresent() {
        val nav = resolveStartupNavId(
            startupTab = NavId.HOME,
            rememberLastTab = false,
            lastOpenedTab = NavId.ALBUMS,
            navItems = listOf(NavId.HOME, NavId.SONGS, NavId.ALBUMS),
        )
        assertEquals(NavId.HOME, nav)
    }

    @Test
    fun startupTab_usesSelectedStartupTabWhenVisible() {
        val nav = resolveStartupNavId(
            startupTab = NavId.SONGS,
            rememberLastTab = false,
            lastOpenedTab = NavId.PLAYLISTS,
            navItems = listOf(NavId.HOME, NavId.SONGS, NavId.PLAYLISTS),
        )
        assertEquals(NavId.SONGS, nav)
    }

    @Test
    fun startupTab_remembersLastTabWhenEnabled() {
        val nav = resolveStartupNavId(
            startupTab = NavId.HOME,
            rememberLastTab = true,
            lastOpenedTab = NavId.PLAYLISTS,
            navItems = listOf(NavId.HOME, NavId.SONGS, NavId.PLAYLISTS),
        )
        assertEquals(NavId.PLAYLISTS, nav)
    }

    @Test
    fun startupTab_fallsBackToHomeWhenHidden() {
        val nav = resolveStartupNavId(
            startupTab = NavId.FAVORITES,
            rememberLastTab = false,
            lastOpenedTab = null,
            navItems = listOf(NavId.HOME, NavId.SONGS, NavId.ALBUMS),
        )
        assertEquals(NavId.HOME, nav)
    }

    @Test
    fun startupTab_fallsBackToFirstVisibleWhenHomeAlsoHidden() {
        val nav = resolveStartupNavId(
            startupTab = NavId.FAVORITES,
            rememberLastTab = true,
            lastOpenedTab = NavId.ARTISTS,
            navItems = listOf(NavId.SONGS, NavId.ALBUMS),
        )
        assertEquals(NavId.SONGS, nav)
    }

    @Test
    fun adjustIndexAfterMove_tracksCurrentItemMovedDirectly() {
        assertEquals(4, adjustIndexAfterMove(currentIndex = 1, from = 1, to = 4, size = 6))
        assertEquals(0, adjustIndexAfterMove(currentIndex = 3, from = 3, to = 0, size = 6))
    }

    @Test
    fun adjustIndexAfterMove_shiftsCurrentWhenNeighborCrosses() {
        // Item moved from before current to after current -> current shifts left by 1
        assertEquals(1, adjustIndexAfterMove(currentIndex = 2, from = 0, to = 4, size = 6))
        // Item moved from after current to before current -> current shifts right by 1
        assertEquals(3, adjustIndexAfterMove(currentIndex = 2, from = 5, to = 1, size = 6))
        // Moving solely before or solely after current leaves current unchanged
        assertEquals(3, adjustIndexAfterMove(currentIndex = 3, from = 0, to = 1, size = 6))
        assertEquals(1, adjustIndexAfterMove(currentIndex = 1, from = 4, to = 5, size = 6))
    }

    @Test
    fun adjustIndexAfterMove_clampsOutOfRangeSafely() {
        assertEquals(0, adjustIndexAfterMove(currentIndex = 0, from = -1, to = 2, size = 3))
        assertEquals(0, adjustIndexAfterMove(currentIndex = 5, from = 0, to = 1, size = 0))
    }

    @Test
    fun volumeStep_mapsAndClampsCorrectly() {
        assertEquals(15, computeTargetVolumeStep(startVolume = 10, cumulativeDeltaFraction = 0.8f, minVolume = 0, maxVolume = 15))
        assertEquals(0, computeTargetVolumeStep(startVolume = 3, cumulativeDeltaFraction = -0.9f, minVolume = 0, maxVolume = 15))
        assertEquals(8, computeTargetVolumeStep(startVolume = 5, cumulativeDeltaFraction = 0.2f, minVolume = 0, maxVolume = 15))
        assertEquals(5, computeTargetVolumeStep(startVolume = 5, cumulativeDeltaFraction = 0.4f, minVolume = 5, maxVolume = 5))
    }

    @Test
    fun settingsDefaults_preserveExpectedBehavior() {
        val d = Settings()
        assertEquals(NavId.HOME, d.startupTab)
        assertFalse(d.rememberLastTab)
        assertTrue(d.playerVolumeGesture)
        assertTrue(d.playerSwipeTrack)
        assertTrue(d.playerSwipeDownDismiss)
        assertTrue(d.playerMotionEnabled)
        assertTrue(d.miniSwipeTrack)
        assertTrue(d.miniSwipeUpExpand)
        assertFalse(d.miniDoubleTapPlayPause) // Instant single-tap open by default
        assertEquals(GestureSensitivity.NORMAL, GestureSensitivity.fromKey("unknown"))
        assertEquals(MotionIntensity.SUBTLE, MotionIntensity.fromKey("unknown"))
        assertEquals(ArtworkTransitionStyle.CROSSFADE, ArtworkTransitionStyle.fromKey("unknown"))
    }
}
