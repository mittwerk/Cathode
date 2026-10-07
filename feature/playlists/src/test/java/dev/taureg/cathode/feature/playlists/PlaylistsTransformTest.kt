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

import androidx.appstate.transform.testing.transformTest
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.taureg.cathode.core.domain.CathodePlaylist
import dev.taureg.cathode.core.domain.CathodeVideoDetails
import dev.taureg.cathode.core.domain.CathodeVideoList
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlaylistsTransformTest {

    @Test
    fun `producePlaylistsState reactively filters and sorts playlists`() = transformTest {
        val rawPlaylists = listOf(
            CathodePlaylist(1L, "Zebra Videos", "Z", false, 2, emptyList()),
            CathodePlaylist(2L, "Alpha Linux", "A", true, 10, emptyList()),
            CathodePlaylist(3L, "Beta Music", "B", true, 5, emptyList()),
        )

        var playlistsInput by mutableStateOf(rawPlaylists)
        var isLoadingInput by mutableStateOf(false)
        var filterQueryInput by mutableStateOf("")
        var sortOrderInput by mutableStateOf(PlaylistSortOrder.TITLE_ASC)

        val transformScope = TransformScope()
        val uiState = transformScope.launchTransform(PlaylistsState()) {
            producePlaylistsState(
                rawPlaylists = playlistsInput,
                isLoading = isLoadingInput,
                filterQuery = filterQueryInput,
                sortOrder = sortOrderInput,
            )
        }
        backgroundScope.launch(testDispatcher) { with(transformScope) { run() } }
        advance()

        assertFalse(uiState.value.isLoading)
        assertEquals(
            listOf("Alpha Linux", "Beta Music", "Zebra Videos"),
            uiState.value.playlists.map { it.title },
        )

        sortOrderInput = PlaylistSortOrder.VIDEO_COUNT_DESC
        advance()
        assertEquals(
            listOf("Alpha Linux", "Beta Music", "Zebra Videos"),
            uiState.value.playlists.map { it.title },
        )

        sortOrderInput = PlaylistSortOrder.VIDEO_COUNT_ASC
        advance()
        assertEquals(
            listOf("Zebra Videos", "Beta Music", "Alpha Linux"),
            uiState.value.playlists.map { it.title },
        )

        filterQueryInput = "linux"
        advance()
        assertEquals(listOf("Alpha Linux"), uiState.value.playlists.map { it.title })

        playlistsInput = emptyList()
        isLoadingInput = true
        advance()
        assertTrue(uiState.value.isLoading)
        assertTrue(uiState.value.playlists.isEmpty())

        uiState.dispose()
    }

    @Test
    fun `producePlaylistDetailState reactively filters videos by title or author`() = transformTest {
        val videos = listOf(
            CathodeVideoList(1, "u1", "Compose Basics", "/t1.jpg", "Alice", null, "05:00", "100", "2026-01-01"),
            CathodeVideoList(2, "u2", "Linux Kernel", "/t2.jpg", "Bob", null, "15:00", "500", "2026-01-02"),
        )
        val playlist = CathodePlaylist(10L, "Tech", null, true, 2, videos)

        var playlistInput by mutableStateOf<CathodePlaylist?>(playlist)
        var isLoadingInput by mutableStateOf(false)
        var filterQueryInput by mutableStateOf("")
        var instanceUrlInput by mutableStateOf<String?>("https://example.org")

        val transformScope = TransformScope()
        val uiState = transformScope.launchTransform(PlaylistDetailState()) {
            producePlaylistDetailState(
                playlist = playlistInput,
                isLoading = isLoadingInput,
                filterQuery = filterQueryInput,
                instanceUrl = instanceUrlInput,
            )
        }
        backgroundScope.launch(testDispatcher) { with(transformScope) { run() } }
        advance()

        assertEquals(2, uiState.value.displayedVideos.size)
        assertEquals("https://example.org", uiState.value.instanceUrl)

        filterQueryInput = "bob"
        advance()
        assertEquals(listOf("u2"), uiState.value.displayedVideos.map { it.uuid })

        filterQueryInput = ""
        instanceUrlInput = "https://other.onion"
        advance()
        assertEquals(2, uiState.value.displayedVideos.size)
        assertEquals("https://other.onion", uiState.value.instanceUrl)

        uiState.dispose()
    }

    @Test
    fun `produceWatchHistoryState reactively filters history and tracks dialog state`() = transformTest {
        val history = listOf(
            CathodeVideoDetails(
                id = 1,
                uuid = "h1",
                title = "PeerTube Federation",
                description = "ActivityPub overview",
                durationText = "12:00",
                viewsCount = "300",
                publishedAt = "2026-02-01",
                authorName = "Framasoft",
                authorAvatarUrl = null,
                thumbnailUrl = "/h1.jpg",
                streamUrl = "/h1.m3u8",
            ),
            CathodeVideoDetails(
                id = 2,
                uuid = "h2",
                title = "Tor Routing",
                description = "Onion services",
                durationText = "08:00",
                viewsCount = "120",
                publishedAt = "2026-02-02",
                authorName = "Privacy Lab",
                authorAvatarUrl = null,
                thumbnailUrl = "/h2.jpg",
                streamUrl = "/h2.m3u8",
            ),
        )

        var rawVideosInput by mutableStateOf(history)
        var searchQueryInput by mutableStateOf("")
        var isSearchActiveInput by mutableStateOf(false)
        var showClearDialogInput by mutableStateOf(false)

        val transformScope = TransformScope()
        val uiState = transformScope.launchTransform(WatchHistoryState()) {
            produceWatchHistoryState(
                rawVideos = rawVideosInput,
                isLoading = false,
                searchQuery = searchQueryInput,
                isSearchActive = isSearchActiveInput,
                showClearConfirmDialog = showClearDialogInput,
            )
        }
        backgroundScope.launch(testDispatcher) { with(transformScope) { run() } }
        advance()

        assertEquals(2, uiState.value.videos.size)

        isSearchActiveInput = true
        searchQueryInput = "activitypub"
        advance()
        assertTrue(uiState.value.isSearchActive)
        assertEquals(listOf("h1"), uiState.value.videos.map { it.uuid })

        showClearDialogInput = true
        advance()
        assertTrue(uiState.value.showClearConfirmDialog)

        uiState.dispose()
    }
}
