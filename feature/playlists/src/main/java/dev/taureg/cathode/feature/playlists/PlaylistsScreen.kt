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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.WatchLater
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.designsystem.components.CathodeEmptyState
import dev.taureg.cathode.core.designsystem.components.CathodeGlassCard
import dev.taureg.cathode.core.designsystem.components.CathodeTopAppBar
import dev.taureg.cathode.core.domain.CathodePlaylist
import dev.taureg.cathode.core.domain.PlaylistId
import dev.taureg.cathode.feature.playlists.dialog.CreatePlaylistDialog
import org.orbitmvi.orbit.compose.collectSideEffect

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistsScreen(
    modifier: Modifier = Modifier,
    viewModel: PlaylistsViewModel = hiltViewModel(),
    onNavigateToPlaylist: (Long) -> Unit,
    onNavigateToHistory: () -> Unit = {},
    onNavigateToSubscriptions: () -> Unit = {},
    onNavigateUp: (() -> Unit)? = null,
) {
    val state by viewModel.uiState
    val context = LocalContext.current

    viewModel.collectSideEffect { effect ->
        when (effect) {
            is PlaylistsSideEffect.NavigateToPlaylist -> onNavigateToPlaylist(effect.playlistId)
            is PlaylistsSideEffect.ShowMessage -> {
                Toast.makeText(context, effect.message.asString(context), Toast.LENGTH_SHORT).show()
            }
        }
    }

    PlaylistsScreenContent(
        state = state,
        modifier = modifier,
        onPlaylistClick = viewModel::onPlaylistClick,
        onNavigateToHistory = onNavigateToHistory,
        onNavigateToSubscriptions = onNavigateToSubscriptions,
        onNavigateUp = onNavigateUp,
        onSortOrderSelected = viewModel::setSortOrder,
        onFilterQueryChanged = viewModel::setFilterQuery,
        onCreatePlaylist = viewModel::createPlaylist,
        onDeletePlaylist = viewModel::deletePlaylist,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistsScreenContent(
    state: PlaylistsState,
    modifier: Modifier = Modifier,
    onPlaylistClick: (Long) -> Unit,
    onNavigateToHistory: () -> Unit = {},
    onNavigateToSubscriptions: () -> Unit = {},
    onNavigateUp: (() -> Unit)? = null,
    onSortOrderSelected: (PlaylistSortOrder) -> Unit,
    onFilterQueryChanged: (String) -> Unit,
    onCreatePlaylist: (String, String?) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var playlistToDelete by remember { mutableStateOf<CathodePlaylist?>(null) }

    Scaffold(
        modifier = modifier,
        topBar = {
            CathodeTopAppBar(
                title = stringResource(R.string.playlists_title),
                onNavigateBack = onNavigateUp,
                actions = {
                    IconButton(onClick = onNavigateToHistory) {
                        Icon(
                            imageVector = Icons.Default.WatchLater,
                            contentDescription = stringResource(R.string.watch_history_title)
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showCreateDialog = true }) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = stringResource(R.string.playlists_create)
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
        } else {
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CathodeGlassCard(
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToHistory,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.WatchLater,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.watch_history_title),
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    CathodeGlassCard(
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToSubscriptions,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Subscriptions,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.subscriptions_title),
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                var expanded by remember { mutableStateOf(false) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val currentSortText = when (state.sortOrder) {
                        PlaylistSortOrder.TITLE_ASC -> stringResource(R.string.playlists_sort_title_asc)
                        PlaylistSortOrder.TITLE_DESC -> stringResource(R.string.playlists_sort_title_desc)
                        PlaylistSortOrder.VIDEO_COUNT_DESC -> stringResource(R.string.playlists_sort_videos_desc)
                        PlaylistSortOrder.VIDEO_COUNT_ASC -> stringResource(R.string.playlists_sort_videos_asc)
                    }
                    Text(
                        text = stringResource(R.string.playlists_sort_by, currentSortText),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Box {
                        IconButton(onClick = { expanded = true }) {
                            Icon(
                                Icons.AutoMirrored.Filled.Sort,
                                contentDescription = stringResource(R.string.playlists_sort)
                            )
                        }
                        DropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.playlists_sort_title_asc)) },
                                onClick = {
                                    onSortOrderSelected(PlaylistSortOrder.TITLE_ASC)
                                    expanded = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.playlists_sort_title_desc)) },
                                onClick = {
                                    onSortOrderSelected(PlaylistSortOrder.TITLE_DESC)
                                    expanded = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.playlists_sort_videos_desc)) },
                                onClick = {
                                    onSortOrderSelected(PlaylistSortOrder.VIDEO_COUNT_DESC)
                                    expanded = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.playlists_sort_videos_asc)) },
                                onClick = {
                                    onSortOrderSelected(PlaylistSortOrder.VIDEO_COUNT_ASC)
                                    expanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = state.filterQuery,
                    onValueChange = onFilterQueryChanged,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    placeholder = { Text(stringResource(R.string.playlists_search_hint)) },
                    trailingIcon = {
                        if (state.filterQuery.isNotEmpty()) {
                            IconButton(onClick = { onFilterQueryChanged("") }) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = stringResource(R.string.action_cancel),
                                )
                            }
                        }
                    },
                    singleLine = true
                )

                if (state.playlists.isEmpty()) {
                    CathodeEmptyState(
                        icon = Icons.AutoMirrored.Filled.Sort,
                        title = if (state.filterQuery.isNotBlank()) {
                            stringResource(R.string.playlists_no_matching_playlists)
                        } else {
                            stringResource(R.string.playlists_empty)
                        },
                        subtitle = if (state.filterQuery.isBlank()) {
                            stringResource(R.string.playlists_create_first_hint)
                        } else null,
                        actionButtonText = if (state.filterQuery.isBlank()) {
                            stringResource(R.string.playlists_create)
                        } else null,
                        onActionClick = if (state.filterQuery.isBlank()) {
                            { showCreateDialog = true }
                        } else null,
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 88.dp),
                    ) {
                        items(
                            items = state.playlists,
                            key = { it.id },
                            contentType = { "PlaylistItem" },
                        ) { playlist ->
                            PlaylistItem(
                                playlist = playlist,
                                onClick = { onPlaylistClick(playlist.id) },
                                onDeleteClick = if (!PlaylistId(playlist.id).isWatchLater) {
                                    { playlistToDelete = playlist }
                                } else null
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreatePlaylistDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { title, description ->
                onCreatePlaylist(title, description)
                showCreateDialog = false
            },
            showDescriptionField = true,
        )
    }

    playlistToDelete?.let { playlist ->
        AlertDialog(
            onDismissRequest = { playlistToDelete = null },
            title = { Text(stringResource(R.string.playlists_delete_title)) },
            text = { Text(stringResource(R.string.playlists_delete_message, playlist.title)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeletePlaylist(playlist.id)
                        playlistToDelete = null
                    }
                ) {
                    Text(
                        stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { playlistToDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
fun PlaylistItem(
    playlist: CathodePlaylist,
    onClick: () -> Unit,
    onDeleteClick: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (PlaylistId(playlist.id).isWatchLater) {
                Icon(
                    imageVector = Icons.Default.WatchLater,
                    contentDescription = stringResource(R.string.playlist_watch_later),
                    modifier = Modifier.padding(end = 16.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = playlist.title, style = MaterialTheme.typography.titleMedium)
                playlist.description?.let { description ->
                    if (description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(text = description, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.playlists_video_count, playlist.videoCount),
                    style = MaterialTheme.typography.labelMedium
                )
            }
            if (onDeleteClick != null) {
                IconButton(onClick = onDeleteClick) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = stringResource(R.string.playlists_delete_title),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
