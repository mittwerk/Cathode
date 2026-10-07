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

data class CathodeChannel(
    val id: Int = 0,
    val name: String,
    val displayName: String,
    val description: String = "",
    val avatarUrl: String? = null,
    val bannerUrl: String? = null,
    val followersCount: Int = 0,
    val host: String? = null,
    val url: String? = null,
    val isSubscribed: Boolean = false,
) {
    val handle: String
        get() = if (!host.isNullOrBlank() && !name.contains("@")) "$name@$host" else name
}
