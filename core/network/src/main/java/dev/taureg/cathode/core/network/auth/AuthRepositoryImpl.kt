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

package dev.taureg.cathode.core.network.auth

import arrow.core.Either
import arrow.core.raise.catch
import arrow.core.raise.either
import arrow.core.raise.ensure
import dev.taureg.cathode.core.common.AppError
import dev.taureg.cathode.core.common.toAppError
import dev.taureg.cathode.core.domain.AuthRepository
import dev.taureg.cathode.core.domain.SettingsRepository
import dev.taureg.cathode.core.network.PeerTubeApi
import dev.taureg.cathode.core.network.dto.auth.OAuthErrorResponse
import dev.taureg.cathode.core.network.dto.auth.OAuthTokenResponse
import io.ktor.client.plugins.ResponseException
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val api: PeerTubeApi,
    private val settingsRepository: SettingsRepository,
    private val json: Json,
) : AuthRepository {

    override suspend fun login(
        username: String,
        password: String,
        otp: String?
    ): Either<AppError, Unit> = either {
        val trimmedUsername = username.trim()
        val trimmedOtp = otp?.trim()?.ifBlank { null }

        ensure(trimmedUsername.isNotBlank() && password.isNotBlank()) {
            AppError.Validation("Username and password cannot be empty")
        }

        val client = catch({
            api.getOAuthClient()
        }) { throwable ->
            raise(throwable.toAppError())
        }

        val response = try {
            api.requestToken(
                clientId = client.clientId,
                clientSecret = client.clientSecret,
                grantType = "password",
                responseType = "code",
                username = trimmedUsername,
                password = password,
                otp = trimmedOtp,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: ResponseException) {
            e.response
        } catch (throwable: Throwable) {
            raise(throwable.toAppError())
        }

        val responseText = try {
            response.bodyAsText()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            ""
        }

        if (!response.status.isSuccess()) {
            val errorDto = try {
                json.decodeFromString<OAuthErrorResponse>(responseText)
            } catch (_: Exception) {
                null
            }

            if (errorDto?.code == "missing_two_factor") {
                raise(
                    AppError.AuthError(
                        isTwoFactorRequired = true,
                        message = "Two-factor authentication code required"
                    )
                )
            }

            val errorMessage = if (errorDto != null) {
                when {
                    errorDto.code == "invalid_two_factor" -> "Invalid two-factor authentication code"
                    !errorDto.errorDescription.isNullOrBlank() -> errorDto.errorDescription
                    !errorDto.detail.isNullOrBlank() -> errorDto.detail
                    !errorDto.message.isNullOrBlank() -> errorDto.message
                    errorDto.error == "invalid_grant" -> "Invalid username or password"
                    errorDto.error == "invalid_request" -> "Invalid request"
                    !errorDto.error.isNullOrBlank() -> errorDto.error
                    responseText.isNotBlank() -> responseText
                    else -> "Authentication failed (${response.status.value})"
                }
            } else if (responseText.isNotBlank()) {
                responseText
            } else {
                "Authentication failed (${response.status.value})"
            }

            raise(AppError.AuthError(message = errorMessage))
        }

        val tokenResponse = catch({
            json.decodeFromString<OAuthTokenResponse>(responseText)
        }) { throwable ->
            raise(throwable.toAppError())
        }

        ensure(tokenResponse.accessToken.isNotBlank()) {
            AppError.AuthError(message = "Empty access token returned by server")
        }

        settingsRepository.setUserToken(tokenResponse.accessToken).bind()
        Timber.d("Successfully authenticated user")
    }

    override suspend fun logout(): Either<AppError, Unit> = either {
        settingsRepository.setUserToken(null).bind()
        Timber.d("User logged out, token cleared")
    }
}
