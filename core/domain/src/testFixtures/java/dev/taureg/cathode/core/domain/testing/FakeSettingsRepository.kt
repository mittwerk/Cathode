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
import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import dev.taureg.cathode.core.common.AppError
import dev.taureg.cathode.core.domain.SettingsRepository
import dev.taureg.cathode.core.domain.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class FakeSettingsRepository : SettingsRepository {
    var shouldFail: Boolean = false
    var errorToReturn: AppError = AppError.NetworkError("Settings error")

    val useTorState = MutableStateFlow(false)
    val instanceUrlState = MutableStateFlow<Option<String>>(None)
    val languageState = MutableStateFlow("en")
    val themeState = MutableStateFlow(ThemeMode.SYSTEM)
    val userTokenState = MutableStateFlow<Option<String>>(None)
    val backgroundPlaybackState = MutableStateFlow(false)

    override val useTorFlow: Flow<Boolean> = useTorState.asStateFlow()
    override val instanceUrlFlow: Flow<Option<String>> = instanceUrlState.asStateFlow()
    override val languageFlow: Flow<String> = languageState.asStateFlow()
    override val themeFlow: Flow<ThemeMode> = themeState.asStateFlow()
    override val userTokenFlow: Flow<Option<String>> = userTokenState.asStateFlow()
    override val backgroundPlaybackFlow: Flow<Boolean> = backgroundPlaybackState.asStateFlow()

    override suspend fun setUseTor(enabled: Boolean): Either<AppError, Unit> {
        if (shouldFail) return Either.Left(errorToReturn)
        useTorState.value = enabled
        return Either.Right(Unit)
    }

    override suspend fun setInstanceUrl(url: String): Either<AppError, Unit> {
        if (shouldFail) return Either.Left(errorToReturn)
        instanceUrlState.value = if (url.isBlank()) None else Some(url)
        return Either.Right(Unit)
    }

    override suspend fun validateAndSetInstanceUrl(url: String): Either<AppError, Unit> {
        if (shouldFail) return Either.Left(errorToReturn)
        instanceUrlState.value = if (url.isBlank()) None else Some(url)
        return Either.Right(Unit)
    }

    override suspend fun setUserToken(token: String?): Either<AppError, Unit> {
        if (shouldFail) return Either.Left(errorToReturn)
        userTokenState.value = if (token.isNullOrBlank()) None else Some(token)
        return Either.Right(Unit)
    }

    override suspend fun setLanguage(language: String): Either<AppError, Unit> {
        if (shouldFail) return Either.Left(errorToReturn)
        languageState.value = language
        return Either.Right(Unit)
    }

    override suspend fun setTheme(theme: ThemeMode): Either<AppError, Unit> {
        if (shouldFail) return Either.Left(errorToReturn)
        themeState.value = theme
        return Either.Right(Unit)
    }

    override suspend fun setBackgroundPlayback(enabled: Boolean): Either<AppError, Unit> {
        if (shouldFail) return Either.Left(errorToReturn)
        backgroundPlaybackState.value = enabled
        return Either.Right(Unit)
    }

    override suspend fun checkTorConnection(): Either<AppError, String> {
        if (shouldFail) return Either.Left(errorToReturn)
        return Either.Right("127.0.0.1")
    }
}
