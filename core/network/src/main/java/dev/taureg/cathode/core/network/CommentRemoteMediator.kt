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
import androidx.paging.LoadType
import androidx.paging.PagingState
import androidx.paging.RemoteMediator
import androidx.room.withTransaction
import dev.taureg.cathode.core.common.toAppError
import dev.taureg.cathode.core.database.CathodeDatabase
import dev.taureg.cathode.core.database.CommentEntity
import dev.taureg.cathode.core.database.RemoteKey
import kotlin.coroutines.cancellation.CancellationException

@OptIn(ExperimentalPagingApi::class)
class CommentRemoteMediator(
    private val videoUuid: String,
    private val database: CathodeDatabase,
    private val api: PeerTubeApi,
) : RemoteMediator<Int, CommentEntity>() {

    override suspend fun initialize(): InitializeAction {
        return InitializeAction.LAUNCH_INITIAL_REFRESH
    }

    override suspend fun load(
        loadType: LoadType,
        state: PagingState<Int, CommentEntity>,
    ): MediatorResult {
        return try {
            val offset = when (loadType) {
                LoadType.REFRESH -> 0
                LoadType.PREPEND -> return MediatorResult.Success(endOfPaginationReached = true)
                LoadType.APPEND -> {
                    val remoteKey = getRemoteKeyForLastItem(state)
                    val nextKey = remoteKey?.nextKey ?: return MediatorResult.Success(
                        endOfPaginationReached = remoteKey != null
                    )
                    nextKey
                }
            }

            val response = api.getCommentThreads(
                id = videoUuid,
                start = offset,
                count = state.config.pageSize
            )

            val comments = response.data
            val endOfPaginationReached = comments.isEmpty() ||
                    if (response.total > 0) {
                        offset + comments.size >= response.total
                    } else {
                        comments.size < state.config.pageSize
                    }

            database.withTransaction {
                if (loadType == LoadType.REFRESH) {
                    database.commentDao.clearCommentsByVideo(videoUuid)
                    database.remoteKeyDao.clearCommentRemoteKeysByVideo(videoUuid)
                }

                val prevKey =
                    if (offset == 0) null else (offset - state.config.pageSize).coerceAtLeast(0)
                val nextKey = if (endOfPaginationReached) null else offset + comments.size

                val keys = comments.map {
                    RemoteKey(
                        uuid = "comment_${videoUuid}_${it.id}",
                        prevKey = prevKey,
                        nextKey = nextKey
                    )
                }

                val entities = comments.map { it.toEntity(videoUuid) }

                database.remoteKeyDao.upsertAll(keys)
                database.commentDao.upsertAll(entities)
            }

            MediatorResult.Success(endOfPaginationReached = endOfPaginationReached)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            MediatorResult.Error(e.toAppError())
        }
    }

    private suspend fun getRemoteKeyForLastItem(state: PagingState<Int, CommentEntity>): RemoteKey? =
        state.pages
            .lastOrNull { it.data.isNotEmpty() }
            ?.data
            ?.lastOrNull()
            ?.let { comment ->
                database.remoteKeyDao.remoteKeysId("comment_${videoUuid}_${comment.id}")
            }
}
