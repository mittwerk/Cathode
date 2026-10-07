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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.taureg.cathode.core.designsystem.R

@Composable
fun InitializationScreen(
    modifier: Modifier = Modifier,
    state: InitializationState,
    onRetry: () -> Unit,
    onOpenSettings: (() -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth(),
        ) {
            AnimatedContent(
                targetState = state.hasError,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "InitIndicatorTransition",
            ) { hasError ->
                if (!hasError) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                }
            }

            val statusText = when (state.status) {
                InitializationState.Status.Checking -> null
                InitializationState.Status.Connecting -> stringResource(R.string.tor_status_connecting)
                InitializationState.Status.CheckingServer -> stringResource(R.string.init_checking_server)
                InitializationState.Status.TorFailed -> stringResource(R.string.tor_status_failed)
                InitializationState.Status.ServerFailed -> stringResource(R.string.init_server_unreachable)
            }

            AnimatedVisibility(
                visible = !statusText.isNullOrBlank(),
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                if (statusText != null) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Spacer(modifier = Modifier.height(20.dp))
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.Center,
                            color = if (state.hasError) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = state.hasError,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 24.dp),
                ) {
                    Button(
                        onClick = onRetry,
                        modifier = Modifier.fillMaxWidth(0.6f),
                    ) {
                        Text(text = stringResource(R.string.action_retry))
                    }

                    if (onOpenSettings != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.fillMaxWidth(0.6f),
                        ) {
                            Text(text = stringResource(R.string.settings_title))
                        }
                    }
                }
            }
        }
    }
}
