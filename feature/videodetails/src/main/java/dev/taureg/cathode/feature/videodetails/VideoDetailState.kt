/*
 * Copyright (c) 2025-2026 mittwerk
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

import androidx.compose.runtime.Immutable
import dev.taureg.cathode.core.designsystem.core.UiText
import dev.taureg.cathode.core.domain.CathodeComment
import dev.taureg.cathode.core.domain.CathodeVideoDetails
import dev.taureg.cathode.core.domain.CathodeVideoList
import dev.taureg.cathode.core.domain.VideoQuality
import dev.taureg.cathode.core.domain.VideoRating

@Immutable
data class VideoDetailState(
    val isLoading: Boolean = false,
    val currentVideoUuid: String? = null,
    val videoDetails: CathodeVideoDetails? = null,
    val relatedVideos: List<CathodeVideoList> = emptyList(),
    val streamUrl: String? = null,
    val error: UiText? = null,
    val instanceUrl: String? = null,
    val resumePositionMs: Long? = null,
    val showResumePrompt: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val availableQualities: List<VideoQuality> = emptyList(),
    val selectedQuality: VideoQuality? = null,
    val queue: List<CathodeVideoList> = emptyList(),
    val commentInputText: String = "",
    val isPostingComment: Boolean = false,
    val isLoggedIn: Boolean = false,
    val userRating: VideoRating = VideoRating.NONE,
    val likesCount: Long = 0L,
    val dislikesCount: Long = 0L,
    val isRatingLoading: Boolean = false,
    val replyingToComment: CathodeComment? = null,
    val isSubscribed: Boolean = false,
    val isSubscribing: Boolean = false,
)

