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

import androidx.paging.PagingSource
import androidx.paging.PagingState
import dev.taureg.cathode.core.common.toAppError
import dev.taureg.cathode.core.database.SubscriptionDao
import dev.taureg.cathode.core.domain.CathodeVideoList
import dev.taureg.cathode.core.domain.SettingsRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlin.coroutines.cancellation.CancellationException

class SubscriptionVideosPagingSource(
    private val api: PeerTubeApi,
    private val subscriptionDao: SubscriptionDao,
    private val settingsRepository: SettingsRepository,
) : PagingSource<Int, CathodeVideoList>() {

    @Volatile
    private var cachedGuestVideos: List<CathodeVideoList>? = null

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, CathodeVideoList> {
        val start = params.key ?: 0

        return try {
            val token = settingsRepository.userTokenFlow.first().getOrNull()
            if (token != null) {
                val response = api.getUserSubscriptionVideos(
                    start = start,
                    count = params.loadSize,
                    sort = "-publishedAt",
                    authorization = "Bearer $token",
                )

                val rawData = response.data
                val videos = rawData.mapNotNull { it.toDomainOrNull() }

                val endOfPagination = rawData.isEmpty() ||
                        if (response.total > 0) {
                            start + rawData.size >= response.total
                        } else {
                            rawData.size < params.loadSize
                        }

                LoadResult.Page(
                    data = videos,
                    prevKey = if (start == 0) null else maxOf(0, start - params.loadSize),
                    nextKey = if (endOfPagination) null else start + rawData.size,
                )
            } else {
                val sortedVideos = cachedGuestVideos ?: run {
                    val subscriptions = subscriptionDao.getAll()
                    if (subscriptions.isEmpty()) {
                        return LoadResult.Page(
                            data = emptyList(),
                            prevKey = null,
                            nextKey = null,
                        )
                    }

                    val semaphore = Semaphore(MAX_CONCURRENT_CHANNEL_REQUESTS)
                    val results = coroutineScope {
                        subscriptions.map { sub ->
                            async {
                                semaphore.withPermit {
                                    try {
                                        val resp = api.getChannelVideos(
                                            channelHandle = sub.channelHandle,
                                            start = 0,
                                            count = 10,
                                            sort = "-publishedAt",
                                        )
                                        Result.success(resp.data.mapNotNull { it.toDomainOrNull() })
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        Result.failure(e)
                                    }
                                }
                            }
                        }.awaitAll()
                    }

                    val successCount = results.count { it.isSuccess }
                    if (successCount == 0) {
                        val firstFailure = results.firstNotNullOfOrNull { it.exceptionOrNull() }
                        if (firstFailure != null) {
                            return LoadResult.Error(firstFailure.toAppError())
                        }
                    }

                    results.mapNotNull { it.getOrNull() }
                        .flatten()
                        .distinctBy { it.uuid }
                        .sortedByDescending { it.publishedAt }
                        .also { cachedGuestVideos = it }
                }

                val fromIndex = minOf(start, sortedVideos.size)
                val toIndex = minOf(start + params.loadSize, sortedVideos.size)
                val pagedData = if (fromIndex < toIndex) sortedVideos.subList(
                    fromIndex,
                    toIndex
                ) else emptyList()

                val endOfPagination = toIndex >= sortedVideos.size

                LoadResult.Page(
                    data = pagedData,
                    prevKey = if (start == 0) null else maxOf(0, start - params.loadSize),
                    nextKey = if (endOfPagination) null else toIndex,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LoadResult.Error(e.toAppError())
        }
    }

    override fun getRefreshKey(state: PagingState<Int, CathodeVideoList>): Int? =
        state.anchorPosition?.let { anchorPosition ->
            state.closestPageToPosition(anchorPosition)?.prevKey?.plus(state.config.pageSize)
                ?: state.closestPageToPosition(anchorPosition)?.nextKey?.minus(state.config.pageSize)
        }

    companion object {
        private const val MAX_CONCURRENT_CHANNEL_REQUESTS = 5
    }
}
