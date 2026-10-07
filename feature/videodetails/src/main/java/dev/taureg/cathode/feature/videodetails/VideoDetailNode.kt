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

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.bumble.appyx.core.modality.BuildContext
import com.bumble.appyx.core.node.Node

class VideoDetailNode(
    buildContext: BuildContext,
    private val videoUuid: String,
    private val playlistId: Long? = null,
    private val onNavigateUp: () -> Unit,
    private val onChannelClick: (String) -> Unit = {},
    private val onNavigateToLogin: () -> Unit = {},
    private val onSearchClick: () -> Unit = {},
    private val addToPlaylistSheet: (@Composable (videoUuid: String, onDismiss: () -> Unit) -> Unit)? = null,
) : Node(buildContext) {
    @Composable
    override fun View(modifier: Modifier) {
        val viewModel: VideoDetailViewModel = hiltViewModel()

        VideoDetailScreen(
            modifier = modifier,
            uuid = videoUuid,
            playlistId = playlistId,
            onNavigateUp = onNavigateUp,
            onChannelClick = onChannelClick,
            onNavigateToLogin = onNavigateToLogin,
            onSearchClick = onSearchClick,
            viewModel = viewModel,
            addToPlaylistSheet = addToPlaylistSheet,
        )
    }
}
