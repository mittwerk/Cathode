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

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.taureg.cathode.core.domain.SettingsRepository
import dev.taureg.cathode.core.domain.VideoRepository
import dev.taureg.cathode.data.proxy.ProxyManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.syntax.Syntax
import org.orbitmvi.orbit.viewmodel.orbitContainer
import androidx.compose.runtime.Immutable
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

@Immutable
data class InitializationState(
    val status: Status = Status.Checking,
    val hasError: Boolean = false,
) {
    enum class Status {
        Checking,
        Connecting,
        CheckingServer,
        TorFailed,
        ServerFailed,
    }
}

sealed class InitializationSideEffect {
    data object NavigateToSetup : InitializationSideEffect()

    data object NavigateToReady : InitializationSideEffect()
}

@HiltViewModel
class InitializationViewModel
@Inject
constructor(
    private val settingsRepository: SettingsRepository,
    private val proxyManager: ProxyManager,
    private val videoRepository: VideoRepository,
) : ViewModel(),
    OrbitContainerHost<InitializationState, InitializationState, InitializationSideEffect> {
    override val container =
        orbitContainer<InitializationState, InitializationSideEffect>(InitializationState())

    private var initJob: Job? = null

    fun retry() {
        initJob?.cancel()
        initJob = intent {
            executeInitialization()
        }
    }

    fun checkInitialization() {
        if (initJob?.isActive == true) return
        initJob = intent {
            executeInitialization()
        }
    }

    private suspend fun Syntax<InitializationState, InitializationSideEffect>.executeInitialization() {
        if (state.hasError || state.status != InitializationState.Status.Checking) {
            reduce { state.copy(hasError = false, status = InitializationState.Status.Checking) }
        }
        val instanceUrl = settingsRepository.instanceUrlFlow.first()
        if (instanceUrl.isNone()) {
            postSideEffect(InitializationSideEffect.NavigateToSetup)
            return
        }

        val useTor = settingsRepository.useTorFlow.first()
        if (useTor) {
            reduce {
                state.copy(
                    hasError = false,
                    status = InitializationState.Status.Connecting
                )
            }

            proxyManager.start()
            val isReady = proxyManager.awaitReady(60.seconds)

            if (!isReady) {
                reduce {
                    state.copy(
                        hasError = true,
                        status = InitializationState.Status.TorFailed
                    )
                }
                return
            }
        }

        reduce { state.copy(status = InitializationState.Status.CheckingServer) }

        videoRepository.checkServerConnection().fold(
            ifLeft = { error ->
                reduce {
                    state.copy(
                        hasError = true,
                        status = InitializationState.Status.ServerFailed
                    )
                }
            },
            ifRight = {
                postSideEffect(InitializationSideEffect.NavigateToReady)
            }
        )
    }
}
