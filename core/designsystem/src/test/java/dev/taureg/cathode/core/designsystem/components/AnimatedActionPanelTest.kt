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

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Delete
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
class AnimatedActionPanelTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `actionPanel renders and expands on toggle click`() {
        var isExpanded by mutableStateOf(false)
        var actionClicked = false

        composeTestRule.setContent {
            CathodeTheme(darkTheme = true, dynamicColor = false) {
                AnimatedActionPanel(
                    isExpanded = isExpanded,
                    onToggleExpand = { isExpanded = !isExpanded },
                    items =
                        listOf(
                            ActionPanelItem(
                                icon = Icons.AutoMirrored.Filled.Reply,
                                title = "Reply",
                                onClick = { actionClicked = true },
                                testTag = "item_reply",
                            ),
                            ActionPanelItem(
                                icon = Icons.Default.Delete,
                                title = "Delete",
                                onClick = {},
                                testTag = "item_delete",
                            ),
                        ),
                )
            }
        }

        composeTestRule.onNodeWithTag("action_panel_container").assertIsDisplayed()
        composeTestRule.onNodeWithTag("action_panel_toggle").performClick()

        isExpanded shouldBe true

        composeTestRule.onNodeWithTag("item_reply").assertIsDisplayed()
        composeTestRule.onNodeWithTag("item_reply").performClick()
        actionClicked shouldBe true
        isExpanded shouldBe false
    }
}
