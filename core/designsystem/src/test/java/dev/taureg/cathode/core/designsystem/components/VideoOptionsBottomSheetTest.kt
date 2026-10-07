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

package dev.taureg.cathode.core.designsystem.components

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import dev.taureg.cathode.core.designsystem.R
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class VideoOptionsBottomSheetTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `videoOptionsContent displays title and triggers saveToWatchLater`() {
        var watchLaterClicked = false

        composeTestRule.setContent {
            VideoOptionsContent(
                videoTitle = "Awesome PeerTube Video",
                onSaveToWatchLater = { watchLaterClicked = true },
                onSaveToPlaylist = {},
            )
        }

        composeTestRule.onNodeWithTag("VideoOptionsTitle").assertIsDisplayed()
        composeTestRule.onNodeWithText("Awesome PeerTube Video").assertIsDisplayed()

        val saveWatchLaterText = context.getString(R.string.action_save_to_watch_later)
        composeTestRule.onNodeWithText(saveWatchLaterText).assertIsDisplayed()

        composeTestRule.onNodeWithTag("OptionSaveToWatchLater").performClick()

        watchLaterClicked shouldBe true
    }

    @Test
    fun `videoOptionsContent triggers saveToPlaylist`() {
        var playlistClicked = false

        composeTestRule.setContent {
            VideoOptionsContent(
                videoTitle = "Another Video",
                onSaveToWatchLater = {},
                onSaveToPlaylist = { playlistClicked = true },
            )
        }

        val savePlaylistText = context.getString(R.string.action_save_to_playlist)
        composeTestRule.onNodeWithText(savePlaylistText).assertIsDisplayed()

        composeTestRule.onNodeWithTag("OptionSaveToPlaylist").performClick()

        playlistClicked shouldBe true
    }

    @Test
    fun `videoOptionsContent triggers share when provided`() {
        var shareClicked = false

        composeTestRule.setContent {
            VideoOptionsContent(
                videoTitle = "Shared Video",
                onSaveToWatchLater = {},
                onSaveToPlaylist = {},
                onShare = { shareClicked = true }
            )
        }

        val shareText = context.getString(R.string.action_share)
        composeTestRule.onNodeWithText(shareText).assertIsDisplayed()

        composeTestRule.onNodeWithTag("OptionShare").performClick()

        shareClicked shouldBe true
    }

    @Test
    fun `videoOptionsContent triggers remove from playlist when provided`() {
        var removeClicked = false

        composeTestRule.setContent {
            VideoOptionsContent(
                videoTitle = "Playlist Video",
                onSaveToWatchLater = {},
                onSaveToPlaylist = {},
                onRemoveFromPlaylist = { removeClicked = true }
            )
        }

        val removeText = context.getString(R.string.playlists_remove_video_title)
        composeTestRule.onNodeWithText(removeText).assertIsDisplayed()

        composeTestRule.onNodeWithTag("OptionRemoveFromPlaylist").performClick()

        removeClicked shouldBe true
    }
}
