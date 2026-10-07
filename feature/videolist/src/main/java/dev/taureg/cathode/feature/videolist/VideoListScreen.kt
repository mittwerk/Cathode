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

package dev.taureg.cathode.feature.videolist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import dev.taureg.cathode.core.common.AppConstants
import dev.taureg.cathode.core.common.ShareUtils
import dev.taureg.cathode.core.common.toAppError
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.designsystem.components.CathodeEmptyState
import dev.taureg.cathode.core.designsystem.components.CathodeTopAppBar
import dev.taureg.cathode.core.designsystem.components.VideoItem
import dev.taureg.cathode.core.designsystem.components.VideoOptionsBottomSheet
import dev.taureg.cathode.core.designsystem.core.toUiText
import dev.taureg.cathode.core.domain.CathodeVideoList
import org.orbitmvi.orbit.compose.collectAsState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoListScreen(
    modifier: Modifier = Modifier,
    viewModel: VideoListViewModel = hiltViewModel(),
    onVideoClick: (String, List<CathodeVideoList>) -> Unit,
    onChannelClick: (String) -> Unit = {},
    addToPlaylistSheet: (@Composable (videoUuid: String, onDismiss: () -> Unit) -> Unit)? = null,
) {
    val state by viewModel.collectAsState()
    val context = LocalContext.current
    val videos = viewModel.pagedVideos.collectAsLazyPagingItems()
    var showPlaylistSheet by remember { mutableStateOf(false) }
    var selectedVideoUuid by remember { mutableStateOf<String?>(null) }
    var selectedVideoForOptions by remember { mutableStateOf<CathodeVideoList?>(null) }

    Scaffold(
        modifier = modifier,
        topBar = {
            CathodeTopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            ),
                        )
                        val instanceHost = remember(state.instanceUrl) {
                            state.instanceUrl?.let { url ->
                                runCatching { java.net.URI(url).host ?: url }.getOrDefault(url)
                                    .removePrefix("www.")
                            }
                        }
                        if (!instanceHost.isNullOrBlank()) {
                            Surface(
                                modifier = Modifier.weight(1f, fill = false),
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            ) {
                                Text(
                                    text = instanceHost,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                },
                centered = false,
                actions = {
                    Surface(
                        onClick = { viewModel.onSettingsClick() },
                        shape = RoundedCornerShape(12.dp),
                        color = if (state.isTorEnabled) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(
                                        color = if (state.isTorEnabled) Color(0xFF4CAF50) else MaterialTheme.colorScheme.outline,
                                        shape = CircleShape,
                                    )
                            )
                            Text(
                                text = if (state.isTorEnabled) stringResource(R.string.tor_protected) else stringResource(R.string.tor_direct),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.isTorEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            )
        },
    ) { padding ->
        val isRefreshing = videos.loadState.refresh is LoadState.Loading && videos.itemCount > 0

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { videos.refresh() },
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    count = videos.itemCount,
                    key = { index -> "${videos.peek(index)?.uuid ?: "item"}_$index" },
                    contentType = videos.itemContentType { "VideoItem" }
                ) { index ->
                    val video = videos[index]
                    if (video != null) {
                        VideoItem(
                            video = video,
                            onClick = { onVideoClick(video.uuid, videos.itemSnapshotList.items) },
                            onMoreOptionsClick = {
                                selectedVideoForOptions = video
                            },
                            onChannelClick = {
                                val handle = video.channelHandle ?: video.authorName
                                if (handle.isNotBlank()) onChannelClick(handle)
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
                                contentAlignment = Alignment.Center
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
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.error_loading_more),
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall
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
                CathodeEmptyState(
                    icon = Icons.Default.Refresh,
                    title = stringResource(R.string.error_network),
                    subtitle = refreshError.error.toAppError().toUiText().asString(context),
                    actionButtonText = stringResource(R.string.action_retry),
                    onActionClick = { videos.retry() },
                )
            } else if (videos.loadState.refresh is LoadState.NotLoading && videos.itemCount == 0) {
                CathodeEmptyState(
                    icon = Icons.Default.Home,
                    title = stringResource(R.string.videolist_empty_title),
                    subtitle = stringResource(R.string.videolist_empty_subtitle),
                    actionButtonText = stringResource(R.string.action_retry),
                    onActionClick = { videos.refresh() },
                )
            }
        }

        selectedVideoForOptions?.let { video ->
            VideoOptionsBottomSheet(
                videoTitle = video.title,
                onDismissRequest = { selectedVideoForOptions = null },
                onSaveToWatchLater = {
                    viewModel.saveToWatchLater(video.uuid)
                },
                onSaveToPlaylist = {
                    selectedVideoUuid = video.uuid
                    showPlaylistSheet = true
                },
                onShare = {
                    ShareUtils.shareVideo(
                        context = context,
                        title = video.title,
                        uuid = video.uuid,
                        baseUrl = state.instanceUrl
                            ?: AppConstants.BASE_URL,
                    )
                }
            )
        }

        if (showPlaylistSheet) {
            selectedVideoUuid?.let { uuid ->
                addToPlaylistSheet?.invoke(uuid) {
                    showPlaylistSheet = false
                    selectedVideoUuid = null
                }
            }
        }

    }
}
