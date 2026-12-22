/*
 * Copyright (C) 2026 minjaalfred
 *
 * This file is part of D-Player.
 *
 * D-Player is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * D-Player is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with D-Player.  If not, see <https://www.gnu.org/licenses/>.
 */
package com.dplayer.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dplayer.ui.settings.SettingsScreen
import com.dplayer.ui.theme.DPlayerTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * UI tests for the Settings screen.
 * Test names avoid spaces: Android's dex compiler rejects spaces in method names.
 */
@RunWith(AndroidJUnit4::class)
class SettingsUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun settingsScreenShowsAudioSection() {
        composeTestRule.setContent {
            DPlayerTheme {
                SettingsScreen()
            }
        }

        composeTestRule.onNodeWithText("Audio").assertExists()
    }

    @Test
    fun settingsScreenShowsPlaybackSection() {
        composeTestRule.setContent {
            DPlayerTheme {
                SettingsScreen()
            }
        }

        composeTestRule.onNodeWithText("Playback").assertExists()
    }

    @Test
    fun settingsScreenShowsLibrarySection() {
        composeTestRule.setContent {
            DPlayerTheme {
                SettingsScreen()
            }
        }

        composeTestRule.onNodeWithText("Library").assertExists()
    }

    @Test
    fun crossfadeSettingIsShown() {
        composeTestRule.setContent {
            DPlayerTheme {
                SettingsScreen()
            }
        }

        composeTestRule.onNodeWithText("Crossfade").assertExists()
    }

    @Test
    fun shuffleSettingIsShown() {
        composeTestRule.setContent {
            DPlayerTheme {
                SettingsScreen()
            }
        }

        composeTestRule.onNodeWithText("Shuffle").assertExists()
    }
}
