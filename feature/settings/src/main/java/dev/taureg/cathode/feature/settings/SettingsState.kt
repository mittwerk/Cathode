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

import androidx.compose.runtime.Immutable
import dev.taureg.cathode.core.common.AppConstants
import dev.taureg.cathode.core.designsystem.core.UiText
import dev.taureg.cathode.core.domain.ThemeMode
import dev.taureg.cathode.core.domain.TorState

@Immutable
data class SettingsState(
    val useTor: Boolean = false,
    val languageCode: String = AppConstants.DEFAULT_LANGUAGE,
    val isLoading: Boolean = true,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val torIpInfo: String? = null,
    val isCheckingTor: Boolean = false,
    val torCheckFailed: Boolean = false,
    val torState: TorState = TorState.DISABLED,
    val instanceUrl: String = "",
    val userToken: String? = null,
    val isBackgroundPlaybackEnabled: Boolean = false,
)

sealed interface SettingsSideEffect {
    data class ShowSnackbar(
        val message: UiText,
    ) : SettingsSideEffect

    data class ShowToast(
        val message: UiText,
    ) : SettingsSideEffect
}
