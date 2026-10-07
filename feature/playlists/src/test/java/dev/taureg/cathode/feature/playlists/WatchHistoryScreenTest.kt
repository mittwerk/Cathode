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

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import arrow.core.Either
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.designsystem.theme.CathodeTheme
import dev.taureg.cathode.core.domain.CathodeVideoDetails
import dev.taureg.cathode.core.domain.VideoRepository
import dev.taureg.cathode.core.domain.usecases.video.PlaybackQueueManager
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WatchHistoryScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val videoRepository: VideoRepository = mockk()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val playbackQueueManager =
        PlaybackQueueManager()

    private val testVideos = listOf(
        CathodeVideoDetails(
            id = 1,
            uuid = "uuid-hist-1",
            title = "Android Compose Navigation",
            description = "Appyx deep dive",
            durationText = "10:00",
            viewsCount = "2.5K",
            publishedAt = "2026-03-01",
            authorName = "Android Dev",
            authorAvatarUrl = null,
            thumbnailUrl = "/thumb1.jpg",
            streamUrl = "/stream1.m3u8",
            playbackPosition = 300000L, // 50%
            lastWatchedAt = 5000L
        ),
        CathodeVideoDetails(
            id = 2,
            uuid = "uuid-hist-2",
            title = "Debian 13 Setup",
            description = "Trixie configuration",
            durationText = "20:00",
            viewsCount = "10K",
            publishedAt = "2026-03-02",
            authorName = "Debian Fan",
            authorAvatarUrl = null,
            thumbnailUrl = "/thumb2.jpg",
            streamUrl = "/stream2.m3u8",
            playbackPosition = 0L,
            lastWatchedAt = 3000L
        )
    )

    @Before
    fun setUp() {
        coEvery { videoRepository.clearWatchHistory() } returns Either.Right(Unit)
        coEvery { videoRepository.removeFromWatchHistory(any()) } returns Either.Right(Unit)
    }

    @Test
    fun `empty watch history renders empty message`() {
        every { videoRepository.observeWatchHistory() } returns flowOf(emptyList())
        val viewModel = WatchHistoryViewModel(videoRepository, playbackQueueManager)

        composeTestRule.setContent {
            CathodeTheme(darkTheme = true, dynamicColor = false) {
                WatchHistoryScreen(
                    viewModel = viewModel,
                    onNavigateToVideo = {},
                    onNavigateUp = {}
                )
            }
        }

        val emptyText = context.getString(R.string.watch_history_empty)
        composeTestRule.onNodeWithText(emptyText).assertIsDisplayed()
    }

    @Test
    fun `watch history renders video items, metadata and progress bar`() {
        every { videoRepository.observeWatchHistory() } returns flowOf(testVideos)
        val viewModel = WatchHistoryViewModel(videoRepository, playbackQueueManager)
        var clickedVideoUuid: String? = null

        composeTestRule.setContent {
            CathodeTheme(darkTheme = true, dynamicColor = false) {
                WatchHistoryScreen(
                    viewModel = viewModel,
                    onNavigateToVideo = { clickedVideoUuid = it },
                    onNavigateUp = {}
                )
            }
        }

        val titleText = context.getString(R.string.watch_history_title)
        composeTestRule.onNodeWithText(titleText).assertIsDisplayed()

        composeTestRule.onNodeWithText("Android Compose Navigation").assertIsDisplayed()
        composeTestRule.onNodeWithText("Debian 13 Setup").assertIsDisplayed()

        // Progress bar for video 1 (playbackPosition > 0)
        composeTestRule.onNodeWithTag("watch_history_progress_bar_uuid-hist-1").assertExists()

        // Clicking item
        composeTestRule.onNodeWithText("Android Compose Navigation").performClick()
        composeTestRule.waitUntil(5000) { clickedVideoUuid != null }
        assertEquals("uuid-hist-1", clickedVideoUuid)
    }

    @Test
    fun `searching filters history list`() {
        every { videoRepository.observeWatchHistory() } returns flowOf(testVideos)
        val viewModel = WatchHistoryViewModel(videoRepository, playbackQueueManager)

        composeTestRule.setContent {
            CathodeTheme(darkTheme = true, dynamicColor = false) {
                WatchHistoryScreen(
                    viewModel = viewModel,
                    onNavigateToVideo = {},
                    onNavigateUp = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("watch_history_search_button").performClick()
        composeTestRule.onNodeWithTag("watch_history_search_input").performTextInput("Debian")

        composeTestRule.onNodeWithText("Debian 13 Setup").assertIsDisplayed()
        composeTestRule.onNodeWithText("Android Compose Navigation").assertDoesNotExist()
    }

    @Test
    fun `clicking clear button shows confirmation dialog`() {
        every { videoRepository.observeWatchHistory() } returns flowOf(testVideos)
        val viewModel = WatchHistoryViewModel(videoRepository, playbackQueueManager)

        composeTestRule.setContent {
            CathodeTheme(darkTheme = true, dynamicColor = false) {
                WatchHistoryScreen(
                    viewModel = viewModel,
                    onNavigateToVideo = {},
                    onNavigateUp = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("watch_history_clear_button").performClick()

        val dialogTitle = context.getString(R.string.watch_history_clear_title)
        val dialogMessage = context.getString(R.string.watch_history_clear_message)

        composeTestRule.onNodeWithText(dialogTitle).assertIsDisplayed()
        composeTestRule.onNodeWithText(dialogMessage).assertIsDisplayed()
        composeTestRule.onNodeWithTag("watch_history_clear_confirm_button").assertIsDisplayed()
    }
}
