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

package dev.taureg.cathode.core.domain

import arrow.core.Either
import arrow.core.Option
import dev.taureg.cathode.core.common.AppError
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val useTorFlow: Flow<Boolean>
    val instanceUrlFlow: Flow<Option<String>>
    val languageFlow: Flow<String>
    val themeFlow: Flow<ThemeMode>
    val userTokenFlow: Flow<Option<String>>
    val backgroundPlaybackFlow: Flow<Boolean>

    suspend fun setUseTor(enabled: Boolean): Either<AppError, Unit>
    suspend fun setInstanceUrl(url: String): Either<AppError, Unit>
    suspend fun validateAndSetInstanceUrl(url: String): Either<AppError, Unit>
    suspend fun setUserToken(token: String?): Either<AppError, Unit>
    suspend fun setLanguage(language: String): Either<AppError, Unit>
    suspend fun setTheme(theme: ThemeMode): Either<AppError, Unit>
    suspend fun setBackgroundPlayback(enabled: Boolean): Either<AppError, Unit>
    suspend fun checkTorConnection(): Either<AppError, String>
}