/*
 * Copyright (c) 2025 mittwerk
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

package dev.taureg.cathode.core.network.dto.videodetails

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class Channel(
    @SerialName("avatars")
    val avatars: List<Avatar>? = null,
    @SerialName("banners")
    val banners: List<JsonElement>? = null,
    @SerialName("createdAt")
    val createdAt: String? = null,
    @SerialName("description")
    val description: String? = null,
    @SerialName("displayName")
    val displayName: String? = null,
    @SerialName("followersCount")
    val followersCount: Int? = null,
    @SerialName("followingCount")
    val followingCount: Int? = null,
    @SerialName("host")
    val host: String? = null,
    @SerialName("id")
    val id: Int? = null,
    @SerialName("isLocal")
    val isLocal: Boolean? = null,
    @SerialName("name")
    val name: String? = null,
    @SerialName("ownerAccount")
    val ownerAccount: OwnerAccount? = null,
    @SerialName("support")
    val support: String? = null,
    @SerialName("updatedAt")
    val updatedAt: String? = null,
    @SerialName("url")
    val url: String? = null,
)
