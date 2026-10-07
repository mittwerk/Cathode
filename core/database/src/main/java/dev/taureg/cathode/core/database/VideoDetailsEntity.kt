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

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import dev.taureg.cathode.core.domain.CathodeVideoDetails

/**
 * Room entity representing cached full details of a PeerTube video,
 * including user playback progress, timestamps, and reaction counters.
 */
@Entity(
    tableName = "video_details",
    indices = [
        Index(value = ["lastWatchedAt"], orders = [Index.Order.DESC]),
    ],
)
data class VideoDetailsEntity(
    @PrimaryKey
    val uuid: String,
    val id: Int,
    val title: String,
    val description: String,
    val durationText: String,
    val viewsCount: String,
    val publishedAt: String,
    val authorName: String,
    val authorAvatarUrl: String?,
    val thumbnailUrl: String,
    val streamUrl: String?,
    @ColumnInfo(defaultValue = "0")
    val playbackPosition: Long = 0L,
    @ColumnInfo(defaultValue = "0")
    val lastWatchedAt: Long = 0L,
    @ColumnInfo(defaultValue = "0")
    val likes: Long = 0L,
    @ColumnInfo(defaultValue = "0")
    val dislikes: Long = 0L,
    val channelHandle: String? = null,
)

/**
 * Maps database entity to domain model.
 */
fun VideoDetailsEntity.toDomain(): CathodeVideoDetails = CathodeVideoDetails(
    id = id,
    uuid = uuid,
    title = title,
    description = description,
    durationText = durationText,
    viewsCount = viewsCount,
    publishedAt = publishedAt,
    authorName = authorName,
    authorAvatarUrl = authorAvatarUrl,
    thumbnailUrl = thumbnailUrl,
    streamUrl = streamUrl,
    playbackPosition = playbackPosition,
    lastWatchedAt = lastWatchedAt,
    likes = likes,
    dislikes = dislikes,
    channelHandle = channelHandle,
)

/**
 * Maps domain model to database entity.
 */
fun CathodeVideoDetails.toEntity(): VideoDetailsEntity = VideoDetailsEntity(
    uuid = uuid,
    id = id,
    title = title,
    description = description,
    durationText = durationText,
    viewsCount = viewsCount,
    publishedAt = publishedAt,
    authorName = authorName,
    authorAvatarUrl = authorAvatarUrl,
    thumbnailUrl = thumbnailUrl,
    streamUrl = streamUrl,
    playbackPosition = playbackPosition,
    lastWatchedAt = lastWatchedAt,
    likes = likes,
    dislikes = dislikes,
    channelHandle = channelHandle,
)
