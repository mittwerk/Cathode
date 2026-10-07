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

import arrow.core.Either
import arrow.core.raise.catch
import arrow.core.raise.either
import arrow.core.raise.ensure
import dev.taureg.cathode.core.common.AppError
import dev.taureg.cathode.core.common.toAppError
import dev.taureg.cathode.core.database.CathodeDatabase
import dev.taureg.cathode.core.database.PlaylistEntity
import dev.taureg.cathode.core.domain.CathodePlaylist
import dev.taureg.cathode.core.domain.PlaylistRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class PlaylistRepositoryImpl @Inject constructor(
    private val database: CathodeDatabase,
) : PlaylistRepository {

    override fun observeAllPlaylists(): Flow<List<CathodePlaylist>> {
        return database.playlistDao.observeAllPlaylistsWithCount()
            .map { entities -> entities.map { it.toDomain() } }
    }

    override fun observePlaylistDetails(playlistId: Long): Flow<CathodePlaylist?> {
        return database.playlistDao.observePlaylistWithVideos(playlistId)
            .map { relation -> relation?.toDomain() }
    }

    override suspend fun createPlaylist(
        title: String,
        description: String?,
    ): Either<AppError, Long> = either {
        ensure(title.isNotBlank()) {
            AppError.Validation("Playlist title cannot be blank")
        }

        catch({
            val entity = PlaylistEntity(
                title = title.trim(),
                description = description?.trim()
            )
            database.playlistDao.insertPlaylist(entity)
        }) { throwable ->
            raise(throwable.toAppError())
        }
    }

    override suspend fun deletePlaylist(playlistId: Long): Either<AppError, Unit> = either {
        ensure(playlistId != PlaylistRepository.WATCH_LATER_PLAYLIST_ID) {
            AppError.Validation("Cannot delete system playlist 'Watch Later'")
        }
        catch({ database.playlistDao.deletePlaylist(playlistId) }) { throwable ->
            raise(throwable.toAppError())
        }
    }

    override suspend fun addVideoToPlaylist(
        playlistId: Long,
        videoUuid: String,
    ): Either<AppError, Unit> = either {
        catch({
            database.playlistDao.addVideoToPlaylist(playlistId, videoUuid)
        }) { throwable ->
            raise(throwable.toAppError())
        }
    }

    override suspend fun removeVideoFromPlaylist(
        playlistId: Long,
        videoUuid: String,
    ): Either<AppError, Unit> = either {
        catch({
            database.playlistDao.removeVideoFromPlaylist(playlistId, videoUuid)
        }) { throwable ->
            raise(throwable.toAppError())
        }
    }

    override suspend fun checkVideoInPlaylist(
        playlistId: Long,
        videoUuid: String,
    ): Either<AppError, Boolean> = either {
        catch({
            database.playlistDao.isVideoInPlaylist(playlistId, videoUuid)
        }) { throwable ->
            raise(throwable.toAppError())
        }
    }

    override fun observePlaylistIdsForVideo(videoUuid: String): Flow<List<Long>> =
        database.playlistDao.observePlaylistIdsForVideo(videoUuid)

    override suspend fun getPlaylistIdsForVideo(
        videoUuid: String,
    ): Either<AppError, List<Long>> = either {
        catch({
            database.playlistDao.getPlaylistIdsForVideo(videoUuid)
        }) { throwable ->
            raise(throwable.toAppError())
        }
    }
}