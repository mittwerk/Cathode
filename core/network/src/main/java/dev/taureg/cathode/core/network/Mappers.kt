/*
 * Copyright (c) 2025-2026 mittwerk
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

package dev.taureg.cathode.core.network

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensureNotNull
import dev.taureg.cathode.core.common.AppError
import dev.taureg.cathode.core.common.TimeUtils
import dev.taureg.cathode.core.common.UrlUtils
import dev.taureg.cathode.core.database.PlaylistWithCount
import dev.taureg.cathode.core.database.PlaylistWithVideos
import dev.taureg.cathode.core.database.SubscriptionEntity
import dev.taureg.cathode.core.database.VideoEntity
import dev.taureg.cathode.core.domain.CathodeChannel
import dev.taureg.cathode.core.domain.CathodePlaylist
import dev.taureg.cathode.core.domain.CathodeVideoDetails
import dev.taureg.cathode.core.domain.CathodeVideoList
import dev.taureg.cathode.core.network.dto.channel.ChannelDetailsDto
import dev.taureg.cathode.core.network.dto.videodetails.VideoDetails
import dev.taureg.cathode.core.network.dto.videolist.Data

fun formatDuration(totalSeconds: Int): String =
    TimeUtils.formatDurationSeconds(totalSeconds)

fun formatMediaUrl(path: String?): String? =
    UrlUtils.formatMediaUrl(path)

private fun sanitizeStreamUrl(rawUrl: String?): String? {
    val trimmed = rawUrl?.trim()?.takeIf { it.isNotBlank() } ?: return null
    val lower = trimmed.lowercase()
    return when {
        lower.startsWith("https://") || lower.startsWith("http://") || trimmed.startsWith("/") -> trimmed
        else -> null
    }
}

private fun sanitizeAndFirstValidStreamUrl(vararg candidates: String?): String? =
    candidates.firstNotNullOfOrNull { sanitizeStreamUrl(it) }

fun VideoEntity.toDomain(): CathodeVideoList {
    return CathodeVideoList(
        id = this.uuid.hashCode(),
        uuid = this.uuid,
        title = this.name,
        thumbnailUrl = formatMediaUrl(this.thumbnailPath) ?: "",
        authorName = this.channelDisplayName,
        authorAvatarUrl = formatMediaUrl(this.channelAvatarUrl),
        durationText = formatDuration(this.duration),
        viewsCount = "${this.views}",
        publishedAt = this.publishedAt,
        durationMs = this.duration * 1000L,
        channelHandle = this.channelHandle,
    )
}

fun VideoDetails.toDomain(): CathodeVideoDetails {
    val durationInt = this.duration ?: 0
    val firstPlaylist = this.streamingPlaylists?.firstOrNull()
    val rawStreamUrl = sanitizeAndFirstValidStreamUrl(
        firstPlaylist?.playlistUrl,
        firstPlaylist?.files?.firstOrNull()?.fileUrl,
        firstPlaylist?.files?.firstOrNull()?.fileDownloadUrl,
        this.files?.firstOrNull()?.fileUrl,
        this.files?.firstOrNull()?.fileDownloadUrl,
    )

    val avatarPath = this.channel?.avatars?.firstOrNull()?.let { it.path ?: it.fileUrl }
        ?: this.account?.avatars?.firstOrNull()?.let { it.path ?: it.fileUrl }

    return CathodeVideoDetails(
        id = this.id ?: this.uuid?.hashCode() ?: 0,
        uuid = this.uuid ?: "",
        title = this.name ?: "",
        description = this.description ?: "",
        durationText = formatDuration(durationInt),
        viewsCount = "${this.views ?: 0}",
        publishedAt = this.publishedAt ?: "",
        authorName = this.channel?.displayName ?: this.account?.displayName ?: "",
        authorAvatarUrl = formatMediaUrl(avatarPath),
        thumbnailUrl = formatMediaUrl(this.thumbnailPath) ?: "",
        streamUrl = rawStreamUrl,
        durationMs = durationInt * 1000L,
        likes = this.likes ?: 0L,
        dislikes = this.dislikes ?: 0L,
        channelHandle = buildChannelHandle(
            name = this.channel?.name ?: this.account?.name,
            host = this.channel?.host ?: this.account?.host,
            isLocal = this.channel?.isLocal ?: false,
        ),
    )
}

fun buildChannelHandle(
    name: String?,
    host: String?,
    isLocal: Boolean? = null,
): String? {
    if (name.isNullOrBlank()) return null
    if (name.contains("@")) return name
    if (isLocal == true) return name
    if (!host.isNullOrBlank()) return "$name@$host"
    return name
}

fun Data.toDomain(): Either<AppError, CathodeVideoList> = either {
    val nonNullId = ensureNotNull(
        this@toDomain.id ?: this@toDomain.uuid.hashCode()
    ) { AppError.Validation("ID is missing") }
    val nonNullUuid = ensureNotNull(this@toDomain.uuid) { AppError.Validation("UUID is missing") }
    val nonNullName = ensureNotNull(this@toDomain.name) { AppError.Validation("Name is missing") }

    val avatarPath = this@toDomain.channel?.avatars?.firstOrNull()?.let { it.path ?: it.fileUrl }
        ?: this@toDomain.account?.avatars?.firstOrNull()?.let { it.path ?: it.fileUrl }

    CathodeVideoList(
        id = nonNullId,
        uuid = nonNullUuid,
        title = nonNullName,
        thumbnailUrl = formatMediaUrl(this@toDomain.thumbnailPath) ?: "",
        authorName = this@toDomain.channel?.displayName ?: this@toDomain.account?.displayName
        ?: "Unknown",
        authorAvatarUrl = formatMediaUrl(avatarPath),
        durationText = formatDuration(this@toDomain.duration ?: 0),
        viewsCount = "${this@toDomain.views ?: 0}",
        publishedAt = this@toDomain.publishedAt ?: "",
        durationMs = (this@toDomain.duration ?: 0) * 1000L,
        channelHandle = buildChannelHandle(
            name = this@toDomain.channel?.name ?: this@toDomain.account?.name,
            host = this@toDomain.channel?.host ?: this@toDomain.account?.host,
            isLocal = this@toDomain.channel?.isLocal ?: this@toDomain.isLocal ?: false,
        ),
    )
}

fun Data.toDomainOrNull(): CathodeVideoList? {
    val nonNullName = this.name ?: return null
    val nonNullUuid = this.uuid
    val nonNullId = this.id ?: nonNullUuid.hashCode()

    val avatarPath = this.channel?.avatars?.firstOrNull()?.let { it.path ?: it.fileUrl }
        ?: this.account?.avatars?.firstOrNull()?.let { it.path ?: it.fileUrl }

    return CathodeVideoList(
        id = nonNullId,
        uuid = nonNullUuid,
        title = nonNullName,
        thumbnailUrl = formatMediaUrl(this.thumbnailPath) ?: "",
        authorName = this.channel?.displayName ?: this.account?.displayName ?: "Unknown",
        authorAvatarUrl = formatMediaUrl(avatarPath),
        durationText = formatDuration(this.duration ?: 0),
        viewsCount = "${this.views ?: 0}",
        publishedAt = this.publishedAt ?: "",
        durationMs = (this.duration ?: 0) * 1000L,
        channelHandle = buildChannelHandle(
            name = this.channel?.name ?: this.account?.name,
            host = this.channel?.host ?: this.account?.host,
            isLocal = this.channel?.isLocal ?: this.isLocal ?: false,
        ),
    )
}

fun PlaylistWithCount.toDomain(): CathodePlaylist = CathodePlaylist(
    id = playlist.id,
    title = playlist.title,
    description = playlist.description,
    isLocalOnly = playlist.isLocalOnly,
    videoCount = videoCount,
    videos = emptyList()
)

fun PlaylistWithVideos.toDomain(): CathodePlaylist = CathodePlaylist(
    id = playlist.id,
    title = playlist.title,
    description = playlist.description,
    isLocalOnly = playlist.isLocalOnly,
    videoCount = videos.size,
    videos = videos.map { it.toDomain() })

fun Data.toEntity(): VideoEntity = VideoEntity(
    uuid = uuid,
    name = name.orEmpty(),
    duration = duration ?: 0,
    thumbnailPath = thumbnailPath.orEmpty(),
    views = (views ?: 0),
    publishedAt = publishedAt.orEmpty(),
    channelDisplayName = channel?.displayName ?: account?.displayName.orEmpty(),
    channelAvatarUrl = channel?.avatars?.firstOrNull()?.let { it.path ?: it.fileUrl }
        ?: account?.avatars?.firstOrNull()?.let { it.path ?: it.fileUrl },
    channelHandle = buildChannelHandle(
        name = channel?.name ?: account?.name,
        host = channel?.host ?: account?.host,
        isLocal = channel?.isLocal ?: isLocal ?: false,
    ),
)

fun ChannelDetailsDto.toDomain(isSubscribed: Boolean = false): CathodeChannel {
    val avatarPath = this.avatars?.firstOrNull()?.let { it.path ?: it.fileUrl }
    val bannerPath = this.banners?.firstOrNull()?.let { it.path ?: it.fileUrl }
    return CathodeChannel(
        id = this.id ?: 0,
        name = this.name.orEmpty(),
        displayName = this.displayName ?: this.name.orEmpty(),
        description = this.description.orEmpty(),
        avatarUrl = formatMediaUrl(avatarPath),
        bannerUrl = formatMediaUrl(bannerPath),
        followersCount = this.followersCount ?: 0,
        host = this.host,
        url = this.url,
        isSubscribed = isSubscribed,
    )
}

fun SubscriptionEntity.toDomain(): CathodeChannel = CathodeChannel(
    id = 0,
    name = this.channelHandle.substringBefore('@'),
    displayName = this.displayName,
    description = this.description,
    avatarUrl = formatMediaUrl(this.avatarUrl),
    bannerUrl = formatMediaUrl(this.bannerUrl),
    followersCount = this.followersCount,
    host = this.host ?: this.channelHandle.substringAfter('@', "").ifBlank { null },
    url = this.url,
    isSubscribed = true,
)

fun CathodeChannel.toEntity(): SubscriptionEntity = SubscriptionEntity(
    channelHandle = this.handle,
    displayName = this.displayName,
    avatarUrl = this.avatarUrl,
    bannerUrl = this.bannerUrl,
    description = this.description,
    followersCount = this.followersCount,
    host = this.host,
    url = this.url,
)