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
import dev.taureg.cathode.core.database.CommentEntity
import dev.taureg.cathode.core.database.RemoteKey
import dev.taureg.cathode.core.network.dto.comment.CommentDto
import dev.taureg.cathode.core.network.dto.comment.CommentListDto
import dev.taureg.cathode.core.network.dto.videolist.Account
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
class CommentRemoteMediatorTest {

    private lateinit var database: CathodeDatabase
    private val api = mockk<PeerTubeApi>()
    private val videoUuid = "test-video-uuid"
    private lateinit var mediator: CommentRemoteMediator

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            CathodeDatabase::class.java
        ).allowMainThreadQueries().build()

        mediator = CommentRemoteMediator(videoUuid, database, api)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `refresh with comments sets nextKey when more comments exist in total`() = runTest {
        val comments = listOf(createCommentDto(id = 101, text = "Comment 101"))
        coEvery {
            api.getCommentThreads(id = videoUuid, start = 0, count = 10)
        } returns CommentListDto(total = 20, data = comments)

        val state = PagingState<Int, CommentEntity>(
            pages = emptyList(),
            anchorPosition = null,
            config = PagingConfig(pageSize = 10),
            leadingPlaceholderCount = 0
        )

        val result = mediator.load(LoadType.REFRESH, state)

        result.shouldBeInstanceOf<RemoteMediator.MediatorResult.Success>()
        result.endOfPaginationReached shouldBe false
        val savedKey = database.remoteKeyDao.remoteKeysId("comment_${videoUuid}_101")
        savedKey?.nextKey shouldBe 1
    }

    @Test
    fun `refresh with comments sets null nextKey when all comments loaded`() = runTest {
        val comments = listOf(createCommentDto(id = 101, text = "Comment 101"))
        coEvery {
            api.getCommentThreads(id = videoUuid, start = 0, count = 10)
        } returns CommentListDto(total = 1, data = comments)

        val state = PagingState<Int, CommentEntity>(
            pages = emptyList(),
            anchorPosition = null,
            config = PagingConfig(pageSize = 10),
            leadingPlaceholderCount = 0
        )

        val result = mediator.load(LoadType.REFRESH, state)

        result.shouldBeInstanceOf<RemoteMediator.MediatorResult.Success>()
        result.endOfPaginationReached shouldBe true
        val savedKey = database.remoteKeyDao.remoteKeysId("comment_${videoUuid}_101")
        savedKey?.nextKey shouldBe null
    }

    @Test
    fun `refresh preserves comment remote keys of other videos`() = runTest {
        val otherVideoUuid = "other-video-uuid"
        database.remoteKeyDao.upsertAll(
            listOf(RemoteKey(uuid = "comment_${otherVideoUuid}_999", prevKey = null, nextKey = 20))
        )

        val comments = listOf(createCommentDto(id = 101, text = "Comment 101"))
        coEvery {
            api.getCommentThreads(id = videoUuid, start = 0, count = 10)
        } returns CommentListDto(total = 20, data = comments)

        val state = PagingState<Int, CommentEntity>(
            pages = emptyList(),
            anchorPosition = null,
            config = PagingConfig(pageSize = 10),
            leadingPlaceholderCount = 0
        )

        val result = mediator.load(LoadType.REFRESH, state)

        result.shouldBeInstanceOf<RemoteMediator.MediatorResult.Success>()
        // Other video's comment key should still be intact!
        val otherKey = database.remoteKeyDao.remoteKeysId("comment_${otherVideoUuid}_999")
        otherKey shouldBe RemoteKey(
            uuid = "comment_${otherVideoUuid}_999",
            prevKey = null,
            nextKey = 20
        )
    }

    @Test
    fun `prepend returns Success immediately`() = runTest {
        val state = PagingState<Int, CommentEntity>(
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
    fun `append fetches next page using remote key of last comment`() = runTest {
        val existingEntity = CommentEntity(
            id = 50,
            url = "",
            text = "Old",
            threadId = 50,
            inReplyToCommentId = null,
            videoId = 1,
            videoUuid = videoUuid,
            createdAt = "2026-01-01",
            updatedAt = "2026-01-01",
            deletedAt = null,
            isDeleted = false,
            totalRepliesFromVideoAuthor = 0,
            totalReplies = 0,
            accountName = "user",
            accountDisplayName = "User",
            accountAvatarUrl = null
        )
        database.commentDao.upsertAll(listOf(existingEntity))
        database.remoteKeyDao.upsertAll(
            listOf(
                RemoteKey(
                    uuid = "comment_${videoUuid}_50",
                    prevKey = 0,
                    nextKey = 10
                )
            )
        )

        val state = PagingState(
            pages = listOf(
                PagingSource.LoadResult.Page(
                    data = listOf(existingEntity),
                    prevKey = null,
                    nextKey = 10
                )
            ),
            anchorPosition = 0,
            config = PagingConfig(pageSize = 10),
            leadingPlaceholderCount = 0
        )

        val nextComments = listOf(createCommentDto(id = 51, text = "Newer"))
        coEvery {
            api.getCommentThreads(id = videoUuid, start = 10, count = 10)
        } returns CommentListDto(total = 20, data = nextComments)

        val result = mediator.load(LoadType.APPEND, state)

        result.shouldBeInstanceOf<RemoteMediator.MediatorResult.Success>()
        val savedNextKey = database.remoteKeyDao.remoteKeysId("comment_${videoUuid}_51")
        savedNextKey?.uuid shouldBe "comment_${videoUuid}_51"
        savedNextKey?.nextKey shouldBe 11
    }

    @Test
    fun `load returns Error when API fails`() = runTest {
        coEvery {
            api.getCommentThreads(id = videoUuid, start = 0, count = 10)
        } throws IOException("Server 500")

        val state = PagingState<Int, CommentEntity>(
            pages = emptyList(),
            anchorPosition = null,
            config = PagingConfig(pageSize = 10),
            leadingPlaceholderCount = 0
        )

        val result = mediator.load(LoadType.REFRESH, state)

        result.shouldBeInstanceOf<RemoteMediator.MediatorResult.Error>()
        result.throwable.message shouldBe "Server 500"
    }

    private fun createCommentDto(id: Int, text: String) = CommentDto(
        id = id,
        url = "https://peertube.example.com/comments/$id",
        text = text,
        threadId = id,
        inReplyToCommentId = null,
        videoId = 1,
        createdAt = "2026-01-01",
        updatedAt = "2026-01-01",
        deletedAt = null,
        isDeleted = false,
        totalRepliesFromVideoAuthor = 0,
        totalReplies = 0,
        account = Account(
            id = 1,
            name = "a",
            displayName = "A",
            url = "",
            host = "",
            avatars = emptyList()
        )
    )
}
