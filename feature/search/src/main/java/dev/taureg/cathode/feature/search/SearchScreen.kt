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

package dev.taureg.cathode.feature.search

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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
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
import dev.taureg.cathode.core.domain.SortOption
import org.orbitmvi.orbit.compose.collectAsState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel(),
    onChannelClick: (String) -> Unit = {},
    addToPlaylistSheet: (@Composable (videoUuid: String, onDismiss: () -> Unit) -> Unit)? = null,
) {
    val state by viewModel.collectAsState()
    val context = LocalContext.current
    val videos = viewModel.searchResults.collectAsLazyPagingItems()
    val keyboardController = LocalSoftwareKeyboardController.current

    var textFieldValue by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(state.query, TextRange(state.query.length)))
    }

    var showPlaylistSheet by remember { mutableStateOf(false) }
    var selectedVideoUuid by remember { mutableStateOf<String?>(null) }
    var selectedVideoForOptions by remember { mutableStateOf<CathodeVideoList?>(null) }

    Scaffold(
        modifier = modifier,
        topBar = {
            CathodeTopAppBar(
                title = {
                    TextField(
                        value = textFieldValue,
                        onValueChange = { newValue ->
                            textFieldValue = newValue
                            viewModel.onQueryChanged(newValue.text)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(stringResource(R.string.search_hint)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                viewModel.onSearch(textFieldValue.text)
                                keyboardController?.hide()
                            }
                        ),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            disabledContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (textFieldValue.text.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            textFieldValue = TextFieldValue("")
                                            viewModel.onQueryChanged("")
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Clear,
                                            contentDescription = stringResource(R.string.action_clear)
                                        )
                                    }
                                }
                                IconButton(onClick = { viewModel.toggleFilterSheet() }) {
                                    Icon(
                                        imageVector = Icons.Default.FilterList,
                                        contentDescription = stringResource(R.string.search_filters)
                                    )
                                }
                            }
                        }
                    )
                },
                onNavigateBack = viewModel::onBackClick
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (videos.itemCount > 0) {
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
                                    val handle = video.channelHandle ?: video.authorName
                                    if (handle.isNotBlank()) onChannelClick(handle)
                                },
                            )
                        }
                    }

                    when (videos.loadState.append) {
                        is LoadState.Loading -> {
                            item(key = "append_loading", contentType = "AppendLoading") {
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
                            item(key = "append_error", contentType = "AppendError") {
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
            } else if (state.hasSearched && videos.loadState.refresh !is LoadState.Loading && videos.loadState.refresh !is LoadState.Error) {
                CathodeEmptyState(
                    icon = Icons.Default.SearchOff,
                    title = stringResource(R.string.search_no_results),
                    subtitle = stringResource(R.string.search_hint),
                )
            } else if (!state.hasSearched) {
                CathodeEmptyState(
                    icon = Icons.Default.Search,
                    title = stringResource(R.string.search_enter_query),
                    subtitle = stringResource(R.string.search_hint),
                )
            }

            if (videos.loadState.refresh is LoadState.Loading && state.hasSearched && videos.itemCount == 0) {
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
            }
        }

        selectedVideoForOptions?.let { video ->
            VideoOptionsBottomSheet(
                videoTitle = video.title,
                onDismissRequest = { selectedVideoForOptions = null },
                onSaveToWatchLater = {
                    viewModel.saveToWatchLater(video.uuid)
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

    if (state.showFilterSheet) {
        val sheetState = rememberModalBottomSheetState()
        ModalBottomSheet(
            onDismissRequest = { viewModel.toggleFilterSheet() },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(
                    stringResource(R.string.search_sort_title),
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(8.dp))

                SortOption.entries.forEach { option ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = state.filter.sort == option,
                                onClick = { viewModel.onFilterChanged(state.filter.copy(sort = option)) },
                                role = Role.RadioButton
                            )
                    ) {
                        RadioButton(
                            selected = state.filter.sort == option,
                            onClick = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when (option) {
                                SortOption.RELEVANCE -> stringResource(R.string.search_sort_relevance)
                                SortOption.DATE_PUBLISHED -> stringResource(R.string.search_sort_date)
                                SortOption.VIEWS -> stringResource(R.string.search_sort_views)
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    stringResource(R.string.search_scope_title),
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = state.filter.isLocal,
                            onValueChange = { viewModel.onFilterChanged(state.filter.copy(isLocal = it)) },
                            role = Role.Switch
                        )
                ) {
                    Switch(
                        checked = state.filter.isLocal,
                        onCheckedChange = null
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (state.filter.isLocal) stringResource(R.string.search_scope_local) else stringResource(
                            R.string.search_scope_federated
                        )
                    )
                }
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}