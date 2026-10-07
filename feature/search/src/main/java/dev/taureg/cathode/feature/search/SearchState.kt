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

import androidx.compose.runtime.Immutable
import dev.taureg.cathode.core.designsystem.core.UiText
import dev.taureg.cathode.core.domain.SearchFilter

@Immutable
data class SearchState(
    val query: String = "",
    val hasSearched: Boolean = false,
    val filter: SearchFilter = SearchFilter(),
    val showFilterSheet: Boolean = false,
    val instanceUrl: String? = null,
)

sealed class SearchSideEffect {
    data class NavigateToPlayer(
        val videoUuid: String,
    ) : SearchSideEffect()

    data object NavigateBack : SearchSideEffect()

    data class ShowMessage(
        val message: UiText,
    ) : SearchSideEffect()
}
