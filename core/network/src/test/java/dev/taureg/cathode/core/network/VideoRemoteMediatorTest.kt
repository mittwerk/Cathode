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
import androidx.paging.PagingConfig
import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.paging.RemoteMediator
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.taureg.cathode.core.database.CathodeDatabase
import dev.taureg.cathode.core.database.RemoteKey
import dev.taureg.cathode.core.database.VideoEntity
import dev.taureg.cathode.core.network.dto.videolist.Account
import dev.taureg.cathode.core.network.dto.videolist.Channel
import dev.taureg.cathode.core.network.dto.videolist.Data
import dev.taureg.cathode.core.network.dto.videolist.VideoList
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException

@OptIn(ExperimentalPagingApi::class)
@RunWith(RobolectricTestRunner::class)
class VideoRemoteMediatorTest {

    private lateinit var database: CathodeDatabase
    private val api = mockk<PeerTubeApi>()
    private lateinit var mediator: VideoRemoteMediator

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            CathodeDatabase::class.java
        ).allowMainThreadQueries().build()

        mediator = VideoRemoteMediator(database, api)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `refresh with data returns Success with endOfPaginationReached false and persists data`() =
        runTest {
            val items = listOf(createData("vid-1", "Video 1"))
            coEvery { api.getVideos(start = 0, count = 10) } returns VideoList(
                data = items,
                total = 100
            )

            val state = PagingState<Int, VideoEntity>(
                pages = emptyList(),
                anchorPosition = null,
                config = PagingConfig(pageSize = 10),
                leadingPlaceholderCount = 0
            )

            val result = mediator.load(LoadType.REFRESH, state)

            result.shouldBeInstanceOf<RemoteMediator.MediatorResult.Success>()
            result.endOfPaginationReached shouldBe false

            val storedKey = database.remoteKeyDao.remoteKeysId("vid-1")
            storedKey?.nextKey shouldBe 1
        }

    @Test
    fun `refresh with full page sets nextKey to page size`() = runTest {
        val items = (1..10).map { createData("vid-$it", "Video $it") }
        coEvery { api.getVideos(start = 0, count = 10) } returns VideoList(
            data = items,
            total = 100
        )

        val state = PagingState<Int, VideoEntity>(
            pages = emptyList(),
            anchorPosition = null,
            config = PagingConfig(pageSize = 10),
            leadingPlaceholderCount = 0
        )

        val result = mediator.load(LoadType.REFRESH, state)

        result.shouldBeInstanceOf<RemoteMediator.MediatorResult.Success>()
        result.endOfPaginationReached shouldBe false

        val storedKey = database.remoteKeyDao.remoteKeysId("vid-1")
        storedKey?.nextKey shouldBe 10
    }

    @Test
    fun `refresh with empty data returns Success with endOfPaginationReached true`() = runTest {
        coEvery { api.getVideos(start = 0, count = 10) } returns VideoList(
            data = emptyList(),
            total = 0
        )

        val state = PagingState<Int, VideoEntity>(
            pages = emptyList(),
            anchorPosition = null,
            config = PagingConfig(pageSize = 10),
            leadingPlaceholderCount = 0
        )

        val result = mediator.load(LoadType.REFRESH, state)

        result.shouldBeInstanceOf<RemoteMediator.MediatorResult.Success>()
        result.endOfPaginationReached shouldBe true
    }

    @Test
    fun `prepend returns Success with endOfPaginationReached true immediately`() = runTest {
        val state = PagingState<Int, VideoEntity>(
            pages = emptyList(),
            anchorPosition = null,
            config = PagingConfig(pageSize = 10),
            leadingPlaceholderCount = 0
        )

        val result = mediator.load(LoadType.PREPEND, state)

        result.shouldBeInstanceOf<RemoteMediator.MediatorResult.Success>()
        result.endOfPaginationReached shouldBe true
    }

    @Test
    fun `append fetches next page using remote key of last item`() = runTest {
        val existingVideo = VideoEntity(
            uuid = "v-prev",
            name = "Prev",
            duration = 60,
            thumbnailPath = "",
            views = 10,
            publishedAt = "",
            channelDisplayName = ""
        )
        database.videoDao.upsertVideo(existingVideo)
        database.remoteKeyDao.upsertAll(
            listOf(
                RemoteKey(
                    "v-prev",
                    0,
                    10
                )
            )
        )

        val state = PagingState(
            pages = listOf(
                PagingSource.LoadParams.Refresh(key = 0, loadSize = 10, placeholdersEnabled = false)
                    .let {
                        PagingSource.LoadResult.Page(
                            data = listOf(existingVideo),
                            prevKey = null,
                            nextKey = 10
                        )
                    }
            ),
            anchorPosition = 0,
            config = PagingConfig(pageSize = 10),
            leadingPlaceholderCount = 0
        )

        val nextItems = listOf(createData("v-next", "Next Video"))
        coEvery { api.getVideos(start = 10, count = 10) } returns VideoList(
            data = nextItems,
            total = 20
        )

        val result = mediator.load(LoadType.APPEND, state)

        result.shouldBeInstanceOf<RemoteMediator.MediatorResult.Success>()
        val nextKey = database.remoteKeyDao.remoteKeysId("v-next")
        nextKey?.nextKey shouldBe 11
    }

    @Test
    fun `load returns Error when API throws exception`() = runTest {
        coEvery { api.getVideos(start = 0, count = 10) } throws IOException("Network timeout")

        val state = PagingState<Int, VideoEntity>(
            pages = emptyList(),
            anchorPosition = null,
            config = PagingConfig(pageSize = 10),
            leadingPlaceholderCount = 0
        )

        val result = mediator.load(LoadType.REFRESH, state)

        result.shouldBeInstanceOf<RemoteMediator.MediatorResult.Error>()
        result.throwable.message shouldBe "Network timeout"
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
            displayName = "Chan",
            avatars = emptyList(),
            host = "",
            url = ""
        ),
        account = Account(
            id = 2,
            name = "acc",
            displayName = "Acc",
            avatars = emptyList(),
            host = "",
            url = ""
        )
    )
}
