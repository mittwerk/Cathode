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

import dev.taureg.cathode.core.network.dto.videodetails.VideoDetails
import dev.taureg.cathode.core.network.dto.videolist.Data
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test

class VideoDetailsParsingTest {
    @Test
    fun testParse() {
        val jsonString = requireNotNull(
            javaClass.classLoader?.getResourceAsStream("video_details.json")
        ) { "video_details.json not found on test classpath" }
            .bufferedReader()
            .use { it.readText() }
        val format = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            isLenient = true
            coerceInputValues = true
            explicitNulls = false
        }
        val videoDetails = format.decodeFromString<VideoDetails>(jsonString)
        videoDetails.uuid shouldBe "6348fcf2-3d80-49c5-9607-c676038bb659"
        videoDetails.name shouldNotBe null
        videoDetails.streamingPlaylists?.firstOrNull()?.files?.size shouldBe 4
    }

    @Test
    fun testParseLargeLongValues() {
        val jsonString = """
            {
                "id": 1,
                "uuid": "test-uuid",
                "shortUUID": "test",
                "isLive": false,
                "createdAt": "2026-01-01T00:00:00.000Z",
                "publishedAt": "2026-01-01T00:00:00.000Z",
                "updatedAt": "2026-01-01T00:00:00.000Z",
                "originallyPublishedAt": null,
                "category": {
                    "id": 1,
                    "label": "Music"
                },
                "licence": {
                    "id": 1,
                    "label": "Attribution"
                },
                "language": {
                    "id": "en",
                    "label": "English"
                },
                "privacy": {
                    "id": 1,
                    "label": "Public"
                },
                "description": "test",
                "duration": 100,
                "isLocal": true,
                "name": "test video",
                "thumbnailPath": "/thumbnail.jpg",
                "previewPath": "/preview.jpg",
                "embedPath": "/embed",
                "views": 3000000000,
                "likes": 5000000000,
                "dislikes": 0,
                "nsfw": false,
                "waitTranscoding": false,
                "state": {
                    "id": 1,
                    "label": "Published"
                },
                "scheduledUpdate": null,
                "blacklisted": false,
                "blacklistedReason": null,
                "account": {
                    "id": 1,
                    "name": "user",
                    "displayName": "User",
                    "url": "http://localhost",
                    "host": "localhost",
                    "avatar": {
                        "path": "/avatar.jpg",
                        "createdAt": "2026-01-01T00:00:00.000Z",
                        "updatedAt": "2026-01-01T00:00:00.000Z"
                    }
                },
                "channel": {
                    "id": 1,
                    "name": "channel",
                    "displayName": "Channel",
                    "url": "http://localhost",
                    "host": "localhost",
                    "avatar": {
                        "path": "/avatar.jpg",
                        "createdAt": "2026-01-01T00:00:00.000Z",
                        "updatedAt": "2026-01-01T00:00:00.000Z"
                    }
                },
                "files": [
                    {
                        "id": 1,
                        "resolution": {
                            "id": 1080,
                            "label": "1080p"
                        },
                        "size": 5000000000,
                        "torrentUrl": "http://localhost/torrent",
                        "torrentDownloadUrl": "http://localhost/torrent",
                        "fileUrl": "http://localhost/file",
                        "fileDownloadUrl": "http://localhost/file",
                        "fps": 60,
                        "metadataUrl": null
                    }
                ],
                "streamingPlaylists": []
            }
        """.trimIndent()

        val format = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            isLenient = true
            coerceInputValues = true
            explicitNulls = false
        }
        val videoDetails = format.decodeFromString<VideoDetails>(jsonString)

        videoDetails.views shouldBe 3000000000L
        videoDetails.likes shouldBe 5000000000L
        videoDetails.files?.first()?.size shouldBe 5000000000L
    }

    @Test
    fun testParseVideoListDataWithNsfwSummaryStringAndObject() {
        val format = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
            explicitNulls = false
        }

        val withString = format.decodeFromString<Data>(
            """
            {
                "id": 1,
                "uuid": "u-1",
                "name": "Video 1",
                "nsfw": true,
                "nsfwSummary": "explicit"
            }
            """.trimIndent()
        )
        withString.nsfwSummary shouldBe JsonPrimitive("explicit")

        val withObject = format.decodeFromString<Data>(
            """
            {
                "id": 2,
                "uuid": "u-2",
                "name": "Video 2",
                "nsfw": true,
                "nsfwSummary": { "id": 1, "label": "Gore" }
            }
            """.trimIndent()
        )
        (withObject.nsfwSummary is JsonObject) shouldBe true
    }
}
