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
import dev.taureg.cathode.core.domain.CathodeVideoList
import dev.taureg.cathode.core.domain.SearchFilter
import kotlin.coroutines.cancellation.CancellationException

class SearchVideoPagingSource(
    private val api: PeerTubeApi,
    private val query: String,
    private val filter: SearchFilter,
) : PagingSource<Int, CathodeVideoList>() {

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, CathodeVideoList> {
        val start = params.key ?: 0

        if (query.isBlank()) {
            return LoadResult.Page(
                data = emptyList(),
                prevKey = null,
                nextKey = null,
            )
        }

        return try {
            val response = api.searchVideos(
                query = query,
                start = start,
                count = params.loadSize,
                sort = filter.sort.apiValue,
                isLocal = if (filter.isLocal) true else null,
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
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LoadResult.Error(e.toAppError())
        }
    }

    override fun getRefreshKey(state: PagingState<Int, CathodeVideoList>): Int? =
        state.anchorPosition?.let { anchorPosition ->
            val anchorPage = state.closestPageToPosition(anchorPosition)
            anchorPage?.prevKey?.plus(state.config.pageSize)
                ?: anchorPage?.nextKey?.minus(state.config.pageSize)
        }
}
