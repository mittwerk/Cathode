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

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaylistDao {

    @Query("SELECT * FROM playlists ORDER BY updatedAt DESC")
    fun observeAllPlaylists(): Flow<List<PlaylistEntity>>

    @Query(
        """
        SELECT p.*, COUNT(x.videoUuid) AS videoCount 
        FROM playlists p 
        LEFT JOIN playlist_video_cross_ref x ON p.id = x.playlistId 
        GROUP BY p.id 
        ORDER BY p.updatedAt DESC
        """
    )
    fun observeAllPlaylistsWithCount(): Flow<List<PlaylistWithCount>>

    @Transaction
    @Query("SELECT * FROM playlists WHERE id = :playlistId")
    fun observePlaylistWithVideos(playlistId: Long): Flow<PlaylistWithVideos?>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Update
    suspend fun updatePlaylist(playlist: PlaylistEntity)

    @Query("UPDATE playlists SET updatedAt = :updatedAt WHERE id = :playlistId")
    suspend fun updatePlaylistTimestamp(
        playlistId: Long,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("DELETE FROM playlists WHERE id = :playlistId AND id != 1")
    suspend fun deletePlaylist(playlistId: Long)

    @Upsert
    suspend fun upsertVideoCrossRef(crossRef: PlaylistVideoCrossRef)

    @Upsert
    suspend fun upsertVideoIntoPlaylist(crossRef: PlaylistVideoCrossRef)

    @Query("DELETE FROM playlist_video_cross_ref WHERE playlistId = :playlistId AND videoUuid = :videoUuid")
    suspend fun deleteVideoCrossRef(playlistId: Long, videoUuid: String)

    @Transaction
    suspend fun addVideoToPlaylist(playlistId: Long, videoUuid: String) {
        upsertVideoCrossRef(PlaylistVideoCrossRef(playlistId = playlistId, videoUuid = videoUuid))
        updatePlaylistTimestamp(playlistId)
    }

    @Transaction
    suspend fun removeVideoFromPlaylist(playlistId: Long, videoUuid: String) {
        deleteVideoCrossRef(playlistId, videoUuid)
        updatePlaylistTimestamp(playlistId)
    }

    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM playlist_video_cross_ref 
            WHERE playlistId = :playlistId AND videoUuid = :videoUuid
        )
        """
    )
    fun observeIsVideoInPlaylist(playlistId: Long, videoUuid: String): Flow<Boolean>

    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM playlist_video_cross_ref 
            WHERE playlistId = :playlistId AND videoUuid = :videoUuid
        )
        """
    )
    suspend fun isVideoInPlaylist(playlistId: Long, videoUuid: String): Boolean

    @Query("SELECT playlistId FROM playlist_video_cross_ref WHERE videoUuid = :videoUuid")
    fun observePlaylistIdsForVideo(videoUuid: String): Flow<List<Long>>

    @Query("SELECT playlistId FROM playlist_video_cross_ref WHERE videoUuid = :videoUuid")
    suspend fun getPlaylistIdsForVideo(videoUuid: String): List<Long>
}
