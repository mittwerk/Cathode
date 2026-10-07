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

package dev.taureg.cathode.core.domain.testing

import arrow.core.Either
import dev.taureg.cathode.core.common.AppError
import dev.taureg.cathode.core.domain.AuthRepository
import dev.taureg.cathode.core.domain.SettingsRepository

class FakeAuthRepository(
    private val settingsRepository: SettingsRepository? = null,
) : AuthRepository {
    var shouldFail: Boolean = false
    var errorToReturn: AppError = AppError.NetworkError("Login failed")

    var lastUsername: String? = null
    var lastPassword: String? = null
    var lastOtp: String? = null

    override suspend fun login(
        username: String,
        password: String,
        otp: String?
    ): Either<AppError, Unit> {
        if (shouldFail) return Either.Left(errorToReturn)
        if (username.isBlank() || password.isBlank()) {
            return Either.Left(AppError.Validation("Username and password cannot be empty"))
        }
        lastUsername = username
        lastPassword = password
        lastOtp = otp
        settingsRepository?.setUserToken("fake-access-token-for-$username")
        return Either.Right(Unit)
    }

    override suspend fun logout(): Either<AppError, Unit> {
        if (shouldFail) return Either.Left(errorToReturn)
        settingsRepository?.setUserToken(null)
        return Either.Right(Unit)
    }
}
