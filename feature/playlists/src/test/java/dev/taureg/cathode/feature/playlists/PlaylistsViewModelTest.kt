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

import app.cash.turbine.test
import dev.taureg.cathode.core.domain.CathodePlaylist
import dev.taureg.cathode.core.domain.PlaylistRepository
import dev.taureg.cathode.core.domain.testing.FakePlaylistRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.time.Duration.Companion.milliseconds

@RunWith(RobolectricTestRunner::class)
@OptIn(ExperimentalCoroutinesApi::class)
class PlaylistsViewModelTest {
    private val playlistRepository = FakePlaylistRepository()
    private lateinit var classUnderTest: PlaylistsViewModel
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)

        playlistRepository.setPlaylists(
            listOf(
                CathodePlaylist(
                    PlaylistRepository.WATCH_LATER_PLAYLIST_ID,
                    "Playlist 1",
                    "Desc 1",
                    true,
                    0,
                    emptyList()
                ),
                CathodePlaylist(2L, "Playlist 2", "Desc 2", true, 0, emptyList())
            )
        )

        classUnderTest = PlaylistsViewModel(playlistRepository)
        testDispatcher.scheduler.advanceUntilIdle()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial state loads playlists`() = runTest(testDispatcher) {
        classUnderTest.container.stateFlow.test {
            val initialState = awaitItem()
            val loadedState = if (initialState.isLoading) awaitItem() else initialState

            assertEquals(false, loadedState.isLoading)
            assertEquals(2, loadedState.playlists.size)
            assertEquals("Playlist 1", loadedState.playlists[0].title)
            assertEquals("Playlist 2", loadedState.playlists[1].title)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `createPlaylist calls repository with title and description`() = runTest(testDispatcher) {
        classUnderTest.createPlaylist("Favorites", "My favorites")
        withTimeout(2000.milliseconds) {
            while (playlistRepository.playlists.values.none { it.title == "Favorites" }) {
                delay(20.milliseconds)
            }
        }

        val created = playlistRepository.playlists.values.find { it.title == "Favorites" }
        assertNotNull(created)
        assertEquals("Favorites", created?.title)
        assertEquals("My favorites", created?.description)
    }

    @Test
    fun `deletePlaylist calls repository with playlistId`() = runTest(testDispatcher) {
        classUnderTest.deletePlaylist(2L)
        withTimeout(2000.milliseconds) {
            while (playlistRepository.playlists[2L] != null) {
                delay(20.milliseconds)
            }
        }

        val remaining = playlistRepository.playlists[2L]
        assertNull(remaining)
    }

    @Test
    fun `deletePlaylist ignores WATCH_LATER_PLAYLIST_ID`() = runTest(testDispatcher) {
        classUnderTest.deletePlaylist(PlaylistRepository.WATCH_LATER_PLAYLIST_ID)
        advanceUntilIdle()

        val watchLater = playlistRepository.playlists[PlaylistRepository.WATCH_LATER_PLAYLIST_ID]
        assertNotNull(watchLater)
    }

    @Test
    fun `onPlaylistClick posts NavigateToPlaylist side effect`() = runTest(testDispatcher) {
        classUnderTest.container.sideEffectFlow.test {
            classUnderTest.onPlaylistClick(42L)
            val effect = awaitItem()
            assertEquals(PlaylistsSideEffect.NavigateToPlaylist(42L), effect)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
