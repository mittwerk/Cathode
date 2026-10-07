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

import de.jensklingenberg.ktorfit.ktorfit
import dev.taureg.cathode.core.network.dto.comment.PostCommentRequest
import io.kotest.matchers.shouldBe
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Test

class PeerTubeApiPostCommentTest {

    @Test
    fun `postCommentThread serializes body and deserializes response without Ktor preparation failure`() =
        runTest {
            val json = Json {
                ignoreUnknownKeys = true
                encodeDefaults = true
                isLenient = true
                coerceInputValues = true
                explicitNulls = false
            }

            var capturedContentType: String? = null
            var capturedAuthorization: String? = null
            var capturedBodyText: String? = null

            val mockEngine = MockEngine { request ->
                capturedContentType =
                    request.body.contentType?.toString() ?: request.headers[HttpHeaders.ContentType]
                capturedAuthorization = request.headers[HttpHeaders.Authorization]
                capturedBodyText =
                    (request.body as? OutgoingContent.ByteArrayContent)?.bytes()
                        ?.decodeToString()

                val responseJson = """
                {
                  "comment": {
                    "id": 123,
                    "url": "https://peertube.example/comments/123",
                    "text": "Hello PeerTube",
                    "threadId": 123,
                    "inReplyToCommentId": null,
                    "videoId": 456,
                    "createdAt": "2026-09-23T06:00:00Z",
                    "updatedAt": "2026-09-23T06:00:00Z",
                    "deletedAt": null,
                    "isDeleted": false,
                    "totalRepliesFromVideoAuthor": 0,
                    "totalReplies": 0,
                    "account": {
                      "id": 1,
                      "name": "tester",
                      "displayName": "Tester",
                      "url": "https://peertube.example/accounts/tester",
                      "host": "peertube.example",
                      "avatars": []
                    }
                  }
                }
            """.trimIndent()

                respond(
                    content = responseJson,
                    status = HttpStatusCode.OK,
                    headers = headersOf(
                        HttpHeaders.ContentType,
                        ContentType.Application.Json.toString()
                    )
                )
            }

            val httpClient = HttpClient(mockEngine) {
                install(ContentNegotiation) {
                    json(json)
                }
            }

            val ktorfit = ktorfit {
                baseUrl("https://peertube.example/")
                httpClient(httpClient)
            }

            val api: PeerTubeApi = ktorfit.createPeerTubeApi()

            val response = api.postCommentThread(
                id = "test-video-uuid",
                request = PostCommentRequest(text = "Hello PeerTube"),
                authorization = "Bearer my-token"
            )

            capturedContentType shouldBe "application/json"
            capturedAuthorization shouldBe "Bearer my-token"
            capturedBodyText shouldBe """{"text":"Hello PeerTube"}"""
            response.comment.id shouldBe 123
            response.comment.text shouldBe "Hello PeerTube"
            response.comment.account?.name shouldBe "tester"
        }
}
