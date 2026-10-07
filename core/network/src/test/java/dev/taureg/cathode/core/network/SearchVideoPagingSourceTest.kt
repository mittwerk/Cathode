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

import androidx.paging.PagingConfig
import androidx.paging.PagingSource
import androidx.paging.PagingState
import dev.taureg.cathode.core.domain.CathodeVideoList
import dev.taureg.cathode.core.domain.SearchFilter
import dev.taureg.cathode.core.domain.SortOption
import dev.taureg.cathode.core.network.dto.videolist.Account
import dev.taureg.cathode.core.network.dto.videolist.Channel
import dev.taureg.cathode.core.network.dto.videolist.Data
import dev.taureg.cathode.core.network.dto.videolist.VideoList
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import java.io.IOException

class SearchVideoPagingSourceTest {

    private val api = mockk<PeerTubeApi>()
    private val filter = SearchFilter(sort = SortOption.DATE_PUBLISHED, isLocal = false)

    private lateinit var pagingSource: SearchVideoPagingSource

    @Before
    fun setUp() {
        pagingSource = SearchVideoPagingSource(api, "query", filter)
    }

    @Test
    fun `load returns Page with nextKey when page has full results`() = runTest {
        val items = (1..5).map { createData("uuid-$it", "Video $it") }
        coEvery {
            api.searchVideos(
                query = "query",
                start = 0,
                count = 5,
                sort = SortOption.DATE_PUBLISHED.apiValue,
                isLocal = null
            )
        } returns VideoList(data = items, total = 50)

        val result = pagingSource.load(
            PagingSource.LoadParams.Refresh(key = 0, loadSize = 5, placeholdersEnabled = false)
        )

        result.shouldBeInstanceOf<PagingSource.LoadResult.Page<Int, *>>()
        val page = result as PagingSource.LoadResult.Page
        page.data shouldHaveSize 5
        page.prevKey shouldBe null
        page.nextKey shouldBe 5
    }

    @Test
    fun `load returns Page with null nextKey when items returned is less than loadSize`() =
        runTest {
            val items = listOf(createData("uuid-last", "Last Video"))
            coEvery {
                api.searchVideos(
                    query = "query",
                    start = 10,
                    count = 5,
                    sort = SortOption.DATE_PUBLISHED.apiValue,
                    isLocal = null
                )
            } returns VideoList(data = items, total = 11)

            val result = pagingSource.load(
                PagingSource.LoadParams.Append(key = 10, loadSize = 5, placeholdersEnabled = false)
            )

            result.shouldBeInstanceOf<PagingSource.LoadResult.Page<Int, *>>()
            val page = result as PagingSource.LoadResult.Page
            page.data shouldHaveSize 1
            page.prevKey shouldBe 5
            page.nextKey shouldBe null
        }

    @Test
    fun `load continues pagination and computes correct nextKey when returned items less than loadSize but total is larger`() =
        runTest {
            val items = (1..3).map { createData("uuid-$it", "Video $it") }
            coEvery {
                api.searchVideos(
                    query = "query",
                    start = 0,
                    count = 5,
                    sort = SortOption.DATE_PUBLISHED.apiValue,
                    isLocal = null
                )
            } returns VideoList(data = items, total = 50)

            val result = pagingSource.load(
                PagingSource.LoadParams.Refresh(key = 0, loadSize = 5, placeholdersEnabled = false)
            )

            result.shouldBeInstanceOf<PagingSource.LoadResult.Page<Int, *>>()
            val page = result as PagingSource.LoadResult.Page
            page.data shouldHaveSize 3
            page.prevKey shouldBe null
            page.nextKey shouldBe 3
        }

    @Test
    fun `load continues pagination even if filtered videos count is less than loadSize`() =
        runTest {
            val validItems = (1..4).map { createData("uuid-$it", "Video $it") }
            val invalidItem = createData("uuid-invalid", "Invalid").copy(name = null)
            val allItems = validItems + invalidItem

            coEvery {
                api.searchVideos(
                    query = "query",
                    start = 0,
                    count = 5,
                    sort = SortOption.DATE_PUBLISHED.apiValue,
                    isLocal = null
                )
            } returns VideoList(data = allItems, total = 50)

            val result = pagingSource.load(
                PagingSource.LoadParams.Refresh(key = 0, loadSize = 5, placeholdersEnabled = false)
            )

            result.shouldBeInstanceOf<PagingSource.LoadResult.Page<Int, *>>()
            val page = result as PagingSource.LoadResult.Page
            page.data shouldHaveSize 4
            page.nextKey shouldBe 5
        }

    @Test
    fun `load returns Error when API throws exception`() = runTest {
        coEvery {
            api.searchVideos(
                query = "query",
                start = 0,
                count = 10,
                sort = SortOption.DATE_PUBLISHED.apiValue,
                isLocal = null
            )
        } throws IOException("Network down")

        val result = pagingSource.load(
            PagingSource.LoadParams.Refresh(key = null, loadSize = 10, placeholdersEnabled = false)
        )

        result.shouldBeInstanceOf<PagingSource.LoadResult.Error<Int, *>>()
        val errorResult = result as PagingSource.LoadResult.Error
        errorResult.throwable.message shouldBe "Network down"
    }

    @Test
    fun `getRefreshKey returns correct anchor key`() {
        val page = PagingSource.LoadResult.Page(
            data = listOf(
                CathodeVideoList(
                    id = 1,
                    uuid = "v1",
                    title = "N",
                    thumbnailUrl = "",
                    authorName = "",
                    authorAvatarUrl = null,
                    durationText = "0:10",
                    viewsCount = "0",
                    publishedAt = ""
                )
            ),
            prevKey = 0,
            nextKey = 20
        )
        val state = PagingState(
            pages = listOf(page),
            anchorPosition = 0,
            config = PagingConfig(pageSize = 10),
            leadingPlaceholderCount = 0
        )

        val refreshKey = pagingSource.getRefreshKey(state)
        refreshKey shouldBe 10
    }

    private fun createData(uuid: String, name: String) = Data(
        uuid = uuid,
        name = name,
        duration = 120,
        thumbnailPath = "/thumb/$uuid.jpg",
        views = 50,
        publishedAt = "2026-01-01",
        channel = Channel(
            id = 1,
            name = "chan",
            displayName = "Chan Display",
            avatars = emptyList(),
            host = "",
            url = ""
        ),
        account = Account(
            id = 2,
            name = "acc",
            displayName = "Acc Display",
            avatars = emptyList(),
            host = "",
            url = ""
        )
    )
}
