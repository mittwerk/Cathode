/*
 * Copyright (c) 2025-2026 mittwerk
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

package dev.taureg.cathode.feature.videolist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.cachedIn
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.designsystem.core.UiText
import dev.taureg.cathode.core.domain.CathodeVideoList
import dev.taureg.cathode.core.domain.PlaylistRepository
import dev.taureg.cathode.core.domain.SettingsRepository
import dev.taureg.cathode.core.domain.VideoRepository
import dev.taureg.cathode.core.domain.usecases.playlist.AddVideoToPlaylistUseCase
import dev.taureg.cathode.core.domain.usecases.video.PlaybackQueueManager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer
import javax.inject.Inject

@HiltViewModel
class VideoListViewModel
@Inject
constructor(
    private val videoRepository: VideoRepository,
    private val playbackQueueManager: PlaybackQueueManager,
    private val addVideoToPlaylistUseCase: AddVideoToPlaylistUseCase,
    private val settingsRepository: SettingsRepository,
) : ViewModel(),
    OrbitContainerHost<VideoListState, VideoListState, VideoListSideEffect> {
    override val container =
        orbitContainer<VideoListState, VideoListSideEffect>(VideoListState())

    init {
        viewModelScope.launch {
            settingsRepository.instanceUrlFlow.collectLatest { optUrl ->
                val url = optUrl.getOrNull()
                intent {
                    reduce { state.copy(instanceUrl = url) }
                }
            }
        }
        viewModelScope.launch {
            settingsRepository.useTorFlow.collectLatest { enabled ->
                intent {
                    reduce { state.copy(isTorEnabled = enabled) }
                }
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val pagedVideos = settingsRepository.instanceUrlFlow
        .distinctUntilChanged()
        .flatMapLatest { videoRepository.getTrendingVideos() }
        .cachedIn(viewModelScope)

    fun onVideoClick(videoUuid: String, currentQueue: List<CathodeVideoList>) =
        intent {
            playbackQueueManager.setQueue(currentQueue, startUuid = videoUuid)
            postSideEffect(VideoListSideEffect.NavigateToPlayer(videoUuid))
        }

    fun onSearchClick() =
        intent {
            postSideEffect(VideoListSideEffect.NavigateToSearch)
        }

    fun onSettingsClick() =
        intent {
            postSideEffect(VideoListSideEffect.NavigateToSettings)
        }

    fun onPlaylistsClick() =
        intent {
            postSideEffect(VideoListSideEffect.NavigateToPlaylists)
        }

    fun onSubscriptionsClick() =
        intent {
            postSideEffect(VideoListSideEffect.NavigateToSubscriptions)
        }

    fun saveToWatchLater(videoUuid: String) =
        intent {
            addVideoToPlaylistUseCase(PlaylistRepository.WATCH_LATER_PLAYLIST_ID, videoUuid).fold(
                ifLeft = {
                    postSideEffect(VideoListSideEffect.ShowMessage(UiText.StringResource(R.string.playlists_add_failed)))
                },
                ifRight = {
                    postSideEffect(VideoListSideEffect.ShowMessage(UiText.StringResource(R.string.saved_to_watch_later)))
                }
            )
        }
}
