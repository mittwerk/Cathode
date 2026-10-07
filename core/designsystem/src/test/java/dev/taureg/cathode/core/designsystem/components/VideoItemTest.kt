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
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.domain.CathodeVideoList
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class VideoItemTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private val sampleVideo = CathodeVideoList(
        id = 1,
        uuid = "uuid-123",
        title = "Sample Video Title",
        thumbnailUrl = "/thumb.jpg",
        authorName = "Super Creator",
        authorAvatarUrl = null,
        durationText = "12:34",
        viewsCount = "1500",
        publishedAt = "2026-01-01"
    )

    @Test
    fun `videoItem renders title, author, duration and triggers onClick`() {
        var clicked = false

        composeTestRule.setContent {
            VideoItem(
                video = sampleVideo,
                onClick = { clicked = true }
            )
        }

        composeTestRule.onNodeWithText("Sample Video Title").assertIsDisplayed()
        composeTestRule.onNodeWithText("Super Creator").assertIsDisplayed()
        composeTestRule.onNodeWithText("12:34").assertIsDisplayed()

        composeTestRule.onNodeWithText("Sample Video Title").performClick()
        clicked shouldBe true
    }

    @Test
    fun `videoItem triggers onMoreOptionsClick when more options button clicked`() {
        var moreClicked = false

        composeTestRule.setContent {
            VideoItem(
                video = sampleVideo,
                onClick = {},
                onMoreOptionsClick = { moreClicked = true }
            )
        }

        val moreDesc = context.getString(R.string.action_more_options)
        composeTestRule.onNodeWithContentDescription(moreDesc).assertIsDisplayed().performClick()

        moreClicked shouldBe true
    }
}
