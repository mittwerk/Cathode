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
import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert

@Dao
interface VideoDao {
    @Upsert
    suspend fun upsertAll(videos: List<VideoEntity>)

    @Upsert
    suspend fun upsertVideo(video: VideoEntity)

    @Query("SELECT v.* FROM videos v INNER JOIN remote_keys r ON v.uuid = r.uuid ORDER BY v.publishedAt DESC")
    fun pagingSource(): PagingSource<Int, VideoEntity>

    @Query("DELETE FROM videos WHERE uuid NOT IN (SELECT videoUuid FROM playlist_video_cross_ref)")
    suspend fun clearAll()
}

@Dao
interface RemoteKeyDao {
    @Upsert
    suspend fun upsertAll(remoteKey: List<RemoteKey>)

    @Query("SELECT * FROM remote_keys WHERE uuid = :uuid")
    suspend fun remoteKeysId(uuid: String): RemoteKey?

    @Query("DELETE FROM remote_keys WHERE uuid NOT LIKE 'comment_%'")
    suspend fun clearVideoRemoteKeys()

    @Query("DELETE FROM remote_keys WHERE uuid LIKE 'comment_%'")
    suspend fun clearCommentRemoteKeys()

    @Query("DELETE FROM remote_keys WHERE substr(uuid, 1, length('comment_' || :videoUuid || '_')) = 'comment_' || :videoUuid || '_'")
    suspend fun clearCommentRemoteKeysByVideo(videoUuid: String)

    @Query("DELETE FROM remote_keys")
    suspend fun clearRemoteKeys()
}
