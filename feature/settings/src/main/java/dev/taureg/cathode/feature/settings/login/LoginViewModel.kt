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

package dev.taureg.cathode.feature.settings.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.designsystem.core.UiText
import dev.taureg.cathode.core.designsystem.core.toUiText
import dev.taureg.cathode.core.domain.AuthRepository
import dev.taureg.cathode.core.domain.SettingsRepository
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer
import javax.inject.Inject

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel(),
    OrbitContainerHost<LoginState, LoginState, LoginSideEffect> {

    override val container =
        orbitContainer<LoginState, LoginSideEffect>(LoginState())

    init {
        observeInstanceUrl()
    }

    private fun observeInstanceUrl() {
        viewModelScope.launch {
            settingsRepository.instanceUrlFlow.collectLatest { instanceOpt ->
                val url = instanceOpt.getOrNull().orEmpty()
                intent {
                    reduce { state.copy(instanceUrl = url) }
                }
            }
        }
    }

    fun onUsernameChanged(username: String) = intent {
        reduce { state.copy(usernameInput = username) }
    }

    fun onPasswordChanged(password: String) = intent {
        reduce { state.copy(passwordInput = password) }
    }

    fun onTwoFactorCodeChanged(code: String) = intent {
        reduce { state.copy(twoFactorCodeInput = code) }
    }

    fun onManualTokenChanged(token: String) = intent {
        reduce { state.copy(manualTokenInput = token) }
    }

    fun togglePasswordVisibility() = intent {
        reduce { state.copy(isPasswordVisible = !state.isPasswordVisible) }
    }

    fun toggleManualTokenMode() = intent {
        reduce { state.copy(isManualTokenMode = !state.isManualTokenMode) }
    }

    fun login() = intent {
        if (state.isLoading) return@intent

        if (state.isManualTokenMode) {
            val token = state.manualTokenInput.trim()
            if (token.isEmpty()) {
                postSideEffect(LoginSideEffect.ShowSnackbar(UiText.StringResource(R.string.login_empty_fields)))
                return@intent
            }
            reduce { state.copy(isLoading = true) }
            settingsRepository.setUserToken(token).fold(
                ifLeft = { error ->
                    reduce { state.copy(isLoading = false) }
                    postSideEffect(LoginSideEffect.ShowSnackbar(error.toUiText()))
                },
                ifRight = {
                    reduce {
                        state.copy(
                            isLoading = false,
                            usernameInput = "",
                            passwordInput = "",
                            manualTokenInput = "",
                            twoFactorCodeInput = "",
                            isTwoFactorRequired = false,
                            isPasswordVisible = false,
                        )
                    }
                    postSideEffect(LoginSideEffect.LoginSuccess)
                }
            )
        } else {
            val username = state.usernameInput.trim()
            val password = state.passwordInput
            if (username.isEmpty() || password.isBlank()) {
                postSideEffect(LoginSideEffect.ShowSnackbar(UiText.StringResource(R.string.login_empty_fields)))
                return@intent
            }

            if (state.isTwoFactorRequired && state.twoFactorCodeInput.trim().isEmpty()) {
                postSideEffect(LoginSideEffect.ShowSnackbar(UiText.StringResource(R.string.login_two_factor_required)))
                return@intent
            }

            reduce { state.copy(isLoading = true) }
            val otp = if (state.isTwoFactorRequired || state.twoFactorCodeInput.isNotBlank()) {
                state.twoFactorCodeInput.trim()
            } else null

            authRepository.login(username, password, otp).fold(
                ifLeft = { error ->
                    val is2Fa =
                        (error is dev.taureg.cathode.core.common.AppError.AuthError && error.isTwoFactorRequired)
                    reduce {
                        state.copy(
                            isLoading = false,
                            isTwoFactorRequired = state.isTwoFactorRequired || is2Fa,
                        )
                    }
                    postSideEffect(LoginSideEffect.ShowSnackbar(error.toUiText()))
                },
                ifRight = {
                    reduce {
                        state.copy(
                            isLoading = false,
                            usernameInput = "",
                            passwordInput = "",
                            manualTokenInput = "",
                            twoFactorCodeInput = "",
                            isTwoFactorRequired = false,
                            isPasswordVisible = false,
                        )
                    }
                    postSideEffect(LoginSideEffect.LoginSuccess)
                }
            )
        }
    }
}
