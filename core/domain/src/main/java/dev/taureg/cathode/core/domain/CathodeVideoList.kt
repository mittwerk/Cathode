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

data class CathodeVideoList(
    val id: Int,
    val uuid: String,
    val title: String,
    val thumbnailUrl: String,
    val authorName: String,
    val authorAvatarUrl: String?,
    val durationText: String,
    val viewsCount: String,
    val publishedAt: String,
    val durationMs: Long = 0L,
    val channelHandle: String? = null,
)
