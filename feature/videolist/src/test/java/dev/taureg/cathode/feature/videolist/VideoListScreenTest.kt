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

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.paging.PagingData
import androidx.test.core.app.ApplicationProvider
import arrow.core.Some
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.designsystem.theme.CathodeTheme
import dev.taureg.cathode.core.domain.CathodeVideoList
import dev.taureg.cathode.core.domain.SettingsRepository
import dev.taureg.cathode.core.domain.VideoRepository
import dev.taureg.cathode.core.domain.usecases.playlist.AddVideoToPlaylistUseCase
import dev.taureg.cathode.core.domain.usecases.video.PlaybackQueueManager
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VideoListScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val videoRepository: VideoRepository = mockk()
    private val playbackQueueManager: PlaybackQueueManager = mockk(relaxed = true)
    private val addVideoToPlaylistUseCase: AddVideoToPlaylistUseCase = mockk(relaxed = true)
    private val settingsRepository: SettingsRepository = mockk()
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private val sampleVideo = CathodeVideoList(
        id = 1,
        uuid = "test-uuid-1",
        title = "Trending Test Video",
        thumbnailUrl = "/test.jpg",
        authorName = "Author Peer",
        authorAvatarUrl = null,
        durationText = "10:20",
        viewsCount = "500",
        publishedAt = "2026-03-01"
    )

    @Before
    fun setUp() {
        every { videoRepository.getTrendingVideos() } returns flowOf(
            PagingData.from(
                listOf(
                    sampleVideo
                )
            )
        )
        every { settingsRepository.instanceUrlFlow } returns flowOf(Some("https://peertube.example.com"))
        every { settingsRepository.useTorFlow } returns flowOf(false)
    }

    @Test
    fun `videoListScreen displays app bar and video item`() {
        val viewModel = VideoListViewModel(
            videoRepository = videoRepository,
            playbackQueueManager = playbackQueueManager,
            addVideoToPlaylistUseCase = addVideoToPlaylistUseCase,
            settingsRepository = settingsRepository,
        )

        composeTestRule.setContent {
            CathodeTheme(
                darkTheme = true,
                dynamicColor = false
            ) {
                VideoListScreen(
                    viewModel = viewModel,
                    onVideoClick = { _, _ -> }
                )
            }
        }

        composeTestRule.onNodeWithText("Cathode").assertIsDisplayed()
        composeTestRule.onNodeWithText("Trending Test Video").assertIsDisplayed()
        composeTestRule.onNodeWithText("Author Peer").assertIsDisplayed()
    }

    @Test
    fun `tapping 3 dots opens VideoOptionsBottomSheet`() {
        val viewModel = VideoListViewModel(
            videoRepository = videoRepository,
            playbackQueueManager = playbackQueueManager,
            addVideoToPlaylistUseCase = addVideoToPlaylistUseCase,
            settingsRepository = settingsRepository,
        )

        composeTestRule.setContent {
            CathodeTheme(
                darkTheme = true,
                dynamicColor = false
            ) {
                VideoListScreen(
                    viewModel = viewModel,
                    onVideoClick = { _, _ -> }
                )
            }
        }

        val moreDesc = context.getString(R.string.action_more_options)
        composeTestRule.onNodeWithContentDescription(moreDesc).assertIsDisplayed().performClick()

        val saveToWatchLaterText = context.getString(R.string.action_save_to_watch_later)
        composeTestRule.onNodeWithText(saveToWatchLaterText).assertIsDisplayed()

        val saveToPlaylistText = context.getString(R.string.action_save_to_playlist)
        composeTestRule.onNodeWithText(saveToPlaylistText).assertIsDisplayed()
    }
}
