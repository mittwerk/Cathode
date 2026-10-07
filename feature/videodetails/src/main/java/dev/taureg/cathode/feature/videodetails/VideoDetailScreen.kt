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

import android.content.Context
import android.media.AudioManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.paging.compose.collectAsLazyPagingItems
import dev.taureg.cathode.core.common.AppConstants
import dev.taureg.cathode.core.common.ShareUtils
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.designsystem.components.CathodeWaveProgressBar
import dev.taureg.cathode.core.designsystem.components.EqualizerVisualizerBar
import dev.taureg.cathode.core.designsystem.components.VisualizerMode
import dev.taureg.cathode.core.designsystem.components.VideoItem
import dev.taureg.cathode.core.designsystem.components.VideoOptionsBottomSheet
import kotlinx.coroutines.isActive
import androidx.compose.runtime.mutableLongStateOf
import dev.taureg.cathode.core.domain.CathodeComment
import dev.taureg.cathode.core.domain.CathodeVideoList
import dev.taureg.cathode.core.domain.VideoQuality
import dev.taureg.cathode.feature.videodetails.ui.PlayerControlsOverlay
import dev.taureg.cathode.feature.videodetails.ui.PlayerGestureHudOverlay
import dev.taureg.cathode.feature.videodetails.ui.VideoActionsBar
import dev.taureg.cathode.feature.videodetails.ui.VideoDetailPipAndLifecycleEffect
import dev.taureg.cathode.feature.videodetails.ui.VideoHeaderSection
import dev.taureg.cathode.feature.videodetails.ui.findActivity
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.orbitmvi.orbit.compose.collectAsState
import org.orbitmvi.orbit.compose.collectSideEffect
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun VideoDetailScreen(
    modifier: Modifier = Modifier,
    uuid: String,
    playlistId: Long? = null,
    onNavigateUp: () -> Unit,
    onChannelClick: (String) -> Unit = {},
    onNavigateToLogin: () -> Unit = {},
    onSearchClick: () -> Unit = {},
    viewModel: VideoDetailViewModel = hiltViewModel(),
    addToPlaylistSheet: (@Composable (videoUuid: String, onDismiss: () -> Unit) -> Unit)? = null,
) {
    val state by viewModel.collectAsState()
    val context = LocalContext.current
    val comments = viewModel.comments.collectAsLazyPagingItems()
    val player by viewModel.player.collectAsStateWithLifecycle()
    val isBackgroundPlaybackEnabled by viewModel.isBackgroundPlaybackEnabled.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var isPlaying by remember { mutableStateOf(player?.isPlaying == true) }
    DisposableEffect(player) {
        val p = player ?: return@DisposableEffect onDispose { isPlaying = false }
        isPlaying = p.isPlaying
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
        }
        p.addListener(listener)
        onDispose { p.removeListener(listener) }
    }

    var isFullscreen by rememberSaveable { mutableStateOf(false) }
    var isPipMode by rememberSaveable { mutableStateOf(false) }
    var showPlaylistSheet by rememberSaveable { mutableStateOf(false) }
    var selectedRelatedVideoForOptions by remember { mutableStateOf<CathodeVideoList?>(null) }
    var selectedRelatedVideoUuid by remember { mutableStateOf<String?>(null) }

    var currentPosMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var bufferedPosMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(player, isPlaying) {
        val p = player ?: return@LaunchedEffect
        currentPosMs = p.currentPosition.coerceAtLeast(0L)
        durationMs = p.duration.coerceAtLeast(0L)
        bufferedPosMs = p.bufferedPosition.coerceAtLeast(0L)
        while (isActive && isPlaying) {
            delay(350.milliseconds)
            currentPosMs = p.currentPosition.coerceAtLeast(0L)
            durationMs = p.duration.coerceAtLeast(0L)
            bufferedPosMs = p.bufferedPosition.coerceAtLeast(0L)
        }
    }

    val playbackProgress =
        if (durationMs > 0L) (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    val bufferedPlaybackProgress =
        if (durationMs > 0L) (bufferedPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    val activity = remember(context) { context.findActivity() as? ComponentActivity }

    LockOrientationAndSystemBars(isFullscreen = isFullscreen, isPipMode = isPipMode)

    VideoDetailPipAndLifecycleEffect(
        player = player,
        isPlaying = isPlaying,
        onPipModeChanged = { isPipMode = it },
        onSavePlaybackPosition = { viewModel.saveCurrentPlaybackPosition() },
        isBackgroundPlaybackEnabled = isBackgroundPlaybackEnabled,
    )

    val playbackFinishedStr = stringResource(R.string.video_playback_finished)
    val loginButtonStr = stringResource(R.string.login_button)
    viewModel.collectSideEffect { sideEffect ->
        when (sideEffect) {
            is VideoDetailSideEffect.FinishedPlaying -> {
                Toast.makeText(context, playbackFinishedStr, Toast.LENGTH_SHORT).show()
            }
            is VideoDetailSideEffect.ShowError -> {
                Toast.makeText(context, sideEffect.message.asString(context), Toast.LENGTH_SHORT).show()
            }
            is VideoDetailSideEffect.ShowMessage -> {
                Toast.makeText(context, sideEffect.message.asString(context), Toast.LENGTH_SHORT).show()
            }
            is VideoDetailSideEffect.RequireAuth -> {
                coroutineScope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    val result = snackbarHostState.showSnackbar(
                        message = sideEffect.message.asString(context),
                        actionLabel = loginButtonStr,
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        onNavigateToLogin()
                    }
                }
            }
        }
    }

    BackHandler(enabled = isFullscreen) { isFullscreen = false }

    LaunchedEffect(uuid, playlistId) { viewModel.loadVideo(uuid, playlistId) }

    var seekHudState by remember { mutableStateOf<Boolean?>(null) }
    var brightnessHudValue by remember { mutableStateOf<Float?>(null) }
    var volumeHudValue by remember { mutableStateOf<Float?>(null) }
    var hudDismissJob by remember { mutableStateOf<Job?>(null) }
    var commentPendingDelete by remember { mutableStateOf<CathodeComment?>(null) }

    fun triggerSeek(forward: Boolean) {
        viewModel.seekBy(if (forward) 10_000L else -10_000L)
        seekHudState = forward
        hudDismissJob?.cancel()
        hudDismissJob = coroutineScope.launch {
            delay(700.milliseconds)
            seekHudState = null
        }
    }

    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    var accumulatedVolume by remember { mutableStateOf<Float?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        VideoDetailContent(
            state = state,
            isPlaying = isPlaying,
            isFullscreen = isFullscreen,
            isPipMode = isPipMode,
            onNavigateUp = onNavigateUp,
            onChannelClick = onChannelClick,
            onToggleSubscription = viewModel::toggleChannelSubscription,
            onResumePlayback = { viewModel.resumePlayback() },
            onStartOver = { viewModel.dismissResumePrompt(clearPosition = true) },
            onSpeedSelected = { viewModel.setPlaybackSpeed(it) },
            onQualitySelected = { viewModel.setVideoQuality(it) },
            onAddToWatchLater = { viewModel.addToWatchLater() },
            onAddToPlaylist = { showPlaylistSheet = true },
            onToggleLike = { viewModel.toggleLike() },
            onToggleDislike = { viewModel.toggleDislike() },
            onSearchClick = onSearchClick,
            onShare = {
                state.videoDetails?.let { details ->
                    ShareUtils.shareVideo(
                        context = context,
                        title = details.title,
                        uuid = details.uuid,
                        baseUrl = state.instanceUrl ?: AppConstants.BASE_URL,
                    )
                }
            },
            onRelatedVideoClick = { viewModel.loadVideo(it) },
            onRelatedVideoMoreOptionsClick = { selectedRelatedVideoForOptions = it },
            onQueueVideoClick = { viewModel.loadVideo(it) },
            onPreviousVideoClick = { viewModel.playPrevious() },
            onNextVideoClick = { viewModel.playNext() },
            onRetry = { viewModel.loadVideo(uuid, playlistId, forceReload = true) },
            onEqualizerClick = { if (isPlaying) player?.pause() else player?.play() },
            progress = playbackProgress,
            bufferedProgress = bufferedPlaybackProgress,
            onSeek = { targetRatio ->
                player?.let { p ->
                    val duration = p.duration
                    if (duration > 0L) {
                        val targetMs = (targetRatio.coerceIn(0f, 1f) * duration).toLong()
                        p.seekTo(targetMs)
                        currentPosMs = targetMs
                    }
                }
            },
            playerContent = if (state.streamUrl != null) {
                {
                    Box(Modifier.fillMaxSize()) {
                        CathodePlayerView(
                            player = player,
                            isPipMode = isPipMode,
                            onDoubleTapSeek = { triggerSeek(it) },
                            onBrightnessDelta = { delta ->
                                val window = activity?.window ?: return@CathodePlayerView
                                val cur = window.attributes.screenBrightness.takeIf { it >= 0f } ?: 0.5f
                                val next = (cur + delta).coerceIn(0.01f, 1f)
                                window.attributes = window.attributes.apply { screenBrightness = next }
                                brightnessHudValue = next
                                volumeHudValue = null
                            },
                            onVolumeDelta = { delta ->
                                audioManager?.let { am ->
                                    val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).toFloat()
                                    if (max <= 0f) return@let
                                    val curFloat = accumulatedVolume ?: am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
                                    val nextFloat = (curFloat + delta * max).coerceIn(0f, max)
                                    accumulatedVolume = nextFloat
                                    am.setStreamVolume(AudioManager.STREAM_MUSIC, nextFloat.roundToInt(), 0)
                                    volumeHudValue = nextFloat / max
                                    brightnessHudValue = null
                                }
                            },
                            onFinishGesture = {
                                accumulatedVolume = null
                                hudDismissJob?.cancel()
                                hudDismissJob = coroutineScope.launch {
                                    delay(1000.milliseconds)
                                    brightnessHudValue = null
                                    volumeHudValue = null
                                }
                            },
                            onFullscreenToggle = { isFullscreen = it },
                            modifier = Modifier.fillMaxSize()
                        )

                        PlayerGestureHudOverlay(
                            seekHudState = seekHudState,
                            brightnessHudValue = brightnessHudValue,
                            volumeHudValue = volumeHudValue,
                        )
                    }
                }
            } else null,
            commentsContent = {
                commentsSection(
                    comments = comments,
                    commentInputText = state.commentInputText,
                    isPostingComment = state.isPostingComment,
                    isLoggedIn = state.isLoggedIn,
                    replyingToComment = state.replyingToComment,
                    onCommentTextChanged = viewModel::onCommentTextChanged,
                    onPostComment = viewModel::postComment,
                    onReplyComment = viewModel::startReplyToComment,
                    onCancelReply = viewModel::cancelReply,
                    onDeleteComment = { commentPendingDelete = it },
                    onRetry = { comments.retry() },
                )
            },
            modifier = Modifier.fillMaxSize()
        )

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = 8.dp)
        )
    }

    commentPendingDelete?.let { comment ->
        AlertDialog(
            onDismissRequest = { commentPendingDelete = null },
            title = {
                Text(text = stringResource(R.string.comment_delete_title))
            },
            text = {
                Text(text = stringResource(R.string.comment_delete_confirmation))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteComment(comment.id)
                        commentPendingDelete = null
                    }
                ) {
                    Text(
                        text = stringResource(R.string.comment_delete_confirm),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { commentPendingDelete = null }
                ) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            }
        )
    }

    selectedRelatedVideoForOptions?.let { video ->
        VideoOptionsBottomSheet(
            videoTitle = video.title,
            onDismissRequest = { selectedRelatedVideoForOptions = null },
            onSaveToWatchLater = { viewModel.addToWatchLater(video.uuid) },
            onSaveToPlaylist = {
                selectedRelatedVideoUuid = video.uuid
                showPlaylistSheet = true
            },
            onShare = {
                ShareUtils.shareVideo(
                    context = context,
                    title = video.title,
                    uuid = video.uuid,
                    baseUrl = state.instanceUrl ?: AppConstants.BASE_URL,
                )
            }
        )
    }

    if (showPlaylistSheet) {
        val targetUuid = selectedRelatedVideoUuid ?: state.videoDetails?.uuid ?: uuid
        addToPlaylistSheet?.invoke(targetUuid) {
            showPlaylistSheet = false
            selectedRelatedVideoUuid = null
        }
    }
}

@Composable
fun VideoDetailContent(
    state: VideoDetailState,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = false,
    isFullscreen: Boolean = false,
    isPipMode: Boolean = false,
    onNavigateUp: () -> Unit = {},
    onChannelClick: (String) -> Unit = {},
    onToggleSubscription: () -> Unit = {},
    onResumePlayback: () -> Unit = {},
    onStartOver: () -> Unit = {},
    onSpeedSelected: (Float) -> Unit = {},
    onQualitySelected: (VideoQuality) -> Unit = {},
    onAddToWatchLater: () -> Unit = {},
    onAddToPlaylist: () -> Unit = {},
    onToggleLike: () -> Unit = {},
    onToggleDislike: () -> Unit = {},
    onShare: () -> Unit = {},
    onSearchClick: () -> Unit = {},
    onRetry: () -> Unit = {},
    onEqualizerClick: () -> Unit = {},
    progress: Float = 0f,
    bufferedProgress: Float = 0f,
    onSeek: ((Float) -> Unit)? = null,
    onRelatedVideoClick: (String) -> Unit = {},
    onRelatedVideoMoreOptionsClick: (CathodeVideoList) -> Unit = {},
    onQueueVideoClick: (String) -> Unit = {},
    onPreviousVideoClick: () -> Unit = {},
    onNextVideoClick: () -> Unit = {},
    playerContent: (@Composable () -> Unit)? = null,
    commentsContent: (LazyListScope.() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val boxModifier = if (isFullscreen || isPipMode) {
            Modifier
                .fillMaxSize()
                .background(Color.Black)
        } else {
            Modifier
                .fillMaxWidth()
                .background(Color.Black)
                .statusBarsPadding()
                .aspectRatio(16 / 9f)
        }

        Box(
            modifier = boxModifier.testTag("player_box"),
            contentAlignment = Alignment.Center
        ) {
            if (state.isLoading) CircularProgressIndicator(color = Color.White)
            playerContent?.invoke()

            PlayerControlsOverlay(
                state = state,
                isFullscreen = isFullscreen,
                isPipMode = isPipMode,
                onNavigateUp = onNavigateUp,
                onQualitySelected = onQualitySelected,
                onSpeedSelected = onSpeedSelected,
                onResumePlayback = onResumePlayback,
                onStartOver = onStartOver,
                onRetry = onRetry,
            )
        }

        if (!isFullscreen && !isPipMode) {
            AnimatedVisibility(
                visible = state.streamUrl != null,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                var visualizerMode by rememberSaveable { mutableStateOf(VisualizerMode.SPECTRUM) }

                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    EqualizerVisualizerBar(
                        isPlaying = isPlaying,
                        mode = visualizerMode,
                        onClick = {
                            visualizerMode =
                                if (visualizerMode == VisualizerMode.SPECTRUM) {
                                    VisualizerMode.WAVEFORM
                                } else {
                                    VisualizerMode.SPECTRUM
                                }
                            onEqualizerClick()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (progress > 0f || isPlaying) {
                        Spacer(Modifier.height(4.dp))
                        CathodeWaveProgressBar(
                            progress = progress,
                            bufferedProgress = bufferedProgress,
                            isPlaying = isPlaying,
                            onSeek = onSeek,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            LazyColumn(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 16.dp)
                        .testTag("video_detail_list"),
            ) {
                item(key = "video_details", contentType = "VideoDetailsHeader") {
                    state.videoDetails?.let { details ->
                        VideoHeaderSection(
                            details = details,
                            isSubscribed = state.isSubscribed,
                            isSubscribing = state.isSubscribing,
                            onChannelClick = onChannelClick,
                            onToggleSubscription = onToggleSubscription,
                        )
                        Spacer(Modifier.height(10.dp))
                        VideoActionsBar(
                            userRating = state.userRating,
                            likesCount = state.likesCount,
                            dislikesCount = state.dislikesCount,
                            description = details.description,
                            onToggleLike = onToggleLike,
                            onToggleDislike = onToggleDislike,
                            onAddToWatchLater = onAddToWatchLater,
                            onAddToPlaylist = onAddToPlaylist,
                            onShare = onShare,
                            onSearchClick = onSearchClick,
                        )
                    }
                }

                commentsContent?.invoke(this)

                if (state.queue.size > 1) {
                    item(key = "playback_queue", contentType = "PlaybackQueue") {
                        PlaybackQueueSection(
                            queue = state.queue,
                            currentVideoUuid = state.currentVideoUuid ?: state.videoDetails?.uuid,
                            onVideoClick = onQueueVideoClick,
                            onPreviousClick = onPreviousVideoClick,
                            onNextClick = onNextVideoClick,
                        )
                    }
                }

                if (state.relatedVideos.isNotEmpty()) {
                    item(key = "recommendations_header", contentType = "RecommendationsHeader") {
                        Text(
                            text = stringResource(R.string.recommendations_title),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(vertical = 16.dp)
                        )
                    }
                    items(
                        items = state.relatedVideos,
                        key = { it.uuid },
                        contentType = { "RelatedVideoItem" },
                    ) { video ->
                        VideoItem(
                            video = video,
                            onClick = { onRelatedVideoClick(video.uuid) },
                            onMoreOptionsClick = { onRelatedVideoMoreOptionsClick(video) },
                            onChannelClick = {
                                val handle = video.channelHandle ?: video.authorName
                                if (handle.isNotBlank()) onChannelClick(handle)
                            },
                        )
                    }
                }
            }
        }
    }
}