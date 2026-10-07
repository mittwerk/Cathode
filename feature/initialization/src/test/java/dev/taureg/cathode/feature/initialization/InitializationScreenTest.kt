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

package dev.taureg.cathode.feature.initialization

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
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
class InitializationScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun initializationScreen_connectingState_displaysConnectingTextAndNoRetryButton() {
        val state = InitializationState(
            status = InitializationState.Status.Connecting,
            hasError = false
        )

        composeTestRule.setContent {
            CathodeTheme(darkTheme = true, dynamicColor = false) {
                InitializationScreen(
                    state = state,
                    onRetry = {}
                )
            }
        }

        val connectingText = context.getString(R.string.tor_status_connecting)
        val retryText = context.getString(R.string.action_retry)

        composeTestRule.onNodeWithText(connectingText).assertIsDisplayed()
        composeTestRule.onNodeWithText(retryText).assertDoesNotExist()
    }

    @Test
    fun initializationScreen_torFailed_displaysErrorTextAndRetryButton() {
        var retryClicked = false
        val state = InitializationState(
            status = InitializationState.Status.TorFailed,
            hasError = true
        )

        composeTestRule.setContent {
            CathodeTheme(darkTheme = true, dynamicColor = false) {
                InitializationScreen(
                    state = state,
                    onRetry = { retryClicked = true }
                )
            }
        }

        val torFailedText = context.getString(R.string.tor_status_failed)
        val retryText = context.getString(R.string.action_retry)

        composeTestRule.onNodeWithText(torFailedText).assertIsDisplayed()
        composeTestRule.onNodeWithText(retryText).assertIsDisplayed().performClick()

        retryClicked shouldBe true
    }

    @Test
    fun initializationScreen_serverFailed_displaysServerFailedTextAndRetryButton() {
        val state = InitializationState(
            status = InitializationState.Status.ServerFailed,
            hasError = true
        )

        composeTestRule.setContent {
            CathodeTheme(darkTheme = true, dynamicColor = false) {
                InitializationScreen(
                    state = state,
                    onRetry = {}
                )
            }
        }

        val serverFailedText = context.getString(R.string.init_server_unreachable)
        composeTestRule.onNodeWithText(serverFailedText).assertIsDisplayed()
    }
}
