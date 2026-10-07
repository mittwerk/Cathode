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

package dev.taureg.cathode.feature.channel.subscriptions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import arrow.core.Either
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer
import javax.inject.Inject

@HiltViewModel
class SubscriptionsViewModel @Inject constructor(
    private val channelRepository: ChannelRepository,
    private val playbackQueueManager: PlaybackQueueManager,
    private val addVideoToPlaylistUseCase: AddVideoToPlaylistUseCase,
    private val settingsRepository: SettingsRepository,
) : ViewModel(),
    OrbitContainerHost<SubscriptionsState, SubscriptionsState, SubscriptionsSideEffect> {

    override val container =
        orbitContainer<SubscriptionsState, SubscriptionsSideEffect>(SubscriptionsState())

    val pagedVideos: Flow<PagingData<CathodeVideoList>> =
        channelRepository.getSubscriptionVideos().cachedIn(viewModelScope)

    init {
        viewModelScope.launch {
            channelRepository.observeSubscriptions().collectLatest { subs ->
                intent {
                    reduce { state.copy(subscriptions = subs, isLoading = false) }
                }
            }
        }

        viewModelScope.launch {
            settingsRepository.instanceUrlFlow.collectLatest { optUrl ->
                val url = optUrl.getOrNull()
                intent {
                    reduce { state.copy(instanceUrl = url) }
                }
            }
        }

        viewModelScope.launch {
            settingsRepository.userTokenFlow.collectLatest { optToken ->
                val loggedIn = optToken.getOrNull() != null
                intent {
                    reduce { state.copy(isLoggedIn = loggedIn) }
                }
            }
        }
    }

    fun syncSubscriptions() = intent {
        if (state.isSyncing || !state.isLoggedIn) {
            return@intent
        }
        reduce { state.copy(isSyncing = true, error = null) }
        channelRepository.syncSubscriptions().fold(
            ifLeft = { err ->
                reduce { state.copy(isSyncing = false, error = err.toUiText()) }
                postSideEffect(SubscriptionsSideEffect.ShowMessage(err.toUiText()))
            },
            ifRight = {
                reduce { state.copy(isSyncing = false) }
                postSideEffect(SubscriptionsSideEffect.ShowMessage(UiText.StringResource(R.string.subscriptions_sync_success)))
            }
        )
    }

    fun onChannelClick(channelHandle: String) = intent {
        postSideEffect(SubscriptionsSideEffect.NavigateToChannel(channelHandle))
    }

    fun onVideoClick(videoUuid: String, queue: List<CathodeVideoList>) = intent {
        playbackQueueManager.setQueue(queue, videoUuid)
        postSideEffect(SubscriptionsSideEffect.NavigateToVideo(videoUuid))
    }

    fun onSaveToWatchLater(videoUuid: String) = intent {
        val result =
            addVideoToPlaylistUseCase(PlaylistRepository.WATCH_LATER_PLAYLIST_ID, videoUuid)
        when (result) {
            is Either.Left -> postSideEffect(SubscriptionsSideEffect.ShowMessage(result.value.toUiText()))
            is Either.Right -> postSideEffect(
                SubscriptionsSideEffect.ShowMessage(UiText.StringResource(R.string.saved_to_watch_later))
            )
        }
    }

    fun onNavigateBack() = intent {
        postSideEffect(SubscriptionsSideEffect.NavigateBack)
    }
}
