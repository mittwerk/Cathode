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

package dev.taureg.cathode.feature.settings

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import dev.taureg.cathode.core.designsystem.theme.CathodeTheme
import dev.taureg.cathode.core.domain.ThemeMode
import dev.taureg.cathode.core.domain.TorState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = RobolectricDeviceQualifiers.Pixel5)
class SettingsScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun settingsScreen_defaultState() {
        composeTestRule.setContent {
            CathodeTheme(
                darkTheme = true,
                dynamicColor = false
            ) {
                SettingsScreenContent(
                    state = SettingsState(
                        useTor = false,
                        theme = ThemeMode.SYSTEM,
                        languageCode = "en",
                        isCheckingTor = false,
                        torIpInfo = null
                    ),
                    snackbarHostState = SnackbarHostState(),
                    onNavigateBack = {},
                    onUseTorChanged = {},
                    onLanguageSelected = {},
                    onThemeSelected = {}
                )
            }
        }

        composeTestRule.onRoot()
            .captureRoboImage("src/test/snapshots/SettingsScreenTest_settingsScreen_defaultState.png")
    }

    @Test
    fun settingsScreen_torAwaitingIp() {
        composeTestRule.setContent {
            CathodeTheme(
                darkTheme = true,
                dynamicColor = false
            ) {
                SettingsScreenContent(
                    state = SettingsState(
                        useTor = true,
                        torState = TorState.CONNECTING,
                        isCheckingTor = true,
                        torIpInfo = null,
                        theme = ThemeMode.SYSTEM,
                        languageCode = "en"
                    ),
                    snackbarHostState = SnackbarHostState(),
                    onNavigateBack = {},
                    onUseTorChanged = {},
                    onLanguageSelected = {},
                    onThemeSelected = {}
                )
            }
        }

        composeTestRule.onRoot()
            .captureRoboImage("src/test/snapshots/SettingsScreenTest_settingsScreen_torAwaitingIp.png")
    }

    @Test
    fun settingsScreen_torConnectedWithIp() {
        composeTestRule.setContent {
            CathodeTheme(
                darkTheme = true,
                dynamicColor = false
            ) {
                SettingsScreenContent(
                    state = SettingsState(
                        useTor = true,
                        torState = TorState.CONNECTED,
                        isCheckingTor = false,
                        torIpInfo = "🇩🇪 185.220.101.5 (Tor Enabled)",
                        theme = ThemeMode.SYSTEM,
                        languageCode = "en"
                    ),
                    snackbarHostState = SnackbarHostState(),
                    onNavigateBack = {},
                    onUseTorChanged = {},
                    onLanguageSelected = {},
                    onThemeSelected = {}
                )
            }
        }

        composeTestRule.onRoot()
            .captureRoboImage("src/test/snapshots/SettingsScreenTest_settingsScreen_torConnectedWithIp.png")
    }
}
