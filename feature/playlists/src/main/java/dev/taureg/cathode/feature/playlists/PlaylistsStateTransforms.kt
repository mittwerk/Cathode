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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import dev.taureg.cathode.core.domain.CathodePlaylist
import dev.taureg.cathode.core.domain.CathodeVideoDetails

/**
 * Headless `@Composable` transformation that derives [PlaylistsState] from raw playlist
 * data, active filter query, and sort order using Compose snapshot memoization.
 */
@Composable
internal fun producePlaylistsState(
    rawPlaylists: List<CathodePlaylist>,
    isLoading: Boolean,
    filterQuery: String,
    sortOrder: PlaylistSortOrder,
): PlaylistsState {
    val computedPlaylists = remember(rawPlaylists, filterQuery, sortOrder) {
        val filtered = if (filterQuery.isBlank()) {
            rawPlaylists
        } else {
            rawPlaylists.filter { it.title.contains(filterQuery, ignoreCase = true) }
        }

        when (sortOrder) {
            PlaylistSortOrder.TITLE_ASC -> filtered.sortedBy { it.title.lowercase() }
            PlaylistSortOrder.TITLE_DESC -> filtered.sortedByDescending { it.title.lowercase() }
            PlaylistSortOrder.VIDEO_COUNT_DESC -> filtered.sortedByDescending { it.videoCount }
            PlaylistSortOrder.VIDEO_COUNT_ASC -> filtered.sortedBy { it.videoCount }
        }
    }

    return PlaylistsState(
        rawPlaylists = rawPlaylists,
        playlists = computedPlaylists,
        isLoading = isLoading,
        sortOrder = sortOrder,
        filterQuery = filterQuery,
    )
}

/**
 * Headless `@Composable` transformation that derives [PlaylistDetailState] from the loaded
 * playlist, filter query, and current instance URL.
 */
@Composable
internal fun producePlaylistDetailState(
    playlist: CathodePlaylist?,
    isLoading: Boolean,
    filterQuery: String,
    instanceUrl: String?,
): PlaylistDetailState {
    val displayedVideos = remember(playlist, filterQuery) {
        val videos = playlist?.videos.orEmpty()
        if (filterQuery.isBlank()) {
            videos
        } else {
            videos.filter {
                it.title.contains(filterQuery, ignoreCase = true) ||
                    it.authorName.contains(filterQuery, ignoreCase = true)
            }
        }
    }

    return PlaylistDetailState(
        playlist = playlist,
        displayedVideos = displayedVideos,
        isLoading = isLoading,
        filterQuery = filterQuery,
        instanceUrl = instanceUrl,
    )
}

/**
 * Headless `@Composable` transformation that derives [WatchHistoryState] from watch history
 * entries and search/dialog UI inputs.
 */
@Composable
internal fun produceWatchHistoryState(
    rawVideos: List<CathodeVideoDetails>,
    isLoading: Boolean,
    searchQuery: String,
    isSearchActive: Boolean,
    showClearConfirmDialog: Boolean,
): WatchHistoryState {
    val filteredVideos = remember(rawVideos, searchQuery) {
        val trimmed = searchQuery.trim()
        if (trimmed.isEmpty()) {
            rawVideos
        } else {
            rawVideos.filter {
                it.title.contains(trimmed, ignoreCase = true) ||
                    it.authorName.contains(trimmed, ignoreCase = true) ||
                    it.description.contains(trimmed, ignoreCase = true)
            }
        }
    }

    return WatchHistoryState(
        rawVideos = rawVideos,
        videos = filteredVideos,
        isLoading = isLoading,
        searchQuery = searchQuery,
        isSearchActive = isSearchActive,
        showClearConfirmDialog = showClearConfirmDialog,
    )
}
