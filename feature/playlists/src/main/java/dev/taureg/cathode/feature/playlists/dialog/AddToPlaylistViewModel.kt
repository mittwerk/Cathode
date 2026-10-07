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

package dev.taureg.cathode.feature.playlists.dialog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.taureg.cathode.core.common.toAppError
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.designsystem.core.UiText
import dev.taureg.cathode.core.designsystem.core.toUiText
import dev.taureg.cathode.core.domain.CathodePlaylist
import dev.taureg.cathode.core.domain.PlaylistRepository
import dev.taureg.cathode.core.domain.usecases.playlist.AddVideoToPlaylistUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import org.orbitmvi.orbit.OrbitContainerHost
import androidx.compose.runtime.Immutable
import org.orbitmvi.orbit.viewmodel.orbitContainer
import timber.log.Timber
import javax.inject.Inject

@Immutable
data class AddToPlaylistState(
    val playlists: List<CathodePlaylist> = emptyList(),
    val isLoading: Boolean = true,
    val selectedVideoUuid: String? = null,
    val videoInPlaylistMap: Map<Long, Boolean> = emptyMap(),
)

sealed interface AddToPlaylistSideEffect {
    data class ShowMessage(val message: UiText) : AddToPlaylistSideEffect
    data object Dismiss : AddToPlaylistSideEffect
}

@HiltViewModel
class AddToPlaylistViewModel @Inject constructor(
    private val playlistRepository: PlaylistRepository,
    private val addVideoToPlaylistUseCase: AddVideoToPlaylistUseCase,
) : ViewModel(),
    OrbitContainerHost<AddToPlaylistState, AddToPlaylistState, AddToPlaylistSideEffect> {

    override val container =
        orbitContainer<AddToPlaylistState, AddToPlaylistSideEffect>(AddToPlaylistState())

    private val _selectedVideoUuid = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val playlistIdsFlow =
        _selectedVideoUuid.flatMapLatest { uuid ->
            if (uuid == null) {
                flowOf(emptyList())
            } else {
                playlistRepository.observePlaylistIdsForVideo(uuid)
            }
        }

    init {
        viewModelScope.launch {
            combine(
                playlistRepository.observeAllPlaylists(),
                playlistIdsFlow,
                _selectedVideoUuid,
            ) { playlists, containedIds, selectedUuid ->
                val idSet = containedIds.toSet()
                val membership =
                    if (selectedUuid != null) {
                        playlists.associate { it.id to (it.id in idSet) }
                    } else {
                        emptyMap()
                    }
                Triple(playlists, membership, selectedUuid)
            }
                .catch { error ->
                    Timber.e(error, "Failed to observe playlists")
                    intent {
                        reduce { state.copy(isLoading = false) }
                        postSideEffect(
                            AddToPlaylistSideEffect.ShowMessage(error.toAppError().toUiText())
                        )
                    }
                }
                .collectLatest { (playlists, membership, selectedUuid) ->
                    intent {
                        reduce {
                            state.copy(
                                playlists = playlists,
                                isLoading = false,
                                selectedVideoUuid = selectedUuid,
                                videoInPlaylistMap = membership
                            )
                        }
                    }
                }
        }
    }

    fun setVideoUuid(uuid: String) = intent {
        if (_selectedVideoUuid.value == uuid) return@intent
        _selectedVideoUuid.value = uuid
        reduce {
            state.copy(selectedVideoUuid = uuid)
        }
    }

    fun createPlaylist(title: String, description: String? = null) = intent {
        val trimmedTitle = title.trim()
        if (trimmedTitle.isBlank()) return@intent

        playlistRepository.createPlaylist(
            title = trimmedTitle,
            description = description?.trim()?.takeIf { it.isNotBlank() }
        ).fold(
            ifLeft = { error ->
                postSideEffect(
                    AddToPlaylistSideEffect.ShowMessage(
                        error.toUiText()
                    )
                )
            },
            ifRight = { }
        )
    }

    fun toggleVideoInPlaylist(playlistId: Long, isAdding: Boolean) = intent {
        val videoUuid = state.selectedVideoUuid ?: return@intent

        reduce {
            state.copy(
                videoInPlaylistMap = state.videoInPlaylistMap + (playlistId to isAdding)
            )
        }

        val result = if (isAdding) {
            addVideoToPlaylistUseCase(playlistId, videoUuid)
        } else {
            playlistRepository.removeVideoFromPlaylist(playlistId, videoUuid)
        }

        result.fold(
            ifLeft = {
                reduce {
                    state.copy(
                        videoInPlaylistMap = state.videoInPlaylistMap + (playlistId to !isAdding)
                    )
                }
                val errorMsg =
                    if (isAdding) R.string.playlists_add_failed else R.string.playlists_remove_failed
                postSideEffect(AddToPlaylistSideEffect.ShowMessage(UiText.StringResource(errorMsg)))
            },
            ifRight = {
                val successMsg =
                    if (isAdding) R.string.playlists_added else R.string.playlists_removed
                postSideEffect(AddToPlaylistSideEffect.ShowMessage(UiText.StringResource(successMsg)))
            }
        )
    }
}