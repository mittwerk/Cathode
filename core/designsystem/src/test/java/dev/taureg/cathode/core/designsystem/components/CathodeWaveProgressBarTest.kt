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
class CathodeWaveProgressBarTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `cathodeWaveProgressBar displays correctly`() {
        composeTestRule.setContent {
            CathodeTheme(darkTheme = true, dynamicColor = false) {
                CathodeWaveProgressBar(
                    progress = 0.45f,
                    bufferedProgress = 0.70f,
                    isPlaying = true,
                )
            }
        }

        composeTestRule.onNodeWithTag("cathode_wave_progress_bar").assertIsDisplayed()
    }

    @Test
    fun `cathodeWaveProgressBar triggers onSeek when tapped`() {
        var seekedProgress: Float? = null
        composeTestRule.setContent {
            CathodeTheme(darkTheme = false, dynamicColor = false) {
                CathodeWaveProgressBar(
                    progress = 0.2f,
                    isPlaying = true,
                    onSeek = { seekedProgress = it },
                )
            }
        }

        composeTestRule.onNodeWithTag("cathode_wave_progress_bar").performClick()
        seekedProgress shouldBe (0.5f)
    }
}
