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

package dev.taureg.cathode.feature.videodetails

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.paging.PagingData
import androidx.paging.cachedIn
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.taureg.cathode.core.common.AppConstants
import dev.taureg.cathode.core.common.AppError
import dev.taureg.cathode.core.common.ApplicationScope
import dev.taureg.cathode.core.common.UrlUtils
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.designsystem.core.UiText
import dev.taureg.cathode.core.designsystem.core.toUiText
import dev.taureg.cathode.core.domain.CathodeComment
import dev.taureg.cathode.core.domain.ChannelRepository
import dev.taureg.cathode.core.domain.CommentRepository
import dev.taureg.cathode.core.domain.PlaylistRepository
import dev.taureg.cathode.core.domain.SettingsRepository
import dev.taureg.cathode.core.domain.VideoQuality
import dev.taureg.cathode.core.domain.VideoRating
import dev.taureg.cathode.core.domain.VideoRepository
import dev.taureg.cathode.core.domain.usecases.playlist.AddVideoToPlaylistUseCase
import dev.taureg.cathode.core.domain.usecases.video.PlaybackQueueManager
import dev.taureg.cathode.feature.videodetails.delegates.PlaybackSessionCoordinator
import dev.taureg.cathode.feature.videodetails.delegates.VideoCommentsDelegate
import dev.taureg.cathode.feature.videodetails.delegates.VideoRatingDelegate
import dev.taureg.cathode.feature.videodetails.delegates.VideoSubscriptionDelegate
import dev.taureg.cathode.feature.videodetails.player.PlayerControllerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.syntax.Syntax
import org.orbitmvi.orbit.viewmodel.orbitContainer
import timber.log.Timber
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@androidx.annotation.OptIn(UnstableApi::class)
@HiltViewModel
class VideoDetailViewModel @Inject constructor(
    private val videoRepository: VideoRepository,
    private val commentRepository: CommentRepository,
    private val channelRepository: ChannelRepository,
    private val settingsRepository: SettingsRepository,
    private val playlistRepository: PlaylistRepository,
    private val addVideoToPlaylistUseCase: AddVideoToPlaylistUseCase,
    val playbackQueueManager: PlaybackQueueManager,
    private val playerControllerManager: PlayerControllerManager,
    @ApplicationScope private val externalScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val ratingDelegate: VideoRatingDelegate = VideoRatingDelegate(videoRepository),
    private val commentsDelegate: VideoCommentsDelegate = VideoCommentsDelegate(commentRepository),
    private val subscriptionDelegate: VideoSubscriptionDelegate = VideoSubscriptionDelegate(channelRepository),
    private val sessionCoordinator: PlaybackSessionCoordinator = PlaybackSessionCoordinator(
        videoRepository = videoRepository,
        playlistRepository = playlistRepository,
        playbackQueueManager = playbackQueueManager,
        playerControllerManager = playerControllerManager,
        externalScope = externalScope,
    ),
) : ViewModel(),
    OrbitContainerHost<VideoDetailState, VideoDetailState, VideoDetailSideEffect> {

    override val container =
        orbitContainer<VideoDetailState, VideoDetailSideEffect>(
            VideoDetailState(queue = playbackQueueManager.queue.value)
        )

    val player: StateFlow<Player?> = sessionCoordinator.player
    val isBackgroundPlaybackEnabled: StateFlow<Boolean> =
        settingsRepository.backgroundPlaybackFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = false,
        )

    private val _videoUuid = MutableStateFlow<String?>(null)
    private val _reloadTrigger = MutableStateFlow(0)
    private var resumePromptShownForUuid: String? = null
    private var lastPreparedUrl: String? = null
    private var loadJob: Job? = null

    init {
        playerControllerManager.onSeekNext = { playNext() }
        playerControllerManager.onSeekPrevious = { playPrevious() }
        playerControllerManager.hasNextProvider = {
            val currentUuid = _videoUuid.value
            if (currentUuid == null) {
                false
            } else {
                playbackQueueManager.getNextVideo(currentUuid) != null || container.stateFlow.value.relatedVideos.isNotEmpty()
            }
        }
        playerControllerManager.hasPreviousProvider = {
            val currentUuid = _videoUuid.value
            if (currentUuid == null) {
                false
            } else {
                playbackQueueManager.getPreviousVideo(currentUuid) != null
            }
        }

        viewModelScope.launch {
            settingsRepository.instanceUrlFlow.collectLatest { urlOption ->
                val url = urlOption.getOrNull()
                intent {
                    reduce { state.copy(instanceUrl = url) }
                }
            }
        }

        viewModelScope.launch {
            settingsRepository.userTokenFlow.collectLatest { tokenOption ->
                val isLoggedIn = tokenOption.isSome()
                intent {
                    reduce { state.copy(isLoggedIn = isLoggedIn) }
                }
                val currentUuid = _videoUuid.value
                if (isLoggedIn && currentUuid != null) {
                    ratingDelegate.getUserRating(currentUuid).fold(
                        ifLeft = { },
                        ifRight = { rating ->
                            intent {
                                reduce { state.copy(userRating = rating) }
                            }
                        }
                    )
                } else if (!isLoggedIn) {
                    intent {
                        reduce { state.copy(userRating = VideoRating.NONE) }
                    }
                }
            }
        }

        viewModelScope.launch {
            playbackQueueManager.queue.collectLatest { queueList ->
                intent {
                    reduce { state.copy(queue = queueList) }
                }
            }
        }

        viewModelScope.launch {
            val channelHandleFlow = _videoUuid.filterNotNull()
                .flatMapLatest { uuid -> videoRepository.observeVideoDetails(uuid).filterNotNull() }
                .map { details ->
                    details.channelHandle?.ifBlank { null } ?: details.authorName.ifBlank { null }
                }

            subscriptionDelegate.observeIsSubscribed(channelHandleFlow)
                .collectLatest { isSub ->
                    intent {
                        reduce { state.copy(isSubscribed = isSub) }
                    }
                }
        }

        viewModelScope.launch {
            combine(_videoUuid.filterNotNull(), _reloadTrigger) { uuid, _ -> uuid }
                .flatMapLatest { uuid -> videoRepository.observeVideoDetails(uuid).filterNotNull() }
                .collectLatest { details ->
                    val rawPath = details.streamUrl

                    if (!rawPath.isNullOrEmpty()) {
                        val baseUrl =
                            container.stateFlow.value.instanceUrl?.ifBlank { null }
                                ?: settingsRepository.instanceUrlFlow.firstOrNull()?.getOrNull()?.ifBlank { null }
                                ?: AppConstants.BASE_URL
                        val fullUrl = UrlUtils.formatMediaUrl(rawPath, baseUrl) ?: rawPath
                        val artworkUrl = UrlUtils.formatMediaUrl(details.thumbnailUrl, baseUrl)

                        val isNewVideo = lastPreparedUrl != fullUrl

                        // Авто-перемотка к сохранённой позиции
                        val shouldAutoResume = isNewVideo &&
                                details.playbackPosition >= 3000L &&
                                resumePromptShownForUuid != details.uuid

                        val resumeTargetMs =
                            if (shouldAutoResume) details.playbackPosition else C.TIME_UNSET

                        if (shouldAutoResume) {
                            resumePromptShownForUuid = details.uuid
                        }

                        if (isNewVideo) {
                            if (_videoUuid.value != details.uuid) {
                                return@collectLatest
                            }
                            val prepared = preparePlayer(
                                url = fullUrl,
                                targetUuid = details.uuid,
                                startPositionMs = resumeTargetMs,
                                mediaTitle = details.title,
                                mediaArtist = details.authorName,
                                artworkUri = artworkUrl,
                            )
                            if (_videoUuid.value != details.uuid) {
                                return@collectLatest
                            }
                            if (prepared) {
                                lastPreparedUrl = fullUrl
                            } else {
                                val timeoutError = AppError.PlaybackError(message = "Player initialization timed out")
                                intent {
                                    if (_videoUuid.value == details.uuid) {
                                        reduce {
                                            state.copy(
                                                isLoading = false,
                                                error = timeoutError.toUiText(),
                                            )
                                        }
                                        postSideEffect(VideoDetailSideEffect.ShowError(timeoutError.toUiText()))
                                    }
                                }
                                return@collectLatest
                            }
                        }

                        intent {
                            reduce {
                                val keepOptimisticCounts =
                                    details.uuid == state.videoDetails?.uuid &&
                                        (
                                            state.isRatingLoading ||
                                                (
                                                    state.userRating != VideoRating.NONE &&
                                                        details.likes == state.videoDetails?.likes &&
                                                        details.dislikes == state.videoDetails?.dislikes
                                                )
                                        )
                                state.copy(
                                    isLoading = false,
                                    videoDetails = details,
                                    streamUrl = fullUrl,
                                    resumePositionMs = null,
                                    showResumePrompt = false,
                                    likesCount = if (keepOptimisticCounts) state.likesCount else details.likes,
                                    dislikesCount = if (keepOptimisticCounts) state.dislikesCount else details.dislikes,
                                )
                            }
                        }
                    } else {
                        val emptyUrlError = AppError.PlaybackError(message = "Empty video URL")
                        intent {
                            reduce {
                                state.copy(
                                    isLoading = false,
                                    error = emptyUrlError.toUiText(),
                                )
                            }
                            postSideEffect(VideoDetailSideEffect.ShowError(emptyUrlError.toUiText()))
                        }
                    }
                }
        }
    }

    val comments: Flow<PagingData<CathodeComment>> =
        commentsDelegate.observeComments(_videoUuid).cachedIn(viewModelScope)

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (!isPlaying) {
                saveCurrentPlaybackPosition()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
                val duration = sessionCoordinator.getDuration()
                val currentPos = sessionCoordinator.getCurrentPosition()

                val isActuallyFinished = duration > 0L && currentPos >= (duration * 0.95f).toLong()

                if (isActuallyFinished) {
                    val uuid = _videoUuid.value
                    if (uuid != null) {
                        externalScope.launch {
                            sessionCoordinator.clearSavedPlaybackPosition(uuid)
                        }
                    }
                    playNext()
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            Timber.e(error, "Playback error: ${error.errorCodeName} (${error.errorCode})")
            val playbackError = AppError.PlaybackError(
                errorCode = error.errorCode,
                message = error.message ?: "Playback error",
                cause = error
            )
            intent {
                reduce { state.copy(isLoading = false, error = playbackError.toUiText()) }
                postSideEffect(VideoDetailSideEffect.ShowError(playbackError.toUiText()))
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            val heights = mutableSetOf<Int>()
            for (group in tracks.groups) {
                if (group.type == C.TRACK_TYPE_VIDEO) {
                    for (i in 0 until group.length) {
                        val format = group.getTrackFormat(i)
                        if (format.height > 0) {
                            heights.add(format.height)
                        }
                    }
                }
            }
            if (heights.isNotEmpty()) {
                val sortedHeights = heights.sortedDescending()
                intent {
                    val currentSelected = state.selectedQuality
                    val isAuto = currentSelected == null || currentSelected.height == 0
                    val qualities = buildList {
                        add(VideoQuality(height = 0, label = "Auto", isSelected = isAuto))
                        sortedHeights.forEach { h ->
                            add(
                                VideoQuality(
                                    height = h,
                                    label = "${h}p",
                                    isSelected = !isAuto && currentSelected.height == h
                                )
                            )
                        }
                    }
                    reduce {
                        state.copy(
                            availableQualities = qualities,
                            selectedQuality = if (isAuto) VideoQuality.AUTO else currentSelected
                        )
                    }
                }
            }
        }
    }

    fun playNext() = intent {
        val currentUuid = _videoUuid.value ?: state.videoDetails?.uuid ?: return@intent
        val nextVideo = sessionCoordinator.getNextVideo(currentUuid)
        if (nextVideo != null) {
            executeLoadVideo(nextVideo.uuid, null)
        } else {
            val fallbackVideo = state.relatedVideos.firstOrNull { it.uuid != currentUuid }
            if (fallbackVideo != null) {
                playbackQueueManager.addToQueue(fallbackVideo)
                executeLoadVideo(fallbackVideo.uuid, null)
            }
        }
    }

    fun playPrevious() = intent {
        val currentUuid = _videoUuid.value ?: state.videoDetails?.uuid ?: return@intent
        val prevVideo = sessionCoordinator.getPreviousVideo(currentUuid)
        if (prevVideo != null) {
            executeLoadVideo(prevVideo.uuid, null)
        }
    }

    fun loadVideo(
        uuid: String,
        playlistId: Long? = null,
        forceReload: Boolean = false,
    ) = intent {
        executeLoadVideo(uuid, playlistId, forceReload)
    }

    private suspend fun Syntax<VideoDetailState, VideoDetailSideEffect>.executeLoadVideo(
        uuid: String,
        playlistId: Long? = null,
        forceReload: Boolean = false,
    ) {
        if (!forceReload && (state.videoDetails?.uuid == uuid || state.currentVideoUuid == uuid) && (state.streamUrl != null)) return

        withContext(Dispatchers.Main) {
            if (_videoUuid.value != null && _videoUuid.value != uuid) {
                saveCurrentPlaybackPosition()
            }
            resumePromptShownForUuid = null
            lastPreparedUrl = null
            sessionCoordinator.pause()
            sessionCoordinator.clearMediaItems()
        }

        reduce {
            state.copy(
                isLoading = true,
                error = null,
                currentVideoUuid = uuid,
                videoDetails = null,
                streamUrl = null,
                playbackSpeed = state.playbackSpeed,
                availableQualities = emptyList(),
                selectedQuality = VideoQuality.AUTO,
                relatedVideos = emptyList(),
                queue = playbackQueueManager.queue.value.ifEmpty { state.queue },
                resumePositionMs = null,
                showResumePrompt = false,
                commentInputText = "",
                isPostingComment = false,
                userRating = VideoRating.NONE,
                likesCount = 0L,
                dislikesCount = 0L,
                isRatingLoading = false,
                replyingToComment = null,
                isSubscribed = false,
                isSubscribing = false,
            )
        }

        withContext(Dispatchers.Main) {
            loadJob?.cancel()
            _videoUuid.value = uuid
            if (forceReload) {
                _reloadTrigger.update { it + 1 }
            }
            playbackQueueManager.setCurrentVideo(uuid)
        }

        loadJob = viewModelScope.launch {
            launch {
                if (container.stateFlow.value.isLoggedIn) {
                    ratingDelegate.getUserRating(uuid).fold(
                        ifLeft = { },
                        ifRight = { rating ->
                            intent {
                                if (_videoUuid.value == uuid) {
                                    reduce { state.copy(userRating = rating) }
                                }
                            }
                        }
                    )
                }
            }

            launch {
                videoRepository.refreshVideoDetails(uuid).fold(
                    ifLeft = { appError ->
                        Timber.e("Error loading video details: $appError")
                        intent {
                            if (state.videoDetails == null && _videoUuid.value == uuid) {
                                reduce {
                                    state.copy(isLoading = false, error = appError.toUiText())
                                }
                                postSideEffect(VideoDetailSideEffect.ShowError(appError.toUiText()))
                            }
                        }
                    },
                    ifRight = { }
                )
                if (_videoUuid.value == uuid) {
                    videoRepository.updateLastWatched(uuid)
                }
            }

            launch {
                videoRepository.getRelatedVideos(uuid).fold(
                    ifLeft = { error ->
                        Timber.w(error, "Failed to get related videos for %s", uuid)
                    },
                    ifRight = { related ->
                        intent {
                            if (_videoUuid.value == uuid) {
                                reduce { state.copy(relatedVideos = related) }
                                sessionCoordinator.syncRelatedVideos(state.videoDetails, related)
                            }
                        }
                    }
                )
            }

            if (playlistId != null) {
                launch {
                    sessionCoordinator.syncPlaylist(playlistId, uuid)
                }
            }
        }
    }

    fun setPlaybackSpeed(speed: Float) = intent {
        sessionCoordinator.setPlaybackSpeed(speed)
        reduce { state.copy(playbackSpeed = speed) }
    }

    fun setVideoQuality(quality: VideoQuality) = intent {
        sessionCoordinator.setVideoQuality(quality)
        val updatedQualities = state.availableQualities.map {
            it.copy(isSelected = it.height == quality.height)
        }
        reduce {
            state.copy(
                selectedQuality = quality.copy(isSelected = true),
                availableQualities = updatedQualities
            )
        }
    }

    fun seekBy(deltaMs: Long) {
        sessionCoordinator.seekBy(deltaMs)
    }

    fun resumePlayback() = intent {
        val position = state.resumePositionMs ?: return@intent
        sessionCoordinator.seekTo(position)
        reduce {
            state.copy(
                showResumePrompt = false,
                resumePositionMs = null,
            )
        }
    }

    fun dismissResumePrompt(clearPosition: Boolean = false) = intent {
        val uuid = state.videoDetails?.uuid ?: _videoUuid.value
        reduce {
            state.copy(
                showResumePrompt = false,
                resumePositionMs = null,
            )
        }
        if (clearPosition && uuid != null) {
            sessionCoordinator.clearSavedPlaybackPosition(uuid)
        }
    }

    internal fun saveCurrentPlaybackPosition(scope: CoroutineScope = externalScope) {
        sessionCoordinator.saveCurrentPlaybackPosition(_videoUuid.value, scope)
    }

    fun addToWatchLater(videoUuid: String? = null) = intent {
        val uuid = videoUuid ?: state.videoDetails?.uuid ?: return@intent
        addVideoToPlaylistUseCase(PlaylistRepository.WATCH_LATER_PLAYLIST_ID, uuid).fold(
            ifLeft = {
                postSideEffect(VideoDetailSideEffect.ShowError(UiText.StringResource(R.string.playlists_add_failed)))
            },
            ifRight = {
                postSideEffect(VideoDetailSideEffect.ShowMessage(UiText.StringResource(R.string.saved_to_watch_later)))
            }
        )
    }

    fun onCommentTextChanged(text: String) = intent {
        reduce {
            state.copy(commentInputText = text)
        }
    }

    fun toggleLike() = intent {
        val currentUuid = _videoUuid.value ?: state.videoDetails?.uuid ?: return@intent
        if (!state.isLoggedIn) {
            postSideEffect(VideoDetailSideEffect.RequireAuth(UiText.StringResource(R.string.video_rate_auth_required)))
            return@intent
        }
        if (state.isRatingLoading) return@intent

        val transition = ratingDelegate.calculateLikeTransition(state)

        reduce {
            state.copy(
                isRatingLoading = true,
                userRating = transition.targetRating,
                likesCount = transition.newLikes,
                dislikesCount = transition.newDislikes,
            )
        }

        val result = ratingDelegate.executeRating(currentUuid, transition)
        if (_videoUuid.value != currentUuid) return@intent

        result.fold(
            ifLeft = { error ->
                reduce {
                    state.copy(
                        isRatingLoading = false,
                        userRating = transition.oldRating,
                        likesCount = transition.oldLikes,
                        dislikesCount = transition.oldDislikes,
                    )
                }
                if (error is AppError.AuthError) {
                    postSideEffect(VideoDetailSideEffect.RequireAuth(UiText.StringResource(R.string.video_rate_auth_required)))
                } else {
                    postSideEffect(VideoDetailSideEffect.ShowError(error.toUiText()))
                }
            },
            ifRight = { messageRes ->
                reduce {
                    state.copy(isRatingLoading = false)
                }
                postSideEffect(VideoDetailSideEffect.ShowMessage(UiText.StringResource(messageRes)))
            }
        )
    }

    fun toggleDislike() = intent {
        val currentUuid = _videoUuid.value ?: state.videoDetails?.uuid ?: return@intent
        if (!state.isLoggedIn) {
            postSideEffect(VideoDetailSideEffect.RequireAuth(UiText.StringResource(R.string.video_rate_auth_required)))
            return@intent
        }
        if (state.isRatingLoading) return@intent

        val transition = ratingDelegate.calculateDislikeTransition(state)

        reduce {
            state.copy(
                isRatingLoading = true,
                userRating = transition.targetRating,
                likesCount = transition.newLikes,
                dislikesCount = transition.newDislikes,
            )
        }

        val result = ratingDelegate.executeRating(currentUuid, transition)
        if (_videoUuid.value != currentUuid) return@intent

        result.fold(
            ifLeft = { error ->
                reduce {
                    state.copy(
                        isRatingLoading = false,
                        userRating = transition.oldRating,
                        likesCount = transition.oldLikes,
                        dislikesCount = transition.oldDislikes,
                    )
                }
                if (error is AppError.AuthError) {
                    postSideEffect(VideoDetailSideEffect.RequireAuth(UiText.StringResource(R.string.video_rate_auth_required)))
                } else {
                    postSideEffect(VideoDetailSideEffect.ShowError(error.toUiText()))
                }
            },
            ifRight = { messageRes ->
                reduce {
                    state.copy(isRatingLoading = false)
                }
                postSideEffect(VideoDetailSideEffect.ShowMessage(UiText.StringResource(messageRes)))
            }
        )
    }

    fun toggleChannelSubscription() = intent {
        val details = state.videoDetails ?: return@intent
        val currentUuid = _videoUuid.value ?: details.uuid
        if (state.isSubscribing) return@intent

        reduce { state.copy(isSubscribing = true) }

        val result = subscriptionDelegate.toggleSubscription(
            details = details,
            isCurrentlySubscribed = state.isSubscribed,
            onChannelSubscribed = { handle ->
                viewModelScope.launch {
                    subscriptionDelegate.syncChannelDetails(handle)
                }
            }
        )
        if (_videoUuid.value != currentUuid) return@intent

        reduce { state.copy(isSubscribing = false) }

        result.fold(
            ifLeft = { appError ->
                if (appError is AppError.AuthError) {
                    postSideEffect(VideoDetailSideEffect.RequireAuth(appError.toUiText()))
                } else {
                    postSideEffect(VideoDetailSideEffect.ShowError(appError.toUiText()))
                }
            },
            ifRight = { messageRes ->
                postSideEffect(VideoDetailSideEffect.ShowMessage(UiText.StringResource(messageRes)))
            }
        )
    }

    fun startReplyToComment(comment: CathodeComment) = intent {
        reduce {
            state.copy(replyingToComment = comment)
        }
    }

    fun cancelReply() = intent {
        reduce {
            state.copy(replyingToComment = null)
        }
    }

    fun postComment() = intent {
        val currentUuid = _videoUuid.value ?: state.videoDetails?.uuid ?: return@intent
        val text = state.commentInputText.trim()
        if (text.isBlank()) {
            postSideEffect(VideoDetailSideEffect.ShowError(UiText.StringResource(R.string.comment_empty_error)))
            return@intent
        }
        if (state.isPostingComment) {
            return@intent
        }
        if (!state.isLoggedIn) {
            postSideEffect(VideoDetailSideEffect.RequireAuth(UiText.StringResource(R.string.comment_auth_required)))
            return@intent
        }

        reduce {
            state.copy(isPostingComment = true)
        }

        val replyingTo = state.replyingToComment
        val result = commentsDelegate.postComment(currentUuid, text, replyingTo)
        if (_videoUuid.value != currentUuid) return@intent

        result.fold(
            ifLeft = { error ->
                reduce {
                    state.copy(isPostingComment = false)
                }
                if (error is AppError.AuthError) {
                    postSideEffect(VideoDetailSideEffect.RequireAuth(UiText.StringResource(R.string.comment_auth_required)))
                } else {
                    postSideEffect(VideoDetailSideEffect.ShowError(error.toUiText()))
                }
            },
            ifRight = { successMessageRes ->
                reduce {
                    state.copy(
                        isPostingComment = false,
                        commentInputText = "",
                        replyingToComment = null,
                    )
                }
                postSideEffect(VideoDetailSideEffect.ShowMessage(UiText.StringResource(successMessageRes)))
            }
        )
    }

    fun deleteComment(commentId: Int) = intent {
        val currentUuid = _videoUuid.value ?: state.videoDetails?.uuid ?: return@intent
        val result = commentsDelegate.deleteComment(currentUuid, commentId)
        if (_videoUuid.value != currentUuid) return@intent
        result.fold(
            ifLeft = { error ->
                if (error is AppError.AuthError) {
                    postSideEffect(VideoDetailSideEffect.RequireAuth(UiText.StringResource(R.string.comment_auth_required)))
                } else {
                    postSideEffect(VideoDetailSideEffect.ShowError(error.toUiText()))
                }
            },
            ifRight = {
                postSideEffect(VideoDetailSideEffect.ShowMessage(UiText.StringResource(R.string.comment_deleted_success)))
            }
        )
    }

    private suspend fun preparePlayer(
        url: String,
        targetUuid: String,
        startPositionMs: Long = C.TIME_UNSET,
        mediaTitle: String? = null,
        mediaArtist: String? = null,
        artworkUri: String? = null,
    ): Boolean {
        if (_videoUuid.value != targetUuid) {
            return false
        }
        return sessionCoordinator.preparePlayer(
            url = url,
            startPositionMs = startPositionMs,
            playbackSpeed = container.stateFlow.value.playbackSpeed,
            listener = playerListener,
            mediaTitle = mediaTitle,
            mediaArtist = mediaArtist,
            artworkUri = artworkUri,
        )
    }

    public override fun onCleared() {
        loadJob?.cancel()
        sessionCoordinator.saveCurrentPlaybackPosition(_videoUuid.value, externalScope)
        sessionCoordinator.detachListener(playerListener)
        sessionCoordinator.clearCallbacks()
    }
}