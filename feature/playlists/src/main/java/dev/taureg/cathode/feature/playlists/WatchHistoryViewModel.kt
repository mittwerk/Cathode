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
import dev.taureg.cathode.core.domain.CathodeVideoDetails
import dev.taureg.cathode.core.domain.VideoRepository
import dev.taureg.cathode.core.domain.toCathodeVideoList
import dev.taureg.cathode.core.domain.usecases.video.PlaybackQueueManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class WatchHistoryViewModel @Inject constructor(
    private val videoRepository: VideoRepository,
    private val playbackQueueManager: PlaybackQueueManager,
) : ViewModel(), OrbitContainerHost<WatchHistoryState, WatchHistoryState, WatchHistorySideEffect> {

    override val container =
        orbitContainer<WatchHistoryState, WatchHistorySideEffect>(WatchHistoryState())

    private var rawVideosState by mutableStateOf<List<CathodeVideoDetails>>(emptyList())
    private var isLoadingState by mutableStateOf(true)
    private var searchQueryState by mutableStateOf("")
    private var isSearchActiveState by mutableStateOf(false)
    private var showClearConfirmDialogState by mutableStateOf(false)

    val uiState: State<WatchHistoryState> = transform(
        initialValue = WatchHistoryState(),
        scope = viewModelScope,
        dispatcher = Dispatchers.Main.immediate,
    ) {
        produceWatchHistoryState(
            rawVideos = rawVideosState,
            isLoading = isLoadingState,
            searchQuery = searchQueryState,
            isSearchActive = isSearchActiveState,
            showClearConfirmDialog = showClearConfirmDialogState,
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
            videoRepository.observeWatchHistory()
                .catch { error ->
                    Timber.e(error, "Failed to observe watch history")
                    Snapshot.withMutableSnapshot {
                        isLoadingState = false
                    }
                    intent {
                        postSideEffect(
                            WatchHistorySideEffect.ShowToast(
                                error.toAppError().toUiText()
                            )
                        )
                    }
                }
                .collectLatest { history ->
                    Snapshot.withMutableSnapshot {
                        rawVideosState = history
                        isLoadingState = false
                    }
                }
        }
    }

    fun setSearchQuery(query: String) {
        Snapshot.withMutableSnapshot {
            searchQueryState = query
        }
    }

    fun setSearchActive(active: Boolean) {
        Snapshot.withMutableSnapshot {
            isSearchActiveState = active
            if (!active) {
                searchQueryState = ""
            }
        }
    }

    fun showClearDialog() {
        Snapshot.withMutableSnapshot {
            showClearConfirmDialogState = true
        }
    }

    fun dismissClearDialog() {
        Snapshot.withMutableSnapshot {
            showClearConfirmDialogState = false
        }
    }

    fun clearHistory() = intent {
        Snapshot.withMutableSnapshot {
            showClearConfirmDialogState = false
        }
        videoRepository.clearWatchHistory().fold(
            ifLeft = { error ->
                postSideEffect(WatchHistorySideEffect.ShowToast(error.toUiText()))
            },
            ifRight = {
                postSideEffect(
                    WatchHistorySideEffect.ShowToast(
                        UiText.StringResource(R.string.watch_history_cleared)
                    )
                )
            },
        )
    }

    fun removeFromHistory(uuid: String) = intent {
        videoRepository.removeFromWatchHistory(uuid).fold(
            ifLeft = { error ->
                postSideEffect(WatchHistorySideEffect.ShowToast(error.toUiText()))
            },
            ifRight = {
                postSideEffect(
                    WatchHistorySideEffect.ShowToast(
                        UiText.StringResource(R.string.watch_history_item_removed)
                    )
                )
            },
        )
    }

    fun playVideo(video: CathodeVideoDetails) = intent {
        val historyAsQueue = uiState.value.videos.map { it.toCathodeVideoList() }
        playbackQueueManager.setQueue(historyAsQueue, startUuid = video.uuid)
        postSideEffect(WatchHistorySideEffect.NavigateToVideo(video.uuid))
    }
}
