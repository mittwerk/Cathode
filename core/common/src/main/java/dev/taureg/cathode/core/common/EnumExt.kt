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

import kotlin.enums.enumEntries

/**
 * Safely converts a nullable [String] to the corresponding enum entry [T],
 * or returns `null` if the string is null, blank, or matches no constant.
 *
 * Uses Kotlin's [enumEntries] to avoid allocating a new array on each invocation.
 *
 * @param ignoreCase `true` to match case-insensitively; defaults to `true`.
 */
inline fun <reified T : Enum<T>> String?.toEnumOrNull(ignoreCase: Boolean = true): T? {
    if (this.isNullOrBlank()) return null
    return enumEntries<T>().firstOrNull { it.name.equals(this, ignoreCase = ignoreCase) }
}

/**
 * Converts a nullable [String] to the corresponding enum entry [T],
 * or returns [default] if the string is null, blank, or invalid.
 *
 * @param default The fallback value returned when conversion fails.
 * @param ignoreCase `true` to match case-insensitively; defaults to `true`.
 */
inline fun <reified T : Enum<T>> String?.toEnumOrDefault(
    default: T,
    ignoreCase: Boolean = true,
): T {
    return toEnumOrNull<T>(ignoreCase = ignoreCase) ?: default
}