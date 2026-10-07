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

package dev.taureg.cathode.feature.channel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.designsystem.core.UiText
import dev.taureg.cathode.core.designsystem.core.toUiText
import dev.taureg.cathode.core.domain.CathodeVideoList
import dev.taureg.cathode.core.domain.ChannelRepository
import dev.taureg.cathode.core.domain.PlaylistRepository
import dev.taureg.cathode.core.domain.SettingsRepository
import dev.taureg.cathode.core.domain.usecases.playlist.AddVideoToPlaylistUseCase
import dev.taureg.cathode.core.domain.usecases.video.PlaybackQueueManager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer
import javax.inject.Inject

@HiltViewModel
class ChannelViewModel @Inject constructor(
    private val channelRepository: ChannelRepository,
    private val playbackQueueManager: PlaybackQueueManager,
    private val addVideoToPlaylistUseCase: AddVideoToPlaylistUseCase,
    private val settingsRepository: SettingsRepository,
) : ViewModel(),
    OrbitContainerHost<ChannelState, ChannelState, ChannelSideEffect> {

    override val container =
        orbitContainer<ChannelState, ChannelSideEffect>(ChannelState())

    private val _channelHandle = MutableStateFlow<String?>(null)
    private var loadDetailsJob: Job? = null
    private var subscriptionJob: Job? = null

    init {
        viewModelScope.launch {
            settingsRepository.instanceUrlFlow.collectLatest { optUrl ->
                val url = optUrl.getOrNull()
                intent {
                    reduce { state.copy(instanceUrl = url) }
                }
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val pagedVideos: Flow<PagingData<CathodeVideoList>> =
        _channelHandle
            .filterNotNull()
            .distinctUntilChanged()
            .flatMapLatest { handle ->
                channelRepository.getChannelVideos(handle)
            }
            .cachedIn(viewModelScope)

    fun loadChannel(channelHandle: String) {
        val isNewHandle = _channelHandle.value != channelHandle
        _channelHandle.value = channelHandle

        subscriptionJob?.cancel()
        subscriptionJob = viewModelScope.launch {
            channelRepository.observeIsSubscribed(channelHandle).collectLatest { isSub ->
                intent {
                    if (_channelHandle.value == channelHandle) {
                        reduce { state.copy(isSubscribed = isSub) }
                    }
                }
            }
        }

        loadDetailsJob?.cancel()
        loadDetailsJob = intent {
            reduce {
                state.copy(
                    channel = if (isNewHandle) null else state.channel,
                    isSubscribed = if (isNewHandle) false else state.isSubscribed,
                    isLoading = true,
                    error = null,
                )
            }
            val result = channelRepository.getChannelDetails(channelHandle)
            if (_channelHandle.value != channelHandle) return@intent
            result.fold(
                ifLeft = { appError ->
                    reduce { state.copy(isLoading = false, error = appError.toUiText()) }
                },
                ifRight = { channel ->
                    reduce {
                        state.copy(
                            channel = channel,
                            isSubscribed = state.isSubscribed || channel.isSubscribed,
                            isLoading = false,
                            error = null,
                        )
                    }
                }
            )
        }
    }

    fun toggleSubscription() = intent {
        val channel = state.channel ?: return@intent
        if (state.isSubscribing) return@intent

        reduce { state.copy(isSubscribing = true) }

        if (state.isSubscribed) {
            val result = channelRepository.unsubscribe(channel.handle)
            reduce { state.copy(isSubscribing = false) }
            result.fold(
                ifLeft = { appError ->
                    postSideEffect(ChannelSideEffect.ShowMessage(appError.toUiText()))
                },
                ifRight = {
                    postSideEffect(ChannelSideEffect.ShowMessage(UiText.StringResource(R.string.channel_unsubscribed_success)))
                }
            )
        } else {
            val result = channelRepository.subscribe(channel)
            reduce { state.copy(isSubscribing = false) }
            result.fold(
                ifLeft = { appError ->
                    postSideEffect(ChannelSideEffect.ShowMessage(appError.toUiText()))
                },
                ifRight = {
                    postSideEffect(ChannelSideEffect.ShowMessage(UiText.StringResource(R.string.channel_subscribed_success)))
                }
            )
        }
    }

    fun onVideoClick(videoUuid: String, currentQueue: List<CathodeVideoList>) = intent {
        playbackQueueManager.setQueue(currentQueue, startUuid = videoUuid)
        postSideEffect(ChannelSideEffect.NavigateToVideo(videoUuid))
    }

    fun saveToWatchLater(videoUuid: String) = intent {
        addVideoToPlaylistUseCase(PlaylistRepository.WATCH_LATER_PLAYLIST_ID, videoUuid).fold(
            ifLeft = {
                postSideEffect(ChannelSideEffect.ShowMessage(UiText.StringResource(R.string.playlists_add_failed)))
            },
            ifRight = {
                postSideEffect(ChannelSideEffect.ShowMessage(UiText.StringResource(R.string.saved_to_watch_later)))
            }
        )
    }

    fun onNavigateUp() = intent {
        postSideEffect(ChannelSideEffect.NavigateUp)
    }
}
