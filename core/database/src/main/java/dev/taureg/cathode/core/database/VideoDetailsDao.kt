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
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for caching detailed PeerTube video metadata,
 * playback positions, and local watch history.
 */
@Dao
interface VideoDetailsDao {

    @Query("SELECT * FROM video_details WHERE uuid = :uuid LIMIT 1")
    fun observeVideoDetails(uuid: String): Flow<VideoDetailsEntity?>

    @Query("SELECT * FROM video_details WHERE uuid = :uuid LIMIT 1")
    suspend fun getVideoDetails(uuid: String): VideoDetailsEntity?

    @Upsert
    suspend fun upsertVideoDetails(videoDetails: VideoDetailsEntity)

    /**
     * Atomically preserves local watch history and playback position when updating
     * metadata fetched from a remote instance.
     */
    @Transaction
    suspend fun upsertPreservingPlayback(details: VideoDetailsEntity) {
        val existing = getVideoDetails(details.uuid)
        if (existing != null) {
            upsertVideoDetails(
                details.copy(
                    playbackPosition = existing.playbackPosition,
                    lastWatchedAt = existing.lastWatchedAt,
                )
            )
        } else {
            upsertVideoDetails(details)
        }
    }

    /**
     * Updates both the playback position and the last-watched timestamp in a single atomic statement.
     */
    @Query(
        """
        UPDATE video_details 
        SET playbackPosition = :position, 
            lastWatchedAt = :timestamp 
        WHERE uuid = :uuid
        """
    )
    suspend fun updatePlaybackProgress(
        uuid: String,
        position: Long,
        timestamp: Long = System.currentTimeMillis(),
    )

    @Query("UPDATE video_details SET playbackPosition = :position WHERE uuid = :uuid")
    suspend fun updatePlaybackPosition(uuid: String, position: Long)

    @Query("SELECT playbackPosition FROM video_details WHERE uuid = :uuid")
    suspend fun getPlaybackPosition(uuid: String): Long?

    /**
     * Observes the entire watch history as a stream of lists.
     */
    @Query("SELECT * FROM video_details WHERE lastWatchedAt > 0 ORDER BY lastWatchedAt DESC")
    fun observeWatchHistory(): Flow<List<VideoDetailsEntity>>

    /**
     * Provides a paged source of watch history items for continuous scrolling in UI.
     */
    @Query("SELECT * FROM video_details WHERE lastWatchedAt > 0 ORDER BY lastWatchedAt DESC")
    fun pagingWatchHistory(): PagingSource<Int, VideoDetailsEntity>

    @Query("UPDATE video_details SET lastWatchedAt = :timestamp WHERE uuid = :uuid")
    suspend fun updateLastWatched(uuid: String, timestamp: Long)

    @Query("UPDATE video_details SET lastWatchedAt = 0, playbackPosition = 0 WHERE uuid = :uuid")
    suspend fun removeFromWatchHistory(uuid: String)

    @Query("UPDATE video_details SET lastWatchedAt = 0, playbackPosition = 0 WHERE lastWatchedAt > 0")
    suspend fun clearWatchHistory()

    @Query("DELETE FROM video_details WHERE uuid = :uuid")
    suspend fun deleteVideoDetails(uuid: String)

    @Query("DELETE FROM video_details")
    suspend fun clearAll()
}