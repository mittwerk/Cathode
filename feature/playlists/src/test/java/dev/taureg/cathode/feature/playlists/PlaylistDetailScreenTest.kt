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

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import arrow.core.Some
import dev.taureg.cathode.core.designsystem.theme.CathodeTheme
import dev.taureg.cathode.core.domain.CathodePlaylist
import dev.taureg.cathode.core.domain.CathodeVideoList
import dev.taureg.cathode.core.domain.PlaylistRepository
import dev.taureg.cathode.core.domain.SettingsRepository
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
class PlaylistDetailScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val playlistRepository: PlaylistRepository = mockk()
    private val playbackQueueManager: PlaybackQueueManager = mockk(relaxed = true)
    private val settingsRepository: SettingsRepository =
        mockk(relaxed = true)
    private val addVideoToPlaylistUseCase: AddVideoToPlaylistUseCase =
        mockk(relaxed = true)

    private val testVideo = CathodeVideoList(
        id = 10,
        uuid = "video-in-playlist-10",
        title = "Awesome Linux Tutorial",
        thumbnailUrl = "/linux.jpg",
        authorName = "Tux Channel",
        authorAvatarUrl = null,
        durationText = "15:00",
        viewsCount = "1200",
        publishedAt = "2026-02-15"
    )

    private val samplePlaylist = CathodePlaylist(
        id = 5L,
        title = "Linux Learning",
        description = "All linux tutorials",
        isLocalOnly = true,
        videoCount = 1,
        videos = listOf(testVideo)
    )

    @Before
    fun setUp() {
        every { settingsRepository.instanceUrlFlow } returns flowOf(Some("https://peertube.example.com"))
        every { playlistRepository.observePlaylistDetails(5L) } returns flowOf(samplePlaylist)
    }

    @Test
    fun `playlistDetailScreen displays playlist title and video item`() {
        val viewModel = PlaylistDetailViewModel(
            playlistRepository = playlistRepository,
            playbackQueueManager = playbackQueueManager,
            settingsRepository = settingsRepository,
            addVideoToPlaylistUseCase = addVideoToPlaylistUseCase,
        )

        var clickedVideoUuid: String? = null

        composeTestRule.setContent {
            CathodeTheme(
                darkTheme = true,
                dynamicColor = false
            ) {
                PlaylistDetailScreen(
                    playlistId = 5L,
                    viewModel = viewModel,
                    onNavigateUp = {},
                    onNavigateToVideo = { clickedVideoUuid = it }
                )
            }
        }

        composeTestRule.onNodeWithText("Linux Learning").assertIsDisplayed()
        composeTestRule.onNodeWithText("Awesome Linux Tutorial").assertIsDisplayed()

        composeTestRule.onNodeWithText("Awesome Linux Tutorial").performScrollTo().performClick()
        composeTestRule.waitUntil(5000) { clickedVideoUuid != null }
        assert(clickedVideoUuid == "video-in-playlist-10")
    }

    @Test
    fun `playlistDetailScreen more options opens bottom sheet with remove option`() {
        val viewModel = PlaylistDetailViewModel(
            playlistRepository = playlistRepository,
            playbackQueueManager = playbackQueueManager,
            settingsRepository = settingsRepository,
            addVideoToPlaylistUseCase = addVideoToPlaylistUseCase,
        )

        composeTestRule.setContent {
            CathodeTheme(
                darkTheme = true,
                dynamicColor = false
            ) {
                PlaylistDetailScreen(
                    playlistId = 5L,
                    viewModel = viewModel,
                    onNavigateUp = {},
                    onNavigateToVideo = {}
                )
            }
        }

        // Click 3 dots
        composeTestRule.onNodeWithText("Awesome Linux Tutorial").assertIsDisplayed()
        composeTestRule.onNode(hasContentDescription("More options"))
            .performClick()

        // VideoOptionsBottomSheet should show
        composeTestRule.onNode(hasTestTag("OptionRemoveFromPlaylist"))
            .assertIsDisplayed()
        composeTestRule.onNode(hasTestTag("OptionSaveToWatchLater"))
            .assertIsDisplayed()
        composeTestRule.onNode(hasTestTag("OptionShare"))
            .assertIsDisplayed()
    }

    @Test
    fun `playlistDetailScreen play all button clicks first video`() {
        val viewModel = PlaylistDetailViewModel(
            playlistRepository = playlistRepository,
            playbackQueueManager = playbackQueueManager,
            settingsRepository = settingsRepository,
            addVideoToPlaylistUseCase = addVideoToPlaylistUseCase,
        )

        var clickedVideoUuid: String? = null

        composeTestRule.setContent {
            CathodeTheme(
                darkTheme = true,
                dynamicColor = false
            ) {
                PlaylistDetailScreen(
                    playlistId = 5L,
                    viewModel = viewModel,
                    onNavigateUp = {},
                    onNavigateToVideo = { clickedVideoUuid = it }
                )
            }
        }

        composeTestRule.onNodeWithText("Play All").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assert(clickedVideoUuid == "video-in-playlist-10")
    }
}
