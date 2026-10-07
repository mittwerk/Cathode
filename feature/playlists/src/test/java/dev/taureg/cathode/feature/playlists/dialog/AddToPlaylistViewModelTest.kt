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

package dev.taureg.cathode.feature.playlists.dialog

import app.cash.turbine.test
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.designsystem.core.UiText
import dev.taureg.cathode.core.domain.CathodePlaylist
import dev.taureg.cathode.core.domain.CathodeVideoDetails
import dev.taureg.cathode.core.domain.testing.FakePlaylistRepository
import dev.taureg.cathode.core.domain.testing.FakeVideoRepository
import dev.taureg.cathode.core.domain.usecases.playlist.AddVideoToPlaylistUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AddToPlaylistViewModelTest {

    private val playlistRepository = FakePlaylistRepository()
    private val videoRepository = FakeVideoRepository()
    private val addVideoToPlaylistUseCase =
        AddVideoToPlaylistUseCase(playlistRepository, videoRepository)

    private lateinit var classUnderTest: AddToPlaylistViewModel
    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)

        playlistRepository.setPlaylists(
            listOf(
                CathodePlaylist(1L, "Смотреть позже", "", true, 0, emptyList())
            )
        )
        videoRepository.videoDetailsMap["video-123"] = CathodeVideoDetails(
            id = 1,
            uuid = "video-123",
            title = "Test Video",
            description = "",
            durationText = "",
            viewsCount = "",
            publishedAt = "",
            authorName = "",
            authorAvatarUrl = null,
            thumbnailUrl = "",
            streamUrl = "",
            playbackPosition = 0L,
            lastWatchedAt = 0L
        )

        classUnderTest = AddToPlaylistViewModel(
            playlistRepository, addVideoToPlaylistUseCase
        )
        testDispatcher.scheduler.advanceUntilIdle()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial state loads playlists`() = runTest {
        classUnderTest.container.stateFlow.test {
            val initialState = awaitItem()
            val loadedState = if (initialState.isLoading) awaitItem() else initialState

            assertEquals(false, loadedState.isLoading)
            assertEquals(1, loadedState.playlists.size)
            assertEquals("Смотреть позже", loadedState.playlists[0].title)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `setVideoUuid updates state`() = runTest {
        classUnderTest.container.stateFlow.test {
            val testUuid = "video-123"
            classUnderTest.setVideoUuid(testUuid)

            var state = awaitItem()
            while (state.selectedVideoUuid != testUuid) {
                state = awaitItem()
            }
            assertEquals(testUuid, state.selectedVideoUuid)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `createPlaylist triggers usecase and posts error side effect on failure`() = runTest {
        playlistRepository.shouldFail = true
        playlistRepository.errorToReturn =
            dev.taureg.cathode.core.common.AppError.UnknownError("Error")

        classUnderTest.container.sideEffectFlow.test {
            classUnderTest.createPlaylist("New Playlist")
            val sideEffect = awaitItem()
            assert(sideEffect is AddToPlaylistSideEffect.ShowMessage)
            assertEquals(
                UiText.DynamicString("Error"),
                (sideEffect as AddToPlaylistSideEffect.ShowMessage).message
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `createPlaylist with blank title does not call repository`() = runTest {
        val initialCount = playlistRepository.playlists.size
        classUnderTest.createPlaylist("   ")
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(initialCount, playlistRepository.playlists.size)
    }

    @Test
    fun `toggleVideoInPlaylist adds video to playlist`() = runTest {
        val playlistId = 1L
        val videoUuid = "video-123"

        classUnderTest.setVideoUuid(videoUuid)
        playlistRepository.shouldFail = true
        playlistRepository.errorToReturn =
            dev.taureg.cathode.core.common.AppError.UnknownError("Error")

        classUnderTest.container.sideEffectFlow.test {
            classUnderTest.toggleVideoInPlaylist(playlistId, isAdding = true)
            val sideEffect = awaitItem()
            assert(sideEffect is AddToPlaylistSideEffect.ShowMessage)
            assertEquals(
                UiText.StringResource(R.string.playlists_add_failed),
                (sideEffect as AddToPlaylistSideEffect.ShowMessage).message
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `toggleVideoInPlaylist removes video from playlist`() = runTest {
        val playlistId = 1L
        val videoUuid = "video-123"

        classUnderTest.setVideoUuid(videoUuid)
        playlistRepository.shouldFail = true
        playlistRepository.errorToReturn =
            dev.taureg.cathode.core.common.AppError.UnknownError("Error")

        classUnderTest.container.sideEffectFlow.test {
            classUnderTest.toggleVideoInPlaylist(playlistId, isAdding = false)
            val sideEffect = awaitItem()
            assert(sideEffect is AddToPlaylistSideEffect.ShowMessage)
            assertEquals(
                UiText.StringResource(R.string.playlists_remove_failed),
                (sideEffect as AddToPlaylistSideEffect.ShowMessage).message
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `createPlaylist succeeds and does not post error side effect`() = runTest {
        playlistRepository.shouldFail = false

        classUnderTest.container.sideEffectFlow.test {
            classUnderTest.createPlaylist("New Playlist")
            expectNoEvents()
        }
    }

    @Test
    fun `toggleVideoInPlaylist with isAdding true succeeds, updates membership and posts added message`() =
        runTest {
            val playlistId = 1L
            val videoUuid = "video-123"
            playlistRepository.shouldFail = false
            classUnderTest.setVideoUuid(videoUuid)

            classUnderTest.container.sideEffectFlow.test {
                classUnderTest.toggleVideoInPlaylist(playlistId, isAdding = true)
                val sideEffect = awaitItem()
                assert(sideEffect is AddToPlaylistSideEffect.ShowMessage)
                assertEquals(
                    UiText.StringResource(R.string.playlists_added),
                    (sideEffect as AddToPlaylistSideEffect.ShowMessage).message
                )
                cancelAndIgnoreRemainingEvents()
            }

            assertEquals(
                true,
                classUnderTest.container.stateFlow.value.videoInPlaylistMap[playlistId]
            )
        }

    @Test
    fun `toggleVideoInPlaylist with isAdding false succeeds, updates membership and posts removed message`() =
        runTest {
            val playlistId = 1L
            val videoUuid = "video-123"
            playlistRepository.shouldFail = false
            playlistRepository.addVideoToPlaylist(playlistId, videoUuid)
            classUnderTest.setVideoUuid(videoUuid)

            classUnderTest.container.sideEffectFlow.test {
                classUnderTest.toggleVideoInPlaylist(playlistId, isAdding = false)
                val sideEffect = awaitItem()
                assert(sideEffect is AddToPlaylistSideEffect.ShowMessage)
                assertEquals(
                    UiText.StringResource(R.string.playlists_removed),
                    (sideEffect as AddToPlaylistSideEffect.ShowMessage).message
                )
                cancelAndIgnoreRemainingEvents()
            }

            assertEquals(
                false,
                classUnderTest.container.stateFlow.value.videoInPlaylistMap[playlistId]
            )
        }

    @Test
    fun `toggleVideoInPlaylist without selectedVideoUuid does nothing`() = runTest {
        playlistRepository.shouldFail = false
        val initialVideoCount = playlistRepository.playlists[1L]?.videoCount ?: 0
        classUnderTest.toggleVideoInPlaylist(1L, isAdding = true)
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(initialVideoCount, playlistRepository.playlists[1L]?.videoCount ?: 0)
    }
}
