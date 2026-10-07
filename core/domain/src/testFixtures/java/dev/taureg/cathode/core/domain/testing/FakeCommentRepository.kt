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

package dev.taureg.cathode.core.domain.testing

import androidx.paging.PagingData
import arrow.core.Either
import dev.taureg.cathode.core.common.AppError
import dev.taureg.cathode.core.domain.CathodeComment
import dev.taureg.cathode.core.domain.CommentRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import java.util.concurrent.atomic.AtomicInteger

class FakeCommentRepository : CommentRepository {
    var shouldFail: Boolean = false
    var errorToReturn: AppError = AppError.NetworkError("Failed to post comment")
    private val nextCommentId = AtomicInteger(1000)

    private val commentsMap = mutableMapOf<String, MutableStateFlow<List<CathodeComment>>>()

    fun setComments(videoUuid: String, comments: List<CathodeComment>) {
        getOrCreateFlow(videoUuid).value = comments
    }

    fun addComment(videoUuid: String, comment: CathodeComment) {
        val flow = getOrCreateFlow(videoUuid)
        flow.value += comment
    }

    fun getStoredComments(videoUuid: String): List<CathodeComment> {
        return commentsMap[videoUuid]?.value ?: emptyList()
    }

    private fun getOrCreateFlow(videoUuid: String): MutableStateFlow<List<CathodeComment>> {
        return commentsMap.getOrPut(videoUuid) { MutableStateFlow(emptyList()) }
    }

    override fun getCommentsForVideo(videoUuid: String): Flow<PagingData<CathodeComment>> {
        return getOrCreateFlow(videoUuid).asStateFlow().map { PagingData.from(it) }
    }

    override suspend fun postComment(
        videoUuid: String,
        text: String,
    ): Either<AppError, CathodeComment> {
        if (shouldFail) return Either.Left(errorToReturn)

        val newComment = CathodeComment(
            id = nextCommentId.getAndIncrement(),
            text = text,
            threadId = nextCommentId.get(),
            inReplyToCommentId = null,
            videoId = 1,
            videoUuid = videoUuid,
            createdAt = "2026-09-22T18:00:00Z",
            isDeleted = false,
            totalReplies = 0,
            accountName = "current_user",
            accountDisplayName = "Current User",
            accountAvatarUrl = null,
        )
        addComment(videoUuid, newComment)
        return Either.Right(newComment)
    }

    override suspend fun postCommentReply(
        videoUuid: String,
        parentCommentId: Int,
        text: String,
    ): Either<AppError, CathodeComment> {
        if (shouldFail) return Either.Left(errorToReturn)

        val newComment = CathodeComment(
            id = nextCommentId.getAndIncrement(),
            text = text,
            threadId = parentCommentId,
            inReplyToCommentId = parentCommentId,
            videoId = 1,
            videoUuid = videoUuid,
            createdAt = "2026-09-22T18:00:00Z",
            isDeleted = false,
            totalReplies = 0,
            accountName = "current_user",
            accountDisplayName = "Current User",
            accountAvatarUrl = null,
        )
        addComment(videoUuid, newComment)
        return Either.Right(newComment)
    }

    override suspend fun deleteComment(
        videoUuid: String,
        commentId: Int,
    ): Either<AppError, Unit> {
        if (shouldFail) return Either.Left(errorToReturn)
        val flow = getOrCreateFlow(videoUuid)
        flow.value = flow.value.filterNot { it.id == commentId }
        return Either.Right(Unit)
    }
}
