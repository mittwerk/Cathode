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

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.taureg.cathode.core.common.AppError
import dev.taureg.cathode.core.database.CathodeDatabase
import dev.taureg.cathode.core.domain.testing.FakeSettingsRepository
import dev.taureg.cathode.core.network.dto.comment.CommentDto
import dev.taureg.cathode.core.network.dto.comment.PostCommentRequest
import dev.taureg.cathode.core.network.dto.comment.PostCommentResponse
import dev.taureg.cathode.core.network.dto.videolist.Account
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpStatusCode
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CommentRepositoryImplTest {

    private lateinit var database: CathodeDatabase
    private val api = mockk<PeerTubeApi>()
    private val settingsRepository = FakeSettingsRepository()
    private lateinit var repository: CommentRepositoryImpl

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            CathodeDatabase::class.java
        ).allowMainThreadQueries().build()

        repository = CommentRepositoryImpl(api, database, settingsRepository)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `getCommentsForVideo returns valid PagingData flow`() = runTest {
        val flow = repository.getCommentsForVideo("test-video-uuid")
        flow.shouldNotBeNull()

        val firstPagingData = flow.first()
        firstPagingData.shouldNotBeNull()
    }

    @Test
    fun `postComment fails with validation error when text is blank`() = runTest {
        val result = repository.postComment("test-uuid", "   ")
        result.isLeft().shouldBeTrue()
        result.onLeft { error ->
            (error is AppError.Validation).shouldBeTrue()
            error.message shouldBe "Comment text cannot be empty"
        }
    }

    @Test
    fun `postComment fails with AuthError when not authenticated`() = runTest {
        settingsRepository.setUserToken(null)

        val result = repository.postComment("test-uuid", "Nice video!")
        result.isLeft().shouldBeTrue()
        result.onLeft { error ->
            (error is AppError.AuthError).shouldBeTrue()
            error.message shouldBe "Authentication required to post comments"
        }
    }

    @Test
    fun `postCommentReply fails with AuthError when not authenticated`() = runTest {
        settingsRepository.setUserToken(null)

        val result = repository.postCommentReply("test-uuid", 42, "Nice reply!")
        result.isLeft().shouldBeTrue()
        result.onLeft { error ->
            (error is AppError.AuthError).shouldBeTrue()
            error.message shouldBe "Authentication required to post comments"
        }
    }

    @Test
    fun `postComment successfully posts comment and saves to database`() = runTest {
        settingsRepository.setUserToken("test-bearer-token")

        val expectedCommentDto = CommentDto(
            id = 42,
            url = "https://peertube.example/comments/42",
            text = "Nice video!",
            threadId = 42,
            inReplyToCommentId = null,
            videoId = 100,
            createdAt = "2026-09-22T12:00:00Z",
            updatedAt = "2026-09-22T12:00:00Z",
            deletedAt = null,
            isDeleted = false,
            totalRepliesFromVideoAuthor = 0,
            totalReplies = 0,
            account = Account(
                id = 1,
                name = "john_doe",
                displayName = "John Doe",
                url = "https://peertube.example/accounts/john_doe",
                host = "peertube.example",
                avatars = emptyList(),
            )
        )

        coEvery {
            api.postCommentThread(
                id = "test-uuid",
                request = PostCommentRequest(text = "Nice video!"),
                authorization = "Bearer test-bearer-token"
            )
        } returns PostCommentResponse(comment = expectedCommentDto)

        val result = repository.postComment("test-uuid", "  Nice video!  ")
        result.isRight().shouldBeTrue()
        result.onRight { comment ->
            comment.id shouldBe 42
            comment.text shouldBe "Nice video!"
            comment.videoUuid shouldBe "test-uuid"
            comment.accountName shouldBe "john_doe"
            comment.accountDisplayName shouldBe "John Doe"
        }

        // Verify inserted into database
        val dbComments = database.commentDao.getCommentsByVideoList("test-uuid")
        dbComments.size shouldBe 1
        dbComments.first().id shouldBe 42
        dbComments.first().text shouldBe "Nice video!"

        coVerify {
            api.postCommentThread(
                id = "test-uuid",
                request = PostCommentRequest(text = "Nice video!"),
                authorization = "Bearer test-bearer-token"
            )
        }
    }

    @Test
    fun `postCommentReply successfully calls api and saves reply to database`() = runTest {
        settingsRepository.setUserToken("test-bearer-token")

        val replyDto = CommentDto(
            id = 43,
            url = "https://peertube.example/comments/43",
            text = "Nice reply!",
            threadId = 42,
            inReplyToCommentId = 42,
            videoId = 100,
            createdAt = "2026-09-22T12:05:00Z",
            updatedAt = "2026-09-22T12:05:00Z",
            deletedAt = null,
            isDeleted = false,
            totalRepliesFromVideoAuthor = 0,
            totalReplies = 0,
            account = Account(id = 1, name = "bob", displayName = "Bob", avatars = emptyList()),
        )

        coEvery {
            api.postCommentReply(
                id = "test-uuid",
                commentId = 42,
                request = PostCommentRequest(text = "Nice reply!"),
                authorization = "Bearer test-bearer-token"
            )
        } returns PostCommentResponse(comment = replyDto)

        val result = repository.postCommentReply("test-uuid", 42, "Nice reply!")

        result.isRight().shouldBeTrue()
        result.onRight { comment ->
            comment.id shouldBe 43
            comment.text shouldBe "Nice reply!"
            comment.inReplyToCommentId shouldBe 42
        }

        val dbComments = database.commentDao.getCommentsByVideoList("test-uuid")
        dbComments.size shouldBe 1
        dbComments.first().id shouldBe 43
        dbComments.first().inReplyToCommentId shouldBe 42
    }

    @Test
    fun `deleteComment fails with AuthError when not authenticated`() = runTest {
        settingsRepository.setUserToken(null)

        val result = repository.deleteComment("test-uuid", 42)
        result.isLeft().shouldBeTrue()
        result.onLeft { error ->
            (error is AppError.AuthError).shouldBeTrue()
            error.message shouldBe "Authentication required to delete comments"
        }
    }

    @Test
    fun `deleteComment successfully calls api and deletes comment from database`() = runTest {
        settingsRepository.setUserToken("test-bearer-token")

        val commentDto = CommentDto(
            id = 42,
            url = "https://peertube.example/comments/42",
            text = "To delete",
            threadId = 42,
            inReplyToCommentId = null,
            videoId = 100,
            createdAt = "2026-09-22T12:00:00Z",
            updatedAt = "2026-09-22T12:00:00Z",
            deletedAt = null,
            isDeleted = false,
            totalRepliesFromVideoAuthor = 0,
            totalReplies = 0,
            account = null,
        )
        database.commentDao.upsertAll(listOf(commentDto.toEntity("test-uuid")))
        database.commentDao.getCommentsByVideoList("test-uuid").size shouldBe 1

        val mockResponse = mockk<HttpResponse>()
        every { mockResponse.status } returns HttpStatusCode.NoContent
        coEvery {
            api.deleteComment(
                id = "test-uuid",
                commentId = 42,
                authorization = "Bearer test-bearer-token"
            )
        } returns mockResponse

        val result = repository.deleteComment("test-uuid", 42)
        result.isRight().shouldBeTrue()

        database.commentDao.getCommentsByVideoList("test-uuid").size shouldBe 0
        coVerify {
            api.deleteComment(
                id = "test-uuid",
                commentId = 42,
                authorization = "Bearer test-bearer-token"
            )
        }
    }

    @Test
    fun `deleteComment fails when api returns 403 Forbidden`() = runTest {
        settingsRepository.setUserToken("test-bearer-token")

        val mockResponse = mockk<HttpResponse>()
        every { mockResponse.status } returns HttpStatusCode.Forbidden
        coEvery {
            api.deleteComment(
                id = "test-uuid",
                commentId = 42,
                authorization = "Bearer test-bearer-token"
            )
        } returns mockResponse

        val result = repository.deleteComment("test-uuid", 42)
        result.isLeft().shouldBeTrue()
        result.onLeft { error ->
            (error is AppError.AuthError).shouldBeTrue()
            error.message shouldBe "You are not authorized to delete this comment"
        }
    }
}
