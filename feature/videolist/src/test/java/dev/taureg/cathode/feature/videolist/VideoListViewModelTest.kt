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

package dev.taureg.cathode.feature.videolist

import androidx.paging.PagingData
import app.cash.turbine.test
import arrow.core.Either
import arrow.core.Option
import arrow.core.Some
import dev.taureg.cathode.core.common.AppError
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.designsystem.core.UiText
import dev.taureg.cathode.core.domain.CathodeVideoList
import dev.taureg.cathode.core.domain.PlaylistRepository
import dev.taureg.cathode.core.domain.SettingsRepository
import dev.taureg.cathode.core.domain.VideoRepository
import dev.taureg.cathode.core.domain.usecases.playlist.AddVideoToPlaylistUseCase
import dev.taureg.cathode.core.domain.usecases.video.PlaybackQueueManager
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VideoListViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private val videoRepository: VideoRepository = mockk()
    private val playbackQueueManager: PlaybackQueueManager = mockk(relaxed = true)
    private val addVideoToPlaylistUseCase: AddVideoToPlaylistUseCase = mockk()
    private val settingsRepository: SettingsRepository = mockk()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { videoRepository.getTrendingVideos() } returns flowOf(PagingData.empty())
        every { settingsRepository.instanceUrlFlow } returns flowOf(Some("https://peertube.example.com"))
        every { settingsRepository.useTorFlow } returns flowOf(false)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel() = VideoListViewModel(
        videoRepository = videoRepository,
        playbackQueueManager = playbackQueueManager,
        addVideoToPlaylistUseCase = addVideoToPlaylistUseCase,
        settingsRepository = settingsRepository,
    )

    @Test
    fun `initial state captures instanceUrl from settingsRepository`() =
        runTest {
            val viewModel = createViewModel()
            viewModel.container.stateFlow.test {
                val first = awaitItem()
                if (first.instanceUrl == null) {
                    val second = awaitItem()
                    assertEquals("https://peertube.example.com", second.instanceUrl)
                } else {
                    assertEquals("https://peertube.example.com", first.instanceUrl)
                }
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `onVideoClick posts NavigateToPlayer side effect`() =
        runTest {
            val viewModel = createViewModel()

            viewModel.container.sideEffectFlow.test {
                viewModel.onVideoClick("video-uuid-123", emptyList())
                assertEquals(VideoListSideEffect.NavigateToPlayer("video-uuid-123"), awaitItem())
            }
        }

    @Test
    fun `onSearchClick posts NavigateToSearch side effect`() =
        runTest {
            val viewModel = createViewModel()

            viewModel.container.sideEffectFlow.test {
                viewModel.onSearchClick()
                assertEquals(VideoListSideEffect.NavigateToSearch, awaitItem())
            }
        }

    @Test
    fun `onSettingsClick posts NavigateToSettings side effect`() =
        runTest {
            val viewModel = createViewModel()

            viewModel.container.sideEffectFlow.test {
                viewModel.onSettingsClick()
                assertEquals(VideoListSideEffect.NavigateToSettings, awaitItem())
            }
        }

    @Test
    fun `onPlaylistsClick posts NavigateToPlaylists side effect`() =
        runTest {
            val viewModel = createViewModel()

            viewModel.container.sideEffectFlow.test {
                viewModel.onPlaylistsClick()
                assertEquals(VideoListSideEffect.NavigateToPlaylists, awaitItem())
            }
        }

    @Test
    fun `onSubscriptionsClick posts NavigateToSubscriptions side effect`() =
        runTest {
            val viewModel = createViewModel()

            viewModel.container.sideEffectFlow.test {
                viewModel.onSubscriptionsClick()
                assertEquals(VideoListSideEffect.NavigateToSubscriptions, awaitItem())
            }
        }

    @Test
    fun `onVideoClick sets playback queue in queue manager`() =
        runTest {
            val viewModel = createViewModel()
            val queue = listOf(
                CathodeVideoList(
                    id = 1,
                    uuid = "uuid-1",
                    title = "T",
                    thumbnailUrl = "",
                    authorName = "A",
                    authorAvatarUrl = null,
                    durationText = "1:00",
                    viewsCount = "1",
                    publishedAt = "P"
                )
            )

            viewModel.onVideoClick("uuid-1", queue)

            verify { playbackQueueManager.setQueue(queue, startUuid = "uuid-1") }
        }

    @Test
    fun `saveToWatchLater success posts ShowMessage with saved_to_watch_later`() =
        runTest {
            coEvery {
                addVideoToPlaylistUseCase(PlaylistRepository.WATCH_LATER_PLAYLIST_ID, "uuid-1")
            } returns Either.Right(Unit)

            val viewModel = createViewModel()

            viewModel.container.sideEffectFlow.test {
                viewModel.saveToWatchLater("uuid-1")
                assertEquals(
                    VideoListSideEffect.ShowMessage(UiText.StringResource(R.string.saved_to_watch_later)),
                    awaitItem()
                )
            }
        }

    @Test
    fun `saveToWatchLater failure posts ShowMessage with playlists_add_failed`() =
        runTest {
            coEvery {
                addVideoToPlaylistUseCase(PlaylistRepository.WATCH_LATER_PLAYLIST_ID, "uuid-1")
            } returns Either.Left(AppError.UnknownError("DB error"))

            val viewModel = createViewModel()

            viewModel.container.sideEffectFlow.test {
                viewModel.saveToWatchLater("uuid-1")
                assertEquals(
                    VideoListSideEffect.ShowMessage(UiText.StringResource(R.string.playlists_add_failed)),
                    awaitItem()
                )
            }
        }

    @Test
    fun `pagedVideos reloads when instanceUrl changes`() =
        runTest(testDispatcher) {
            val instanceFlow = MutableStateFlow<Option<String>>(Some("https://instance-a.example.com"))
            every { settingsRepository.instanceUrlFlow } returns instanceFlow

            val viewModel = createViewModel()
            val collectJob = launch {
                viewModel.pagedVideos.collect {}
            }
            advanceUntilIdle()

            instanceFlow.value = Some("https://instance-b.example.com")
            advanceUntilIdle()

            verify(exactly = 2) { videoRepository.getTrendingVideos() }
            collectJob.cancel()
        }
}
