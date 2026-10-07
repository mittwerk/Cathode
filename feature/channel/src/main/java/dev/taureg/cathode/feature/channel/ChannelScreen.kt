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

package dev.taureg.cathode.feature.channel

import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import coil3.compose.AsyncImage
import dev.taureg.cathode.core.common.AppConstants
import dev.taureg.cathode.core.common.ShareUtils
import dev.taureg.cathode.core.common.UrlUtils
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.designsystem.components.VideoItem
import dev.taureg.cathode.core.designsystem.components.VideoOptionsBottomSheet
import dev.taureg.cathode.core.domain.CathodeChannel
import dev.taureg.cathode.core.domain.CathodeVideoList
import org.orbitmvi.orbit.compose.collectAsState
import org.orbitmvi.orbit.compose.collectSideEffect

@Composable
fun ChannelScreen(
    channelHandle: String,
    modifier: Modifier = Modifier,
    onNavigateUp: () -> Unit = {},
    onNavigateToVideo: (String) -> Unit = {},
    addToPlaylistSheet: (@Composable (videoUuid: String, onDismiss: () -> Unit) -> Unit)? = null,
    viewModel: ChannelViewModel = hiltViewModel(),
) {
    val state by viewModel.collectAsState()
    val context = LocalContext.current

    viewModel.collectSideEffect { effect ->
        when (effect) {
            is ChannelSideEffect.ShowMessage -> {
                Toast.makeText(context, effect.message.asString(context), Toast.LENGTH_SHORT).show()
            }

            is ChannelSideEffect.NavigateToVideo -> {
                onNavigateToVideo(effect.videoUuid)
            }

            is ChannelSideEffect.NavigateUp -> {
                onNavigateUp()
            }
        }
    }

    LaunchedEffect(channelHandle) {
        viewModel.loadChannel(channelHandle)
    }

    val pagedVideos = viewModel.pagedVideos.collectAsLazyPagingItems()

    ChannelContent(
        state = state,
        pagedVideos = pagedVideos,
        channelHandle = channelHandle,
        modifier = modifier,
        onNavigateUp = onNavigateUp,
        onToggleSubscription = viewModel::toggleSubscription,
        onVideoClick = viewModel::onVideoClick,
        onSaveToWatchLater = viewModel::saveToWatchLater,
        onRetryLoad = { viewModel.loadChannel(channelHandle) },
        addToPlaylistSheet = addToPlaylistSheet,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelContent(
    state: ChannelState,
    pagedVideos: LazyPagingItems<CathodeVideoList>,
    channelHandle: String,
    modifier: Modifier = Modifier,
    onNavigateUp: () -> Unit,
    onToggleSubscription: () -> Unit,
    onVideoClick: (String, List<CathodeVideoList>) -> Unit,
    onSaveToWatchLater: (String) -> Unit,
    onRetryLoad: () -> Unit,
    addToPlaylistSheet: (@Composable (videoUuid: String, onDismiss: () -> Unit) -> Unit)? = null,
) {

    var selectedVideoForOptions by remember { mutableStateOf<CathodeVideoList?>(null) }
    var selectedVideoForPlaylist by remember { mutableStateOf<String?>(null) }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = state.channel?.displayName ?: channelHandle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateUp) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                )
            )
        }
    ) { innerPadding ->
        if (state.isLoading && state.channel == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        } else if (state.error != null && state.channel == null) {
            val context = LocalContext.current
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(24.dp),
                ) {
                    Text(
                        text = state.error.asString(context),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Button(onClick = onRetryLoad) {
                        Text(stringResource(R.string.action_retry))
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                state.channel?.let { channel ->
                    item(key = "channel_header", contentType = "ChannelHeader") {
                        ChannelHeader(
                            channel = channel,
                            isSubscribed = state.isSubscribed,
                            isSubscribing = state.isSubscribing,
                            onToggleSubscription = onToggleSubscription,
                        )
                    }

                    item(key = "channel_divider", contentType = "ChannelDivider") {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            HorizontalDivider()
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.channel_videos),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                }

                if (pagedVideos.loadState.refresh is LoadState.Loading) {
                    item(key = "videos_loading", contentType = "LoadingState") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                } else if (pagedVideos.loadState.refresh is LoadState.Error) {
                    item(key = "videos_error", contentType = "ErrorState") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.error_loading_more),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                            Button(onClick = { pagedVideos.retry() }) {
                                Text(stringResource(R.string.action_retry))
                            }
                        }
                    }
                } else if (pagedVideos.itemCount == 0 && pagedVideos.loadState.refresh is LoadState.NotLoading) {
                    item(key = "videos_empty", contentType = "EmptyState") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.channel_empty_videos),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    items(
                        count = pagedVideos.itemCount,
                        key = { index -> "${pagedVideos.peek(index)?.uuid ?: "item"}_$index" },
                        contentType = pagedVideos.itemContentType { "ChannelVideoItem" }
                    ) { index ->
                        pagedVideos[index]?.let { video ->
                            VideoItem(
                                video = video,
                                onClick = {
                                    onVideoClick(video.uuid, pagedVideos.itemSnapshotList.items)
                                },
                                onMoreOptionsClick = {
                                    selectedVideoForOptions = video
                                },
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        }
                    }

                    when (pagedVideos.loadState.append) {
                        is LoadState.Loading -> {
                            item(key = "append_loading", contentType = "AppendLoading") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                                }
                            }
                        }

                        is LoadState.Error -> {
                            item(key = "append_error", contentType = "AppendError") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = stringResource(R.string.error_loading_more),
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    TextButton(onClick = { pagedVideos.retry() }) {
                                        Text(stringResource(R.string.action_retry))
                                    }
                                }
                            }
                        }

                        else -> Unit
                    }
                }
            }
        }
    }

    selectedVideoForOptions?.let { video ->
        val context = LocalContext.current
        VideoOptionsBottomSheet(
            videoTitle = video.title,
            onDismissRequest = { selectedVideoForOptions = null },
            onSaveToWatchLater = {
                onSaveToWatchLater(video.uuid)
                selectedVideoForOptions = null
            },
            onSaveToPlaylist = {
                selectedVideoForPlaylist = video.uuid
                selectedVideoForOptions = null
            },
            onShare = {
                ShareUtils.shareVideo(
                    context = context,
                    title = video.title,
                    uuid = video.uuid,
                    baseUrl = state.instanceUrl ?: AppConstants.BASE_URL,
                )
                selectedVideoForOptions = null
            },
        )
    }

    selectedVideoForPlaylist?.let { videoUuid ->
        addToPlaylistSheet?.invoke(videoUuid) {
            selectedVideoForPlaylist = null
        }
    }
}

@Composable
fun ChannelHeader(
    channel: CathodeChannel,
    isSubscribed: Boolean,
    isSubscribing: Boolean,
    onToggleSubscription: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isDescriptionExpanded by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        // Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.surfaceVariant,
                        )
                    )
                )
        ) {
            if (!channel.bannerUrl.isNullOrEmpty()) {
                val fullBannerUrl = remember(channel.bannerUrl) {
                    UrlUtils.formatMediaUrl(channel.bannerUrl)
                }
                AsyncImage(
                    model = fullBannerUrl,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
        }

        // Profile row with overlapping avatar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = (-36).dp)
            ) {
                // Avatar
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .border(3.dp, MaterialTheme.colorScheme.surface, CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!channel.avatarUrl.isNullOrEmpty()) {
                        val fullAvatarUrl = remember(channel.avatarUrl) {
                            UrlUtils.formatMediaUrl(channel.avatarUrl)
                        }
                        AsyncImage(
                            model = fullAvatarUrl,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.AccountCircle,
                            contentDescription = null,
                            modifier = Modifier.size(72.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))

                // Subscribe Button
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(bottom = 4.dp),
                    contentAlignment = Alignment.BottomEnd,
                ) {
                    if (isSubscribed) {
                        OutlinedButton(
                            onClick = onToggleSubscription,
                            enabled = !isSubscribing,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.testTag("channel_subscribe_button"),
                        ) {
                            if (isSubscribing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.channel_subscribed))
                            }
                        }
                    } else {
                        Button(
                            onClick = onToggleSubscription,
                            enabled = !isSubscribing,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.testTag("channel_subscribe_button"),
                        ) {
                            if (isSubscribing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                Text(stringResource(R.string.channel_subscribe))
                            }
                        }
                    }
                }
            }

            // Info below avatar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = (-24).dp)
            ) {
                Text(
                    text = channel.displayName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                val handleText = if (!channel.host.isNullOrEmpty()) {
                    "@${channel.name}@${channel.host}"
                } else {
                    "@${channel.name}"
                }

                Text(
                    text = handleText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )

                Spacer(Modifier.height(4.dp))

                Text(
                    text = pluralStringResource(
                        R.plurals.channel_subscribers,
                        channel.followersCount,
                        channel.followersCount,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (channel.description.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = channel.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (isDescriptionExpanded) Int.MAX_VALUE else 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .animateContentSize()
                            .clickable { isDescriptionExpanded = !isDescriptionExpanded },
                    )
                }
            }
        }
    }
}
