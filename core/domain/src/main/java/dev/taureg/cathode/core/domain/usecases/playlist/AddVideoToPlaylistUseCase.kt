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

package dev.taureg.cathode.core.domain.usecases.playlist

import arrow.core.Either
import arrow.core.raise.either
import dev.taureg.cathode.core.common.AppError
import dev.taureg.cathode.core.domain.PlaylistRepository
import dev.taureg.cathode.core.domain.VideoRepository
import javax.inject.Inject

class AddVideoToPlaylistUseCase @Inject constructor(
    private val playlistRepository: PlaylistRepository,
    private val videoRepository: VideoRepository
) {
    suspend operator fun invoke(
        playlistId: Long,
        videoUuid: String
    ): Either<AppError, Unit> = either {
        videoRepository.refreshVideoDetails(videoUuid)
        playlistRepository.addVideoToPlaylist(playlistId, videoUuid).bind()
    }
}
