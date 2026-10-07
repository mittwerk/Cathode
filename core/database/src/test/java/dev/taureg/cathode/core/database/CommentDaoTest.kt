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

package dev.taureg.cathode.core.database

import androidx.paging.PagingSource
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CommentDaoTest {

    private lateinit var database: CathodeDatabase
    private lateinit var commentDao: CommentDao

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            CathodeDatabase::class.java
        ).allowMainThreadQueries().build()

        commentDao = database.commentDao
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `upsertAll and getCommentsByVideo filter by videoUuid and sort by createdAt DESC`() =
        runTest {
            val comments = listOf(
                createComment(
                    id = 1,
                    videoUuid = "vid-1",
                    text = "First comment",
                    createdAt = "2026-01-01T10:00:00Z"
                ),
                createComment(
                    id = 2,
                    videoUuid = "vid-1",
                    text = "Second comment",
                    createdAt = "2026-01-01T12:00:00Z"
                ),
                createComment(
                    id = 3,
                    videoUuid = "vid-2",
                    text = "Other video comment",
                    createdAt = "2026-01-01T11:00:00Z"
                ),
            )
            commentDao.upsertAll(comments)

            val pagingSource = commentDao.getCommentsByVideo("vid-1")
            val page = pagingSource.load(
                PagingSource.LoadParams.Refresh(
                    key = null,
                    loadSize = 10,
                    placeholdersEnabled = false
                )
            ) as PagingSource.LoadResult.Page

            page.data shouldHaveSize 2
            // Sorted by createdAt DESC
            page.data.map { it.id } shouldContainExactly listOf(2, 1)
            page.data.first().text shouldBe "Second comment"
        }

    @Test
    fun `clearCommentsByVideo deletes only comments for specified video`() = runTest {
        val comments = listOf(
            createComment(
                id = 1,
                videoUuid = "vid-1",
                text = "Comment 1",
                createdAt = "2026-01-01T10:00:00Z"
            ),
            createComment(
                id = 2,
                videoUuid = "vid-2",
                text = "Comment 2",
                createdAt = "2026-01-01T11:00:00Z"
            ),
        )
        commentDao.upsertAll(comments)

        commentDao.clearCommentsByVideo("vid-1")

        val pageVid1 = commentDao.getCommentsByVideo("vid-1").load(
            PagingSource.LoadParams.Refresh(key = null, loadSize = 10, placeholdersEnabled = false)
        ) as PagingSource.LoadResult.Page
        pageVid1.data shouldHaveSize 0

        val pageVid2 = commentDao.getCommentsByVideo("vid-2").load(
            PagingSource.LoadParams.Refresh(key = null, loadSize = 10, placeholdersEnabled = false)
        ) as PagingSource.LoadResult.Page
        pageVid2.data shouldHaveSize 1
        pageVid2.data.first().id shouldBe 2
    }

    @Test
    fun `deleteCommentById deletes comment from table`() = runTest {
        val comment = createComment(
            id = 42,
            videoUuid = "vid-1",
            text = "To delete",
            createdAt = "2026-01-01T10:00:00Z"
        )
        commentDao.upsertAll(listOf(comment))

        commentDao.getCommentById(42).shouldNotBeNull()

        commentDao.deleteCommentById(42)

        commentDao.getCommentById(42).shouldBeNull()
    }

    private fun createComment(id: Int, videoUuid: String, text: String, createdAt: String) =
        CommentEntity(
            id = id,
            url = "https://peertube.example.com/comments/$id",
            text = text,
            threadId = id,
            inReplyToCommentId = null,
            videoId = 10,
            videoUuid = videoUuid,
            createdAt = createdAt,
            updatedAt = createdAt,
            deletedAt = null,
            isDeleted = false,
            totalRepliesFromVideoAuthor = 0,
            totalReplies = 0,
            accountName = "user_$id",
            accountDisplayName = "User $id",
            accountAvatarUrl = null,
        )
}
