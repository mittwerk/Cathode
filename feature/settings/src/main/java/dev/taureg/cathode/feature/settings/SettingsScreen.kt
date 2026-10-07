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

package dev.taureg.cathode.feature.settings

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.designsystem.components.CathodeTopAppBar
import dev.taureg.cathode.core.designsystem.components.SettingsItemRow
import dev.taureg.cathode.core.designsystem.components.SettingsRadioGroup
import dev.taureg.cathode.core.domain.ThemeMode
import dev.taureg.cathode.core.domain.TorState
import org.orbitmvi.orbit.compose.collectAsState
import org.orbitmvi.orbit.compose.collectSideEffect

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    onNavigateBack: () -> Unit,
    onNavigateToLogin: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(state.useTor, state.torState, state.torCheckFailed) {
        if (
            state.useTor &&
            state.torState == TorState.CONNECTED &&
            state.torIpInfo == null &&
            !state.isCheckingTor &&
            !state.torCheckFailed
        ) {
            viewModel.checkTorStatus()
        }
    }

    viewModel.collectSideEffect { sideEffect ->
        when (sideEffect) {
            is SettingsSideEffect.ShowSnackbar -> {
                snackbarHostState.showSnackbar(sideEffect.message.asString(context))
            }

            is SettingsSideEffect.ShowToast -> {
                Toast.makeText(
                    context,
                    sideEffect.message.asString(context),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    SettingsScreenContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onNavigateBack = onNavigateBack,
        onNavigateToLogin = onNavigateToLogin,
        onUseTorChanged = viewModel::setUseTor,
        onLanguageSelected = viewModel::setLanguage,
        onThemeSelected = viewModel::setTheme,
        onInstanceUrlChanged = viewModel::setInstanceUrl,
        onUserTokenChanged = viewModel::setUserToken,
        onCheckTorStatus = viewModel::checkTorStatus,
        onBackgroundPlaybackChanged = viewModel::setBackgroundPlayback,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreenContent(
    modifier: Modifier = Modifier,
    state: SettingsState,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    onNavigateToLogin: () -> Unit = {},
    onUseTorChanged: (Boolean) -> Unit,
    onLanguageSelected: (String) -> Unit,
    onThemeSelected: (ThemeMode) -> Unit,
    onInstanceUrlChanged: (String) -> Unit = {},
    onUserTokenChanged: (String?) -> Unit = {},
    onCheckTorStatus: () -> Unit = {},
    onBackgroundPlaybackChanged: (Boolean) -> Unit = {},
) {
    var showInstanceDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    Scaffold(
        modifier = modifier,
        topBar = {
            CathodeTopAppBar(
                title = stringResource(R.string.settings_title),
                onNavigateBack = onNavigateBack
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(scrollState)
                .padding(16.dp),
        ) {
            SettingsItemRow(
                title = stringResource(R.string.settings_use_tor_title),
                summary = stringResource(R.string.settings_use_tor_summary),
                trailingContent = {
                    Switch(
                        checked = state.useTor,
                        onCheckedChange = onUseTorChanged,
                        enabled = !state.isLoading,
                    )
                }
            )

            AnimatedVisibility(
                visible = state.useTor,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        // 1. Tor connection daemon status row
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            when (state.torState) {
                                TorState.CONNECTING -> {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = stringResource(R.string.tor_status_connecting),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                TorState.CONNECTED -> {
                                    Text(
                                        text = "🟢",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    Text(
                                        text = stringResource(R.string.tor_status_connected),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                TorState.ERROR -> {
                                    Text(
                                        text = "🔴",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    Text(
                                        text = stringResource(R.string.tor_status_failed),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }

                                TorState.DISABLED -> {
                                    Text(
                                        text = stringResource(R.string.tor_status_disabled),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        // 2. IP and Flag row with waiting status
                        if (state.torIpInfo != null) {
                            Text(
                                text = "IP: ${state.torIpInfo}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        } else if (
                            state.isCheckingTor ||
                            state.torState == TorState.CONNECTING ||
                            (state.torState == TorState.CONNECTED && !state.torCheckFailed)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = stringResource(R.string.tor_status_awaiting_ip),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else if (state.torState == TorState.CONNECTED) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.tor_ip_check_failed),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                TextButton(onClick = onCheckTorStatus) {
                                    Text(stringResource(R.string.tor_retry_check))
                                }
                            }
                        } else {
                            Text(
                                text = stringResource(R.string.tor_ip_check_failed),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            SettingsItemRow(
                title = stringResource(R.string.settings_instance_url_title),
                summary = state.instanceUrl.ifEmpty { stringResource(R.string.unknown) },
                onClick = { showInstanceDialog = true }
            )

            Spacer(modifier = Modifier.height(24.dp))

            SettingsItemRow(
                title = stringResource(R.string.settings_account_title),
                summary = if (state.userToken.isNullOrBlank()) {
                    stringResource(R.string.settings_account_not_logged_in)
                } else {
                    stringResource(R.string.settings_account_logged_in)
                },
                onClick = {
                    if (state.userToken.isNullOrBlank()) {
                        onNavigateToLogin()
                    } else {
                        showLogoutDialog = true
                    }
                }
            )

            Spacer(modifier = Modifier.height(24.dp))

            SettingsItemRow(
                title = stringResource(R.string.settings_background_playback_title),
                summary = stringResource(R.string.settings_background_playback_summary),
                trailingContent = {
                    Switch(
                        checked = state.isBackgroundPlaybackEnabled,
                        onCheckedChange = onBackgroundPlaybackChanged,
                        enabled = !state.isLoading,
                    )
                }
            )

            Spacer(modifier = Modifier.height(24.dp))

            SettingsItemRow(
                title = stringResource(R.string.settings_language_title),
                summary = stringResource(R.string.settings_language_summary),
            )
            SettingsRadioGroup(
                options = listOf(
                    AppConstants.DEFAULT_LANGUAGE to "English",
                    "ru" to "Русский"
                ),
                selectedOption = state.languageCode,
                onOptionSelected = onLanguageSelected
            )

            Spacer(modifier = Modifier.height(24.dp))

            SettingsItemRow(
                title = stringResource(R.string.settings_theme_title),
                summary = stringResource(R.string.settings_theme_summary),
            )
            SettingsRadioGroup(
                options = listOf(
                    ThemeMode.SYSTEM to stringResource(R.string.settings_theme_system),
                    ThemeMode.LIGHT to stringResource(R.string.settings_theme_light),
                    ThemeMode.DARK to stringResource(R.string.settings_theme_dark)
                ),
                selectedOption = state.theme,
                onOptionSelected = onThemeSelected
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showInstanceDialog) {
        var inputUrl by remember(showInstanceDialog) { mutableStateOf(state.instanceUrl) }
        AlertDialog(
            onDismissRequest = { showInstanceDialog = false },
            title = { Text(stringResource(R.string.settings_instance_url_title)) },
            text = {
                OutlinedTextField(
                    value = inputUrl,
                    onValueChange = { inputUrl = it },
                    label = { Text(stringResource(R.string.setup_instance_url_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = inputUrl.trim()
                        if (trimmed.isNotBlank()) {
                            onInstanceUrlChanged(trimmed)
                            showInstanceDialog = false
                        }
                    },
                    enabled = inputUrl.isNotBlank()
                ) {
                    Text(stringResource(R.string.action_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showInstanceDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text(stringResource(R.string.settings_account_title)) },
            text = { Text(stringResource(R.string.settings_account_logout_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUserTokenChanged(null)
                        showLogoutDialog = false
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(stringResource(R.string.settings_account_logout))
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}
