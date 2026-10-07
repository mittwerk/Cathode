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

package dev.taureg.cathode.feature.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import dev.taureg.cathode.core.common.AppConstants
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.domain.InstanceUrl
import org.orbitmvi.orbit.compose.collectAsState
import org.orbitmvi.orbit.compose.collectSideEffect

@Composable
fun SetupScreen(
    onSetupComplete: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SetupViewModel = hiltViewModel(),
) {
    val state by viewModel.collectAsState()

    viewModel.collectSideEffect { sideEffect ->
        when (sideEffect) {
            SetupSideEffect.SetupComplete -> onSetupComplete()
        }
    }

    SetupContent(
        state = state,
        onUrlChanged = viewModel::onUrlChanged,
        onSaveClicked = viewModel::onSaveClicked,
        onUseTorChanged = viewModel::onUseTorChanged,
        modifier = modifier,
    )
}

@Composable
fun SetupContent(
    state: SetupState,
    onUrlChanged: (String) -> Unit,
    onSaveClicked: () -> Unit,
    modifier: Modifier = Modifier,
    onUseTorChanged: (Boolean) -> Unit = {},
) {
    Scaffold(modifier = modifier) { paddingValues ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.setup_welcome_title),
                style = MaterialTheme.typography.headlineMedium,
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.setup_welcome_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(32.dp))

            val instanceUrl = InstanceUrl(state.instanceUrl)
            val isDarknet = instanceUrl.isDarknet
            val placeholderUrl =
                if (instanceUrl.isOnion) {
                    "example.onion"
                } else if (instanceUrl.isI2p) {
                    "example.i2p"
                } else {
                    "video.infosec.exchange"
                }

            val hasProtocol = state.instanceUrl.trim()
                .startsWith("http://", ignoreCase = true) || state.instanceUrl.trim()
                .startsWith("https://", ignoreCase = true)

            OutlinedTextField(
                value = state.instanceUrl,
                onValueChange = onUrlChanged,
                enabled = !state.isLoading,
                label = { Text(stringResource(R.string.setup_instance_url_label)) },
                prefix = if (hasProtocol) null else {
                    { Text(if (isDarknet) AppConstants.HTTP_PREFIX else AppConstants.HTTPS_PREFIX) }
                },
                placeholder = { Text(placeholderUrl) },
                isError = state.isError,
                supportingText =
                    if (state.isError) {
                        { Text(stringResource(R.string.setup_instance_url_error)) }
                    } else {
                        null
                    },
                keyboardOptions =
                    KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Done,
                    ),
                keyboardActions =
                    KeyboardActions(
                        onDone = {
                            if (state.instanceUrl.isNotBlank() && !state.isLoading) {
                                onSaveClicked()
                            }
                        }
                    ),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_use_tor_title),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = stringResource(R.string.settings_use_tor_summary),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = state.useTor,
                    onCheckedChange = onUseTorChanged,
                    enabled = !state.isLoading,
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = onSaveClicked,
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isLoading && state.instanceUrl.isNotBlank(),
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Text(stringResource(R.string.setup_save_button))
                }
            }
        }
    }
}
