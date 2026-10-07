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

import dev.taureg.cathode.core.common.UrlUtils
import dev.taureg.cathode.core.database.CommentEntity
import dev.taureg.cathode.core.domain.CathodeComment
import dev.taureg.cathode.core.network.dto.comment.CommentDto

fun CommentDto.toEntity(videoUuid: String): CommentEntity = CommentEntity(
    id = this.id,
    url = this.url,
    text = this.text,
    threadId = this.threadId,
    inReplyToCommentId = this.inReplyToCommentId,
    videoId = this.videoId,
    videoUuid = videoUuid,
    createdAt = this.createdAt,
    updatedAt = this.updatedAt,
    deletedAt = this.deletedAt,
    isDeleted = this.isDeleted,
    totalRepliesFromVideoAuthor = this.totalRepliesFromVideoAuthor,
    totalReplies = this.totalReplies,
    accountName = this.account?.name,
    accountDisplayName = this.account?.displayName ?: this.account?.name,
    accountAvatarUrl = UrlUtils.formatMediaUrl(this.account?.avatars?.firstOrNull()?.path)
)

fun CommentEntity.toDomain(): CathodeComment = CathodeComment(
    id = this.id,
    text = this.text,
    threadId = this.threadId,
    inReplyToCommentId = this.inReplyToCommentId,
    videoId = this.videoId,
    videoUuid = this.videoUuid,
    createdAt = this.createdAt,
    isDeleted = this.isDeleted,
    totalReplies = this.totalReplies,
    accountName = this.accountName ?: "Unknown",
    accountDisplayName = this.accountDisplayName ?: "Unknown",
    accountAvatarUrl = this.accountAvatarUrl
)
