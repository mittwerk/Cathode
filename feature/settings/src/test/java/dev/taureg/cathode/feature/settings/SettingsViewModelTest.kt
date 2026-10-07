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

import arrow.core.None
import arrow.core.Some
import dev.taureg.cathode.core.common.AppError
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.designsystem.core.UiText
import dev.taureg.cathode.core.domain.testing.FakeSettingsRepository
import dev.taureg.cathode.data.proxy.FakeProxyManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.orbitmvi.orbit.test.TestSettings
import org.orbitmvi.orbit.test.testWithInternalState

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private val settingsRepository = FakeSettingsRepository()
    private val proxyManager = FakeProxyManager()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        settingsRepository.shouldFail = false
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `setUseTor true sets repository value and checks tor status when connected`() =
        runTest {
            val viewModel = SettingsViewModel(
                settingsRepository,
                proxyManager
            )

            viewModel.testWithInternalState(this, null, null, TestSettings()) {
                expectInternalState { copy(isLoading = false) }
                containerHost.setUseTor(true)
                expectInternalState { copy(useTor = true) }

                proxyManager.setState(dev.taureg.cathode.core.domain.TorState.CONNECTED)
                expectInternalState { copy(torState = dev.taureg.cathode.core.domain.TorState.CONNECTED) }
                expectInternalState { copy(isCheckingTor = true, torIpInfo = null, torCheckFailed = false) }
                expectInternalState { copy(isCheckingTor = false, torIpInfo = "127.0.0.1", torCheckFailed = false) }
            }

            assertEquals(true, settingsRepository.useTorState.value)
        }

    @Test
    fun `setUseTor false sets repository value`() =
        runTest {
            val viewModel = SettingsViewModel(
                settingsRepository,
                proxyManager
            )

            viewModel.testWithInternalState(this, null, null, TestSettings()) {
                expectInternalState { copy(isLoading = false) }
                containerHost.setUseTor(false)
            }

            assertEquals(false, settingsRepository.useTorState.value)
        }

    @Test
    fun `setLanguage sets repository value`() =
        runTest {
            val viewModel = SettingsViewModel(
                settingsRepository,
                proxyManager
            )

            viewModel.testWithInternalState(this, null, null, TestSettings()) {
                expectInternalState { copy(isLoading = false) }
                containerHost.setLanguage("ru")
            }

            assertEquals("ru", settingsRepository.languageState.value)
        }

    @Test
    fun `setInstanceUrl sets repository value`() =
        runTest {
            val viewModel = SettingsViewModel(
                settingsRepository,
                proxyManager
            )

            viewModel.testWithInternalState(this, null, null, TestSettings()) {
                expectInternalState { copy(isLoading = false) }
                containerHost.setInstanceUrl("https://peertube.example.com")
            }

            assertEquals(
                Some("https://peertube.example.com"),
                settingsRepository.instanceUrlState.value
            )
        }

    @Test
    fun `setInstanceUrl with invalid syntax posts validation ShowSnackbar without calling repository`() =
        runTest {
            val viewModel = SettingsViewModel(settingsRepository, proxyManager)

            viewModel.testWithInternalState(this, null, null, TestSettings()) {
                expectInternalState { copy(isLoading = false) }
                containerHost.setInstanceUrl("bad-url")
                expectSideEffect(
                    SettingsSideEffect.ShowSnackbar(
                        UiText.StringResource(
                            R.string.setup_instance_url_error
                        )
                    )
                )
            }
        }

    @Test
    fun `setInstanceUrl with repository error posts ShowSnackbar with mapped UiText`() =
        runTest {
            val error = AppError.Validation("Invalid URL")
            settingsRepository.shouldFail = true
            settingsRepository.errorToReturn = error
            val viewModel = SettingsViewModel(settingsRepository, proxyManager)

            viewModel.testWithInternalState(this, null, null, TestSettings()) {
                expectInternalState { copy(isLoading = false) }
                containerHost.setInstanceUrl("https://peertube.example.com")
                expectSideEffect(
                    SettingsSideEffect.ShowSnackbar(
                        UiText.StringResource(
                            R.string.error_validation,
                            "Invalid URL"
                        )
                    )
                )
            }
        }

    @Test
    fun `setUseTor with error posts ShowSnackbar with mapped UiText`() =
        runTest {
            val error = AppError.DataStoreError("Failed to save")
            settingsRepository.shouldFail = true
            settingsRepository.errorToReturn = error
            val viewModel = SettingsViewModel(settingsRepository, proxyManager)

            viewModel.testWithInternalState(this, null, null, TestSettings()) {
                expectInternalState { copy(isLoading = false) }
                containerHost.setUseTor(true)
                expectSideEffect(
                    SettingsSideEffect.ShowSnackbar(
                        UiText.StringResource(
                            R.string.error_reading_preferences
                        )
                    )
                )
            }
        }

    @Test
    fun `checkTorStatus with error clears torIpInfo and posts ShowSnackbar`() =
        runTest {
            val error = AppError.NetworkError("Tor failed")
            settingsRepository.shouldFail = true
            settingsRepository.errorToReturn = error
            val viewModel = SettingsViewModel(settingsRepository, proxyManager)

            viewModel.testWithInternalState(this, null, null, TestSettings()) {
                expectInternalState { copy(isLoading = false) }
                containerHost.checkTorStatus()
                expectInternalState { copy(isCheckingTor = true, torIpInfo = null, torCheckFailed = false) }
                expectInternalState { copy(isCheckingTor = false, torIpInfo = null, torCheckFailed = true) }
                expectSideEffect(
                    SettingsSideEffect.ShowSnackbar(
                        UiText.StringResource(
                            R.string.error_network
                        )
                    )
                )
            }
        }

    @Test
    fun `setUserToken sets repository value and posts ShowToast with saved message`() =
        runTest {
            val viewModel = SettingsViewModel(
                settingsRepository,
                proxyManager
            )

            viewModel.testWithInternalState(this, null, null, TestSettings()) {
                expectInternalState { copy(isLoading = false) }
                containerHost.setUserToken("my-secret-token")
                expectSideEffect(
                    SettingsSideEffect.ShowToast(
                        UiText.StringResource(
                            R.string.settings_token_saved
                        )
                    )
                )
                expectInternalState { copy(userToken = "my-secret-token") }
            }

            assertEquals(Some("my-secret-token"), settingsRepository.userTokenState.value)
        }

    @Test
    fun `setUserToken null clears repository value and posts ShowToast with removed message`() =
        runTest {
            settingsRepository.userTokenState.value = Some("existing-token")
            val viewModel = SettingsViewModel(
                settingsRepository,
                proxyManager
            )

            viewModel.testWithInternalState(this, null, null, TestSettings()) {
                expectInternalState { copy(isLoading = false, userToken = "existing-token") }
                containerHost.setUserToken(null)
                expectSideEffect(
                    SettingsSideEffect.ShowToast(
                        UiText.StringResource(
                            R.string.settings_token_removed
                        )
                    )
                )
                expectInternalState { copy(userToken = null) }
            }

            assertEquals(None, settingsRepository.userTokenState.value)
        }

    @Test
    fun `setUserToken with error posts ShowSnackbar with mapped UiText`() =
        runTest {
            val error =
                AppError.DataStoreError("Failed to save token")
            settingsRepository.shouldFail = true
            settingsRepository.errorToReturn = error
            val viewModel = SettingsViewModel(settingsRepository, proxyManager)

            viewModel.testWithInternalState(this, null, null, TestSettings()) {
                expectInternalState { copy(isLoading = false) }
                containerHost.setUserToken("test-token")
                expectSideEffect(
                    SettingsSideEffect.ShowSnackbar(
                        UiText.StringResource(
                            R.string.error_reading_preferences
                        )
                    )
                )
            }
        }
}
