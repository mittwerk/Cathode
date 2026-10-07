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

import arrow.core.None
import arrow.core.Some
import dev.taureg.cathode.core.common.AppError
import dev.taureg.cathode.core.domain.testing.FakeSettingsRepository
import dev.taureg.cathode.core.domain.testing.FakeVideoRepository
import dev.taureg.cathode.data.proxy.FakeProxyManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.orbitmvi.orbit.test.TestSettings
import org.orbitmvi.orbit.test.testWithInternalState

@OptIn(ExperimentalCoroutinesApi::class)
class InitializationViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private val settingsRepository = FakeSettingsRepository()
    private val videoRepository = FakeVideoRepository()
    private val proxyManager = FakeProxyManager()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        settingsRepository.instanceUrlState.value = None
        settingsRepository.useTorState.value = false
        videoRepository.shouldFail = false
        proxyManager.awaitReadyResult = true
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `navigates to setup if instanceUrl is null`() =
        runTest {
            settingsRepository.instanceUrlState.value = None
            val viewModel = InitializationViewModel(
                settingsRepository, proxyManager, videoRepository
            )

            viewModel.testWithInternalState(this, null, null, TestSettings()) {
                containerHost.checkInitialization()
                expectSideEffect(InitializationSideEffect.NavigateToSetup)
            }
        }

    @Test
    fun `navigates to ready if useTor is false`() =
        runTest {
            settingsRepository.instanceUrlState.value = Some("https://example.com")
            settingsRepository.useTorState.value = false
            val viewModel = InitializationViewModel(
                settingsRepository, proxyManager, videoRepository
            )

            viewModel.testWithInternalState(this, null, null, TestSettings()) {
                containerHost.checkInitialization()
                expectInternalState { copy(status = InitializationState.Status.CheckingServer) }
                expectSideEffect(InitializationSideEffect.NavigateToReady)
            }
        }

    @Test
    fun `starts proxyManager and navigates to ready if tor connects successfully`() =
        runTest {
            settingsRepository.instanceUrlState.value = Some("https://example.com")
            settingsRepository.useTorState.value = true
            proxyManager.awaitReadyResult = true

            val viewModel = InitializationViewModel(
                settingsRepository, proxyManager, videoRepository
            )

            viewModel.testWithInternalState(this, null, null, TestSettings()) {
                containerHost.checkInitialization()
                expectInternalState { copy(status = InitializationState.Status.Connecting) }
                expectInternalState { copy(status = InitializationState.Status.CheckingServer) }
                expectSideEffect(InitializationSideEffect.NavigateToReady)
            }
        }

    @Test
    fun `sets error status if tor connection fails`() =
        runTest {
            settingsRepository.instanceUrlState.value = Some("https://example.com")
            settingsRepository.useTorState.value = true
            proxyManager.awaitReadyResult = false

            val viewModel = InitializationViewModel(
                settingsRepository, proxyManager, videoRepository
            )

            viewModel.testWithInternalState(this, null, null, TestSettings()) {
                containerHost.checkInitialization()
                expectInternalState { copy(status = InitializationState.Status.Connecting) }
                expectInternalState {
                    copy(
                        status = InitializationState.Status.TorFailed,
                        hasError = true
                    )
                }
            }
        }

    @Test
    fun `sets ServerFailed status when checkServerConnection fails`() =
        runTest {
            settingsRepository.instanceUrlState.value = Some("https://example.com")
            settingsRepository.useTorState.value = false
            videoRepository.shouldFail = true
            videoRepository.errorToReturn = AppError.NetworkError("Server down")

            val viewModel = InitializationViewModel(
                settingsRepository, proxyManager, videoRepository
            )

            viewModel.testWithInternalState(this, null, null, TestSettings()) {
                containerHost.checkInitialization()
                expectInternalState { copy(status = InitializationState.Status.CheckingServer) }
                expectInternalState {
                    copy(
                        status = InitializationState.Status.ServerFailed,
                        hasError = true
                    )
                }
            }
        }

    @Test
    fun `retry clears error and triggers checkInitialization`() =
        runTest {
            settingsRepository.instanceUrlState.value = Some("https://example.com")
            settingsRepository.useTorState.value = false

            val viewModel = InitializationViewModel(
                settingsRepository, proxyManager, videoRepository
            )

            viewModel.testWithInternalState(
                this, initialState = InitializationState(
                    status = InitializationState.Status.ServerFailed,
                    hasError = true
                ), timeout = null, settings = TestSettings()
            ) {
                containerHost.retry()
                expectInternalState {
                    copy(
                        status = InitializationState.Status.Checking,
                        hasError = false
                    )
                }
                expectInternalState { copy(status = InitializationState.Status.CheckingServer) }
                expectSideEffect(InitializationSideEffect.NavigateToReady)
            }
        }
}
