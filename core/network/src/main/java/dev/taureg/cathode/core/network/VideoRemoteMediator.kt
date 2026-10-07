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
import dev.taureg.cathode.core.database.RemoteKey
import dev.taureg.cathode.core.database.VideoEntity
import kotlin.coroutines.cancellation.CancellationException

@OptIn(ExperimentalPagingApi::class)
class VideoRemoteMediator(
    private val database: CathodeDatabase,
    private val api: PeerTubeApi,
) : RemoteMediator<Int, VideoEntity>() {

    override suspend fun initialize(): InitializeAction {
        return InitializeAction.LAUNCH_INITIAL_REFRESH
    }

    override suspend fun load(
        loadType: LoadType,
        state: PagingState<Int, VideoEntity>,
    ): MediatorResult {
        return try {
            val offset = when (loadType) {
                LoadType.REFRESH -> 0
                LoadType.PREPEND -> return MediatorResult.Success(endOfPaginationReached = true)
                LoadType.APPEND -> {
                    val remoteKey = getRemoteKeyForLastItem(state)
                        ?: return MediatorResult.Success(endOfPaginationReached = false)
                    remoteKey.nextKey ?: return MediatorResult.Success(
                        endOfPaginationReached = true
                    )
                }
            }

            val response = api.getVideos(
                start = offset,
                count = state.config.pageSize
            )
            val videos = response.data

            val endOfPaginationReached = videos.isEmpty() ||
                    if (response.total > 0) {
                        offset + videos.size >= response.total
                    } else {
                        videos.size < state.config.pageSize
                    }

            database.withTransaction {
                if (loadType == LoadType.REFRESH) {
                    database.remoteKeyDao.clearVideoRemoteKeys()
                    database.videoDao.clearAll()
                }

                val prevKey =
                    if (offset == 0) null else (offset - state.config.pageSize).coerceAtLeast(0)
                val nextKey = if (endOfPaginationReached) null else offset + videos.size

                val keys = videos.mapNotNull { video ->
                    val cleanUuid = video.uuid.trim()
                    if (cleanUuid.isNotEmpty()) {
                        RemoteKey(
                            uuid = cleanUuid,
                            prevKey = prevKey,
                            nextKey = nextKey
                        )
                    } else {
                        null
                    }
                }
                val entities = videos.mapNotNull { video ->
                    val cleanUuid = video.uuid.trim()
                    if (cleanUuid.isNotEmpty()) {
                        video.copy(uuid = cleanUuid).toEntity()
                    } else {
                        null
                    }
                }

                database.remoteKeyDao.upsertAll(keys)
                database.videoDao.upsertAll(entities)
            }

            MediatorResult.Success(endOfPaginationReached = endOfPaginationReached)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            MediatorResult.Error(e.toAppError())
        }
    }

    private suspend fun getRemoteKeyForLastItem(state: PagingState<Int, VideoEntity>): RemoteKey? {
        return state.pages
            .lastOrNull { it.data.isNotEmpty() }
            ?.data
            ?.lastOrNull()
            ?.let { video ->
                database.remoteKeyDao.remoteKeysId(video.uuid)
            }
    }
}
