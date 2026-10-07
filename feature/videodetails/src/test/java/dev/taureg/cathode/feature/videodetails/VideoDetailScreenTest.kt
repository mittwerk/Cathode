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

package dev.taureg.cathode.feature.videodetails

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.designsystem.core.UiText
import dev.taureg.cathode.core.designsystem.theme.CathodeTheme
import dev.taureg.cathode.core.domain.CathodeVideoDetails
import dev.taureg.cathode.core.domain.CathodeVideoList
import dev.taureg.cathode.core.domain.VideoQuality
import dev.taureg.cathode.core.domain.VideoRating
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h915dp")
class VideoDetailScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private val sampleVideoDetails =
        CathodeVideoDetails(
            id = 1,
            uuid = "test-video-uuid",
            title = "Awesome Linux Tutorial",
            description = "This is an in-depth video about Debian Linux.",
            durationText = "15:42",
            viewsCount = "12K",
            publishedAt = "2 days ago",
            authorName = "PenguinTech",
            authorAvatarUrl = null,
            thumbnailUrl = "https://example.com/thumb.jpg",
            streamUrl = "https://example.com/stream.mp4",
        )

    private val sampleRelatedVideo =
        CathodeVideoList(
            id = 2,
            uuid = "related-video-uuid",
            title = "Advanced Shell Scripting",
            durationText = "08:20",
            viewsCount = "5.4K",
            publishedAt = "1 week ago",
            authorName = "PenguinTech",
            authorAvatarUrl = null,
            thumbnailUrl = "https://example.com/thumb2.jpg",
        )

    @Test
    fun videoDetailContent_displaysVideoDetailsAndTriggersActions() {
        var watchLaterClicked = false
        var addToPlaylistClicked = false
        var shareClicked = false
        var searchClicked = false

        val state =
            VideoDetailState(
                isLoading = false,
                videoDetails = sampleVideoDetails,
                relatedVideos = emptyList(),
            )

        composeTestRule.setContent {
            CathodeTheme(darkTheme = true, dynamicColor = false) {
                VideoDetailContent(
                    state = state,
                    onAddToWatchLater = { watchLaterClicked = true },
                    onAddToPlaylist = { addToPlaylistClicked = true },
                    onShare = { shareClicked = true },
                    onSearchClick = { searchClicked = true },
                )
            }
        }

        // Verify title, author, description
        composeTestRule.onNodeWithText("Awesome Linux Tutorial").assertIsDisplayed()
        composeTestRule.onNodeWithText("PenguinTech").assertIsDisplayed()
        composeTestRule
            .onNodeWithText("This is an in-depth video about Debian Linux.")
            .assertIsDisplayed()

        // Verify watch later click
        val watchLaterDesc = context.getString(R.string.playlist_watch_later)
        composeTestRule
            .onNodeWithContentDescription(watchLaterDesc)
            .assertIsDisplayed()
            .performClick()
        watchLaterClicked shouldBe true

        // Verify add to playlist click
        val addToPlaylistDesc = context.getString(R.string.playlist_add)
        composeTestRule
            .onNodeWithContentDescription(addToPlaylistDesc)
            .assertIsDisplayed()
            .performClick()
        addToPlaylistClicked shouldBe true

        // Verify share click
        val shareDesc = context.getString(R.string.action_share)
        composeTestRule.onNodeWithContentDescription(shareDesc).assertIsDisplayed().performClick()
        shareClicked shouldBe true

        // Verify search click
        val searchDesc = context.getString(R.string.action_search)
        composeTestRule.onNodeWithContentDescription(searchDesc).assertIsDisplayed().performClick()
        searchClicked shouldBe true
    }

    @Test
    fun videoDetailContent_errorState_displaysErrorMessageAndTriggersRetry() {
        var retryClicked = false
        val state =
            VideoDetailState(
                isLoading = false,
                error = UiText.DynamicString("Connection timed out"),
            )

        composeTestRule.setContent {
            CathodeTheme(darkTheme = true, dynamicColor = false) {
                VideoDetailContent(
                    state = state,
                    onRetry = { retryClicked = true },
                )
            }
        }

        composeTestRule.onNodeWithText("Connection timed out").assertIsDisplayed()
        val retryText = context.getString(R.string.action_retry)
        composeTestRule.onNodeWithText(retryText).assertIsDisplayed().performClick()
        retryClicked shouldBe true
    }

    @Test
    fun videoDetailContent_displaysRelatedVideos() {
        var relatedClickedUuid: String? = null

        val state =
            VideoDetailState(
                isLoading = false,
                videoDetails = null,
                relatedVideos = listOf(sampleRelatedVideo),
            )

        composeTestRule.setContent {
            CathodeTheme(darkTheme = true, dynamicColor = false) {
                VideoDetailContent(
                    state = state,
                    onRelatedVideoClick = { relatedClickedUuid = it },
                )
            }
        }

        val recommendationsHeader = context.getString(R.string.recommendations_title)
        composeTestRule.onNodeWithText(recommendationsHeader).assertIsDisplayed()
        composeTestRule
            .onNodeWithText("Advanced Shell Scripting")
            .assertIsDisplayed()
            .performClick()

        relatedClickedUuid shouldBe "related-video-uuid"
    }

    @Test
    fun videoDetailContent_displaysResumePrompt_andHandlesResumeAndStartOver() {
        var resumeClicked = false
        var startOverClicked = false

        val state =
            VideoDetailState(
                isLoading = false,
                videoDetails = sampleVideoDetails,
                showResumePrompt = true,
                resumePositionMs = 65000L,
            )

        composeTestRule.setContent {
            CathodeTheme(darkTheme = true, dynamicColor = false) {
                VideoDetailContent(
                    state = state,
                    onResumePlayback = { resumeClicked = true },
                    onStartOver = { startOverClicked = true },
                )
            }
        }

        val promptText = context.getString(R.string.resume_playback_prompt, "01:05")
        composeTestRule.onNodeWithText(promptText).assertIsDisplayed()

        val resumeText = context.getString(R.string.action_resume)
        composeTestRule.onNodeWithText(resumeText).assertIsDisplayed().performClick()
        resumeClicked shouldBe true

        val startOverText = context.getString(R.string.action_start_over)
        composeTestRule.onNodeWithText(startOverText).assertIsDisplayed().performClick()
        startOverClicked shouldBe true
    }

    @Test
    fun videoDetailContent_displaysPlaybackSpeed_andHandlesSpeedSelection() {
        var selectedSpeed: Float? = null

        val state =
            VideoDetailState(
                isLoading = false,
                videoDetails = sampleVideoDetails,
                streamUrl = "https://example.com/stream.mp4",
                playbackSpeed = 1.0f,
            )

        composeTestRule.setContent {
            CathodeTheme(darkTheme = true, dynamicColor = false) {
                VideoDetailContent(
                    state = state,
                    onSpeedSelected = { selectedSpeed = it },
                )
            }
        }

        composeTestRule.onNodeWithText("1.0x").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithText("1.5x").assertIsDisplayed().performClick()

        selectedSpeed shouldBe 1.5f
    }

    @Test
    fun videoDetailContent_displaysQualityBadge_andHandlesQualitySelection() {
        var selectedQuality: VideoQuality? = null

        val qualities =
            listOf(
                VideoQuality(height = 0, label = "Auto", isSelected = true),
                VideoQuality(height = 720, label = "720p", isSelected = false),
                VideoQuality(height = 1080, label = "1080p", isSelected = false),
            )

        val state =
            VideoDetailState(
                isLoading = false,
                videoDetails = sampleVideoDetails,
                streamUrl = "https://example.com/stream.mp4",
                availableQualities = qualities,
                selectedQuality = qualities[0],
            )

        composeTestRule.setContent {
            CathodeTheme(darkTheme = true, dynamicColor = false) {
                VideoDetailContent(
                    state = state,
                    onQualitySelected = { selectedQuality = it },
                )
            }
        }

        val autoText = context.getString(R.string.quality_auto)
        composeTestRule.onNodeWithTag("player_quality_badge").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithText("720p").assertIsDisplayed().performClick()

        selectedQuality?.height shouldBe 720
    }

    @Test
    fun videoDetailContent_gestureHUDs_displayedWhenTriggered() {
        val state =
            VideoDetailState(
                isLoading = false,
                videoDetails = sampleVideoDetails,
                streamUrl = "https://example.com/stream.mp4",
            )

        composeTestRule.setContent {
            CathodeTheme(darkTheme = true, dynamicColor = false) {
                VideoDetailContent(
                    state = state,
                    playerContent = {
                        Box {
                            PlayerSeekHud(
                                visible = true,
                                isForward = false,
                                modifier = Modifier.testTag("player_rewind_hud"),
                            )
                            PlayerSeekHud(
                                visible = true,
                                isForward = true,
                                modifier = Modifier.testTag("player_forward_hud"),
                            )
                            PlayerValueHud(
                                visible = true,
                                icon = Icons.Default.BrightnessMedium,
                                percent = 75,
                                progress = 0.75f,
                                modifier = Modifier.testTag("player_brightness_hud"),
                            )
                            PlayerValueHud(
                                visible = true,
                                icon = Icons.AutoMirrored.Filled.VolumeUp,
                                percent = 50,
                                progress = 0.50f,
                                modifier = Modifier.testTag("player_volume_hud"),
                            )
                        }
                    },
                )
            }
        }

        composeTestRule.onNodeWithTag("player_rewind_hud").assertIsDisplayed()
        composeTestRule.onNodeWithText("-10s").assertIsDisplayed()

        composeTestRule.onNodeWithTag("player_forward_hud").assertIsDisplayed()
        composeTestRule.onNodeWithText("+10s").assertIsDisplayed()

        composeTestRule.onNodeWithTag("player_brightness_hud").assertIsDisplayed()
        composeTestRule.onNodeWithText("75%").assertIsDisplayed()

        composeTestRule.onNodeWithTag("player_volume_hud").assertIsDisplayed()
        composeTestRule.onNodeWithText("50%").assertIsDisplayed()
    }

    @Test
    fun videoDetailContent_displaysPlaybackQueueAndTriggersClick() {
        var clickedQueueUuid: String? = null
        var prevClicked = false
        var nextClicked = false

        val queueItem1 =
            CathodeVideoList(
                id = 1,
                uuid = "test-video-uuid",
                title = "Awesome Linux Tutorial",
                durationText = "15:42",
                viewsCount = "12K",
                publishedAt = "2 days ago",
                authorName = "PenguinTech",
                authorAvatarUrl = null,
                thumbnailUrl = "https://example.com/thumb.jpg",
            )
        val queueItem2 = sampleRelatedVideo

        val state =
            VideoDetailState(
                isLoading = false,
                currentVideoUuid = "test-video-uuid",
                videoDetails = sampleVideoDetails,
                queue = listOf(queueItem1, queueItem2),
            )

        composeTestRule.setContent {
            CathodeTheme(darkTheme = true, dynamicColor = false) {
                VideoDetailContent(
                    state = state,
                    onQueueVideoClick = { clickedQueueUuid = it },
                    onPreviousVideoClick = { prevClicked = true },
                    onNextVideoClick = { nextClicked = true },
                )
            }
        }

        val queueTitle = context.getString(R.string.playback_queue_title)
        composeTestRule.onNodeWithText(queueTitle).performScrollTo().assertIsDisplayed()
        composeTestRule
            .onNodeWithText("Advanced Shell Scripting")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        clickedQueueUuid shouldBe "related-video-uuid"
    }

    @Test
    fun videoDetailContent_triggersLikeAndDislikeActions() {
        var likeClicked = false
        var dislikeClicked = false

        val state =
            VideoDetailState(
                isLoading = false,
                videoDetails = sampleVideoDetails,
                likesCount = 42,
                dislikesCount = 3,
                userRating = VideoRating.LIKE,
            )

        composeTestRule.setContent {
            CathodeTheme(darkTheme = true, dynamicColor = false) {
                VideoDetailContent(
                    state = state,
                    onToggleLike = { likeClicked = true },
                    onToggleDislike = { dislikeClicked = true },
                )
            }
        }

        composeTestRule.onNodeWithTag("action_like").assertIsDisplayed().performClick()
        likeClicked shouldBe true

        composeTestRule.onNodeWithTag("action_dislike").assertIsDisplayed().performClick()
        dislikeClicked shouldBe true
    }

    @Test
    fun videoDetailContent_displaysSubscribeButtonAndTriggersClick() {
        var toggleSubscriptionClicked = false

        val state =
            VideoDetailState(
                isLoading = false,
                videoDetails = sampleVideoDetails,
                isSubscribed = false,
            )

        composeTestRule.setContent {
            CathodeTheme(darkTheme = true, dynamicColor = false) {
                VideoDetailContent(
                    state = state,
                    onToggleSubscription = { toggleSubscriptionClicked = true },
                )
            }
        }

        val subscribeButton = composeTestRule.onNodeWithTag("channel_subscribe_button")
        subscribeButton.assertIsDisplayed()
        subscribeButton.performClick()
        toggleSubscriptionClicked shouldBe true

        composeTestRule
            .onNodeWithText(context.getString(R.string.channel_subscribe))
            .assertIsDisplayed()
    }

    @Test
    fun videoDetailContent_displaysSubscribedButtonWhenSubscribed() {
        val state =
            VideoDetailState(
                isLoading = false,
                videoDetails = sampleVideoDetails,
                isSubscribed = true,
            )

        composeTestRule.setContent {
            CathodeTheme(darkTheme = true, dynamicColor = false) {
                VideoDetailContent(
                    state = state,
                )
            }
        }

        val subscribeButton = composeTestRule.onNodeWithTag("channel_subscribe_button")
        subscribeButton.assertIsDisplayed()
        composeTestRule
            .onNodeWithText(context.getString(R.string.channel_subscribed))
            .assertIsDisplayed()
    }

    @Test
    fun videoDetailContent_displaysEqualizerBarWhenStreamUrlIsPresent() {
        val state =
            VideoDetailState(
                isLoading = false,
                videoDetails = sampleVideoDetails,
                streamUrl = "https://example.com/stream.mp4",
            )

        composeTestRule.setContent {
            CathodeTheme(darkTheme = true, dynamicColor = false) {
                VideoDetailContent(
                    state = state,
                    isPlaying = true,
                )
            }
        }

        composeTestRule.onNodeWithTag("equalizer_visualizer_bar").assertIsDisplayed()
    }

    @Test
    fun videoDetailContent_doesNotDisplayEqualizerBarWhenStreamUrlIsNull() {
        val state =
            VideoDetailState(
                isLoading = false,
                videoDetails = sampleVideoDetails,
                streamUrl = null,
            )

        composeTestRule.setContent {
            CathodeTheme(darkTheme = true, dynamicColor = false) {
                VideoDetailContent(
                    state = state,
                    isPlaying = false,
                )
            }
        }

        composeTestRule.onNodeWithTag("equalizer_visualizer_bar").assertDoesNotExist()
    }

    @Test
    fun videoDetailContent_triggersEqualizerClick() {
        var eqClicked = false
        val state =
            VideoDetailState(
                isLoading = false,
                videoDetails = sampleVideoDetails,
                streamUrl = "https://example.com/stream.mp4",
            )

        composeTestRule.setContent {
            CathodeTheme(darkTheme = true, dynamicColor = false) {
                VideoDetailContent(
                    state = state,
                    isPlaying = true,
                    onEqualizerClick = { eqClicked = true },
                )
            }
        }

        composeTestRule.onNodeWithTag("equalizer_visualizer_bar").assertIsDisplayed().performClick()
        eqClicked shouldBe true
    }
}
