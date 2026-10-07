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

import app.cash.turbine.test
import arrow.core.Either
import dev.taureg.cathode.core.common.AppError
import dev.taureg.cathode.core.domain.SettingsRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class SetupViewModelTest {
    private val testDispatcher = UnconfinedTestDispatcher()
    private val settingsRepository: SettingsRepository = mockk()
    private val useTorFlow = MutableStateFlow(false)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        useTorFlow.value = false
        every { settingsRepository.useTorFlow } returns useTorFlow
        coEvery { settingsRepository.setUseTor(any()) } answers {
            useTorFlow.value = firstArg()
            Either.Right(Unit)
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `onUrlChanged updates url and clears error`() =
        runTest {
            val viewModel = SetupViewModel(settingsRepository)

            viewModel.container.stateFlow.test {
                awaitItem() // Skip initial state

                viewModel.onUrlChanged("https://peertube.instance")
                val state = awaitItem()

                assertEquals("https://peertube.instance", state.instanceUrl)
                assertFalse(state.isError)

                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `onSaveClicked with invalid URL sets isError true`() =
        runTest {
            coEvery { settingsRepository.validateAndSetInstanceUrl("invalid url string") } returns
                    Either.Left(AppError.Validation("Invalid URL"))
            val viewModel = SetupViewModel(settingsRepository)

            viewModel.container.stateFlow.test {
                awaitItem() // Initial

                viewModel.onUrlChanged("invalid url string")
                awaitItem() // URL state

                viewModel.onSaveClicked()
                var state = awaitItem()
                if (state.isLoading) {
                    state = awaitItem()
                }

                assertTrue(state.isError)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `onSaveClicked with valid URL saves standardized url and posts SetupComplete`() =
        runTest {
            coEvery { settingsRepository.validateAndSetInstanceUrl("https://v.example.com") } returns
                    Either.Right(Unit)
            val viewModel = SetupViewModel(settingsRepository)

            viewModel.container.sideEffectFlow.test(timeout = 5.seconds) {
                viewModel.onUrlChanged("https://v.example.com")

                viewModel.onSaveClicked()

                val effect = awaitItem()
                assertEquals(SetupSideEffect.SetupComplete, effect)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `onSaveClicked sets isError when repository save fails`() =
        runTest {
            coEvery { settingsRepository.validateAndSetInstanceUrl("https://v.example.com") } returns
                    Either.Left(AppError.DataStoreError("Save failed"))
            val viewModel = SetupViewModel(settingsRepository)

            viewModel.container.stateFlow.test(timeout = 5.seconds) {
                awaitItem()

                viewModel.onUrlChanged("https://v.example.com")
                awaitItem()
                viewModel.onSaveClicked()

                var errorState = awaitItem()
                if (errorState.isLoading) {
                    errorState = awaitItem()
                }
                assertEquals(
                    SetupState(
                        instanceUrl = "https://v.example.com",
                        isLoading = false,
                        isError = true,
                    ),
                    errorState,
                )

                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `onSaveClicked with unreachable server URL sets isError true`() =
        runTest {
            coEvery { settingsRepository.validateAndSetInstanceUrl("https://unreachable.org") } returns
                    Either.Left(AppError.NetworkError("Failed to connect"))
            val viewModel = SetupViewModel(settingsRepository)

            viewModel.container.stateFlow.test(timeout = 5.seconds) {
                awaitItem()

                viewModel.onUrlChanged("https://unreachable.org")
                awaitItem()

                viewModel.onSaveClicked()

                var errorState = awaitItem()
                if (errorState.isLoading) {
                    errorState = awaitItem()
                }
                assertTrue(errorState.isError)
                assertFalse(errorState.isLoading)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `onUseTorChanged updates settingsRepository and state`() =
        runTest {
            val viewModel = SetupViewModel(settingsRepository)

            viewModel.container.stateFlow.test {
                assertFalse(awaitItem().useTor)

                viewModel.onUseTorChanged(true)
                assertTrue(awaitItem().useTor)
                coVerify(exactly = 1) { settingsRepository.setUseTor(true) }

                cancelAndIgnoreRemainingEvents()
            }
        }
}
