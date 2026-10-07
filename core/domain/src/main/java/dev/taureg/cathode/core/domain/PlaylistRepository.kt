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

package dev.taureg.cathode.core.domain

import arrow.core.Either
import dev.taureg.cathode.core.common.AppError
import kotlinx.coroutines.flow.Flow

interface PlaylistRepository {
    companion object {
        const val WATCH_LATER_PLAYLIST_ID = 1L
    }

    fun observeAllPlaylists(): Flow<List<CathodePlaylist>>
    fun observePlaylistDetails(playlistId: Long): Flow<CathodePlaylist?>
    suspend fun createPlaylist(title: String, description: String?): Either<AppError, Long>
    suspend fun deletePlaylist(playlistId: Long): Either<AppError, Unit>
    suspend fun addVideoToPlaylist(playlistId: Long, videoUuid: String): Either<AppError, Unit>
    suspend fun removeVideoFromPlaylist(playlistId: Long, videoUuid: String): Either<AppError, Unit>
    suspend fun checkVideoInPlaylist(playlistId: Long, videoUuid: String): Either<AppError, Boolean>
    fun observePlaylistIdsForVideo(videoUuid: String): Flow<List<Long>>
    suspend fun getPlaylistIdsForVideo(videoUuid: String): Either<AppError, List<Long>>
}

