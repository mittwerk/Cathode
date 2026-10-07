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

package dev.taureg.cathode.feature.initialization

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.bumble.appyx.core.modality.BuildContext
import com.bumble.appyx.core.node.Node
import org.orbitmvi.orbit.compose.collectAsState
import org.orbitmvi.orbit.compose.collectSideEffect

class InitializationNode(
    buildContext: BuildContext,
    private val onSetupRequired: () -> Unit,
    private val onReady: () -> Unit,
    private val onOpenSettings: (() -> Unit)? = null,
) : Node(buildContext) {
    @Composable
    override fun View(modifier: Modifier) {
        val viewModel = hiltViewModel<InitializationViewModel>()
        val state by viewModel.collectAsState()

        viewModel.collectSideEffect { sideEffect ->
            when (sideEffect) {
                is InitializationSideEffect.NavigateToSetup -> onSetupRequired()
                is InitializationSideEffect.NavigateToReady -> onReady()
            }
        }

        LaunchedEffect(Unit) {
            viewModel.checkInitialization()
        }

        InitializationScreen(
            modifier = modifier,
            state = state,
            onRetry = { viewModel.retry() },
            onOpenSettings = onOpenSettings,
        )
    }
}
