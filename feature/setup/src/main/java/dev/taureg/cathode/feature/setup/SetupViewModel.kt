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

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.taureg.cathode.core.domain.SettingsRepository
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer
import javax.inject.Inject

@HiltViewModel
class SetupViewModel
@Inject
constructor(
    private val settingsRepository: SettingsRepository,
) : ViewModel(),
    OrbitContainerHost<SetupState, SetupState, SetupSideEffect> {
    override val container = orbitContainer<SetupState, SetupSideEffect>(SetupState())

    init {
        viewModelScope.launch {
            settingsRepository.useTorFlow.collectLatest { useTor ->
                intent {
                    reduce { state.copy(useTor = useTor) }
                }
            }
        }
    }

    fun onUrlChanged(url: String) =
        intent {
            reduce { state.copy(instanceUrl = url, isError = false) }
        }

    fun onUseTorChanged(enabled: Boolean) =
        intent {
            if (state.isLoading) return@intent
            settingsRepository.setUseTor(enabled)
        }

    fun onSaveClicked() =
        intent {
            if (state.isLoading) return@intent
            reduce { state.copy(isLoading = true, isError = false) }

            settingsRepository.validateAndSetInstanceUrl(state.instanceUrl).fold(
                ifLeft = {
                    reduce { state.copy(isLoading = false, isError = true) }
                },
                ifRight = {
                    reduce { state.copy(isLoading = false) }
                    postSideEffect(SetupSideEffect.SetupComplete)
                },
            )
        }
}
