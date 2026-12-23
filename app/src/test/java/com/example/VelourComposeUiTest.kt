package com.example

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VelourComposeUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @OptIn(ExperimentalTestApi::class)
    private fun dismissLaunchPromptsIfPresent() {
        composeRule.waitUntil(timeoutMillis = 8_000L) {
            composeRule.onAllNodes(hasTestTag("continue_limited_access_button")).fetchSemanticsNodes().isNotEmpty() ||
                composeRule.onAllNodes(hasTestTag("nav_tab_home")).fetchSemanticsNodes().isNotEmpty()
        }
        if (composeRule.onAllNodesWithTag("continue_limited_access_button").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithTag("continue_limited_access_button").performClick()
            composeRule.waitForIdle()
        }
        if (composeRule.onAllNodesWithText("Not now").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithText("Not now").performClick()
            composeRule.waitForIdle()
        }
    }

    @Test
    fun launchesHome_navigatesDockTabs_andOpensPlaybackCrossfadeSetting() {
        dismissLaunchPromptsIfPresent()

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("nav_tab_home").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("nav_tab_home").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_songs").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_playlists").assertIsDisplayed()

        // Navigate to Songs tab
        composeRule.onNodeWithTag("nav_tab_songs").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("header_settings_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("header_settings_button").assertIsDisplayed()

        // Navigate to Playlists tab and verify M3U8 import entry point
        composeRule.onNodeWithTag("nav_tab_playlists").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("playlists_import_m3u_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("playlists_import_m3u_button").assertIsDisplayed()

        // Open Settings -> Playback and verify Track transitions crossfade setting is displayed
        composeRule.onNodeWithTag("header_settings_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodes(hasText("Settings")).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Playback"))
        composeRule.onNodeWithText("Playback").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodes(hasText("Track transitions")).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Track transitions").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("2s").performScrollTo().performClick()
        composeRule.waitForIdle()
    }
}
