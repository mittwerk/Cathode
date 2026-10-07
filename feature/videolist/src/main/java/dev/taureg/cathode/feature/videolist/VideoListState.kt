/*
 * Copyright (c) 2025 mittwerk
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

package dev.taureg.cathode.feature.videolist

import androidx.compose.runtime.Immutable
import dev.taureg.cathode.core.designsystem.core.UiText

@Immutable
data class VideoListState(
    val isLoading: Boolean = false,
    val error: UiText? = null,
    val instanceUrl: String? = null,
    val isTorEnabled: Boolean = false,
)
