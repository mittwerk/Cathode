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
data class StreamingPlaylists(
    @SerialName("files")
    val files: List<File>? = null,
    @SerialName("id")
    val id: Int? = null,
    @SerialName("playlistUrl")
    val playlistUrl: String? = null,
    @SerialName("redundancies")
    val redundancies: List<JsonElement>? = null,
    @SerialName("segmentsSha256Url")
    val segmentsSha256Url: String? = null,
    @SerialName("type")
    val type: Int? = null,
)
