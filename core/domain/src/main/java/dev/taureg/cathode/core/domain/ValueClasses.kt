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

@JvmInline
value class VideoUuid(val value: String) {
    init {
        require(value.isNotBlank()) { "Video UUID cannot be blank" }
    }
}

@JvmInline
value class ChannelHandle(val value: String) {
    val withAt: String get() = if (value.startsWith("@")) value else "@$value"
    val clean: String get() = value.removePrefix("@")
}

@JvmInline
value class PlaylistId(val value: Long) {
    val isWatchLater: Boolean get() = value == PlaylistRepository.WATCH_LATER_PLAYLIST_ID
}

@JvmInline
value class CommentId(val value: Long)

@JvmInline
value class UserToken(val value: String) {
    val bearer: String get() = "Bearer $value"

    override fun toString(): String = "UserToken(***)"
}

@JvmInline
value class InstanceUrl(val value: String) {
    val cleanHost: String
        get() = value.trim()
            .let { raw ->
                val lower = raw.lowercase()
                when {
                    lower.startsWith("https://") -> raw.substring(8)
                    lower.startsWith("http://") -> raw.substring(7)
                    else -> raw
                }
            }
            .removePrefix("//")
            .substringBefore("/")
            .substringBefore("?")
            .substringBefore("#")
            .substringAfterLast("@")
            .let { hostPort ->
                if (hostPort.startsWith("[")) {
                    hostPort.substringBefore("]") + "]"
                } else {
                    hostPort.substringBefore(":")
                }
            }

    val isOnion: Boolean get() = cleanHost.endsWith(".onion", ignoreCase = true)
    val isI2p: Boolean get() = cleanHost.endsWith(".i2p", ignoreCase = true)
    val isDarknet: Boolean get() = isOnion || isI2p
}

@JvmInline
value class PlaybackPositionMs(val value: Long) {
    val inSeconds: Long get() = value / 1000L
}

@JvmInline
value class PlaybackSpeed(val value: Float) {
    val label: String get() = "${value}x"

    companion object {
        val NORMAL = PlaybackSpeed(1.0f)
    }
}
