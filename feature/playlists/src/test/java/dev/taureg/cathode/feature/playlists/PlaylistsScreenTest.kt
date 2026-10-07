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
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.designsystem.theme.CathodeTheme
import dev.taureg.cathode.core.domain.CathodePlaylist
import dev.taureg.cathode.core.domain.PlaylistRepository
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
class PlaylistsScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val playlistRepository: PlaylistRepository = mockk()
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private val testPlaylists = listOf(
        CathodePlaylist(
            id = PlaylistRepository.WATCH_LATER_PLAYLIST_ID,
            title = "Watch Later",
            description = "Videos to watch later",
            isLocalOnly = false,
            videoCount = 2,
            videos = emptyList()
        ),
        CathodePlaylist(
            id = 2L,
            title = "Linux Tech News",
            description = "FOSS and Linux videos",
            isLocalOnly = true,
            videoCount = 5,
            videos = emptyList()
        )
    )

    @Before
    fun setUp() {
        every { playlistRepository.observeAllPlaylists() } returns flowOf(testPlaylists)
    }

    @Test
    fun `playlistsScreen renders playlists and handles clicks`() {
        val viewModel = PlaylistsViewModel(playlistRepository)
        var navigatedPlaylistId: Long? = null

        composeTestRule.setContent {
            CathodeTheme(
                darkTheme = true,
                dynamicColor = false
            ) {
                PlaylistsScreen(
                    viewModel = viewModel,
                    onNavigateToPlaylist = { navigatedPlaylistId = it },
                    onNavigateUp = {}
                )
            }
        }

        val titleText = context.getString(R.string.playlists_title)
        composeTestRule.onNodeWithText(titleText).assertIsDisplayed()

        composeTestRule.onNodeWithText("Watch Later").assertIsDisplayed()
        composeTestRule.onNodeWithText("Linux Tech News").assertIsDisplayed()

        composeTestRule.onNodeWithText("Linux Tech News").performClick()
        composeTestRule.waitUntil(5000) { navigatedPlaylistId != null }
        assertEquals(2L, navigatedPlaylistId)
    }

    @Test
    fun `clicking create FAB shows create playlist dialog`() {
        val viewModel = PlaylistsViewModel(playlistRepository)

        composeTestRule.setContent {
            CathodeTheme(
                darkTheme = true,
                dynamicColor = false
            ) {
                PlaylistsScreen(
                    viewModel = viewModel,
                    onNavigateToPlaylist = {},
                    onNavigateUp = {}
                )
            }
        }

        val createText = context.getString(R.string.playlists_create)
        composeTestRule.onNodeWithContentDescription(createText).assertIsDisplayed().performClick()

        val createTitle = context.getString(R.string.playlists_create_title)
        composeTestRule.onNodeWithText(createTitle).assertIsDisplayed()
    }

    @Test
    fun `search filters playlists and clear button resets filter`() {
        val viewModel = PlaylistsViewModel(playlistRepository)

        composeTestRule.setContent {
            CathodeTheme(
                darkTheme = true,
                dynamicColor = false
            ) {
                PlaylistsScreen(
                    viewModel = viewModel,
                    onNavigateToPlaylist = {},
                    onNavigateUp = {}
                )
            }
        }

        val hint = context.getString(R.string.playlists_search_hint)
        composeTestRule.onNodeWithText(hint).performTextInput("Linux")

        composeTestRule.onNodeWithText("Linux Tech News").assertIsDisplayed()
        composeTestRule.onNodeWithText("Watch Later").assertDoesNotExist()

        val cancelDesc = context.getString(R.string.action_cancel)
        composeTestRule.onNodeWithContentDescription(cancelDesc).performClick()

        composeTestRule.onNodeWithText("Watch Later").assertIsDisplayed()
        composeTestRule.onNodeWithText("Linux Tech News").assertIsDisplayed()
    }
}
