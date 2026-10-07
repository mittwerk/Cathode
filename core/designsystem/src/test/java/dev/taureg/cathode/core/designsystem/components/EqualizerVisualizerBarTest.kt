/*
 * Copyright (c) 2026 mittwerk
 *
 * This program is free software: you can redistribute it and/or modify it under
 * the terms of the GNU General Public License as published by the Free Software Foundation,
 * either version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY;
 * without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program.
 * If not, see <https://www.gnu.org/licenses/>.
 */

package dev.taureg.cathode.core.designsystem.components

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import dev.taureg.cathode.core.designsystem.theme.CathodeTheme
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class EqualizerVisualizerBarTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `equalizerVisualizerBar displays when playing`() {
        composeTestRule.setContent {
            CathodeTheme(darkTheme = true, dynamicColor = false) {
                EqualizerVisualizerBar(
                    isPlaying = true,
                )
            }
        }

        composeTestRule.onNodeWithTag("equalizer_visualizer_bar").assertIsDisplayed()
    }

    @Test
    fun `equalizerVisualizerBar displays when paused`() {
        composeTestRule.setContent {
            CathodeTheme(darkTheme = true, dynamicColor = false) {
                EqualizerVisualizerBar(
                    isPlaying = false,
                )
            }
        }

        composeTestRule.onNodeWithTag("equalizer_visualizer_bar").assertIsDisplayed()
    }

    @Test
    fun `equalizerVisualizerBar renders with custom barCount without error`() {
        composeTestRule.setContent {
            CathodeTheme(darkTheme = false, dynamicColor = false) {
                EqualizerVisualizerBar(
                    isPlaying = true,
                    barCount = 16,
                )
            }
        }

        composeTestRule.onNodeWithTag("equalizer_visualizer_bar").assertIsDisplayed()
    }

    @Test
    fun `equalizerVisualizerBar triggers onClick when clicked`() {
        var clicked = false
        composeTestRule.setContent {
            CathodeTheme(darkTheme = true, dynamicColor = false) {
                EqualizerVisualizerBar(
                    isPlaying = true,
                    onClick = { clicked = true },
                )
            }
        }

        composeTestRule.onNodeWithTag("equalizer_visualizer_bar").performClick()
        clicked shouldBe true
    }

    @Test
    fun `equalizerVisualizerBar renders waveform mode without error`() {
        composeTestRule.setContent {
            CathodeTheme(darkTheme = true, dynamicColor = false) {
                EqualizerVisualizerBar(
                    isPlaying = true,
                    mode = VisualizerMode.WAVEFORM,
                    adaptiveBarCount = true,
                )
            }
        }

        composeTestRule.onNodeWithTag("equalizer_visualizer_bar").assertIsDisplayed()
    }
}
