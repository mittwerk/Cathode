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

import androidx.paging.PagingData
import app.cash.turbine.test
import arrow.core.Either
import arrow.core.Some
import dev.taureg.cathode.core.common.AppError
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.designsystem.core.UiText
import dev.taureg.cathode.core.domain.CathodeVideoList
import dev.taureg.cathode.core.domain.PlaylistRepository
import dev.taureg.cathode.core.domain.SearchFilter
import dev.taureg.cathode.core.domain.SettingsRepository
import dev.taureg.cathode.core.domain.SortOption
import dev.taureg.cathode.core.domain.VideoRepository
import dev.taureg.cathode.core.domain.usecases.playlist.AddVideoToPlaylistUseCase
import dev.taureg.cathode.core.domain.usecases.video.PlaybackQueueManager
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private val videoRepository: VideoRepository = mockk()
    private val playbackQueueManager: PlaybackQueueManager = mockk(relaxed = true)
    private val addVideoToPlaylistUseCase: AddVideoToPlaylistUseCase = mockk(relaxed = true)
    private val settingsRepository: SettingsRepository = mockk()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { videoRepository.searchVideos(any(), any()) } returns flowOf(PagingData.empty())
        every { settingsRepository.instanceUrlFlow } returns emptyFlow()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel() = SearchViewModel(
        videoRepository = videoRepository,
        playbackQueueManager = playbackQueueManager,
        addVideoToPlaylistUseCase = addVideoToPlaylistUseCase,
        settingsRepository = settingsRepository,
    )

    @Test
    fun `initial state captures instanceUrl from settingsRepository`() =
        runTest {
            every { settingsRepository.instanceUrlFlow } returns flowOf(Some("https://peertube.example.com"))
            val viewModel = createViewModel()

            viewModel.container.stateFlow.test {
                val first = awaitItem()
                if (first.instanceUrl == null) {
                    val second = awaitItem()
                    assertEquals("https://peertube.example.com", second.instanceUrl)
                } else {
                    assertEquals("https://peertube.example.com", first.instanceUrl)
                }
            }
        }

    @Test
    fun `onQueryChanged updates query in state`() =
        runTest {
            val viewModel = createViewModel()

            viewModel.container.stateFlow.test {
                assertEquals("", awaitItem().query)
                viewModel.onQueryChanged("debian")
                assertEquals("debian", awaitItem().query)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `onVideoClick posts NavigateToPlayer side effect`() =
        runTest {
            val viewModel = createViewModel()

            viewModel.container.sideEffectFlow.test {
                viewModel.onVideoClick("test-video-uuid", emptyList())
                assertEquals(SearchSideEffect.NavigateToPlayer("test-video-uuid"), awaitItem())
            }
        }

    @Test
    fun `onBackClick posts NavigateBack side effect`() =
        runTest {
            val viewModel = createViewModel()

            viewModel.container.sideEffectFlow.test {
                viewModel.onBackClick()
                assertEquals(SearchSideEffect.NavigateBack, awaitItem())
            }
        }

    @Test
    fun `onQueryChanged with blank string resets search results and hasSearched`() =
        runTest {
            val viewModel = createViewModel()

            viewModel.container.stateFlow.test {
                awaitItem() // initial

                viewModel.onQueryChanged("peertube")
                awaitItem() // query = "peertube"

                viewModel.onQueryChanged("")
                val state = awaitItem()
                assertEquals("", state.query)
                assertEquals(false, state.hasSearched)
            }
        }

    @Test
    fun `onQueryChanged triggers search after 500ms debounce`() =
        runTest {
            val viewModel = createViewModel()

            viewModel.searchResults.test {
                awaitItem() // initial PagingData.empty()

                viewModel.container.stateFlow.test {
                    assertEquals(false, awaitItem().hasSearched)

                    viewModel.onQueryChanged("peertube")
                    val itemWithQuery = awaitItem()
                    assertEquals("peertube", itemWithQuery.query)
                    assertEquals(false, itemWithQuery.hasSearched)

                    testScheduler.advanceTimeBy(600)
                    testScheduler.runCurrent()

                    val itemAfterSearch = awaitItem()
                    assertEquals(true, itemAfterSearch.hasSearched)
                    verify {
                        videoRepository.searchVideos("peertube", any())
                    }
                    cancelAndIgnoreRemainingEvents()
                }
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `toggleFilterSheet flips showFilterSheet state`() =
        runTest {
            val viewModel = createViewModel()

            viewModel.container.stateFlow.test {
                assertEquals(false, awaitItem().showFilterSheet)

                viewModel.toggleFilterSheet()
                assertEquals(true, awaitItem().showFilterSheet)

                viewModel.toggleFilterSheet()
                assertEquals(false, awaitItem().showFilterSheet)
            }
        }

    @Test
    fun `onFilterChanged updates filter and closes filter sheet`() =
        runTest {
            val viewModel = createViewModel()
            val newFilter = SearchFilter(
                sort = SortOption.VIEWS,
                isLocal = true
            )

            viewModel.container.stateFlow.test {
                awaitItem() // initial

                viewModel.toggleFilterSheet()
                assertEquals(true, awaitItem().showFilterSheet)

                viewModel.onFilterChanged(newFilter)
                val state = awaitItem()
                assertEquals(newFilter, state.filter)
                assertEquals(false, state.showFilterSheet)
            }
        }

    @Test
    fun `onVideoClick sets queue on playbackQueueManager`() =
        runTest {
            val viewModel = createViewModel()
            val testQueue = listOf(
                CathodeVideoList(
                    id = 1,
                    uuid = "video-1",
                    title = "Test Video",
                    authorName = "Channel",
                    authorAvatarUrl = null,
                    thumbnailUrl = "thumb.jpg",
                    viewsCount = "100",
                    publishedAt = "2026-01-01",
                    durationText = "10:00"
                )
            )

            viewModel.onVideoClick("video-1", testQueue)
            testScheduler.advanceUntilIdle()

            verify { playbackQueueManager.setQueue(testQueue, startUuid = "video-1") }
        }

    @Test
    fun `saveToWatchLater success posts ShowMessage with saved_to_watch_later`() =
        runTest {
            coEvery {
                addVideoToPlaylistUseCase(PlaylistRepository.WATCH_LATER_PLAYLIST_ID, "video-1")
            } returns Either.Right(Unit)

            val viewModel = createViewModel()

            viewModel.container.sideEffectFlow.test {
                viewModel.saveToWatchLater("video-1")
                assertEquals(
                    SearchSideEffect.ShowMessage(UiText.StringResource(R.string.saved_to_watch_later)),
                    awaitItem()
                )
            }
        }

    @Test
    fun `saveToWatchLater failure posts ShowMessage with playlists_add_failed`() =
        runTest {
            coEvery {
                addVideoToPlaylistUseCase(PlaylistRepository.WATCH_LATER_PLAYLIST_ID, "video-1")
            } returns Either.Left(AppError.UnknownError("DB error"))

            val viewModel = createViewModel()

            viewModel.container.sideEffectFlow.test {
                viewModel.saveToWatchLater("video-1")
                assertEquals(
                    SearchSideEffect.ShowMessage(UiText.StringResource(R.string.playlists_add_failed)),
                    awaitItem()
                )
            }
        }
}
