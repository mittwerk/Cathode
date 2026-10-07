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
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.WatchLater
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import coil3.compose.AsyncImage
import dev.taureg.cathode.core.common.UrlUtils
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.designsystem.components.CathodeEmptyState
import dev.taureg.cathode.core.designsystem.components.CathodeTopAppBar
import dev.taureg.cathode.core.domain.CathodeVideoDetails
import org.orbitmvi.orbit.compose.collectSideEffect

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WatchHistoryScreen(
    modifier: Modifier = Modifier,
    viewModel: WatchHistoryViewModel = hiltViewModel(),
    onNavigateToVideo: (String) -> Unit,
    onNavigateUp: () -> Unit,
    addToPlaylistSheet: (@Composable (videoUuid: String, onDismiss: () -> Unit) -> Unit)? = null,
) {
    val state by viewModel.uiState
    val context = LocalContext.current

    viewModel.collectSideEffect { sideEffect ->
        when (sideEffect) {
            is WatchHistorySideEffect.ShowToast -> {
                Toast.makeText(context, sideEffect.message.asString(context), Toast.LENGTH_SHORT)
                    .show()
            }

            is WatchHistorySideEffect.NavigateToVideo -> {
                onNavigateToVideo(sideEffect.uuid)
            }
        }
    }

    WatchHistoryScreenContent(
        state = state,
        modifier = modifier,
        onNavigateUp = onNavigateUp,
        onVideoClick = { video -> viewModel.playVideo(video) },
        onRemoveFromHistory = viewModel::removeFromHistory,
        onSearchQueryChange = viewModel::setSearchQuery,
        onSearchActiveChange = viewModel::setSearchActive,
        onShowClearDialog = viewModel::showClearDialog,
        onDismissClearDialog = viewModel::dismissClearDialog,
        onConfirmClearHistory = viewModel::clearHistory,
        addToPlaylistSheet = addToPlaylistSheet,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WatchHistoryScreenContent(
    state: WatchHistoryState,
    modifier: Modifier = Modifier,
    onNavigateUp: () -> Unit,
    onVideoClick: (CathodeVideoDetails) -> Unit,
    onRemoveFromHistory: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchActiveChange: (Boolean) -> Unit,
    onShowClearDialog: () -> Unit,
    onDismissClearDialog: () -> Unit,
    onConfirmClearHistory: () -> Unit,
    addToPlaylistSheet: (@Composable (videoUuid: String, onDismiss: () -> Unit) -> Unit)? = null,
) {
    var selectedVideoForPlaylist by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = state.isSearchActive) {
        onSearchActiveChange(false)
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            if (state.isSearchActive) {
                TopAppBar(
                    title = {
                        OutlinedTextField(
                            value = state.searchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = { Text(stringResource(R.string.watch_history_search_hint)) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("watch_history_search_input")
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = { onSearchActiveChange(false) }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.action_back)
                            )
                        }
                    },
                    actions = {
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = stringResource(R.string.action_clear)
                                )
                            }
                        }
                    }
                )
            } else {
                CathodeTopAppBar(
                    title = stringResource(R.string.watch_history_title),
                    onNavigateBack = onNavigateUp,
                    actions = {
                        IconButton(
                            onClick = { onSearchActiveChange(true) },
                            modifier = Modifier.testTag("watch_history_search_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = stringResource(R.string.search_hint)
                            )
                        }
                        IconButton(
                            onClick = onShowClearDialog,
                            enabled = state.videos.isNotEmpty() || state.rawVideos.isNotEmpty(),
                            modifier = Modifier.testTag("watch_history_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = stringResource(R.string.watch_history_clear_title)
                            )
                        }
                    }
                )
            }
        }
    ) { padding ->
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if (state.rawVideos.isEmpty()) {
            CathodeEmptyState(
                icon = Icons.Default.WatchLater,
                title = stringResource(R.string.watch_history_empty),
                modifier = Modifier
                    .padding(padding)
                    .testTag("watch_history_empty_text"),
            )
        } else if (state.videos.isEmpty()) {
            CathodeEmptyState(
                icon = Icons.Default.SearchOff,
                title = stringResource(R.string.watch_history_no_results, state.searchQuery),
                modifier = Modifier.padding(padding),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                items(
                    items = state.videos,
                    key = { it.uuid },
                    contentType = { "WatchHistoryItem" },
                ) { video ->
                    WatchHistoryItem(
                        video = video,
                        onClick = { onVideoClick(video) },
                        onRemove = { onRemoveFromHistory(video.uuid) },
                        onAddToPlaylist = { selectedVideoForPlaylist = video.uuid }
                    )
                }
            }
        }
    }

    if (state.showClearConfirmDialog) {
        AlertDialog(
            onDismissRequest = onDismissClearDialog,
            title = { Text(stringResource(R.string.watch_history_clear_title)) },
            text = { Text(stringResource(R.string.watch_history_clear_message)) },
            confirmButton = {
                TextButton(
                    onClick = onConfirmClearHistory,
                    modifier = Modifier.testTag("watch_history_clear_confirm_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_clear_all),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissClearDialog,
                    modifier = Modifier.testTag("watch_history_clear_dismiss_button")
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    selectedVideoForPlaylist?.let { videoUuid ->
        addToPlaylistSheet?.invoke(videoUuid) {
            selectedVideoForPlaylist = null
        }
    }
}

@Composable
fun WatchHistoryItem(
    video: CathodeVideoDetails,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    onAddToPlaylist: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("watch_history_item_${video.uuid}"),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(140.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(8.dp))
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

            val durationMs = remember(video.durationMs, video.durationText) {
                if (video.durationMs > 0L) video.durationMs else parseDurationToMs(video.durationText)
            }
            val progress = remember(video.playbackPosition, durationMs) {
                if (durationMs > 0L && video.playbackPosition > 0L) {
                    (video.playbackPosition.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
            }

            // Duration badge
            if (video.durationText.isNotEmpty()) {
                Surface(
                    color = Color.Black.copy(alpha = 0.8f),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(
                            start = 4.dp,
                            top = 4.dp,
                            end = 4.dp,
                            bottom = if (progress > 0f) 8.dp else 4.dp,
                        )
                ) {
                    Text(
                        text = video.durationText,
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
            }

            if (progress > 0f) {
                androidx.compose.material3.LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(4.dp)
                        .testTag("watch_history_progress_bar_${video.uuid}"),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = video.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = video.authorName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (video.viewsCount.isNotEmpty()) {
                Text(
                    text = video.viewsCount,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Box {
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier.testTag("watch_history_item_more_${video.uuid}")
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = stringResource(R.string.action_more_options)
                )
            }

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.watch_history_remove_item)) },
                    onClick = {
                        menuExpanded = false
                        onRemove()
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                    },
                    modifier = Modifier.testTag("watch_history_item_remove_${video.uuid}")
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.playlists_add_to_playlist)) },
                    onClick = {
                        menuExpanded = false
                        onAddToPlaylist()
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                            contentDescription = null
                        )
                    }
                )
            }
        }
    }
}

private fun parseDurationToMs(durationText: String): Long {
    val rawParts = durationText.split(":")
    val parts = rawParts.mapNotNull { it.trim().toLongOrNull() }
    if (parts.size != rawParts.size || parts.any { it < 0L }) return 0L
    return when (parts.size) {
        3 -> (parts[0] * 3600 + parts[1] * 60 + parts[2]) * 1000L
        2 -> (parts[0] * 60 + parts[1]) * 1000L
        1 -> parts[0] * 1000L
        else -> 0L
    }
}
