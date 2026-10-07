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
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.designsystem.core.UiText
import dev.taureg.cathode.core.designsystem.core.toUiText
import dev.taureg.cathode.core.domain.CathodePlaylist
import dev.taureg.cathode.core.domain.CathodeVideoList
import dev.taureg.cathode.core.domain.PlaylistRepository
import dev.taureg.cathode.core.domain.SettingsRepository
import dev.taureg.cathode.core.domain.usecases.playlist.AddVideoToPlaylistUseCase
import dev.taureg.cathode.core.domain.usecases.video.PlaybackQueueManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer
import timber.log.Timber
import javax.inject.Inject

@Immutable
data class PlaylistDetailState(
    val playlist: CathodePlaylist? = null,
    val displayedVideos: List<CathodeVideoList> = playlist?.videos.orEmpty(),
    val isLoading: Boolean = true,
    val filterQuery: String = "",
    val instanceUrl: String? = null,
)

sealed interface PlaylistDetailSideEffect {
    data class ShowMessage(val message: UiText) : PlaylistDetailSideEffect
    data class NavigateToVideo(val videoUuid: String) : PlaylistDetailSideEffect
}

@HiltViewModel
class PlaylistDetailViewModel @Inject constructor(
    private val playlistRepository: PlaylistRepository,
    private val playbackQueueManager: PlaybackQueueManager,
    private val settingsRepository: SettingsRepository,
    private val addVideoToPlaylistUseCase: AddVideoToPlaylistUseCase,
) : ViewModel(),
    OrbitContainerHost<PlaylistDetailState, PlaylistDetailState, PlaylistDetailSideEffect> {

    override val container =
        orbitContainer<PlaylistDetailState, PlaylistDetailSideEffect>(PlaylistDetailState())

    private var playlistState by mutableStateOf<CathodePlaylist?>(null)
    private var isLoadingState by mutableStateOf(true)
    private var filterQueryState by mutableStateOf("")
    private var instanceUrlState by mutableStateOf<String?>(null)

    val uiState: State<PlaylistDetailState> = transform(
        initialValue = PlaylistDetailState(),
        scope = viewModelScope,
        dispatcher = Dispatchers.Main.immediate,
    ) {
        producePlaylistDetailState(
            playlist = playlistState,
            isLoading = isLoadingState,
            filterQuery = filterQueryState,
            instanceUrl = instanceUrlState,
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
            settingsRepository.instanceUrlFlow.collectLatest { optUrl ->
                val url = optUrl.getOrNull()
                Snapshot.withMutableSnapshot {
                    instanceUrlState = url
                }
            }
        }
    }

    private var loadedPlaylistId: Long? = null
    private var loadJob: Job? = null

    fun loadPlaylist(playlistId: Long) {
        loadJob?.cancel()
        val isNewPlaylist = loadedPlaylistId != playlistId
        loadedPlaylistId = playlistId
        Snapshot.withMutableSnapshot {
            isLoadingState = true
            if (isNewPlaylist) {
                playlistState = null
                filterQueryState = ""
            }
        }

        loadJob = viewModelScope.launch {
            playlistRepository.observePlaylistDetails(playlistId)
                .catch { error ->
                    Timber.e(error, "Failed to observe playlist details for %d", playlistId)
                    Snapshot.withMutableSnapshot {
                        isLoadingState = false
                    }
                    intent {
                        postSideEffect(
                            PlaylistDetailSideEffect.ShowMessage(
                                error.toAppError().toUiText()
                            )
                        )
                    }
                }
                .collectLatest { playlist ->
                    Snapshot.withMutableSnapshot {
                        playlistState = playlist
                        isLoadingState = false
                    }
                }
        }
    }

    fun onVideoClick(videoUuid: String, currentQueue: List<CathodeVideoList>) = intent {
        playbackQueueManager.setQueue(currentQueue, startUuid = videoUuid)
        postSideEffect(PlaylistDetailSideEffect.NavigateToVideo(videoUuid))
    }

    fun setFilterQuery(query: String) {
        Snapshot.withMutableSnapshot {
            filterQueryState = query
        }
    }

    fun removeVideo(playlistId: Long, videoUuid: String) = intent {
        playlistRepository.removeVideoFromPlaylist(playlistId, videoUuid).fold(
            ifLeft = { error ->
                postSideEffect(
                    PlaylistDetailSideEffect.ShowMessage(
                        error.toUiText()
                    )
                )
            },
            ifRight = { }
        )
    }

    fun addToWatchLater(videoUuid: String) = intent {
        addVideoToPlaylistUseCase(PlaylistRepository.WATCH_LATER_PLAYLIST_ID, videoUuid).fold(
            ifLeft = { error ->
                postSideEffect(
                    PlaylistDetailSideEffect.ShowMessage(
                        error.toUiText()
                    )
                )
            },
            ifRight = {
                postSideEffect(
                    PlaylistDetailSideEffect.ShowMessage(
                        UiText.StringResource(R.string.saved_to_watch_later)
                    )
                )
            }
        )
    }
}