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

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SettingsComponentsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `SettingsItemRow displays title, summary and trailing content`() {
        composeTestRule.setContent {
            SettingsItemRow(
                title = "Language",
                summary = "Russian",
                trailingContent = {
                    Text("TrailingWidget")
                }
            )
        }

        composeTestRule.onNodeWithText("Language").assertIsDisplayed()
        composeTestRule.onNodeWithText("Russian").assertIsDisplayed()
        composeTestRule.onNodeWithText("TrailingWidget").assertIsDisplayed()
    }

    @Test
    fun `SettingsRadioGroup displays options and invokes onOptionSelected on click`() {
        var selectedTheme = "Dark"
        val options = listOf(
            "Light" to "Light Mode",
            "Dark" to "Dark Mode",
            "System" to "System Default"
        )

        composeTestRule.setContent {
            SettingsRadioGroup(
                options = options,
                selectedOption = selectedTheme,
                onOptionSelected = { selectedTheme = it }
            )
        }

        composeTestRule.onNodeWithText("Light Mode").assertIsDisplayed()
        composeTestRule.onNodeWithText("Dark Mode").assertIsDisplayed()
        composeTestRule.onNodeWithText("System Default").assertIsDisplayed()

        composeTestRule.onAllNodes(androidx.compose.ui.test.isSelectable())[0].performClick()
        selectedTheme shouldBe "Light"
    }
}
