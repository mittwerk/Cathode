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

import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.designsystem.core.UiText

sealed class VideoDetailSideEffect {
    data class ShowError(
        val message: UiText,
    ) : VideoDetailSideEffect()

    data class ShowMessage(
        val message: UiText,
    ) : VideoDetailSideEffect()

    data class RequireAuth(
        val message: UiText = UiText.StringResource(R.string.comment_auth_required),
    ) : VideoDetailSideEffect()

    data object FinishedPlaying : VideoDetailSideEffect()
}
