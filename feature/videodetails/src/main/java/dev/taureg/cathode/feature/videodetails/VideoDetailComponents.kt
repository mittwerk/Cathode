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

import android.content.pm.ActivityInfo
import android.graphics.Color.BLACK
import android.view.GestureDetector
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.annotation.OptIn
import dev.taureg.cathode.feature.videodetails.ui.findActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.text.HtmlCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import coil3.compose.AsyncImage
import dev.taureg.cathode.core.common.UrlUtils
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.designsystem.components.ActionPanelItem
import dev.taureg.cathode.core.designsystem.components.AnimatedActionPanel
import dev.taureg.cathode.core.domain.CathodeComment
import dev.taureg.cathode.core.domain.CathodeVideoList
import kotlin.math.abs

@Composable
fun LockOrientationAndSystemBars(isFullscreen: Boolean, isPipMode: Boolean) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() as? ComponentActivity }
    val shouldBeLandscape = isFullscreen && !isPipMode

    DisposableEffect(shouldBeLandscape) {
        val window = activity?.window
        val insets = window?.let { WindowInsetsControllerCompat(it, it.decorView) }

        if (shouldBeLandscape) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            insets?.apply {
                hide(WindowInsetsCompat.Type.systemBars())
                systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            insets?.show(WindowInsetsCompat.Type.systemBars())
        }

        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            insets?.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun CathodePlayerView(
    player: Player?,
    isPipMode: Boolean,
    onDoubleTapSeek: (forward: Boolean) -> Unit,
    onBrightnessDelta: (Float) -> Unit,
    onVolumeDelta: (Float) -> Unit,
    onFinishGesture: () -> Unit,
    onFullscreenToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentOnDoubleTapSeek by rememberUpdatedState(onDoubleTapSeek)
    val currentOnBrightnessDelta by rememberUpdatedState(onBrightnessDelta)
    val currentOnVolumeDelta by rememberUpdatedState(onVolumeDelta)
    val currentOnFinishGesture by rememberUpdatedState(onFinishGesture)
    val currentOnFullscreenToggle by rememberUpdatedState(onFullscreenToggle)

    AndroidView(
        factory = { ctx ->
            var pViewRef: PlayerView? = null
            var isScrolling = false
            val gestureDetector =
                GestureDetector(ctx, object : GestureDetector.SimpleOnGestureListener() {
                    override fun onDown(e: MotionEvent): Boolean {
                        isScrolling = false
                        return true
                    }

                    override fun onDoubleTap(e: MotionEvent): Boolean {
                        val w = pViewRef?.width ?: 0
                        if (w > 0) {
                            if (e.x < w / 3f) {
                                currentOnDoubleTapSeek(false)
                                return true
                            } else if (e.x > w * 2f / 3f) {
                                currentOnDoubleTapSeek(true)
                                return true
                            }
                        }
                        return false
                    }

                    override fun onScroll(
                        e1: MotionEvent?,
                        e2: MotionEvent,
                        distanceX: Float,
                        distanceY: Float
                    ): Boolean {
                        val view = pViewRef ?: return false
                        val h = view.height.coerceAtLeast(1).toFloat()
                        if (e1 != null && abs(distanceY) > abs(distanceX)) {
                            isScrolling = true
                            val isLeft = e1.x < view.width / 2f
                            val delta = distanceY / h
                            if (isLeft) currentOnBrightnessDelta(delta) else currentOnVolumeDelta(delta)
                            return true
                        }
                        return false
                    }
                })

            val customPlayerView = object : PlayerView(ctx) {
                override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
                    gestureDetector.onTouchEvent(ev)
                    if (ev.action == MotionEvent.ACTION_UP || ev.action == MotionEvent.ACTION_CANCEL) {
                        if (isScrolling) {
                            currentOnFinishGesture()
                            isScrolling = false
                        }
                    }
                    return if (isScrolling) {
                        parent?.requestDisallowInterceptTouchEvent(true)
                        true
                    } else {
                        super.dispatchTouchEvent(ev)
                    }
                }
            }
            pViewRef = customPlayerView

            customPlayerView.apply {
                this.player = player
                useController = !isPipMode
                setBackgroundColor(BLACK)
                setShowSubtitleButton(true)
                setShowNextButton(true)
                setShowPreviousButton(true)
                setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
                setFullscreenButtonClickListener { currentOnFullscreenToggle(it) }
            }
        },
        modifier = modifier,
        update = { view ->
            view.useController = !isPipMode
            if (view.player != player) view.player = player
        },
        onRelease = { it.player = null }
    )
}

@Composable
fun PlayerSeekHud(
    visible: Boolean,
    isForward: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(),
        exit = fadeOut() + scaleOut(),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .background(Color.Black.copy(alpha = 0.65f), CircleShape)
                .padding(16.dp)
        ) {
            Icon(
                imageVector = if (isForward) Icons.Default.FastForward else Icons.Default.FastRewind,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = if (isForward) "+10s" else "-10s",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
    }
}

@Composable
fun PlayerValueHud(
    visible: Boolean,
    icon: ImageVector,
    percent: Int,
    progress: Float,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color.Black.copy(alpha = 0.75f),
            contentColor = Color.White
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(icon, contentDescription = null, tint = Color.White)
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .width(100.dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = Color.White.copy(alpha = 0.3f)
                )
                Text(
                    text = "$percent%",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
fun CommentInputField(
    modifier: Modifier = Modifier,
    text: String,
    isPosting: Boolean,
    onTextChanged: (String) -> Unit,
    onSendClick: () -> Unit,
    replyingToComment: CathodeComment? = null,
    onCancelReply: (() -> Unit)? = null,
) {
    Column(modifier = modifier) {
        if (replyingToComment != null) {
            Surface(
                shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Reply,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(
                                R.string.comment_replying_to,
                                replyingToComment.accountDisplayName
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (onCancelReply != null) {
                        IconButton(
                            onClick = onCancelReply,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.comment_reply_cancel),
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        OutlinedTextField(
            value = text,
            onValueChange = onTextChanged,
            enabled = !isPosting,
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text(
                    text = if (replyingToComment != null) {
                        stringResource(R.string.comment_reply_hint)
                    } else {
                        stringResource(R.string.comment_input_hint)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            trailingIcon = {
                if (isPosting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    IconButton(
                        onClick = onSendClick,
                        enabled = text.isNotBlank(),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = stringResource(R.string.comment_send),
                            tint = if (text.isNotBlank()) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                            }
                        )
                    }
                }
            },
            maxLines = 4,
            shape = if (replyingToComment != null) {
                RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp)
            } else {
                RoundedCornerShape(16.dp)
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
        )
    }
}

fun LazyListScope.commentsSection(
    comments: LazyPagingItems<CathodeComment>,
    commentInputText: String,
    isPostingComment: Boolean,
    isLoggedIn: Boolean,
    replyingToComment: CathodeComment? = null,
    onCommentTextChanged: (String) -> Unit,
    onPostComment: () -> Unit,
    onReplyComment: (CathodeComment) -> Unit = {},
    onCancelReply: () -> Unit = {},
    onDeleteComment: (CathodeComment) -> Unit,
    onRetry: () -> Unit,
) {
    item {
        Text(
            text = stringResource(R.string.comments_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 16.dp, bottom = 12.dp)
        )
    }

    item {
        CommentInputField(
            text = commentInputText,
            isPosting = isPostingComment,
            onTextChanged = onCommentTextChanged,
            onSendClick = onPostComment,
            replyingToComment = replyingToComment,
            onCancelReply = onCancelReply,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
        )
    }

    when (comments.loadState.refresh) {
        is LoadState.Loading -> item {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(16.dp), contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }

        is LoadState.Error -> item {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.error_loading_comments),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(8.dp))
                Button(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
            }
        }

        else -> {
            if (comments.itemCount == 0) {
                item {
                    Text(
                        text = stringResource(R.string.comments_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )
                }
            } else {
                items(
                    count = comments.itemCount,
                    key = comments.itemKey { it.id },
                    contentType = comments.itemContentType { "comment" }
                ) { index ->
                    comments[index]?.let { comment ->
                        CommentItem(
                            comment = comment,
                            isLoggedIn = isLoggedIn,
                            onReplyComment = onReplyComment,
                            onDeleteComment = onDeleteComment
                        )
                    }
                }

                when (comments.loadState.append) {
                    is LoadState.Loading -> item {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(Modifier.size(24.dp))
                        }
                    }

                    is LoadState.Error -> item {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.error_loading_comments),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(Modifier.width(8.dp))
                            TextButton(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
                        }
                    }

                    else -> Unit
                }
            }
        }
    }
}

@Composable
fun PlaybackQueueSection(
    queue: List<CathodeVideoList>,
    currentVideoUuid: String?,
    onVideoClick: (String) -> Unit,
    onPreviousClick: () -> Unit,
    onNextClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isExpanded by rememberSaveable { mutableStateOf(true) }
    val currentIndex = remember(queue, currentVideoUuid) {
        queue.indexOfFirst { it.uuid == currentVideoUuid }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isExpanded = !isExpanded }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.playback_queue_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (currentIndex != -1) {
                        Text(
                            text = stringResource(
                                R.string.playback_queue_position,
                                currentIndex + 1,
                                queue.size
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                IconButton(
                    onClick = onPreviousClick,
                    enabled = currentIndex > 0,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = stringResource(R.string.action_previous_video),
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onNextClick,
                    enabled = currentIndex != -1 && currentIndex < queue.size - 1,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = stringResource(R.string.action_next_video),
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = { isExpanded = !isExpanded },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    queue.forEachIndexed { index, video ->
                        val isPlaying = video.uuid == currentVideoUuid
                        QueueItemRow(
                            index = index + 1,
                            video = video,
                            isPlaying = isPlaying,
                            onClick = { onVideoClick(video.uuid) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun QueueItemRow(
    index: Int,
    video: CathodeVideoList,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val backgroundColor = if (isPlaying) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
    } else {
        Color.Transparent
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = backgroundColor,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.width(28.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isPlaying) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = stringResource(R.string.playback_now_playing),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Text(
                        text = "$index",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Box(
                modifier = Modifier
                    .width(90.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.DarkGray)
            ) {
                val fullThumbnailUrl = remember(video.thumbnailUrl) {
                    UrlUtils.formatMediaUrl(video.thumbnailUrl)
                }
                AsyncImage(
                    model = fullThumbnailUrl,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                if (video.durationText.isNotBlank()) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.8f),
                        shape = RoundedCornerShape(2.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(2.dp)
                    ) {
                        Text(
                            text = video.durationText,
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 2.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.width(10.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.Normal,
                    color = if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = video.authorName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isPlaying) {
                    Text(
                        text = stringResource(R.string.playback_now_playing),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun CommentItem(
    modifier: Modifier = Modifier,
    comment: CathodeComment,
    isLoggedIn: Boolean,
    onReplyComment: ((CathodeComment) -> Unit)? = null,
    onDeleteComment: (CathodeComment) -> Unit,
) {
    val cleanedText = remember(comment.text) {
        HtmlCompat.fromHtml(comment.text, HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trim()
    }
    val isReply = comment.inReplyToCommentId != null
    var isActionPanelExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = if (isReply) 28.dp else 0.dp)
            .padding(vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = comment.accountDisplayName,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (isLoggedIn && !comment.isDeleted) {
                val actionItems = buildList {
                    if (onReplyComment != null) {
                        add(
                            ActionPanelItem(
                                icon = Icons.AutoMirrored.Filled.Reply,
                                title = stringResource(R.string.comment_reply),
                                onClick = { onReplyComment(comment) },
                                testTag = "comment_action_reply_${comment.id}",
                            )
                        )
                    }
                    add(
                        ActionPanelItem(
                            icon = Icons.Default.Delete,
                            title = stringResource(R.string.comment_delete),
                            onClick = { onDeleteComment(comment) },
                            tint = MaterialTheme.colorScheme.error,
                            testTag = "comment_action_delete_${comment.id}",
                        )
                    )
                }

                AnimatedActionPanel(
                    isExpanded = isActionPanelExpanded,
                    onToggleExpand = { isActionPanelExpanded = !isActionPanelExpanded },
                    items = actionItems,
                    toggleButtonTag = "comment_action_toggle_${comment.id}",
                    panelTag = "comment_action_panel_${comment.id}",
                )
            }
        }
        if (comment.isDeleted) {
            Text(
                text = stringResource(R.string.comment_deleted_placeholder),
                style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.padding(top = 4.dp)
            )
        } else {
            Text(
                text = cleanedText,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
    }
}