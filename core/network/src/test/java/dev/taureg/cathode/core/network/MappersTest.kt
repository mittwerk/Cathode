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

package dev.taureg.cathode.core.network

import dev.taureg.cathode.core.database.VideoEntity
import dev.taureg.cathode.core.network.dto.videodetails.Avatar
import dev.taureg.cathode.core.network.dto.videodetails.Channel
import dev.taureg.cathode.core.network.dto.videodetails.File
import dev.taureg.cathode.core.network.dto.videodetails.State
import dev.taureg.cathode.core.network.dto.videodetails.StreamingPlaylists
import dev.taureg.cathode.core.network.dto.videodetails.VideoDetails
import dev.taureg.cathode.core.network.dto.videolist.Channel as VideoListChannel
import dev.taureg.cathode.core.network.dto.videolist.Data as VideoListData
import io.kotest.matchers.shouldBe
import org.junit.Test

class MappersTest {

    @Test
    fun `VideoEntity toDomain formats duration over one hour with hour prefix`() {
        val entity = VideoEntity(
            uuid = "uuid-long-video",
            name = "Long Movie",
            duration = 3665, // 1h 1m 5s
            thumbnailPath = "/thumb/long.jpg",
            views = 1500,
            publishedAt = "2026-03-01",
            channelDisplayName = "Cinema",
            channelAvatarUrl = "/avatar/cinema.jpg"
        )

        val domain = entity.toDomain()

        domain.id shouldBe "uuid-long-video".hashCode()
        domain.uuid shouldBe "uuid-long-video"
        domain.title shouldBe "Long Movie"
        domain.thumbnailUrl shouldBe "https://video.infosec.exchange/thumb/long.jpg"
        domain.authorName shouldBe "Cinema"
        domain.authorAvatarUrl shouldBe "https://video.infosec.exchange/avatar/cinema.jpg"
        domain.durationText shouldBe "1:01:05"
        domain.viewsCount shouldBe "1500"
        domain.publishedAt shouldBe "2026-03-01"
    }

    @Test
    fun `VideoEntity toDomain formats duration under one hour with MM SS format`() {
        val entity = VideoEntity(
            uuid = "uuid-short",
            name = "Short Clip",
            duration = 65, // 01m 05s
            thumbnailPath = "/thumb/short.jpg",
            views = 20,
            publishedAt = "2026-03-02",
            channelDisplayName = "Creator"
        )

        val domain = entity.toDomain()

        domain.durationText shouldBe "1:05"
    }

    @Test
    fun `VideoDetails toDomain prioritizes streamingPlaylists over files`() {
        val details = createDetails(
            streamingUrl = "/stream/master.m3u8",
            fileUrl = "/files/direct.mp4",
            downloadUrl = "/download/direct.mp4"
        )

        val domain = details.toDomain()

        domain.streamUrl shouldBe "/stream/master.m3u8"
    }

    @Test
    fun `VideoDetails toDomain falls back to fileUrl when streamingPlaylists is absent`() {
        val details = createDetails(
            streamingUrl = null,
            fileUrl = "/files/direct.mp4",
            downloadUrl = "/download/direct.mp4"
        )

        val domain = details.toDomain()

        domain.streamUrl shouldBe "/files/direct.mp4"
    }

    @Test
    fun `VideoDetails toDomain falls back to fileDownloadUrl when fileUrl is null`() {
        val details = createDetails(
            streamingUrl = null,
            fileUrl = null,
            downloadUrl = "/download/direct.mp4"
        )

        val domain = details.toDomain()

        domain.streamUrl shouldBe "/download/direct.mp4"
    }

    @Test
    fun `Data toEntity formats federated channelHandle as name at host`() {
        val data = VideoListData(
            uuid = "fed-uuid-1",
            name = "Federated Video",
            duration = 120,
            thumbnailPath = "/thumb.jpg",
            views = 10,
            publishedAt = "2026-03-01",
            isLocal = false,
            channel = VideoListChannel(
                name = "creator",
                displayName = "Creator",
                host = "remote.peertube.org",
                isLocal = false,
            ),
        )

        val entity = data.toEntity()

        entity.channelHandle shouldBe "creator@remote.peertube.org"
    }

    private fun createDetails(
        streamingUrl: String?,
        fileUrl: String?,
        downloadUrl: String?
    ): VideoDetails = VideoDetails(
        blacklisted = false,
        comments = 0,
        createdAt = "2026-01-01",
        dislikes = 0,
        downloadEnabled = true,
        duration = 3600,
        embedPath = "",
        likes = 10,
        name = "Test Video",
        nsfw = false,
        nsfwFlags = 0,
        previewPath = "",
        publishedAt = "2026-01-01",
        shortUUID = "123",
        state = State(id = 1, label = "Published"),
        tags = emptyList(),
        thumbnailPath = "/thumb.png",
        trackerUrls = emptyList(),
        updatedAt = "2026-01-01",
        url = "https://peertube.example.com/videos/watch/123",
        uuid = "test-uuid",
        viewers = 0,
        views = 100,
        waitTranscoding = false,
        streamingPlaylists = streamingUrl?.let {
            listOf(
                StreamingPlaylists(
                    files = emptyList(),
                    playlistUrl = it,
                    redundancies = emptyList(),
                    segmentsSha256Url = "",
                    type = 1
                )
            )
        },
        files = if (fileUrl != null || downloadUrl != null) {
            listOf(
                File(
                    fileDownloadUrl = downloadUrl,
                    fileUrl = fileUrl,
                    fps = 30,
                    magnetUri = "",
                    resolution = null,
                    size = 1000,
                    torrentDownloadUrl = "",
                    torrentUrl = ""
                )
            )
        } else null,
        channel = Channel(
            avatars = listOf(Avatar(path = "/avatar.png", width = 100)),
            displayName = "My Channel",
            host = "peertube.example.com",
            id = 1,
            name = "my_channel",
            url = "https://peertube.example.com/c/my_channel"
        )
    )
}
