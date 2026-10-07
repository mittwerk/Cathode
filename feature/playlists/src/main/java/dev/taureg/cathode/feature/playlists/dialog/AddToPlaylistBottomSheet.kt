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

package dev.taureg.cathode.feature.playlists.dialog

import android.content.res.Configuration
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.designsystem.theme.CathodeTheme
import dev.taureg.cathode.core.domain.CathodePlaylist
import dev.taureg.cathode.core.domain.CathodeVideoList
import org.orbitmvi.orbit.compose.collectAsState
import org.orbitmvi.orbit.compose.collectSideEffect

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistBottomSheet(
    videoUuid: String,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AddToPlaylistViewModel = hiltViewModel()
) {
    val state by viewModel.collectAsState()
    val context = LocalContext.current

    viewModel.collectSideEffect { sideEffect ->
        when (sideEffect) {
            is AddToPlaylistSideEffect.ShowMessage -> {
                Toast.makeText(
                    context,
                    sideEffect.message.asString(context),
                    Toast.LENGTH_SHORT
                ).show()
            }

            is AddToPlaylistSideEffect.Dismiss -> {
                onDismissRequest()
            }
        }
    }

    LaunchedEffect(videoUuid) {
        viewModel.setVideoUuid(videoUuid)
    }

    AddToPlaylistContent(
        state = state,
        modifier = modifier,
        onDismissRequest = onDismissRequest,
        onToggleVideoInPlaylist = viewModel::toggleVideoInPlaylist,
        onCreatePlaylist = viewModel::createPlaylist,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistContent(
    state: AddToPlaylistState,
    onDismissRequest: () -> Unit,
    onToggleVideoInPlaylist: (playlistId: Long, isAdding: Boolean) -> Unit,
    onCreatePlaylist: (title: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCreateDialog by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = stringResource(R.string.playlists_add_to_playlist),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            if (state.isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    items(
                        items = state.playlists,
                        key = { it.id },
                        contentType = { "PlaylistListItem" }
                    ) { playlist ->
                        val isChecked = state.videoInPlaylistMap[playlist.id] == true
                        PlaylistListItem(
                            playlist = playlist,
                            isChecked = isChecked,
                            onToggle = { isAdding ->
                                onToggleVideoInPlaylist(playlist.id, isAdding)
                            }
                        )
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showCreateDialog = true }
                    .padding(vertical = 12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = stringResource(R.string.playlists_create),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(16.dp))
                Text(
                    text = stringResource(R.string.playlists_create),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
    }

    if (showCreateDialog) {
        CreatePlaylistDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { title ->
                onCreatePlaylist(title)
                showCreateDialog = false
            }
        )
    }
}

@Composable
fun PlaylistListItem(
    playlist: CathodePlaylist,
    isChecked: Boolean,
    onToggle: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                onToggle(!isChecked)
            }
            .padding(vertical = 8.dp)
    ) {
        Checkbox(
            checked = isChecked,
            onCheckedChange = { checked ->
                onToggle(checked)
            }
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(text = playlist.title)
    }
}


private fun createMockPlaylist(
    id: Long,
    title: String,
    description: String? = null,
    isLocalOnly: Boolean = false,
    videoCount: Int = 0,
    videos: List<CathodeVideoList> = emptyList(),
): CathodePlaylist {
    return CathodePlaylist(
        id = id,
        title = title,
        description = description,
        isLocalOnly = isLocalOnly,
        videoCount = videoCount,
        videos = videos,
    )
}

@Composable
private fun AddToPlaylistSheetPreviewContainer(
    state: AddToPlaylistState,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = stringResource(R.string.playlists_add_to_playlist),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            if (state.isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(vertical = 24.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    items(
                        items = state.playlists,
                        key = { it.id },
                        contentType = { "PlaylistListItem" }
                    ) { playlist ->
                        val isChecked = state.videoInPlaylistMap[playlist.id] == true
                        PlaylistListItem(
                            playlist = playlist,
                            isChecked = isChecked,
                            onToggle = {}
                        )
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { }
                    .padding(vertical = 12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = stringResource(R.string.playlists_create),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(16.dp))
                Text(
                    text = stringResource(R.string.playlists_create),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
    }
}

@Preview(name = "Add to Playlist - Content (Light)", showBackground = true)
@Preview(
    name = "Add to Playlist - Content (Dark)",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    showBackground = true
)
@Composable
private fun AddToPlaylistContentPreview() {
    CathodeTheme {
        val samplePlaylists = listOf(
            createMockPlaylist(1L, "Watch Later"),
            createMockPlaylist(2L, "Compose Tutorials & Architecture"),
            createMockPlaylist(3L, "Music & Ambient"),
            createMockPlaylist(4L, "Podcasts"),
        )
        val sampleMap = mapOf(
            1L to true,
            2L to false,
            3L to true,
            4L to false,
        )

        AddToPlaylistSheetPreviewContainer(
            state = AddToPlaylistState(
                isLoading = false,
                playlists = samplePlaylists,
                videoInPlaylistMap = sampleMap,
            )
        )
    }
}

@Preview(name = "Add to Playlist - Loading", showBackground = true)
@Composable
private fun AddToPlaylistLoadingPreview() {
    CathodeTheme {
        AddToPlaylistSheetPreviewContainer(
            state = AddToPlaylistState(
                isLoading = true,
                playlists = emptyList(),
                videoInPlaylistMap = emptyMap(),
            )
        )
    }
}

@Preview(name = "Playlist Item - Checked / Unchecked", showBackground = true)
@Composable
private fun PlaylistListItemPreview() {
    CathodeTheme {
        Surface {
            Column(modifier = Modifier.padding(16.dp)) {
                PlaylistListItem(
                    playlist = createMockPlaylist(1L, "Selected Playlist"),
                    isChecked = true,
                    onToggle = {},
                )
                PlaylistListItem(
                    playlist = createMockPlaylist(2L, "Unselected Playlist"),
                    isChecked = false,
                    onToggle = {},
                )
            }
        }
    }
}