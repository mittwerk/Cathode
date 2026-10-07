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
import arrow.core.Either
import arrow.core.Some
import dev.taureg.cathode.core.domain.CathodePlaylist
import dev.taureg.cathode.core.domain.CathodeVideoList
import dev.taureg.cathode.core.domain.PlaylistRepository
import dev.taureg.cathode.core.domain.SettingsRepository
import dev.taureg.cathode.core.domain.usecases.playlist.AddVideoToPlaylistUseCase
import dev.taureg.cathode.core.domain.usecases.video.PlaybackQueueManager
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@OptIn(ExperimentalCoroutinesApi::class)
class PlaylistDetailViewModelTest {
    private val playlistRepository = mockk<PlaylistRepository>()
    private val playbackQueueManager =
        mockk<PlaybackQueueManager>(relaxed = true)
    private val settingsRepository =
        mockk<SettingsRepository>(relaxed = true)
    private val addVideoToPlaylistUseCase =
        mockk<AddVideoToPlaylistUseCase>(relaxed = true)
    private lateinit var classUnderTest: PlaylistDetailViewModel
    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)

        every { settingsRepository.instanceUrlFlow } returns flowOf(Some("https://peertube.example.com"))
        coEvery { addVideoToPlaylistUseCase.invoke(any(), any()) } returns Either.Right(Unit)

        val testVideos = listOf(
            CathodeVideoList(
                1,
                "uuid_1",
                "Video 1",
                "thumb1",
                "Author 1",
                null,
                "00:10",
                "10",
                "2024"
            ),
            CathodeVideoList(
                2,
                "uuid_2",
                "Video 2",
                "thumb2",
                "Author 2",
                null,
                "00:20",
                "20",
                "2024"
            )
        )

        every { playlistRepository.observePlaylistDetails(1L) } returns flowOf(
            CathodePlaylist(1L, "Playlist 1", "Desc 1", true, 2, testVideos)
        )

        classUnderTest = PlaylistDetailViewModel(
            playlistRepository,
            playbackQueueManager,
            settingsRepository,
            addVideoToPlaylistUseCase
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `loadPlaylist loads playlist details correctly`() = runTest {
        classUnderTest.container.stateFlow.test {
            val initialState = awaitItem()
            assertEquals(true, initialState.isLoading)

            classUnderTest.loadPlaylist(1L)

            val loadedState = awaitItem()
            assertEquals(false, loadedState.isLoading)
            assertEquals("Playlist 1", loadedState.playlist?.title)
            assertEquals(2, loadedState.playlist?.videos?.size)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `removeVideo calls repository with playlistId and videoUuid`() = runTest {
        coEvery {
            playlistRepository.removeVideoFromPlaylist(
                1L,
                "video-1"
            )
        } returns Either.Right(Unit)

        classUnderTest.removeVideo(1L, "video-1")

        coVerify { playlistRepository.removeVideoFromPlaylist(1L, "video-1") }
    }

    @Test
    fun `setFilterQuery filters videos by title or author name`() = runTest {
        classUnderTest.loadPlaylist(1L)

        classUnderTest.container.stateFlow.test {
            var state = awaitItem()
            while (state.playlist?.videos?.size != 2) {
                state = awaitItem()
            }

            classUnderTest.setFilterQuery("Video 1")

            val filteredState = awaitItem()
            assertEquals("Video 1", filteredState.filterQuery)
            assertEquals(1, filteredState.displayedVideos.size)
            assertEquals("Video 1", filteredState.displayedVideos.first().title)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `setFilterQuery with blank query preserves all videos`() = runTest {
        classUnderTest.loadPlaylist(1L)

        classUnderTest.container.stateFlow.test {
            var state = awaitItem()
            while (state.playlist?.videos?.size != 2) {
                state = awaitItem()
            }

            classUnderTest.setFilterQuery("Video 1")
            awaitItem() // filtered

            classUnderTest.setFilterQuery("")
            val resetState = awaitItem()
            assertEquals("", resetState.filterQuery)
            assertEquals(2, resetState.playlist?.videos?.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `onVideoClick sets playback queue in playbackQueueManager and posts NavigateToVideo`() =
        runTest {
            val testVideos = listOf(
                CathodeVideoList(
                    1,
                    "uuid_1",
                    "Video 1",
                    "thumb1",
                    "Author 1",
                    null,
                    "00:10",
                    "10",
                    "2024"
                )
            )

            classUnderTest.container.sideEffectFlow.test {
                classUnderTest.onVideoClick("uuid_1", testVideos)
                testDispatcher.scheduler.advanceUntilIdle()

                io.mockk.verify { playbackQueueManager.setQueue(testVideos, startUuid = "uuid_1") }
                val effect = awaitItem()
                assertEquals(PlaylistDetailSideEffect.NavigateToVideo("uuid_1"), effect)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `addToWatchLater delegates to addVideoToPlaylistUseCase`() = runTest {
        classUnderTest.addToWatchLater("uuid_test")
        testScheduler.advanceUntilIdle()

        coVerify(timeout = 2000) {
            addVideoToPlaylistUseCase.invoke(
                PlaylistRepository.WATCH_LATER_PLAYLIST_ID,
                "uuid_test"
            )
        }
    }

    @Test
    fun `instanceUrl is populated from settingsRepository`() = runTest {
        classUnderTest.container.stateFlow.test {
            val state = awaitItem()
            assertEquals("https://peertube.example.com", state.instanceUrl)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
