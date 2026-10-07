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

import androidx.paging.PagingData
import arrow.core.Either
import dev.taureg.cathode.core.common.AppError
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.domain.CathodeComment
import dev.taureg.cathode.core.domain.CommentRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import javax.inject.Inject

/**
 * Delegate responsible for comment operations: pagination, posting, replies, and deletion.
 */
class VideoCommentsDelegate @Inject constructor(
    private val commentRepository: CommentRepository,
) {

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeComments(videoUuidFlow: Flow<String?>): Flow<PagingData<CathodeComment>> {
        return videoUuidFlow
            .filterNotNull()
            .flatMapLatest { commentRepository.getCommentsForVideo(it) }
    }

    suspend fun postComment(
        videoUuid: String,
        text: String,
        replyingTo: CathodeComment?,
    ): Either<AppError, Int> {
        val result = if (replyingTo != null) {
            commentRepository.postCommentReply(videoUuid, replyingTo.id, text)
        } else {
            commentRepository.postComment(videoUuid, text)
        }

        return result.map {
            if (replyingTo != null) {
                R.string.comment_reply_success
            } else {
                R.string.comment_success
            }
        }
    }

    suspend fun deleteComment(
        videoUuid: String,
        commentId: Int,
    ): Either<AppError, Unit> {
        return commentRepository.deleteComment(videoUuid, commentId)
    }
}
