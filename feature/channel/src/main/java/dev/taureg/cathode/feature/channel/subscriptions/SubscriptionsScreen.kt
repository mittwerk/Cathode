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

package dev.taureg.cathode.feature.channel.subscriptions

import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import coil3.compose.AsyncImage
import dev.taureg.cathode.core.common.AppConstants
import dev.taureg.cathode.core.common.ShareUtils
import dev.taureg.cathode.core.common.UrlUtils
import dev.taureg.cathode.core.common.toAppError
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.designsystem.components.CathodeEmptyState
import dev.taureg.cathode.core.designsystem.components.CathodeTopAppBar
import dev.taureg.cathode.core.designsystem.components.VideoItem
import dev.taureg.cathode.core.designsystem.components.VideoOptionsBottomSheet
import dev.taureg.cathode.core.designsystem.core.toUiText
import dev.taureg.cathode.core.domain.CathodeChannel
import dev.taureg.cathode.core.domain.CathodeVideoList
import org.orbitmvi.orbit.compose.collectAsState
import org.orbitmvi.orbit.compose.collectSideEffect

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionsScreen(
    modifier: Modifier = Modifier,
    viewModel: SubscriptionsViewModel = hiltViewModel(),
    onNavigateToVideo: (String) -> Unit,
    onNavigateToChannel: (String) -> Unit,
    onNavigateBack: (() -> Unit)? = null,
    addToPlaylistSheet: (@Composable (videoUuid: String, onDismiss: () -> Unit) -> Unit)? = null,
) {
    val state by viewModel.collectAsState()
    val context = LocalContext.current
    val videos = viewModel.pagedVideos.collectAsLazyPagingItems()

    var showPlaylistSheet by remember { mutableStateOf(false) }
    var selectedVideoUuid by remember { mutableStateOf<String?>(null) }
    var selectedVideoForOptions by remember { mutableStateOf<CathodeVideoList?>(null) }

    viewModel.collectSideEffect { effect ->
        when (effect) {
            is SubscriptionsSideEffect.NavigateToVideo -> onNavigateToVideo(effect.videoUuid)
            is SubscriptionsSideEffect.NavigateToChannel -> onNavigateToChannel(effect.channelHandle)
            is SubscriptionsSideEffect.NavigateBack -> onNavigateBack?.invoke()
            is SubscriptionsSideEffect.ShowMessage -> {
                Toast.makeText(context, effect.message.asString(context), Toast.LENGTH_SHORT).show()
            }
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            CathodeTopAppBar(
                title = stringResource(R.string.subscriptions_title),
                onNavigateBack = onNavigateBack,
                actions = {
                    if (state.isLoggedIn) {
                        IconButton(
                            onClick = { viewModel.syncSubscriptions() },
                            enabled = !state.isSyncing,
                        ) {
                            if (state.isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = stringResource(R.string.subscriptions_sync),
                                )
                            }
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (state.isLoading && state.subscriptions.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        } else if (state.subscriptions.isEmpty()) {
            CathodeEmptyState(
                icon = Icons.Default.Subscriptions,
                title = stringResource(R.string.subscriptions_empty_title),
                subtitle = stringResource(R.string.subscriptions_empty_desc),
                actionButtonText = if (onNavigateBack != null) stringResource(R.string.subscriptions_explore_videos) else null,
                onActionClick = onNavigateBack,
                modifier = Modifier.padding(padding),
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                Text(
                    text = pluralStringResource(
                        R.plurals.subscriptions_count,
                        state.subscriptions.size,
                        state.subscriptions.size,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )

                SubscribedChannelsRow(
                    subscriptions = state.subscriptions,
                    instanceUrl = state.instanceUrl,
                    onChannelClick = viewModel::onChannelClick,
                )

                HorizontalDivider()

                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(
                            count = videos.itemCount,
                            key = { index -> "${videos.peek(index)?.uuid ?: "item"}_$index" },
                            contentType = videos.itemContentType { "SubscriptionVideoItem" },
                        ) { index ->
                            val video = videos[index]
                            if (video != null) {
                                VideoItem(
                                    video = video,
                                    onClick = {
                                        viewModel.onVideoClick(
                                            video.uuid,
                                            videos.itemSnapshotList.items
                                        )
                                    },
                                    onMoreOptionsClick = {
                                        selectedVideoForOptions = video
                                    },
                                    onChannelClick = {
                                        val handle = (video.channelHandle ?: video.authorName).trim()
                                        if (handle.isNotBlank()) {
                                            viewModel.onChannelClick(handle)
                                        }
                                    },
                                )
                            }
                        }

                        when (videos.loadState.append) {
                            is LoadState.Loading -> {
                                item(key = "append_loading", contentType = "LoadingItem") {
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
                                item(key = "append_error", contentType = "ErrorItem") {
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
                                        TextButton(onClick = { videos.retry() }) {
                                            Text(stringResource(R.string.action_retry))
                                        }
                                    }
                                }
                            }

                            else -> Unit
                        }
                    }

                    if (videos.loadState.refresh is LoadState.Loading && videos.itemCount == 0) {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    }

                    val refreshError = videos.loadState.refresh as? LoadState.Error
                    if (refreshError != null && videos.itemCount == 0) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = refreshError.error.toAppError().toUiText().asString(context),
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = { videos.retry() }) {
                                Text(stringResource(R.string.action_retry))
                            }
                        }
                    } else if (videos.loadState.refresh is LoadState.NotLoading && videos.itemCount == 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.subscriptions_empty_feed),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }

    selectedVideoForOptions?.let { video ->
        VideoOptionsBottomSheet(
            videoTitle = video.title,
            onDismissRequest = { selectedVideoForOptions = null },
            onSaveToWatchLater = {
                viewModel.onSaveToWatchLater(video.uuid)
                selectedVideoForOptions = null
            },
            onSaveToPlaylist = {
                selectedVideoUuid = video.uuid
                showPlaylistSheet = true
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

    val targetVideoUuid = selectedVideoUuid
    if (showPlaylistSheet && targetVideoUuid != null && addToPlaylistSheet != null) {
        addToPlaylistSheet(targetVideoUuid) {
            showPlaylistSheet = false
            selectedVideoUuid = null
        }
    }
}

@Composable
fun SubscribedChannelsRow(
    subscriptions: List<CathodeChannel>,
    instanceUrl: String?,
    onChannelClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(
            items = subscriptions,
            key = { it.handle },
            contentType = { "ChannelAvatarItem" },
        ) { channel ->
            val resolvedAvatarUrl = UrlUtils.formatMediaUrl(channel.avatarUrl, instanceUrl)
            Column(
                modifier = Modifier
                    .width(68.dp)
                    .clickable { onChannelClick(channel.handle) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!resolvedAvatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = resolvedAvatarUrl,
                            contentDescription = channel.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.AccountCircle,
                            contentDescription = channel.displayName,
                            modifier = Modifier.size(36.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = channel.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
