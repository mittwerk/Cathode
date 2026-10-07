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

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Room entity representing a cached summary item of a PeerTube video
 * for feeds, search results, and playlist contents.
 */
@Entity(
    tableName = "videos",
    indices = [
        Index(value = ["publishedAt"], orders = [Index.Order.DESC]),
        Index(value = ["channelHandle"]),
    ],
)
data class VideoEntity(
    @PrimaryKey
    val uuid: String,
    val id: Int = 0,
    val name: String,
    val duration: Int,
    val thumbnailPath: String,
    val views: Long,
    val publishedAt: String,
    val channelDisplayName: String,
    val channelAvatarUrl: String? = null,
    val channelHandle: String? = null,
)
