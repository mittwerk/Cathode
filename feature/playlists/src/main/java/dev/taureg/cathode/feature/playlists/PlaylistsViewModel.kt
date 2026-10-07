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

package dev.taureg.cathode.feature.playlists

import androidx.appstate.transform.transform
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.taureg.cathode.core.common.toAppError
import dev.taureg.cathode.core.designsystem.core.UiText
import dev.taureg.cathode.core.designsystem.core.toUiText
import dev.taureg.cathode.core.domain.CathodePlaylist
import dev.taureg.cathode.core.domain.PlaylistId
import dev.taureg.cathode.core.domain.PlaylistRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer
import timber.log.Timber
import javax.inject.Inject

enum class PlaylistSortOrder {
    TITLE_ASC, TITLE_DESC, VIDEO_COUNT_DESC, VIDEO_COUNT_ASC
}

@Immutable
data class PlaylistsState(
    val rawPlaylists: List<CathodePlaylist> = emptyList(),
    val playlists: List<CathodePlaylist> = emptyList(),
    val isLoading: Boolean = true,
    val sortOrder: PlaylistSortOrder = PlaylistSortOrder.TITLE_ASC,
    val filterQuery: String = ""
)

sealed interface PlaylistsSideEffect {
    data class NavigateToPlaylist(val playlistId: Long) : PlaylistsSideEffect
    data class ShowMessage(val message: UiText) : PlaylistsSideEffect
}

@HiltViewModel
class PlaylistsViewModel @Inject constructor(
    private val playlistRepository: PlaylistRepository
) : ViewModel(), OrbitContainerHost<PlaylistsState, PlaylistsState, PlaylistsSideEffect> {

    override val container = orbitContainer<PlaylistsState, PlaylistsSideEffect>(PlaylistsState())

    private var rawPlaylistsState by mutableStateOf<List<CathodePlaylist>>(emptyList())
    private var isLoadingState by mutableStateOf(true)
    private var sortOrderState by mutableStateOf(PlaylistSortOrder.TITLE_ASC)
    private var filterQueryState by mutableStateOf("")

    val uiState: State<PlaylistsState> = transform(
        initialValue = PlaylistsState(),
        scope = viewModelScope,
        dispatcher = Dispatchers.Main.immediate,
    ) {
        producePlaylistsState(
            rawPlaylists = rawPlaylistsState,
            isLoading = isLoadingState,
            filterQuery = filterQueryState,
            sortOrder = sortOrderState,
        )
    }

    init {
        viewModelScope.launch {
            snapshotFlow { uiState.value }
                .distinctUntilChanged()
                .collectLatest { computedState ->
                    intent {
                        reduce { computedState }
                    }
                }
        }
        viewModelScope.launch {
            playlistRepository.observeAllPlaylists()
                .catch { error ->
                    Timber.e(error, "Failed to observe playlists")
                    Snapshot.withMutableSnapshot {
                        isLoadingState = false
                    }
                    intent {
                        postSideEffect(
                            PlaylistsSideEffect.ShowMessage(
                                error.toAppError().toUiText()
                            )
                        )
                    }
                }
                .collectLatest { playlists ->
                    Snapshot.withMutableSnapshot {
                        rawPlaylistsState = playlists
                        isLoadingState = false
                    }
                }
        }
    }

    fun onPlaylistClick(playlistId: Long) = intent {
        postSideEffect(PlaylistsSideEffect.NavigateToPlaylist(playlistId))
    }

    fun setSortOrder(order: PlaylistSortOrder) {
        Snapshot.withMutableSnapshot {
            sortOrderState = order
        }
    }

    fun setFilterQuery(query: String) {
        Snapshot.withMutableSnapshot {
            filterQueryState = query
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
                    PlaylistsSideEffect.ShowMessage(
                        error.toUiText()
                    )
                )
            },
            ifRight = { }
        )
    }

    fun deletePlaylist(playlistId: Long) = intent {
        if (PlaylistId(playlistId).isWatchLater) return@intent

        playlistRepository.deletePlaylist(playlistId).fold(
            ifLeft = { error ->
                postSideEffect(
                    PlaylistsSideEffect.ShowMessage(
                        error.toUiText()
                    )
                )
            },
            ifRight = { }
        )
    }
}