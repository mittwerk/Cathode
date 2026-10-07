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

import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import kotlin.time.Duration.Companion.milliseconds

@RunWith(RobolectricTestRunner::class)
class AppErrorTest {

    @Test
    fun `toAppError maps IOException to AppError NetworkError`() {
        val ioException = IOException("Socket timed out")
        val error = ioException.toAppError()

        error.shouldBeInstanceOf<AppError.NetworkError>()
        error.message shouldBe "Socket timed out"
        error.cause shouldBe ioException
    }

    @Test
    fun `toAppError uses default message for IOException when message is null`() {
        val ioException = IOException()
        val error = ioException.toAppError()

        error.shouldBeInstanceOf<AppError.NetworkError>()
        error.message shouldBe "Network error"
        error.cause shouldBe ioException
    }

    @Test
    fun `toAppError rethrows CancellationException directly`() {
        val cancellation = CancellationException("Coroutines job cancelled")

        val thrown = assertThrows(CancellationException::class.java) {
            cancellation.toAppError()
        }

        thrown.message shouldBe "Coroutines job cancelled"
    }

    @Test
    fun `toAppError maps generic Throwable to AppError UnknownError`() {
        val runtimeException = IllegalStateException("Unexpected state")
        val error = runtimeException.toAppError()

        error.shouldBeInstanceOf<AppError.UnknownError>()
        error.message shouldBe "Unexpected state"
        error.cause shouldBe runtimeException
    }

    @Test
    fun `toAppError uses default message for generic Throwable when message is null`() {
        val exception = RuntimeException()
        val error = exception.toAppError()

        error.shouldBeInstanceOf<AppError.UnknownError>()
        error.message shouldBe "Unknown error"
    }

    @Test
    fun `toAppError maps SocketTimeoutException to TimeoutError with custom or default message`() {
        val exception = java.net.SocketTimeoutException("Read timed out")
        val error = exception.toAppError()

        error.shouldBeInstanceOf<AppError.TimeoutError>()
        error.message shouldBe "Read timed out"
        error.cause shouldBe exception

        val defaultException = java.net.SocketTimeoutException()
        val defaultError = defaultException.toAppError()
        defaultError.shouldBeInstanceOf<AppError.TimeoutError>()
        defaultError.message shouldBe "Connection timed out"
    }

    @Test
    fun `toAppError maps TimeoutCancellationException to TimeoutError`() =
        kotlinx.coroutines.test.runTest {
            val exception =
                io.kotest.assertions.throwables.shouldThrow<kotlinx.coroutines.TimeoutCancellationException> {
                    kotlinx.coroutines.withTimeout(1.milliseconds) {
                        kotlinx.coroutines.delay(100.milliseconds)
                    }
                }
            val error = exception.toAppError()

            error.shouldBeInstanceOf<AppError.TimeoutError>()
            error.cause shouldBe exception
        }

    @Test
    fun `toAppError maps UnknownHostException and ConnectException to NetworkError`() {
        val unknownHost = java.net.UnknownHostException("api.peertube.org")
        val error = unknownHost.toAppError()
        error.shouldBeInstanceOf<AppError.NetworkError>()
        error.message shouldBe "api.peertube.org"

        val connectException = java.net.ConnectException()
        val connectError = connectException.toAppError()
        connectError.shouldBeInstanceOf<AppError.NetworkError>()
        connectError.message shouldBe "No internet connection or host unreachable"
    }

    @Test
    fun `toAppError maps SerializationException to SerializationError`() {
        val serializationException =
            kotlinx.serialization.SerializationException("Invalid JSON token")
        val error = serializationException.toAppError()

        error.shouldBeInstanceOf<AppError.SerializationError>()
        error.message shouldBe "Invalid JSON token"
        error.cause shouldBe serializationException
    }

    @Test
    fun `toAppError maps SQLiteException to DatabaseError`() {
        val sqLiteException = android.database.sqlite.SQLiteException("Table not found")
        val error = sqLiteException.toAppError()

        error.shouldBeInstanceOf<AppError.DatabaseError>()
        error.message shouldBe "Table not found"
        error.cause shouldBe sqLiteException
    }

    @Test
    fun `toAppError is idempotent for existing AppError instances`() {
        val original = AppError.TorError("Tor proxy failed")
        val error = original.toAppError()

        error shouldBe original
    }

    @Test
    fun `AppError hierarchy preserves types and messages`() {
        val validation = AppError.Validation("Invalid input format")
        validation.message shouldBe "Invalid input format"
        validation.cause shouldBe null

        val dataStoreError = AppError.DataStoreError("Disk full", IOException("No space"))
        dataStoreError.message shouldBe "Disk full"
        dataStoreError.cause.shouldBeInstanceOf<IOException>()

        val httpError = AppError.HttpError(404, "Not Found")
        httpError.statusCode shouldBe 404
        httpError.message shouldBe "Not Found"
        httpError.cause shouldBe null

        val torError = AppError.TorError("Proxy unreachable")
        torError.message shouldBe "Proxy unreachable"

        val playbackError = AppError.PlaybackError(errorCode = 2001, message = "ExoPlayer error")
        playbackError.errorCode shouldBe 2001
        playbackError.message shouldBe "ExoPlayer error"

        val authError = AppError.AuthError(isExpired = true, message = "Session expired")
        authError.isExpired shouldBe true
        authError.message shouldBe "Session expired"

        val notFoundError =
            AppError.NotFoundError(entityId = "vid-123", message = "Video not found")
        notFoundError.entityId shouldBe "vid-123"
        notFoundError.message shouldBe "Video not found"

        val timeoutError = AppError.TimeoutError("Socket read timeout")
        timeoutError.message shouldBe "Socket read timeout"
        timeoutError.cause shouldBe null

        val rateLimitError =
            AppError.RateLimitError(retryAfterSeconds = 60L, message = "Too many requests")
        rateLimitError.retryAfterSeconds shouldBe 60L
        rateLimitError.message shouldBe "Too many requests"
    }

    @Test
    fun `fillInStackTrace returns same instance without walking stack`() {
        val error = AppError.UnknownError("Fast error")
        error.fillInStackTrace() shouldBe error
        error.stackTrace.size shouldBe 0
    }
}
