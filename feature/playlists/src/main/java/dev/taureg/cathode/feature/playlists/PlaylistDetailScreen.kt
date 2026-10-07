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

package dev.taureg.cathode.feature.playlists

import android.widget.Toast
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import dev.taureg.cathode.core.common.AppConstants
import dev.taureg.cathode.core.common.ShareUtils
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.designsystem.components.CathodeTopAppBar
import dev.taureg.cathode.core.designsystem.components.VideoItem
import dev.taureg.cathode.core.designsystem.components.VideoOptionsBottomSheet
import dev.taureg.cathode.core.domain.CathodeVideoList
import org.orbitmvi.orbit.compose.collectSideEffect

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailScreen(
    playlistId: Long,
    modifier: Modifier = Modifier,
    viewModel: PlaylistDetailViewModel = hiltViewModel(),
    onNavigateUp: () -> Unit,
    onNavigateToVideo: (String) -> Unit,
    onChannelClick: (String) -> Unit = {},
    addToPlaylistSheet: (@Composable (videoUuid: String, onDismiss: () -> Unit) -> Unit)? = null,
) {
    val context = LocalContext.current
    val state by viewModel.uiState

    viewModel.collectSideEffect { effect ->
        when (effect) {
            is PlaylistDetailSideEffect.ShowMessage -> {
                Toast.makeText(context, effect.message.asString(context), Toast.LENGTH_SHORT).show()
            }

            is PlaylistDetailSideEffect.NavigateToVideo -> {
                onNavigateToVideo(effect.videoUuid)
            }
        }
    }

    LaunchedEffect(playlistId) {
        viewModel.loadPlaylist(playlistId)
    }

    PlaylistDetailContent(
        state = state,
        playlistId = playlistId,
        modifier = modifier,
        onNavigateUp = onNavigateUp,
        onVideoClick = viewModel::onVideoClick,
        onFilterQueryChange = viewModel::setFilterQuery,
        onAddToWatchLater = viewModel::addToWatchLater,
        onRemoveVideo = viewModel::removeVideo,
        onChannelClick = onChannelClick,
        addToPlaylistSheet = addToPlaylistSheet,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailContent(
    state: PlaylistDetailState,
    playlistId: Long,
    modifier: Modifier = Modifier,
    onNavigateUp: () -> Unit,
    onVideoClick: (videoUuid: String, currentQueue: List<CathodeVideoList>) -> Unit,
    onFilterQueryChange: (String) -> Unit,
    onAddToWatchLater: (videoUuid: String) -> Unit,
    onRemoveVideo: (playlistId: Long, videoUuid: String) -> Unit,
    onChannelClick: (String) -> Unit = {},
    addToPlaylistSheet: (@Composable (videoUuid: String, onDismiss: () -> Unit) -> Unit)? = null,
) {
    val context = LocalContext.current
    var selectedVideoForOptions by remember { mutableStateOf<CathodeVideoList?>(null) }
    var videoToRemove by remember { mutableStateOf<CathodeVideoList?>(null) }
    var selectedVideoForPlaylist by remember { mutableStateOf<String?>(null) }

    Scaffold(
        modifier = modifier,
        topBar = {
            CathodeTopAppBar(
                title = state.playlist?.title ?: if (state.isLoading) {
                    stringResource(R.string.playlists_loading)
                } else {
                    stringResource(R.string.playlists_title)
                },
                onNavigateBack = onNavigateUp,
            )
        },
    ) { padding ->
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        } else {
            val videos = state.displayedVideos
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize(),
            ) {
                state.playlist?.let { playlist ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        playlist.description?.let { desc ->
                            if (desc.isNotBlank()) {
                                Text(
                                    text = desc,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 8.dp),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.playlists_video_count,
                                    playlist.videoCount
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            if (videos.isNotEmpty()) {
                                Button(
                                    onClick = {
                                        val firstVideo = videos.first()
                                        onVideoClick(firstVideo.uuid, videos)
                                    },
                                    contentPadding = PaddingValues(
                                        horizontal = 16.dp,
                                        vertical = 8.dp
                                    ),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(text = stringResource(R.string.playlists_play_all))
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = state.filterQuery,
                    onValueChange = onFilterQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    placeholder = { Text(stringResource(R.string.search_hint)) },
                    trailingIcon = {
                        if (state.filterQuery.isNotEmpty()) {
                            IconButton(onClick = { onFilterQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = stringResource(R.string.action_cancel),
                                )
                            }
                        }
                    },
                    singleLine = true,
                )
                if (videos.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (state.filterQuery.isNotBlank()) {
                                stringResource(R.string.playlists_no_matching_videos)
                            } else {
                                stringResource(R.string.playlists_no_videos)
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(
                            items = videos,
                            key = { it.uuid },
                            contentType = { "PlaylistVideoItem" },
                        ) { video ->
                            VideoItem(
                                video = video,
                                onClick = {
                                    onVideoClick(video.uuid, videos)
                                },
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
                }
            }
        }
    }

    selectedVideoForOptions?.let { video ->
        VideoOptionsBottomSheet(
            videoTitle = video.title,
            onDismissRequest = { selectedVideoForOptions = null },
            onSaveToWatchLater = {
                onAddToWatchLater(video.uuid)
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
            onRemoveFromPlaylist = {
                videoToRemove = video
                selectedVideoForOptions = null
            },
        )
    }

    selectedVideoForPlaylist?.let { videoUuid ->
        addToPlaylistSheet?.invoke(videoUuid) {
            selectedVideoForPlaylist = null
        }
    }

    videoToRemove?.let { video ->
        AlertDialog(
            onDismissRequest = { videoToRemove = null },
            title = { Text(stringResource(R.string.playlists_remove_video_title)) },
            text = { Text(stringResource(R.string.playlists_remove_video_message, video.title)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRemoveVideo(playlistId, video.uuid)
                        videoToRemove = null
                    },
                ) {
                    Text(
                        text = stringResource(R.string.action_remove),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { videoToRemove = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
