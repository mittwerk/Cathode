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
import dev.taureg.cathode.core.domain.CathodeComment
import dev.taureg.cathode.core.domain.testing.FakeCommentRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoCommentsDelegateTest {

    private val commentRepository = FakeCommentRepository()
    private val delegate = VideoCommentsDelegate(commentRepository)

    @Test
    fun `postComment top-level returns comment_success`() = runTest {
        val result = delegate.postComment("uuid-1", "Hello world", null)
        assertEquals(Either.Right(R.string.comment_success), result)
    }

    @Test
    fun `postComment reply returns comment_reply_success`() = runTest {
        val parent = CathodeComment(
            id = 42,
            text = "Parent comment",
            threadId = 42,
            inReplyToCommentId = null,
            videoId = 1,
            videoUuid = "uuid-1",
            createdAt = "2026-01-01",
            isDeleted = false,
            totalReplies = 0,
            accountName = "user",
            accountDisplayName = "User",
            accountAvatarUrl = null,
        )
        val result = delegate.postComment("uuid-1", "Reply text", parent)
        assertEquals(Either.Right(R.string.comment_reply_success), result)
    }

    @Test
    fun `deleteComment calls repository deleteComment`() = runTest {
        val result = delegate.deleteComment("uuid-1", 42)
        assertEquals(Either.Right(Unit), result)
    }

    @Test
    fun `postComment returns Left on repository failure`() = runTest {
        commentRepository.shouldFail = true
        val result = delegate.postComment("uuid-1", "Test", null)
        assertTrue(result.isLeft())
    }

    @Test
    fun `deleteComment returns Left on repository failure`() = runTest {
        commentRepository.shouldFail = true
        val result = delegate.deleteComment("uuid-1", 42)
        assertTrue(result.isLeft())
    }
}
