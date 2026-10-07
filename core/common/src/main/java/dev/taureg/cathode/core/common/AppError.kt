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

package dev.taureg.cathode.core.common

import android.database.sqlite.SQLiteException
import io.ktor.client.call.NoTransformationFoundException
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.ResponseException
import io.ktor.serialization.JsonConvertException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.serialization.SerializationException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

sealed class AppError(
    override val message: String,
    override val cause: Throwable? = null,
) : Exception(message, cause) {
    override fun fillInStackTrace(): Throwable = this

    data class NetworkError(
        override val message: String,
        override val cause: Throwable? = null,
    ) : AppError(message, cause)

    data class TimeoutError(
        override val message: String = "Request timed out",
        override val cause: Throwable? = null,
    ) : AppError(message, cause)

    data class RateLimitError(
        val retryAfterSeconds: Long? = null,
        override val message: String = "Too many requests",
        override val cause: Throwable? = null,
    ) : AppError(message, cause)

    data class HttpError(
        val statusCode: Int,
        override val message: String,
        override val cause: Throwable? = null,
    ) : AppError(message, cause)

    data class SerializationError(
        override val message: String,
        override val cause: Throwable? = null,
    ) : AppError(message, cause)

    data class TorError(
        override val message: String,
        override val cause: Throwable? = null,
    ) : AppError(message, cause)

    data class DatabaseError(
        override val message: String,
        override val cause: Throwable? = null,
    ) : AppError(message, cause)

    data class DataStoreError(
        override val message: String,
        override val cause: Throwable? = null,
    ) : AppError(message, cause)

    data class PlaybackError(
        val errorCode: Int? = null,
        override val message: String,
        override val cause: Throwable? = null,
    ) : AppError(message, cause)

    data class AuthError(
        val isExpired: Boolean = false,
        val isTwoFactorRequired: Boolean = false,
        override val message: String = "Authentication failed",
        override val cause: Throwable? = null,
    ) : AppError(message, cause)

    data class NotFoundError(
        val entityId: String? = null,
        override val message: String = "Resource not found",
    ) : AppError(message)

    data class Validation(
        override val message: String,
    ) : AppError(message)

    data class UnknownError(
        override val message: String,
        override val cause: Throwable? = null,
    ) : AppError(message, cause)
}

fun Throwable.toAppError(): AppError = when (this) {
    is TimeoutCancellationException -> AppError.TimeoutError(
        message = message ?: "Operation timed out",
        cause = this,
    )

    is CancellationException -> throw this

    is AppError -> this

    is ResponseException -> {
        val code = response.status.value
        val errorMsg = message ?: "HTTP Error $code"
        when (code) {
            401, 403 -> AppError.AuthError(
                isExpired = code == 401,
                message = errorMsg,
                cause = this,
            )

            404 -> AppError.NotFoundError(
                message = errorMsg,
            )

            429 -> AppError.RateLimitError(
                retryAfterSeconds = response.headers["Retry-After"]?.toLongOrNull(),
                message = errorMsg,
                cause = this,
            )

            else -> AppError.HttpError(
                statusCode = code,
                message = errorMsg,
                cause = this,
            )
        }
    }

    is SerializationException,
    is JsonConvertException,
    is NoTransformationFoundException -> AppError.SerializationError(
        message = message ?: "Malformed response format",
        cause = this,
    )

    is SocketTimeoutException,
    is HttpRequestTimeoutException,
    is ConnectTimeoutException -> AppError.TimeoutError(
        message = message ?: "Connection timed out",
        cause = this,
    )

    is UnknownHostException, is ConnectException -> AppError.NetworkError(
        message = message ?: "No internet connection or host unreachable",
        cause = this,
    )

    is IOException -> AppError.NetworkError(
        message = message ?: "Network error",
        cause = this,
    )

    is SQLiteException -> AppError.DatabaseError(
        message = message ?: "Database operation failure",
        cause = this,
    )

    else -> AppError.UnknownError(
        message = message ?: "Unknown error",
        cause = this,
    )
}
