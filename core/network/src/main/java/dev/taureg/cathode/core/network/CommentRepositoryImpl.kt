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

package dev.taureg.cathode.core.network

import androidx.paging.ExperimentalPagingApi
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.map
import arrow.core.Either
import arrow.core.raise.catch
import arrow.core.raise.either
import arrow.core.raise.ensure
import dev.taureg.cathode.core.common.AppError
import dev.taureg.cathode.core.common.toAppError
import dev.taureg.cathode.core.database.CathodeDatabase
import dev.taureg.cathode.core.domain.CathodeComment
import dev.taureg.cathode.core.domain.CommentRepository
import dev.taureg.cathode.core.domain.SettingsRepository
import dev.taureg.cathode.core.domain.UserToken
import dev.taureg.cathode.core.network.dto.comment.PostCommentRequest
import io.ktor.http.isSuccess
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CommentRepositoryImpl @Inject constructor(
    private val api: PeerTubeApi,
    private val database: CathodeDatabase,
    private val settingsRepository: SettingsRepository,
) : CommentRepository {

    @OptIn(ExperimentalPagingApi::class)
    override fun getCommentsForVideo(videoUuid: String): Flow<PagingData<CathodeComment>> {
        return Pager(
            config = PagingConfig(
                pageSize = COMMENTS_PAGE_SIZE,
                initialLoadSize = COMMENTS_PAGE_SIZE * 3,
                prefetchDistance = 5,
                enablePlaceholders = false,
            ),
            remoteMediator = CommentRemoteMediator(
                videoUuid = videoUuid,
                database = database,
                api = api,
            ),
            pagingSourceFactory = { database.commentDao.getCommentsByVideo(videoUuid) }
        ).flow.map { pagingData ->
            pagingData.map { it.toDomain() }
        }
    }

    override suspend fun postComment(
        videoUuid: String,
        text: String
    ): Either<AppError, CathodeComment> = either {
        val trimmed = text.trim()
        ensure(trimmed.isNotBlank()) {
            AppError.Validation(message = "Comment text cannot be empty")
        }
        val userToken = settingsRepository.userTokenFlow.first().getOrNull()?.let(::UserToken)
        ensure(userToken != null) {
            AppError.AuthError(message = "Authentication required to post comments")
        }
        val response = catch({
            api.postCommentThread(
                id = videoUuid,
                request = PostCommentRequest(text = trimmed),
                authorization = userToken.bearer,
            )
        }) { throwable ->
            raise(throwable.toAppError())
        }

        val entity = response.comment.toEntity(videoUuid)
        catch({
            database.commentDao.upsertAll(listOf(entity))
        }) { throwable ->
            raise(throwable.toAppError())
        }

        entity.toDomain()
    }

    override suspend fun postCommentReply(
        videoUuid: String,
        parentCommentId: Int,
        text: String,
    ): Either<AppError, CathodeComment> = either {
        val trimmed = text.trim()
        ensure(trimmed.isNotBlank()) {
            AppError.Validation(message = "Comment text cannot be empty")
        }
        val userToken = settingsRepository.userTokenFlow.first().getOrNull()?.let(::UserToken)
        ensure(userToken != null) {
            AppError.AuthError(message = "Authentication required to post comments")
        }
        val response = catch({
            api.postCommentReply(
                id = videoUuid,
                commentId = parentCommentId,
                request = PostCommentRequest(text = trimmed),
                authorization = userToken.bearer,
            )
        }) { throwable ->
            raise(throwable.toAppError())
        }

        val entity = response.comment.toEntity(videoUuid)
        catch({
            database.commentDao.upsertAll(listOf(entity))
        }) { throwable ->
            raise(throwable.toAppError())
        }

        entity.toDomain()
    }

    override suspend fun deleteComment(videoUuid: String, commentId: Int): Either<AppError, Unit> =
        either {
            val tokenOption = settingsRepository.userTokenFlow.first()
            val token = tokenOption.fold(
                ifEmpty = { null },
                ifSome = { it }
            )
            ensure(!token.isNullOrBlank()) {
                AppError.AuthError(message = "Authentication required to delete comments")
            }
            val userToken = UserToken(token)
            val response = catch({
                api.deleteComment(
                    id = videoUuid,
                    commentId = commentId,
                    authorization = userToken.bearer,
                )
            }) { throwable ->
                raise(throwable.toAppError())
            }

            if (!response.status.isSuccess()) {
                val code = response.status.value
                if (code == 401 || code == 403) {
                    val message = if (code == 403) {
                        "You are not authorized to delete this comment"
                    } else {
                        "Authentication expired"
                    }
                    raise(AppError.AuthError(isExpired = code == 401, message = message))
                }
                val message = when (code) {
                    404 -> "Comment not found"
                    409 -> "Comment already deleted"
                    else -> "Failed to delete comment ($code)"
                }
                raise(AppError.HttpError(statusCode = code, message = message))
            }

            catch({
                database.commentDao.deleteCommentById(commentId)
            }) { throwable ->
                raise(throwable.toAppError())
            }
        }

    companion object {
        private const val COMMENTS_PAGE_SIZE = 15
    }
}
