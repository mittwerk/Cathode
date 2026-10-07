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

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.domain.CathodePlaylist
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AddToPlaylistBottomSheetTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    private val samplePlaylist = CathodePlaylist(
        id = 1L,
        title = "Favorites",
        description = "My favorites",
        isLocalOnly = true,
        videoCount = 3,
        videos = emptyList()
    )

    @Test
    fun `playlistListItem displays title and toggles on click`() {
        var toggledValue: Boolean? = null

        composeTestRule.setContent {
            dev.taureg.cathode.core.designsystem.theme.CathodeTheme(
                darkTheme = true,
                dynamicColor = false
            ) {
                PlaylistListItem(
                    playlist = samplePlaylist,
                    isChecked = false,
                    onToggle = { toggledValue = it }
                )
            }
        }

        composeTestRule.onNodeWithText("Favorites").assertIsDisplayed()
        composeTestRule.onNodeWithText("Favorites").performClick()

        toggledValue shouldBe true
    }

    @Test
    fun `createPlaylistDialog validates input and triggers onCreate`() {
        var createdTitle: String? = null
        var dismissed = false

        composeTestRule.setContent {
            dev.taureg.cathode.core.designsystem.theme.CathodeTheme(
                darkTheme = true,
                dynamicColor = false
            ) {
                CreatePlaylistDialog(
                    onDismiss = { dismissed = true },
                    onCreate = { createdTitle = it }
                )
            }
        }

        val createTitle = context.getString(R.string.playlists_create_title)
        val createButton = context.getString(R.string.action_create)
        val nameLabel = context.getString(R.string.playlists_create_name_label)

        composeTestRule.onNodeWithText(createTitle).assertIsDisplayed()
        composeTestRule.onNodeWithText(createButton).assertIsNotEnabled()

        composeTestRule.onNodeWithText(nameLabel).performTextInput("Cool Tracks")
        composeTestRule.onNodeWithText(createButton).assertIsEnabled().performClick()

        createdTitle shouldBe "Cool Tracks"
    }

    @Test
    fun `addToPlaylistContent displays title and playlists list`() {
        val state = AddToPlaylistState(
            playlists = listOf(samplePlaylist),
            isLoading = false,
            videoInPlaylistMap = mapOf(1L to true)
        )

        composeTestRule.setContent {
            dev.taureg.cathode.core.designsystem.theme.CathodeTheme(
                darkTheme = true,
                dynamicColor = false
            ) {
                AddToPlaylistContent(
                    state = state,
                    onDismissRequest = {},
                    onToggleVideoInPlaylist = { _, _ -> },
                    onCreatePlaylist = {}
                )
            }
        }

        val sheetTitle = context.getString(R.string.playlists_add_to_playlist)
        composeTestRule.onNodeWithText(sheetTitle).assertIsDisplayed()
        composeTestRule.onNodeWithText("Favorites").assertIsDisplayed()
    }
}
