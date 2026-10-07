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
import dev.taureg.cathode.core.designsystem.core.UiText
import dev.taureg.cathode.core.domain.testing.FakeAuthRepository
import dev.taureg.cathode.core.domain.testing.FakeSettingsRepository
import dev.taureg.cathode.feature.settings.login.LoginSideEffect
import dev.taureg.cathode.feature.settings.login.LoginViewModel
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
class LoginViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private val settingsRepository = FakeSettingsRepository()
    private val authRepository = FakeAuthRepository(settingsRepository)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        authRepository.shouldFail = false
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `input changes update state`() = runTest {
        val viewModel = LoginViewModel(authRepository, settingsRepository)

        viewModel.testWithInternalState(this, null, null, TestSettings()) {
            containerHost.onUsernameChanged("myuser")
            expectInternalState { copy(usernameInput = "myuser") }

            containerHost.onPasswordChanged("mypass")
            expectInternalState { copy(passwordInput = "mypass") }

            containerHost.togglePasswordVisibility()
            expectInternalState { copy(isPasswordVisible = true) }

            containerHost.toggleManualTokenMode()
            expectInternalState { copy(isManualTokenMode = true) }

            containerHost.onManualTokenChanged("my-token")
            expectInternalState { copy(manualTokenInput = "my-token") }
        }
    }

    @Test
    fun `login with empty fields posts ShowSnackbar`() = runTest {
        val viewModel = LoginViewModel(authRepository, settingsRepository)

        viewModel.testWithInternalState(this, null, null, TestSettings()) {
            containerHost.login()
            expectSideEffect(
                LoginSideEffect.ShowSnackbar(
                    UiText.StringResource(
                        dev.taureg.cathode.core.designsystem.R.string.login_empty_fields
                    )
                )
            )
        }
    }

    @Test
    fun `login success posts LoginSuccess side effect and saves token`() = runTest {
        val viewModel = LoginViewModel(authRepository, settingsRepository)

        viewModel.testWithInternalState(this, null, null, TestSettings()) {
            containerHost.onUsernameChanged("alice")
            expectInternalState { copy(usernameInput = "alice") }
            containerHost.onPasswordChanged("secret123")
            expectInternalState { copy(passwordInput = "secret123") }

            containerHost.login()
            expectInternalState { copy(isLoading = true) }
            expectInternalState {
                copy(
                    isLoading = false,
                    usernameInput = "",
                    passwordInput = "",
                    manualTokenInput = "",
                    twoFactorCodeInput = "",
                    isTwoFactorRequired = false,
                    isPasswordVisible = false,
                )
            }
            expectSideEffect(LoginSideEffect.LoginSuccess)
        }

        assertEquals(Some("fake-access-token-for-alice"), settingsRepository.userTokenState.value)
    }

    @Test
    fun `login failure posts ShowSnackbar`() = runTest {
        authRepository.shouldFail = true
        authRepository.errorToReturn = AppError.NetworkError("Bad credentials")
        val viewModel = LoginViewModel(authRepository, settingsRepository)

        viewModel.testWithInternalState(this, null, null, TestSettings()) {
            containerHost.onUsernameChanged("alice")
            expectInternalState { copy(usernameInput = "alice") }
            containerHost.onPasswordChanged("wrong")
            expectInternalState { copy(passwordInput = "wrong") }

            containerHost.login()
            expectInternalState { copy(isLoading = true) }
            expectInternalState { copy(isLoading = false) }
            expectSideEffect(
                LoginSideEffect.ShowSnackbar(
                    UiText.StringResource(
                        dev.taureg.cathode.core.designsystem.R.string.error_network
                    )
                )
            )
        }

        assertEquals(None, settingsRepository.userTokenState.value)
    }

    @Test
    fun `manual token login success saves token and posts LoginSuccess`() = runTest {
        val viewModel = LoginViewModel(authRepository, settingsRepository)

        viewModel.testWithInternalState(this, null, null, TestSettings()) {
            containerHost.toggleManualTokenMode()
            expectInternalState { copy(isManualTokenMode = true) }

            containerHost.onManualTokenChanged("custom-bearer-jwt")
            expectInternalState { copy(manualTokenInput = "custom-bearer-jwt") }

            containerHost.login()
            expectInternalState { copy(isLoading = true) }
            expectInternalState {
                copy(
                    isLoading = false,
                    usernameInput = "",
                    passwordInput = "",
                    manualTokenInput = "",
                    twoFactorCodeInput = "",
                    isTwoFactorRequired = false,
                    isPasswordVisible = false,
                )
            }
            expectSideEffect(LoginSideEffect.LoginSuccess)
        }

        assertEquals(Some("custom-bearer-jwt"), settingsRepository.userTokenState.value)
    }

    @Test
    fun `login with 2FA requirement reveals 2FA input and submits otp`() = runTest {
        authRepository.shouldFail = true
        authRepository.errorToReturn = AppError.AuthError(isTwoFactorRequired = true)
        val viewModel = LoginViewModel(authRepository, settingsRepository)

        viewModel.testWithInternalState(this, null, null, TestSettings()) {
            containerHost.onUsernameChanged("alice")
            expectInternalState { copy(usernameInput = "alice") }
            containerHost.onPasswordChanged("secret123")
            expectInternalState { copy(passwordInput = "secret123") }

            containerHost.login()
            expectInternalState { copy(isLoading = true) }
            expectInternalState { copy(isLoading = false, isTwoFactorRequired = true) }
            expectSideEffect(
                LoginSideEffect.ShowSnackbar(
                    UiText.StringResource(
                        dev.taureg.cathode.core.designsystem.R.string.login_two_factor_required
                    )
                )
            )

            authRepository.shouldFail = false
            containerHost.onTwoFactorCodeChanged("654321")
            expectInternalState { copy(twoFactorCodeInput = "654321") }

            containerHost.login()
            expectInternalState { copy(isLoading = true) }
            expectInternalState {
                copy(
                    isLoading = false,
                    usernameInput = "",
                    passwordInput = "",
                    manualTokenInput = "",
                    twoFactorCodeInput = "",
                    isTwoFactorRequired = false,
                    isPasswordVisible = false,
                )
            }
            expectSideEffect(LoginSideEffect.LoginSuccess)
        }

        assertEquals("654321", authRepository.lastOtp)
        assertEquals(Some("fake-access-token-for-alice"), settingsRepository.userTokenState.value)
    }
}
