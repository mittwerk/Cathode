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

package dev.taureg.cathode.feature.setup

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.designsystem.theme.CathodeTheme
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SetupScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun setupContent_initialState_displaysWelcomeAndButtonDisabledWhenEmpty() {
        val state = SetupState(
            instanceUrl = "",
            isLoading = false,
            isError = false
        )

        composeTestRule.setContent {
            CathodeTheme(darkTheme = true, dynamicColor = false) {
                SetupContent(
                    state = state,
                    onUrlChanged = {},
                    onSaveClicked = {}
                )
            }
        }

        val welcomeTitle = context.getString(R.string.setup_welcome_title)
        val saveButtonText = context.getString(R.string.setup_save_button)

        composeTestRule.onNodeWithText(welcomeTitle).assertIsDisplayed()
        composeTestRule.onNodeWithText(saveButtonText).assertIsDisplayed().assertIsNotEnabled()
    }

    @Test
    fun setupContent_withValidUrl_enablesSubmitButtonAndCallsOnSave() {
        var saveClicked = false
        val state = SetupState(
            instanceUrl = "peertube.example.com",
            isLoading = false,
            isError = false
        )

        composeTestRule.setContent {
            CathodeTheme(darkTheme = true, dynamicColor = false) {
                SetupContent(
                    state = state,
                    onUrlChanged = {},
                    onSaveClicked = { saveClicked = true }
                )
            }
        }

        val saveButtonText = context.getString(R.string.setup_save_button)
        composeTestRule.onNodeWithText(saveButtonText)
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()

        saveClicked shouldBe true
    }

    @Test
    fun setupContent_withError_displaysErrorMessage() {
        val state = SetupState(
            instanceUrl = "invalid-url",
            isLoading = false,
            isError = true
        )

        composeTestRule.setContent {
            CathodeTheme(darkTheme = true, dynamicColor = false) {
                SetupContent(
                    state = state,
                    onUrlChanged = {},
                    onSaveClicked = {}
                )
            }
        }

        val errorText = context.getString(R.string.setup_instance_url_error)
        composeTestRule.onNodeWithText(errorText).assertIsDisplayed()
    }
}
