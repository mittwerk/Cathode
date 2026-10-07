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

package dev.taureg.cathode.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.designsystem.core.UiText
import dev.taureg.cathode.core.domain.CathodeVideoList
import dev.taureg.cathode.core.domain.PlaylistRepository
import dev.taureg.cathode.core.domain.SearchFilter
import dev.taureg.cathode.core.domain.SettingsRepository
import dev.taureg.cathode.core.domain.VideoRepository
import dev.taureg.cathode.core.domain.usecases.playlist.AddVideoToPlaylistUseCase
import dev.taureg.cathode.core.domain.usecases.video.PlaybackQueueManager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

@HiltViewModel
class SearchViewModel
@Inject
constructor(
    private val videoRepository: VideoRepository,
    private val playbackQueueManager: PlaybackQueueManager,
    private val addVideoToPlaylistUseCase: AddVideoToPlaylistUseCase,
    private val settingsRepository: SettingsRepository,
) : ViewModel(),
    OrbitContainerHost<SearchState, SearchState, SearchSideEffect> {
    override val container =
        orbitContainer<SearchState, SearchSideEffect>(SearchState())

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

    private data class SearchParams(
        val query: String,
        val filter: SearchFilter,
        val requestId: Long,
    )

    private val _searchParams = MutableStateFlow<SearchParams?>(null)
    private var searchSequence = 0L

    @OptIn(ExperimentalCoroutinesApi::class)
    val searchResults: Flow<PagingData<CathodeVideoList>> =
        _searchParams
            .flatMapLatest { params ->
                if (params == null) {
                    flowOf(PagingData.empty())
                } else {
                    videoRepository.searchVideos(params.query, params.filter)
                }
            }
            .cachedIn(viewModelScope)

    private var searchJob: Job? = null

    private fun executeSearch(query: String, filter: SearchFilter) {
        val trimmed = query.trim()
        if (trimmed.isNotBlank()) {
            _searchParams.value = SearchParams(trimmed, filter, ++searchSequence)
        }
    }

    fun onQueryChanged(query: String) {
        searchJob?.cancel()
        intent {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) {
                _searchParams.value = null
                reduce { state.copy(query = "", hasSearched = false) }
                return@intent
            }

            reduce { state.copy(query = query) }

            searchJob = viewModelScope.launch {
                delay(400.milliseconds)
                intent {
                    if (state.query.trim() == trimmed) {
                        executeSearch(trimmed, state.filter)
                        reduce { state.copy(hasSearched = true) }
                    }
                }
            }
        }
    }

    fun onSearch(query: String) =
        intent {
            searchJob?.cancel()
            val trimmed = query.trim()
            if (trimmed.isNotBlank()) {
                executeSearch(trimmed, state.filter)
                reduce { state.copy(query = query, hasSearched = true) }
            }
        }

    fun toggleFilterSheet() =
        intent {
            reduce { state.copy(showFilterSheet = !state.showFilterSheet) }
        }

    fun onFilterChanged(filter: SearchFilter) =
        intent {
            searchJob?.cancel()
            reduce { state.copy(filter = filter, showFilterSheet = false) }
            if (state.query.isNotBlank()) {
                executeSearch(state.query.trim(), filter)
                reduce { state.copy(hasSearched = true) }
            }
        }

    fun onVideoClick(videoUuid: String, currentQueue: List<CathodeVideoList>) =
        intent {
            playbackQueueManager.setQueue(currentQueue, startUuid = videoUuid)
            postSideEffect(SearchSideEffect.NavigateToPlayer(videoUuid))
        }

    fun onBackClick() =
        intent {
            postSideEffect(SearchSideEffect.NavigateBack)
        }

    fun saveToWatchLater(videoUuid: String) =
        intent {
            addVideoToPlaylistUseCase(PlaylistRepository.WATCH_LATER_PLAYLIST_ID, videoUuid).fold(
                ifLeft = {
                    postSideEffect(SearchSideEffect.ShowMessage(UiText.StringResource(R.string.playlists_add_failed)))
                },
                ifRight = {
                    postSideEffect(SearchSideEffect.ShowMessage(UiText.StringResource(R.string.saved_to_watch_later)))
                }
            )
        }
}
