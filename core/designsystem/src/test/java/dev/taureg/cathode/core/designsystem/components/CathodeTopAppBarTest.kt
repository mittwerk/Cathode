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

import android.content.Context
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import dev.taureg.cathode.core.designsystem.R
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalMaterial3Api::class)
@RunWith(RobolectricTestRunner::class)
class CathodeTopAppBarTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `topAppBar displays title and calls onNavigateBack when back button clicked`() {
        var backClicked = false

        composeTestRule.setContent {
            CathodeTopAppBar(
                title = "Cathode Title",
                onNavigateBack = { backClicked = true }
            )
        }

        composeTestRule.onNodeWithText("Cathode Title").assertIsDisplayed()

        val backDesc = context.getString(R.string.action_back)
        composeTestRule.onNodeWithContentDescription(backDesc).performClick()

        backClicked shouldBe true
    }


    @Test
    fun `topAppBar displays custom actions`() {
        composeTestRule.setContent {
            CathodeTopAppBar(
                title = "Actions Screen",
                actions = {
                    Text("ActionBtn")
                }
            )
        }

        composeTestRule.onNodeWithText("ActionBtn").assertIsDisplayed()
    }
}
