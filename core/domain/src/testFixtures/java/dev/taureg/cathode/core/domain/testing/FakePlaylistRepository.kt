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

package dev.taureg.cathode.core.domain.testing

import arrow.core.Either
import dev.taureg.cathode.core.common.AppError
import dev.taureg.cathode.core.domain.CathodePlaylist
import dev.taureg.cathode.core.domain.CathodeVideoList
import dev.taureg.cathode.core.domain.PlaylistRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.util.concurrent.atomic.AtomicLong

class FakePlaylistRepository(
    initialPlaylists: List<CathodePlaylist> = listOf(
        CathodePlaylist(
            id = PlaylistRepository.WATCH_LATER_PLAYLIST_ID,
            title = "Watch Later",
            description = "Videos saved for later",
            isLocalOnly = true,
            videoCount = 0,
            videos = emptyList()
        )
    )
) : PlaylistRepository {

    var shouldFail: Boolean = false
    var errorToReturn: AppError = AppError.DatabaseError("Playlist operation failed")

    private val nextId = AtomicLong(100L)
    private val playlistsState =
        MutableStateFlow(initialPlaylists.associateBy { it.id }.toMutableMap())

    val playlists: Map<Long, CathodePlaylist>
        get() = playlistsState.value

    fun setPlaylists(playlists: List<CathodePlaylist>) {
        playlistsState.value = playlists.associateBy { it.id }.toMutableMap()
    }

    override fun observeAllPlaylists(): Flow<List<CathodePlaylist>> =
        playlistsState.asStateFlow().map { it.values.toList() }

    override fun observePlaylistDetails(playlistId: Long): Flow<CathodePlaylist?> =
        playlistsState.asStateFlow().map { it[playlistId] }

    override suspend fun createPlaylist(
        title: String,
        description: String?
    ): Either<AppError, Long> {
        if (shouldFail) return Either.Left(errorToReturn)
        val id = nextId.getAndIncrement()
        val newPlaylist = CathodePlaylist(
            id = id,
            title = title,
            description = description,
            isLocalOnly = true,
            videoCount = 0,
            videos = emptyList()
        )
        val current = playlistsState.value.toMutableMap()
        current[id] = newPlaylist
        playlistsState.value = current
        return Either.Right(id)
    }

    override suspend fun deletePlaylist(playlistId: Long): Either<AppError, Unit> {
        if (shouldFail) return Either.Left(errorToReturn)
        val current = playlistsState.value.toMutableMap()
        current.remove(playlistId)
        playlistsState.value = current
        return Either.Right(Unit)
    }

    override suspend fun addVideoToPlaylist(
        playlistId: Long,
        videoUuid: String
    ): Either<AppError, Unit> {
        if (shouldFail) return Either.Left(errorToReturn)
        val current = playlistsState.value.toMutableMap()
        val playlist = current[playlistId]
            ?: return Either.Left(AppError.NotFoundError(message = "Playlist not found"))
        if (playlist.videos.none { it.uuid == videoUuid }) {
            val stubVideo = CathodeVideoList(
                id = 0,
                uuid = videoUuid,
                title = "Video $videoUuid",
                thumbnailUrl = "",
                authorName = "Author",
                authorAvatarUrl = null,
                durationText = "00:00",
                viewsCount = "0",
                publishedAt = ""
            )
            val updatedVideos = playlist.videos + stubVideo
            current[playlistId] = playlist.copy(
                videos = updatedVideos,
                videoCount = updatedVideos.size
            )
            playlistsState.value = current
        }
        return Either.Right(Unit)
    }

    override suspend fun removeVideoFromPlaylist(
        playlistId: Long,
        videoUuid: String
    ): Either<AppError, Unit> {
        if (shouldFail) return Either.Left(errorToReturn)
        val current = playlistsState.value.toMutableMap()
        val playlist = current[playlistId]
            ?: return Either.Left(AppError.NotFoundError(message = "Playlist not found"))
        val updatedVideos = playlist.videos.filter { it.uuid != videoUuid }
        current[playlistId] = playlist.copy(
            videos = updatedVideos,
            videoCount = updatedVideos.size
        )
        playlistsState.value = current
        return Either.Right(Unit)
    }

    override suspend fun checkVideoInPlaylist(
        playlistId: Long,
        videoUuid: String
    ): Either<AppError, Boolean> {
        if (shouldFail) return Either.Left(errorToReturn)
        val playlist = playlistsState.value[playlistId]
        val exists = playlist?.videos?.any { it.uuid == videoUuid } ?: false
        return Either.Right(exists)
    }

    override fun observePlaylistIdsForVideo(videoUuid: String): Flow<List<Long>> =
        playlistsState
            .map { map ->
                map.values
                    .filter { it.videos.any { v -> v.uuid == videoUuid } }
                    .map { it.id }
            }.distinctUntilChanged()

    override suspend fun getPlaylistIdsForVideo(videoUuid: String): Either<AppError, List<Long>> {
        if (shouldFail) return Either.Left(errorToReturn)
        val ids = playlistsState.value.values
            .filter { it.videos.any { v -> v.uuid == videoUuid } }
            .map { it.id }
        return Either.Right(ids)
    }
}
