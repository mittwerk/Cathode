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

package dev.taureg.cathode.core.network.dto.comment

import dev.taureg.cathode.core.network.dto.videolist.Account
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CommentListDto(
    @SerialName("total") val total: Int = 0,
    @SerialName("data") val data: List<CommentDto> = emptyList(),
)

@Serializable
data class CommentDto(
    @SerialName("id") val id: Int,
    @SerialName("url") val url: String = "",
    @SerialName("text") val text: String = "",
    @SerialName("threadId") val threadId: Int = 0,
    @SerialName("inReplyToCommentId") val inReplyToCommentId: Int? = null,
    @SerialName("videoId") val videoId: Int = 0,
    @SerialName("createdAt") val createdAt: String = "",
    @SerialName("updatedAt") val updatedAt: String = "",
    @SerialName("deletedAt") val deletedAt: String? = null,
    @SerialName("isDeleted") val isDeleted: Boolean = false,
    @SerialName("totalRepliesFromVideoAuthor") val totalRepliesFromVideoAuthor: Int = 0,
    @SerialName("totalReplies") val totalReplies: Int = 0,
    @SerialName("account") val account: Account? = null,
)
