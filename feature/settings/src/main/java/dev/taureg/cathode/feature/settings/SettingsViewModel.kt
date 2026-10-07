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

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import arrow.core.Option
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.taureg.cathode.core.common.UrlUtils
import dev.taureg.cathode.core.designsystem.core.UiText
import dev.taureg.cathode.core.designsystem.core.toUiText
import dev.taureg.cathode.core.domain.SettingsRepository
import dev.taureg.cathode.core.domain.ThemeMode
import dev.taureg.cathode.core.domain.TorState
import dev.taureg.cathode.data.proxy.ProxyManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.syntax.Syntax
import org.orbitmvi.orbit.viewmodel.orbitContainer
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val proxyManager: ProxyManager,
) : ViewModel(),
    OrbitContainerHost<SettingsState, SettingsState, SettingsSideEffect> {

    override val container =
        orbitContainer<SettingsState, SettingsSideEffect>(SettingsState())

    private var torCheckJob: Job? = null

    init {
        observeSettings()
    }

    private fun observeSettings() {
        viewModelScope.launch {
            combine(
                settingsRepository.useTorFlow,
                settingsRepository.languageFlow,
                settingsRepository.themeFlow,
                proxyManager.torState,
                settingsRepository.instanceUrlFlow,
                settingsRepository.userTokenFlow,
                settingsRepository.backgroundPlaybackFlow,
            ) { args: Array<Any?> ->
                @Suppress("UNCHECKED_CAST")
                SettingsData(
                    useTor = args[0] as Boolean,
                    languageCode = args[1] as String,
                    theme = args[2] as ThemeMode,
                    torState = args[3] as TorState,
                    instanceUrl = (args[4] as Option<String>).getOrNull().orEmpty(),
                    userToken = (args[5] as Option<String>).getOrNull(),
                    isBackgroundPlaybackEnabled = args[6] as Boolean,
                )
            }.collect { data ->
                intent {
                    val shouldAutoCheck =
                        data.useTor &&
                            data.torState == TorState.CONNECTED &&
                            state.torIpInfo == null &&
                            !state.isCheckingTor &&
                            !state.torCheckFailed
                    reduce {
                        state.copy(
                            useTor = data.useTor,
                            languageCode = data.languageCode,
                            theme = data.theme,
                            torState = data.torState,
                            instanceUrl = data.instanceUrl,
                            userToken = data.userToken,
                            isBackgroundPlaybackEnabled = data.isBackgroundPlaybackEnabled,
                            isLoading = false,
                        )
                    }
                    if (shouldAutoCheck) {
                        checkTorStatus()
                    }
                }
            }
        }
    }

    private data class SettingsData(
        val useTor: Boolean,
        val languageCode: String,
        val theme: ThemeMode,
        val torState: TorState,
        val instanceUrl: String,
        val userToken: String?,
        val isBackgroundPlaybackEnabled: Boolean,
    )

    fun setBackgroundPlayback(enabled: Boolean) = intent {
        settingsRepository.setBackgroundPlayback(enabled).fold(
            ifLeft = { error ->
                postSideEffect(SettingsSideEffect.ShowSnackbar(error.toUiText()))
            },
            ifRight = { }
        )
    }

    fun setUserToken(token: String?) = intent {
        val sanitizedToken = token?.trim()?.ifEmpty { null }
        settingsRepository.setUserToken(sanitizedToken).fold(
            ifLeft = { error ->
                postSideEffect(SettingsSideEffect.ShowSnackbar(error.toUiText()))
            },
            ifRight = {
                val messageRes = if (sanitizedToken != null) {
                    dev.taureg.cathode.core.designsystem.R.string.settings_token_saved
                } else {
                    dev.taureg.cathode.core.designsystem.R.string.settings_token_removed
                }
                postSideEffect(
                    SettingsSideEffect.ShowToast(
                        UiText.StringResource(
                            messageRes
                        )
                    )
                )
            }
        )
    }

    fun setInstanceUrl(url: String) = intent {
        val trimmed = url.trim().removeSuffix("/")
        if (!UrlUtils.isValidInstanceUrl(trimmed)) {
            postSideEffect(
                SettingsSideEffect.ShowSnackbar(
                    UiText.StringResource(dev.taureg.cathode.core.designsystem.R.string.setup_instance_url_error)
                )
            )
            return@intent
        }
        val normalized = UrlUtils.normalizeInstanceUrl(trimmed)
        settingsRepository.setInstanceUrl(normalized).fold(
            ifLeft = { error ->
                postSideEffect(SettingsSideEffect.ShowSnackbar(error.toUiText()))
            },
            ifRight = { }
        )
    }

    fun setLanguage(languageCode: String) = intent {
        settingsRepository.setLanguage(languageCode).fold(
            ifLeft = { error ->
                postSideEffect(SettingsSideEffect.ShowSnackbar(error.toUiText()))
            },
            ifRight = { }
        )
    }

    fun setUseTor(enabled: Boolean) = intent {
        if (!enabled) {
            torCheckJob?.cancel()
            torCheckJob = null
        }
        settingsRepository.setUseTor(enabled).fold(
            ifLeft = { error ->
                postSideEffect(SettingsSideEffect.ShowSnackbar(error.toUiText()))
            },
            ifRight = {
                if (enabled) {
                    reduce { state.copy(torCheckFailed = false) }
                    if (proxyManager.torState.value == TorState.CONNECTED) {
                        checkTorStatus()
                    }
                } else if (state.torIpInfo != null || state.isCheckingTor || state.torCheckFailed) {
                    reduce {
                        state.copy(
                            torIpInfo = null,
                            isCheckingTor = false,
                            torCheckFailed = false,
                        )
                    }
                }
            }
        )
    }

    fun setTheme(theme: ThemeMode) = intent {
        settingsRepository.setTheme(theme).fold(
            ifLeft = { error ->
                postSideEffect(SettingsSideEffect.ShowSnackbar(error.toUiText()))
            },
            ifRight = { }
        )
    }

    fun checkTorStatus() {
        if (container.stateFlow.value.isCheckingTor) return
        torCheckJob?.cancel()
        torCheckJob = intent {
            checkTorStatusInternal()
        }
    }

    private suspend fun Syntax<SettingsState, SettingsSideEffect>.checkTorStatusInternal() {
        reduce { state.copy(isCheckingTor = true, torIpInfo = null, torCheckFailed = false) }

        settingsRepository.checkTorConnection().fold(
            ifLeft = { error ->
                reduce {
                    state.copy(
                        isCheckingTor = false,
                        torIpInfo = null,
                        torCheckFailed = true,
                    )
                }
                postSideEffect(SettingsSideEffect.ShowSnackbar(error.toUiText()))
            },
            ifRight = { result ->
                reduce {
                    state.copy(
                        isCheckingTor = false,
                        torIpInfo = result,
                        torCheckFailed = false,
                    )
                }
            }
        )
    }
}