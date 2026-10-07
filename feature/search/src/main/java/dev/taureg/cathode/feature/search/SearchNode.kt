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

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.bumble.appyx.core.modality.BuildContext
import com.bumble.appyx.core.node.Node
import org.orbitmvi.orbit.compose.collectSideEffect

class SearchNode(
    buildContext: BuildContext,
    private val onVideoClick: (String) -> Unit,
    private val onNavigateUp: () -> Unit,
    private val onChannelClick: (String) -> Unit = {},
    private val addToPlaylistSheet: (@Composable (videoUuid: String, onDismiss: () -> Unit) -> Unit)? = null,
) : Node(buildContext) {
    @Composable
    override fun View(modifier: Modifier) {
        val viewModel: SearchViewModel = hiltViewModel()

        val context = LocalContext.current

        viewModel.collectSideEffect { sideEffect ->
            when (sideEffect) {
                is SearchSideEffect.NavigateToPlayer -> onVideoClick(sideEffect.videoUuid)
                SearchSideEffect.NavigateBack -> onNavigateUp()
                is SearchSideEffect.ShowMessage -> {
                    Toast
                        .makeText(
                            context,
                            sideEffect.message.asString(context),
                            Toast.LENGTH_SHORT
                        ).show()
                }
            }
        }

        SearchScreen(
            modifier = modifier,
            viewModel = viewModel,
            onChannelClick = onChannelClick,
            addToPlaylistSheet = addToPlaylistSheet,
        )
    }
}
