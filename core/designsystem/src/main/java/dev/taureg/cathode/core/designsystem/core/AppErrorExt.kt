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

package dev.taureg.cathode.core.designsystem.core

import dev.taureg.cathode.core.common.AppError
import dev.taureg.cathode.core.designsystem.R

fun AppError.toUiText(): UiText = when (this) {
    is AppError.NetworkError -> UiText.StringResource(R.string.error_network)
    is AppError.TimeoutError -> UiText.StringResource(R.string.error_timeout)
    is AppError.RateLimitError -> UiText.StringResource(R.string.error_rate_limit)
    is AppError.HttpError -> UiText.StringResource(R.string.error_server, statusCode)
    is AppError.SerializationError -> UiText.StringResource(R.string.error_parsing_json)
    is AppError.TorError -> UiText.StringResource(R.string.error_connection_proxy)
    is AppError.DatabaseError -> UiText.StringResource(R.string.error_generic, message)
    is AppError.DataStoreError -> UiText.StringResource(R.string.error_reading_preferences)
    is AppError.PlaybackError -> UiText.StringResource(R.string.error_failed_to_load_video)
    is AppError.AuthError -> {
        if (isTwoFactorRequired) {
            UiText.StringResource(R.string.login_two_factor_required)
        } else {
            UiText.StringResource(R.string.error_generic, message)
        }
    }

    is AppError.NotFoundError -> UiText.StringResource(R.string.error_generic, message)
    is AppError.Validation -> UiText.StringResource(R.string.error_validation, message)
    is AppError.UnknownError -> {
        if (message.isNotBlank()) {
            UiText.DynamicString(message)
        } else {
            UiText.StringResource(R.string.error_unknown)
        }
    }
}
