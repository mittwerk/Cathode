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

package dev.taureg.cathode.feature.videodetails.delegates

import arrow.core.Either
import dev.taureg.cathode.core.common.AppError
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.domain.VideoRating
import dev.taureg.cathode.core.domain.VideoRepository
import dev.taureg.cathode.feature.videodetails.VideoDetailState
import javax.inject.Inject

/**
 * Data class representing the optimistic state change and rollback state for a video rating.
 */
data class RatingTransition(
    val targetRating: VideoRating,
    val newLikes: Long,
    val newDislikes: Long,
    val oldRating: VideoRating,
    val oldLikes: Long,
    val oldDislikes: Long,
)

/**
 * Delegate responsible for handling video rating calculations and repository interactions.
 */
class VideoRatingDelegate @Inject constructor(
    private val videoRepository: VideoRepository,
) {

    suspend fun getUserRating(videoUuid: String): Either<AppError, VideoRating> =
        videoRepository.getUserVideoRating(videoUuid)

    fun calculateLikeTransition(state: VideoDetailState): RatingTransition {
        val oldRating = state.userRating
        val oldLikes = state.likesCount
        val oldDislikes = state.dislikesCount

        val targetRating = if (oldRating == VideoRating.LIKE) VideoRating.NONE else VideoRating.LIKE
        val newLikes = when (oldRating) {
            VideoRating.LIKE -> (oldLikes - 1).coerceAtLeast(0)
            else -> oldLikes + 1
        }
        val newDislikes = when (oldRating) {
            VideoRating.DISLIKE -> (oldDislikes - 1).coerceAtLeast(0)
            else -> oldDislikes
        }

        return RatingTransition(
            targetRating = targetRating,
            newLikes = newLikes,
            newDislikes = newDislikes,
            oldRating = oldRating,
            oldLikes = oldLikes,
            oldDislikes = oldDislikes,
        )
    }

    fun calculateDislikeTransition(state: VideoDetailState): RatingTransition {
        val oldRating = state.userRating
        val oldLikes = state.likesCount
        val oldDislikes = state.dislikesCount

        val targetRating = if (oldRating == VideoRating.DISLIKE) VideoRating.NONE else VideoRating.DISLIKE
        val newDislikes = when (oldRating) {
            VideoRating.DISLIKE -> (oldDislikes - 1).coerceAtLeast(0)
            else -> oldDislikes + 1
        }
        val newLikes = when (oldRating) {
            VideoRating.LIKE -> (oldLikes - 1).coerceAtLeast(0)
            else -> oldLikes
        }

        return RatingTransition(
            targetRating = targetRating,
            newLikes = newLikes,
            newDislikes = newDislikes,
            oldRating = oldRating,
            oldLikes = oldLikes,
            oldDislikes = oldDislikes,
        )
    }

    suspend fun executeRating(
        videoUuid: String,
        transition: RatingTransition,
    ): Either<AppError, Int> {
        return videoRepository.rateVideo(videoUuid, transition.targetRating).map { actualRating ->
            when (actualRating) {
                VideoRating.LIKE -> R.string.video_liked
                VideoRating.NONE -> R.string.video_rating_removed
                VideoRating.DISLIKE -> R.string.video_disliked
            }
        }
    }
}
