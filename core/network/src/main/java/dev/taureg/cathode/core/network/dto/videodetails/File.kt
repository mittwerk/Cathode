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
data class File(
    @SerialName("fileDownloadUrl")
    val fileDownloadUrl: String? = null,
    @SerialName("fileUrl")
    val fileUrl: String? = null,
    @SerialName("fps")
    val fps: Int? = null,
    @SerialName("hasAudio")
    val hasAudio: Boolean? = null,
    @SerialName("hasVideo")
    val hasVideo: Boolean? = null,
    @SerialName("height")
    val height: Int? = null,
    @SerialName("id")
    val id: Int? = null,
    @SerialName("magnetUri")
    val magnetUri: String? = null,
    @SerialName("metadataUrl")
    val metadataUrl: String? = null,
    @SerialName("playlistUrl")
    val playlistUrl: String? = null,
    @SerialName("resolution")
    val resolution: Resolution? = null,
    @SerialName("size")
    val size: Long? = null,
    @SerialName("storage")
    val storage: JsonElement? = null,
    @SerialName("torrentDownloadUrl")
    val torrentDownloadUrl: String? = null,
    @SerialName("torrentUrl")
    val torrentUrl: String? = null,
    @SerialName("width")
    val width: Int? = null,
)
