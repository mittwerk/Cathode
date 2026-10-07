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
data class VideoDetails(
    @SerialName("account")
    val account: Account? = null,
    @SerialName("aspectRatio")
    val aspectRatio: Double? = null,
    @SerialName("blacklisted")
    val blacklisted: Boolean? = null,
    @SerialName("blacklistedReason")
    val blacklistedReason: JsonElement? = null,
    @SerialName("category")
    val category: Category? = null,
    @SerialName("channel")
    val channel: Channel? = null,
    @SerialName("comments")
    val comments: Long? = null,
    @SerialName("commentsPolicy")
    val commentsPolicy: CommentsPolicy? = null,
    @SerialName("createdAt")
    val createdAt: String? = null,
    @SerialName("description")
    val description: String? = null,
    @SerialName("dislikes")
    val dislikes: Long? = null,
    @SerialName("downloadEnabled")
    val downloadEnabled: Boolean? = null,
    @SerialName("duration")
    val duration: Int? = null,
    @SerialName("embedPath")
    val embedPath: String? = null,
    @SerialName("files")
    val files: List<File>? = null,
    @SerialName("id")
    val id: Int? = null,
    @SerialName("inputFileUpdatedAt")
    val inputFileUpdatedAt: JsonElement? = null,
    @SerialName("isLive")
    val isLive: Boolean? = null,
    @SerialName("isLocal")
    val isLocal: Boolean? = null,
    @SerialName("language")
    val language: Language? = null,
    @SerialName("licence")
    val licence: Licence? = null,
    @SerialName("likes")
    val likes: Long? = null,
    @SerialName("liveSchedules")
    val liveSchedules: List<JsonElement>? = null,
    @SerialName("name")
    val name: String? = null,
    @SerialName("nsfw")
    val nsfw: Boolean? = null,
    @SerialName("nsfwFlags")
    val nsfwFlags: Int? = null,
    @SerialName("nsfwSummary")
    val nsfwSummary: JsonElement? = null,
    @SerialName("originallyPublishedAt")
    val originallyPublishedAt: JsonElement? = null,
    @SerialName("pluginData")
    val pluginData: PluginData? = null,
    @SerialName("previewPath")
    val previewPath: String? = null,
    @SerialName("privacy")
    val privacy: Privacy? = null,
    @SerialName("publishedAt")
    val publishedAt: String? = null,
    @SerialName("shortUUID")
    val shortUUID: String? = null,
    @SerialName("state")
    val state: State? = null,
    @SerialName("streamingPlaylists")
    val streamingPlaylists: List<StreamingPlaylists>? = null,
    @SerialName("support")
    val support: String? = null,
    @SerialName("tags")
    val tags: List<String>? = null,
    @SerialName("thumbnailPath")
    val thumbnailPath: String? = null,
    @SerialName("trackerUrls")
    val trackerUrls: List<String>? = null,
    @SerialName("truncatedDescription")
    val truncatedDescription: String? = null,
    @SerialName("updatedAt")
    val updatedAt: String? = null,
    @SerialName("url")
    val url: String? = null,
    @SerialName("uuid")
    val uuid: String? = null,
    @SerialName("viewers")
    val viewers: Long? = null,
    @SerialName("views")
    val views: Long? = null,
    @SerialName("waitTranscoding")
    val waitTranscoding: Boolean? = null,
)
