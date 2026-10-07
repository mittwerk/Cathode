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

package dev.taureg.cathode.feature.videodetails.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.taureg.cathode.core.domain.ActiveVideo
import dev.taureg.cathode.core.domain.VideoQuality
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds

@OptIn(UnstableApi::class)
@Singleton
open class PlayerControllerManager
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val sessionToken: SessionToken,
) {
    private val _player = MutableStateFlow<Player?>(null)
    open val player: StateFlow<Player?> = _player.asStateFlow()

    private val _activeVideo = MutableStateFlow<ActiveVideo?>(null)
    open val activeVideo: StateFlow<ActiveVideo?> = _activeVideo.asStateFlow()

    private val _isMiniPlayerVisible = MutableStateFlow(false)
    open val isMiniPlayerVisible: StateFlow<Boolean> = _isMiniPlayerVisible.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null

    var onSeekNext: (() -> Unit)? = null
    var onSeekPrevious: (() -> Unit)? = null
    var hasNextProvider: (() -> Boolean)? = null
    var hasPreviousProvider: (() -> Boolean)? = null

    init {
        initController()
    }

    private fun initController() {
        controllerFuture = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture?.addListener(
            {
                val controller = runCatching { controllerFuture?.get() }.getOrNull()
                if (controller != null) {
                    val forwardingPlayer =
                        object : ForwardingPlayer(controller) {
                            override fun getAvailableCommands(): Player.Commands =
                                super
                                    .getAvailableCommands()
                                    .buildUpon()
                                    .add(COMMAND_SEEK_TO_NEXT)
                                    .add(COMMAND_SEEK_TO_PREVIOUS)
                                    .add(COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                                    .add(COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                                    .build()

                            override fun isCommandAvailable(command: @Player.Command Int): Boolean =
                                when (command) {
                                    COMMAND_SEEK_TO_NEXT, COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> hasNextMediaItem()
                                    COMMAND_SEEK_TO_PREVIOUS, COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> hasPreviousMediaItem()
                                    else -> super.isCommandAvailable(command)
                                }

                            override fun hasNextMediaItem(): Boolean =
                                hasNextProvider?.invoke() ?: false

                            override fun hasPreviousMediaItem(): Boolean =
                                hasPreviousProvider?.invoke() ?: false

                            override fun seekToNext() {
                                onSeekNext?.invoke()
                            }

                            override fun seekToPrevious() {
                                onSeekPrevious?.invoke()
                            }

                            override fun seekToNextMediaItem() {
                                onSeekNext?.invoke()
                            }

                            override fun seekToPreviousMediaItem() {
                                onSeekPrevious?.invoke()
                            }
                        }
                    _player.value = forwardingPlayer
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    open fun setActiveVideo(video: ActiveVideo?) {
        _activeVideo.value = video
    }

    open fun setMiniPlayerVisible(visible: Boolean) {
        _isMiniPlayerVisible.value = visible
    }

    open fun isAlreadyLoaded(uuid: String, streamUrl: String? = null): Boolean {
        val current = _activeVideo.value ?: return false
        val p = _player.value ?: return false
        if (current.uuid != uuid) return false
        if (streamUrl != null && current.streamUrl != streamUrl) return false
        return p.mediaItemCount > 0 && p.playbackState != Player.STATE_IDLE
    }

    open suspend fun preparePlayer(
        url: String,
        startPositionMs: Long = C.TIME_UNSET,
        playbackSpeed: Float = 1.0f,
        listener: Player.Listener,
        activeVideo: ActiveVideo? = null,
        mediaTitle: String? = null,
        mediaArtist: String? = null,
        artworkUri: String? = null,
    ): Boolean {
        if (_player.value == null && (controllerFuture == null || controllerFuture?.isDone == true)) {
            controllerFuture?.let { MediaController.releaseFuture(it) }
            controllerFuture = null
            initController()
        }

        val currentPlayer =
            withTimeoutOrNull(3.seconds) {
                player.filterNotNull().firstOrNull()
            } ?: run {
                Timber.w("Player not ready within timeout")
                return false
            }

        val metadata = MediaMetadata.Builder()
            .apply {
                mediaTitle?.takeIf { it.isNotBlank() }?.let(::setTitle)
                mediaArtist?.takeIf { it.isNotBlank() }?.let(::setArtist)
                artworkUri?.takeIf { it.isNotBlank() }?.let { setArtworkUri(it.toUri()) }
            }
            .build()

        val lowerUrl = url.lowercase(Locale.ROOT)
        val mediaItem =
            MediaItem
                .Builder()
                .setUri(url)
                .setMediaMetadata(metadata)
                .apply {
                    when {
                        lowerUrl.contains(".m3u8") || lowerUrl.contains("streaming-playlists") ->
                            setMimeType(MimeTypes.APPLICATION_M3U8)

                        lowerUrl.contains(".mpd") ->
                            setMimeType(MimeTypes.APPLICATION_MPD)

                        lowerUrl.contains(".mp4") ||
                            lowerUrl.contains("/download/") ||
                            lowerUrl.contains("/static/web-videos/") ->
                            setMimeType(MimeTypes.VIDEO_MP4)
                    }
                }.build()

        currentPlayer.trackSelectionParameters =
            currentPlayer.trackSelectionParameters
                .buildUpon()
                .clearVideoSizeConstraints()
                .build()

        currentPlayer.removeListener(listener)
        currentPlayer.addListener(listener)
        currentPlayer.setPlaybackSpeed(playbackSpeed)

        if (startPositionMs > 0L) {
            currentPlayer.setMediaItem(mediaItem, startPositionMs)
        } else {
            currentPlayer.setMediaItem(mediaItem)
        }

        currentPlayer.prepare()
        currentPlayer.playWhenReady = true

        if (activeVideo != null) {
            _activeVideo.value = activeVideo
        } else {
            _activeVideo.value = _activeVideo.value?.copy(streamUrl = url)
        }

        return true
    }

    open fun addListener(listener: Player.Listener) {
        _player.value?.addListener(listener)
    }

    open fun removeListener(listener: Player.Listener) {
        _player.value?.removeListener(listener)
    }

    open fun detachListener(listener: Player.Listener) {
        _player.value?.removeListener(listener)
    }

    open fun clearCallbacks() {
        onSeekNext = null
        onSeekPrevious = null
        hasNextProvider = null
        hasPreviousProvider = null
    }

    open fun getCurrentPosition(): Long = _player.value?.currentPosition ?: 0L

    open fun getDuration(): Long = _player.value?.duration ?: 0L

    open fun pause() {
        _player.value?.pause()
    }

    open fun clearMediaItems() {
        _player.value?.clearMediaItems()
    }

    open fun setPlaybackSpeed(speed: Float) {
        _player.value?.setPlaybackSpeed(speed)
    }

    open fun setVideoQuality(quality: VideoQuality) {
        val p = _player.value ?: return
        val currentParams = p.trackSelectionParameters
        val newParams =
            if (quality.height == 0) {
                currentParams
                    .buildUpon()
                    .clearVideoSizeConstraints()
                    .build()
            } else {
                currentParams
                    .buildUpon()
                    .setMaxVideoSize(Int.MAX_VALUE, quality.height)
                    .setMinVideoSize(0, quality.height)
                    .build()
            }
        p.trackSelectionParameters = newParams
    }

    open fun seekBy(deltaMs: Long) {
        val p = _player.value ?: return
        val current = p.currentPosition
        val duration = p.duration
        val maxPos = if (duration > 0) duration else Long.MAX_VALUE
        val target = (current + deltaMs).coerceIn(0L, maxPos)
        p.seekTo(target)
    }

    open fun seekTo(positionMs: Long) {
        _player.value?.seekTo(positionMs)
    }

    open fun release(listener: Player.Listener? = null) {
        _player.value?.let { p ->
            listener?.let { p.removeListener(it) }
            p.stop()
            p.clearMediaItems()
        }
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        _player.value = null
    }
}
