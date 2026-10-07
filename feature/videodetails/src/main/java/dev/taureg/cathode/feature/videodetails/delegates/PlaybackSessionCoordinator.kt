/*
 * Copyright (c) 2025-2026 mittwerk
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

package dev.taureg.cathode.feature.videodetails.delegates

import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import dev.taureg.cathode.core.common.ApplicationScope
import dev.taureg.cathode.core.domain.CathodeVideoDetails
import dev.taureg.cathode.core.domain.CathodeVideoList
import dev.taureg.cathode.core.domain.PlaylistRepository
import dev.taureg.cathode.core.domain.VideoQuality
import dev.taureg.cathode.core.domain.VideoRepository
import dev.taureg.cathode.core.domain.toCathodeVideoList
import dev.taureg.cathode.core.domain.usecases.video.PlaybackQueueManager
import dev.taureg.cathode.feature.videodetails.player.PlayerControllerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Coordinator responsible for orchestrating video playback, player state,
 * queue transitions, and saving playback positions.
 */
@androidx.annotation.OptIn(UnstableApi::class)
class PlaybackSessionCoordinator @Inject constructor(
    private val videoRepository: VideoRepository,
    private val playlistRepository: PlaylistRepository,
    val playbackQueueManager: PlaybackQueueManager,
    val playerControllerManager: PlayerControllerManager,
    @ApplicationScope private val externalScope: CoroutineScope,
) {

    val player: StateFlow<Player?> = playerControllerManager.player

    suspend fun preparePlayer(
        url: String,
        startPositionMs: Long = C.TIME_UNSET,
        playbackSpeed: Float,
        listener: Player.Listener,
        mediaTitle: String? = null,
        mediaArtist: String? = null,
        artworkUri: String? = null,
    ): Boolean =
        withContext(Dispatchers.Main) {
            playerControllerManager.preparePlayer(
                url = url,
                startPositionMs = startPositionMs,
                playbackSpeed = playbackSpeed,
                listener = listener,
                mediaTitle = mediaTitle,
                mediaArtist = mediaArtist,
                artworkUri = artworkUri,
            )
        }

    suspend fun pause() {
        withContext(Dispatchers.Main) {
            playerControllerManager.pause()
        }
    }

    suspend fun clearMediaItems() {
        withContext(Dispatchers.Main) {
            playerControllerManager.clearMediaItems()
        }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        withContext(Dispatchers.Main) {
            playerControllerManager.setPlaybackSpeed(speed)
        }
    }

    suspend fun setVideoQuality(quality: VideoQuality) {
        withContext(Dispatchers.Main) {
            playerControllerManager.setVideoQuality(quality)
        }
    }

    fun seekBy(deltaMs: Long) {
        playerControllerManager.seekBy(deltaMs)
    }

    suspend fun seekTo(positionMs: Long) {
        withContext(Dispatchers.Main) {
            playerControllerManager.seekTo(positionMs)
        }
    }

    fun detachListener(listener: Player.Listener) {
        playerControllerManager.detachListener(listener)
    }

    fun clearCallbacks() {
        playerControllerManager.clearCallbacks()
    }

    fun getCurrentPosition(): Long = playerControllerManager.getCurrentPosition()

    fun getDuration(): Long = playerControllerManager.getDuration()

    fun saveCurrentPlaybackPosition(
        videoUuid: String?,
        scope: CoroutineScope = externalScope,
    ) {
        if (videoUuid == null) return
        val currentPos = playerControllerManager.getCurrentPosition()
        val duration = playerControllerManager.getDuration()

        val positionToSave = if (currentPos > 0L) {
            if (duration > 0L && currentPos >= (duration * 0.95f).toLong()) {
                0L
            } else {
                currentPos
            }
        } else {
            return
        }

        scope.launch {
            videoRepository.savePlaybackPosition(videoUuid, positionToSave)
        }
    }

    suspend fun clearSavedPlaybackPosition(videoUuid: String) {
        videoRepository.savePlaybackPosition(videoUuid, 0L)
    }

    fun getNextVideo(currentUuid: String): CathodeVideoList? =
        playbackQueueManager.getNextVideo(currentUuid)

    fun getPreviousVideo(currentUuid: String): CathodeVideoList? =
        playbackQueueManager.getPreviousVideo(currentUuid)

    suspend fun syncPlaylist(playlistId: Long, currentUuid: String) {
        if (playbackQueueManager.queue.value.isEmpty()) {
            val playlist = playlistRepository.observePlaylistDetails(playlistId).firstOrNull()
            if (playlist != null && playlist.videos.isNotEmpty()) {
                playbackQueueManager.setQueue(playlist.videos, startUuid = currentUuid)
            }
        }
    }

    fun syncRelatedVideos(
        currentVideo: CathodeVideoDetails?,
        related: List<CathodeVideoList>,
    ) {
        if (playbackQueueManager.queue.value.isEmpty()) {
            val currentVideoAsList = currentVideo?.toCathodeVideoList()
            val baseList = if (currentVideoAsList != null) listOf(currentVideoAsList) else emptyList()
            playbackQueueManager.setQueue(
                (baseList + related).distinctBy { it.uuid },
                startUuid = currentVideo?.uuid,
            )
        }
    }
}
