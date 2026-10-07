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
class SearchScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val videoRepository: VideoRepository = mockk()
    private val playbackQueueManager: PlaybackQueueManager = mockk(relaxed = true)
    private val addVideoToPlaylistUseCase: AddVideoToPlaylistUseCase = mockk(relaxed = true)
    private val settingsRepository: SettingsRepository = mockk()
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private val sampleVideo = CathodeVideoList(
        id = 42,
        uuid = "search-uuid-42",
        title = "Found Search Video",
        thumbnailUrl = "/search.jpg",
        authorName = "Search Channel",
        authorAvatarUrl = null,
        durationText = "05:40",
        viewsCount = "120",
        publishedAt = "2026-03-02"
    )

    @Before
    fun setUp() {
        every { videoRepository.searchVideos(any(), any()) } returns flowOf(
            PagingData.from(
                listOf(
                    sampleVideo
                )
            )
        )
        every { settingsRepository.instanceUrlFlow } returns flowOf(Some("https://peertube.example.com"))
    }

    @Test
    fun `searchScreen displays search placeholder initially`() {
        val viewModel = SearchViewModel(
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
                SearchScreen(
                    viewModel = viewModel
                )
            }
        }

        val enterQueryText = context.getString(R.string.search_enter_query)
        composeTestRule.onNodeWithText(enterQueryText).assertIsDisplayed()
    }

    @Test
    fun `searchScreen with query shows search result and opens VideoOptionsBottomSheet on 3 dots`() {
        val viewModel = SearchViewModel(
            videoRepository = videoRepository,
            playbackQueueManager = playbackQueueManager,
            addVideoToPlaylistUseCase = addVideoToPlaylistUseCase,
            settingsRepository = settingsRepository,
        )

        viewModel.onSearch("android")

        composeTestRule.setContent {
            CathodeTheme(
                darkTheme = true,
                dynamicColor = false
            ) {
                SearchScreen(
                    viewModel = viewModel
                )
            }
        }

        composeTestRule.onNodeWithText("Found Search Video").assertIsDisplayed()

        val moreDesc = context.getString(R.string.action_more_options)
        composeTestRule.onNodeWithContentDescription(moreDesc).assertIsDisplayed().performClick()

        val saveToWatchLaterText = context.getString(R.string.action_save_to_watch_later)
        composeTestRule.onNodeWithText(saveToWatchLaterText).assertIsDisplayed()

        val saveToPlaylistText = context.getString(R.string.action_save_to_playlist)
        composeTestRule.onNodeWithText(saveToPlaylistText).assertIsDisplayed()
    }
}
