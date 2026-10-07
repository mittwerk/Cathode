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

import dev.taureg.cathode.core.database.CommentEntity
import dev.taureg.cathode.core.network.dto.comment.CommentDto
import dev.taureg.cathode.core.network.dto.videolist.Account
import dev.taureg.cathode.core.network.dto.videolist.Avatar
import io.kotest.matchers.shouldBe
import org.junit.Test

class CommentMapperTest {

    @Test
    fun `CommentDto toEntity maps all fields and prefixes avatar path with BASE_URL`() {
        val dto = CommentDto(
            id = 42,
            url = "https://peertube.example.com/comments/42",
            text = "Great video!",
            threadId = 42,
            inReplyToCommentId = null,
            videoId = 10,
            createdAt = "2026-01-01T12:00:00Z",
            updatedAt = "2026-01-01T12:05:00Z",
            deletedAt = null,
            isDeleted = false,
            totalRepliesFromVideoAuthor = 1,
            totalReplies = 3,
            account = Account(
                id = 5,
                name = "john_doe",
                displayName = "John Doe",
                url = "https://peertube.example.com/accounts/john_doe",
                host = "peertube.example.com",
                avatars = listOf(Avatar(path = "/avatar/john.png", width = 120))
            )
        )

        val entity = dto.toEntity(videoUuid = "vid-uuid-99")

        entity.id shouldBe 42
        entity.url shouldBe "https://peertube.example.com/comments/42"
        entity.text shouldBe "Great video!"
        entity.threadId shouldBe 42
        entity.inReplyToCommentId shouldBe null
        entity.videoId shouldBe 10
        entity.videoUuid shouldBe "vid-uuid-99"
        entity.createdAt shouldBe "2026-01-01T12:00:00Z"
        entity.updatedAt shouldBe "2026-01-01T12:05:00Z"
        entity.deletedAt shouldBe null
        entity.isDeleted shouldBe false
        entity.totalRepliesFromVideoAuthor shouldBe 1
        entity.totalReplies shouldBe 3
        entity.accountName shouldBe "john_doe"
        entity.accountDisplayName shouldBe "John Doe"
        entity.accountAvatarUrl shouldBe "${PeerTubeApi.BASE_URL.removeSuffix("/")}/avatar/john.png"
    }

    @Test
    fun `CommentDto toEntity falls back to account name when displayName is null`() {
        val dto = CommentDto(
            id = 1,
            url = "",
            text = "Test",
            threadId = 1,
            inReplyToCommentId = null,
            videoId = 1,
            createdAt = "",
            updatedAt = "",
            deletedAt = null,
            isDeleted = false,
            totalRepliesFromVideoAuthor = 0,
            totalReplies = 0,
            account = Account(
                id = 2,
                name = "only_name",
                displayName = null,
                url = "",
                host = "",
                avatars = emptyList()
            )
        )

        val entity = dto.toEntity(videoUuid = "uuid-1")

        entity.accountName shouldBe "only_name"
        entity.accountDisplayName shouldBe "only_name"
        entity.accountAvatarUrl shouldBe null
    }

    @Test
    fun `CommentDto toEntity preserves already absolute avatar URL from federated instances`() {
        val dto = CommentDto(
            id = 43,
            url = "https://remote.example.org/comments/43",
            text = "Federated comment",
            threadId = 43,
            inReplyToCommentId = null,
            videoId = 10,
            createdAt = "2026-01-01T12:00:00Z",
            updatedAt = "2026-01-01T12:00:00Z",
            deletedAt = null,
            isDeleted = false,
            totalRepliesFromVideoAuthor = 0,
            totalReplies = 0,
            account = Account(
                id = 6,
                name = "federated_user",
                displayName = "Federated User",
                url = "https://remote.example.org/accounts/federated_user",
                host = "remote.example.org",
                avatars = listOf(
                    Avatar(path = "https://remote.example.org/static/avatars/fed.png", width = 120)
                )
            )
        )

        val entity = dto.toEntity(videoUuid = "vid-uuid-100")

        entity.accountAvatarUrl shouldBe "https://remote.example.org/static/avatars/fed.png"
    }

    @Test
    fun `CommentEntity toDomain maps correctly and defaults null account fields to Unknown`() {
        val entity = CommentEntity(
            id = 10,
            url = "url",
            text = "Hello world",
            threadId = 10,
            inReplyToCommentId = 5,
            videoId = 1,
            videoUuid = "uuid-abc",
            createdAt = "2026-02-01",
            updatedAt = "2026-02-01",
            deletedAt = null,
            isDeleted = true,
            totalRepliesFromVideoAuthor = 0,
            totalReplies = 2,
            accountName = null,
            accountDisplayName = null,
            accountAvatarUrl = null
        )

        val domain = entity.toDomain()

        domain.id shouldBe 10
        domain.text shouldBe "Hello world"
        domain.threadId shouldBe 10
        domain.inReplyToCommentId shouldBe 5
        domain.videoId shouldBe 1
        domain.videoUuid shouldBe "uuid-abc"
        domain.createdAt shouldBe "2026-02-01"
        domain.isDeleted shouldBe true
        domain.totalReplies shouldBe 2
        domain.accountName shouldBe "Unknown"
        domain.accountDisplayName shouldBe "Unknown"
        domain.accountAvatarUrl shouldBe null
    }
}
