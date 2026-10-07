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

package dev.taureg.cathode.feature.videodetails.delegates

import arrow.core.Either
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.domain.VideoRating
import dev.taureg.cathode.core.domain.VideoRepository
import dev.taureg.cathode.feature.videodetails.VideoDetailState
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class VideoRatingDelegateTest {

    private val videoRepository: VideoRepository = mockk()
    private val delegate = VideoRatingDelegate(videoRepository)

    @Test
    fun `getUserRating calls videoRepository getUserVideoRating`() = runTest {
        coEvery { videoRepository.getUserVideoRating("uuid-1") } returns Either.Right(VideoRating.LIKE)

        val result = delegate.getUserRating("uuid-1")
        assertEquals(Either.Right(VideoRating.LIKE), result)
        coVerify { videoRepository.getUserVideoRating("uuid-1") }
    }

    @Test
    fun `calculateLikeTransition from NONE to LIKE increments likes`() {
        val state = VideoDetailState(
            userRating = VideoRating.NONE,
            likesCount = 10,
            dislikesCount = 2,
        )

        val transition = delegate.calculateLikeTransition(state)
        assertEquals(VideoRating.LIKE, transition.targetRating)
        assertEquals(11L, transition.newLikes)
        assertEquals(2L, transition.newDislikes)
    }

    @Test
    fun `calculateLikeTransition from LIKE to NONE decrements likes`() {
        val state = VideoDetailState(
            userRating = VideoRating.LIKE,
            likesCount = 10,
            dislikesCount = 2,
        )

        val transition = delegate.calculateLikeTransition(state)
        assertEquals(VideoRating.NONE, transition.targetRating)
        assertEquals(9L, transition.newLikes)
        assertEquals(2L, transition.newDislikes)
    }

    @Test
    fun `calculateDislikeTransition from NONE to DISLIKE increments dislikes`() {
        val state = VideoDetailState(
            userRating = VideoRating.NONE,
            likesCount = 10,
            dislikesCount = 2,
        )

        val transition = delegate.calculateDislikeTransition(state)
        assertEquals(VideoRating.DISLIKE, transition.targetRating)
        assertEquals(10L, transition.newLikes)
        assertEquals(3L, transition.newDislikes)
    }

    @Test
    fun `calculateDislikeTransition from DISLIKE to NONE decrements dislikes`() {
        val state = VideoDetailState(
            userRating = VideoRating.DISLIKE,
            likesCount = 10,
            dislikesCount = 2,
        )

        val transition = delegate.calculateDislikeTransition(state)
        assertEquals(VideoRating.NONE, transition.targetRating)
        assertEquals(10L, transition.newLikes)
        assertEquals(1L, transition.newDislikes)
    }

    @Test
    fun `calculateLikeTransition from DISLIKE to LIKE increments likes and decrements dislikes`() {
        val state = VideoDetailState(
            userRating = VideoRating.DISLIKE,
            likesCount = 10,
            dislikesCount = 5,
        )

        val transition = delegate.calculateLikeTransition(state)
        assertEquals(VideoRating.LIKE, transition.targetRating)
        assertEquals(11L, transition.newLikes)
        assertEquals(4L, transition.newDislikes)
    }

    @Test
    fun `calculateDislikeTransition from LIKE to DISLIKE increments dislikes and decrements likes`() {
        val state = VideoDetailState(
            userRating = VideoRating.LIKE,
            likesCount = 10,
            dislikesCount = 5,
        )

        val transition = delegate.calculateDislikeTransition(state)
        assertEquals(VideoRating.DISLIKE, transition.targetRating)
        assertEquals(9L, transition.newLikes)
        assertEquals(6L, transition.newDislikes)
    }

    @Test
    fun `executeRating maps LIKE to video_liked string resource`() = runTest {
        coEvery { videoRepository.rateVideo("uuid-1", VideoRating.LIKE) } returns Either.Right(VideoRating.LIKE)
        val transition = RatingTransition(
            targetRating = VideoRating.LIKE,
            newLikes = 1,
            newDislikes = 0,
            oldRating = VideoRating.NONE,
            oldLikes = 0,
            oldDislikes = 0,
        )

        val result = delegate.executeRating("uuid-1", transition)
        assertEquals(Either.Right(R.string.video_liked), result)
    }

    @Test
    fun `executeRating maps DISLIKE to video_disliked string resource`() = runTest {
        coEvery { videoRepository.rateVideo("uuid-1", VideoRating.DISLIKE) } returns Either.Right(VideoRating.DISLIKE)
        val transition = RatingTransition(
            targetRating = VideoRating.DISLIKE,
            newLikes = 0,
            newDislikes = 1,
            oldRating = VideoRating.NONE,
            oldLikes = 0,
            oldDislikes = 0,
        )

        val result = delegate.executeRating("uuid-1", transition)
        assertEquals(Either.Right(R.string.video_disliked), result)
    }

    @Test
    fun `executeRating maps NONE to video_rating_removed string resource`() = runTest {
        coEvery { videoRepository.rateVideo("uuid-1", VideoRating.NONE) } returns Either.Right(VideoRating.NONE)
        val transition = RatingTransition(
            targetRating = VideoRating.NONE,
            newLikes = 0,
            newDislikes = 0,
            oldRating = VideoRating.LIKE,
            oldLikes = 1,
            oldDislikes = 0,
        )

        val result = delegate.executeRating("uuid-1", transition)
        assertEquals(Either.Right(R.string.video_rating_removed), result)
    }

    @Test
    fun `executeRating returns Left on repository failure`() = runTest {
        val error = dev.taureg.cathode.core.common.AppError.NetworkError("Network failed")
        coEvery { videoRepository.rateVideo("uuid-1", VideoRating.LIKE) } returns Either.Left(error)
        val transition = RatingTransition(
            targetRating = VideoRating.LIKE,
            newLikes = 1,
            newDislikes = 0,
            oldRating = VideoRating.NONE,
            oldLikes = 0,
            oldDislikes = 0,
        )

        val result = delegate.executeRating("uuid-1", transition)
        assertEquals(Either.Left(error), result)
    }
}
