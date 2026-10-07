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

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import dev.taureg.cathode.core.common.AppError
import dev.taureg.cathode.core.designsystem.R
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AppErrorExtTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `NetworkError maps to error_network string resource`() {
        val error = AppError.NetworkError("connection refused")
        val uiText = error.toUiText()
        uiText.asString(context) shouldBe context.getString(R.string.error_network)
    }

    @Test
    fun `TimeoutError maps to error_timeout string resource`() {
        val error = AppError.TimeoutError("request timed out")
        val uiText = error.toUiText()
        uiText.asString(context) shouldBe context.getString(R.string.error_timeout)
    }

    @Test
    fun `RateLimitError maps to error_rate_limit string resource`() {
        val error = AppError.RateLimitError(retryAfterSeconds = 60, message = "Too many requests")
        val uiText = error.toUiText()
        uiText.asString(context) shouldBe context.getString(R.string.error_rate_limit)
    }

    @Test
    fun `HttpError maps to error_server with statusCode argument`() {
        val error = AppError.HttpError(statusCode = 404, message = "Not Found")
        val uiText = error.toUiText()
        uiText.asString(context) shouldBe context.getString(R.string.error_server, 404)
    }

    @Test
    fun `DataStoreError maps to error_reading_preferences string resource`() {
        val error = AppError.DataStoreError("corrupt file")
        val uiText = error.toUiText()
        uiText.asString(context) shouldBe context.getString(R.string.error_reading_preferences)
    }

    @Test
    fun `Validation error maps to error_validation with message argument`() {
        val error = AppError.Validation("Invalid instance URL")
        val uiText = error.toUiText()
        uiText.asString(context) shouldBe context.getString(
            R.string.error_validation,
            "Invalid instance URL"
        )
    }

    @Test
    fun `UnknownError with message maps to DynamicString`() {
        val error = AppError.UnknownError("Custom failure")
        val uiText = error.toUiText()
        uiText.asString(context) shouldBe "Custom failure"
    }

    @Test
    fun `UnknownError with blank message maps to error_unknown string resource`() {
        val error = AppError.UnknownError("")
        val uiText = error.toUiText()
        uiText.asString(context) shouldBe context.getString(R.string.error_unknown)
    }

    @Test
    fun `SerializationError maps to error_parsing_json string resource`() {
        val error = AppError.SerializationError("Malformed JSON")
        val uiText = error.toUiText()
        uiText.asString(context) shouldBe context.getString(R.string.error_parsing_json)
    }

    @Test
    fun `TorError maps to error_connection_proxy string resource`() {
        val error = AppError.TorError("Proxy timeout")
        val uiText = error.toUiText()
        uiText.asString(context) shouldBe context.getString(R.string.error_connection_proxy)
    }

    @Test
    fun `DatabaseError maps to error_generic with message argument`() {
        val error = AppError.DatabaseError("Disk I/O failure")
        val uiText = error.toUiText()
        uiText.asString(context) shouldBe context.getString(
            R.string.error_generic,
            "Disk I/O failure"
        )
    }

    @Test
    fun `PlaybackError maps to error_failed_to_load_video string resource`() {
        val error = AppError.PlaybackError(errorCode = 1001, message = "Decoder failed")
        val uiText = error.toUiText()
        uiText.asString(context) shouldBe context.getString(R.string.error_failed_to_load_video)
    }

    @Test
    fun `AuthError maps to error_generic with message argument`() {
        val error = AppError.AuthError(isExpired = true, message = "Token expired")
        val uiText = error.toUiText()
        uiText.asString(context) shouldBe context.getString(R.string.error_generic, "Token expired")
    }

    @Test
    fun `NotFoundError maps to error_generic with message argument`() {
        val error = AppError.NotFoundError(message = "Video not found")
        val uiText = error.toUiText()
        uiText.asString(context) shouldBe context.getString(
            R.string.error_generic,
            "Video not found"
        )
    }
}
