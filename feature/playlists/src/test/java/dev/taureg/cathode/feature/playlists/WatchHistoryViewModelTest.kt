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
import dev.taureg.cathode.core.domain.CathodeVideoDetails
import dev.taureg.cathode.core.domain.testing.FakeVideoRepository
import dev.taureg.cathode.core.domain.usecases.video.PlaybackQueueManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@OptIn(ExperimentalCoroutinesApi::class)
class WatchHistoryViewModelTest {
    private val videoRepository = FakeVideoRepository()
    private val playbackQueueManager =
        PlaybackQueueManager()
    private lateinit var viewModel: WatchHistoryViewModel
    private val testDispatcher = UnconfinedTestDispatcher()

    private val testHistory = listOf(
        CathodeVideoDetails(
            id = 1,
            uuid = "uuid-1",
            title = "Kotlin 2.4 Coroutines",
            description = "Deep dive into coroutines",
            durationText = "15:00",
            viewsCount = "1.2K",
            publishedAt = "2026-01-01",
            authorName = "JetBrains",
            authorAvatarUrl = null,
            thumbnailUrl = "thumb1.jpg",
            streamUrl = "stream1.m3u8",
            playbackPosition = 300000L,
            lastWatchedAt = 2000L
        ),
        CathodeVideoDetails(
            id = 2,
            uuid = "uuid-2",
            title = "Debian 13 Linux",
            description = "Linux kernel insights",
            durationText = "25:00",
            viewsCount = "5.4K",
            publishedAt = "2026-01-02",
            authorName = "Greg KH",
            authorAvatarUrl = null,
            thumbnailUrl = "thumb2.jpg",
            streamUrl = "stream2.m3u8",
            playbackPosition = 60000L,
            lastWatchedAt = 1000L
        )
    )

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        videoRepository.setWatchHistory(testHistory)

        viewModel = WatchHistoryViewModel(videoRepository, playbackQueueManager)
        testDispatcher.scheduler.advanceUntilIdle()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial state observes and loads watch history`() = runTest {
        viewModel.container.stateFlow.test {
            val state = awaitItem()
            assertFalse(state.isLoading)
            assertEquals(2, state.videos.size)
            assertEquals("uuid-1", state.videos[0].uuid)
            assertEquals("uuid-2", state.videos[1].uuid)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `search filters videos by title or author`() = runTest {
        viewModel.container.stateFlow.test {
            val initial = awaitItem()
            assertEquals(2, initial.videos.size)

            viewModel.setSearchQuery("Kotlin")
            val filteredByTitle = awaitItem()
            assertEquals(1, filteredByTitle.videos.size)
            assertEquals("uuid-1", filteredByTitle.videos[0].uuid)

            viewModel.setSearchQuery("Greg")
            val filteredByAuthor = awaitItem()
            assertEquals(1, filteredByAuthor.videos.size)
            assertEquals("uuid-2", filteredByAuthor.videos[0].uuid)

            viewModel.setSearchQuery("nonexistent")
            val emptyResult = awaitItem()
            assertEquals(0, emptyResult.videos.size)

            viewModel.setSearchActive(false)
            val clearedState = awaitItem()
            assertEquals("", clearedState.searchQuery)
            assertEquals(2, clearedState.videos.size)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `clear dialog show, dismiss, and confirm clear`() = runTest {
        viewModel.container.stateFlow.test {
            awaitItem() // Initial

            viewModel.showClearDialog()
            val stateWithDialog = awaitItem()
            assertTrue(stateWithDialog.showClearConfirmDialog)

            viewModel.dismissClearDialog()
            val stateDismissed = awaitItem()
            assertFalse(stateDismissed.showClearConfirmDialog)

            viewModel.showClearDialog()
            awaitItem()

            viewModel.clearHistory()
            val stateCleared = awaitItem()
            assertFalse(stateCleared.showClearConfirmDialog)

            assertTrue(videoRepository.watchHistory.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `removeFromHistory calls repository with uuid`() = runTest {
        viewModel.container.sideEffectFlow.test {
            viewModel.removeFromHistory("uuid-1")
            testScheduler.advanceUntilIdle()

            val effect = awaitItem()
            assertTrue(effect is WatchHistorySideEffect.ShowToast)

            assertTrue(videoRepository.watchHistory.none { it.uuid == "uuid-1" })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `playVideo updates PlaybackQueueManager queue`() = runTest(testDispatcher) {
        viewModel.container.sideEffectFlow.test {
            viewModel.playVideo(testHistory.first())
            val effect = awaitItem()
            assertTrue(effect is WatchHistorySideEffect.NavigateToVideo)

            val currentQueue = playbackQueueManager.queue.value
            assertEquals(2, currentQueue.size)
            assertEquals("uuid-1", currentQueue[0].uuid)
            assertEquals("uuid-2", currentQueue[1].uuid)
            assertEquals("uuid-1", playbackQueueManager.currentVideoUuid.value)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
