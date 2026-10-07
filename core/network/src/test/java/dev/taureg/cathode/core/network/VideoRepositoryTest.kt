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

import androidx.room.RoomDatabase
import androidx.room.withTransaction
import app.cash.turbine.test
import arrow.core.None
import arrow.core.Some
import dev.taureg.cathode.core.common.AppError
import dev.taureg.cathode.core.database.CathodeDatabase
import dev.taureg.cathode.core.database.VideoDetailsEntity
import dev.taureg.cathode.core.domain.SettingsRepository
import dev.taureg.cathode.core.domain.VideoRating
import dev.taureg.cathode.core.network.dto.rating.RatingRequest
import dev.taureg.cathode.core.network.dto.rating.UserRatingResponse
import dev.taureg.cathode.core.network.dto.videodetails.State
import dev.taureg.cathode.core.network.dto.videodetails.VideoDetails
import dev.taureg.cathode.core.network.dto.videolist.VideoList
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpStatusCode
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class VideoRepositoryTest {
    private val api: PeerTubeApi = mockk()
    private val database: CathodeDatabase = mockk(relaxed = true)
    private val settingsRepository: SettingsRepository = mockk(relaxed = true)
    private lateinit var repository: VideoRepositoryImpl

    @Before
    fun setUp() {
        mockkStatic("androidx.room.RoomDatabaseKt")
        coEvery { any<RoomDatabase>().withTransaction<Any?>(any()) } coAnswers {
            val block = secondArg<suspend () -> Any?>()
            block.invoke()
        }
        every { settingsRepository.userTokenFlow } returns flowOf(Some("test-token"))
        repository = VideoRepositoryImpl(api, database, settingsRepository)
    }

    @org.junit.After
    fun tearDown() {
        unmockkStatic("androidx.room.RoomDatabaseKt")
    }


    @Test
    fun `refreshVideoDetails success returns Right`() =
        runTest {
            val dummyDetails = createDummyDetails("uuid-101")
            coEvery { api.getVideoDetails("uuid-101") } returns dummyDetails

            val result = repository.refreshVideoDetails("uuid-101")

            assertTrue(result.isRight())
            coVerify {
                database.videoDetailsDao.upsertVideoDetails(match {
                    it.uuid == "uuid-101" && it.viewsCount == "100"
                })
                database.videoDao.upsertVideo(match {
                    it.uuid == "uuid-101" && it.views == 100L
                })
            }
        }

    @Test
    fun `refreshVideoDetailsWithRelated success returns Right and updates database`() =
        runTest {
            val dummyDetails = createDummyDetails("uuid-rel")
            val dummyRelated = VideoList(data = emptyList(), total = 0)
            coEvery { api.getVideoDetails("uuid-rel") } returns dummyDetails
            coEvery { api.getRelatedVideos("uuid-rel") } returns dummyRelated

            val result = repository.refreshVideoDetailsWithRelated("uuid-rel")

            assertTrue(result.isRight())
            coVerify {
                database.videoDetailsDao.upsertVideoDetails(match { it.uuid == "uuid-rel" })
                database.videoDao.upsertVideo(match { it.uuid == "uuid-rel" })
            }
        }

    @Test
    fun `observeVideoDetails emits domain details mapped from database`() =
        runTest {
            val entity = VideoDetailsEntity(
                uuid = "uuid-obs",
                id = 42,
                title = "Test Video",
                description = "Description",
                durationText = "01:40",
                viewsCount = "100",
                publishedAt = "2026-01-01",
                authorName = "Creator",
                authorAvatarUrl = null,
                thumbnailUrl = "https://example.com/thumb.jpg",
                streamUrl = "https://example.com/stream.m3u8",
            )
            every { database.videoDetailsDao.observeVideoDetails("uuid-obs") } returns flowOf(entity)

            repository.observeVideoDetails("uuid-obs").test {
                val result = awaitItem()
                assertNotNull(result)
                assertEquals("uuid-obs", result?.uuid)
                assertEquals("Test Video", result?.title)
                assertEquals("01:40", result?.durationText)
                awaitComplete()
            }
        }

    @Test
    fun `observeVideoDetails returns null when database emits null`() =
        runTest {
            every { database.videoDetailsDao.observeVideoDetails("uuid-null") } returns flowOf(null)

            repository.observeVideoDetails("uuid-null").test {
                val result = awaitItem()
                assertNull(result)
                awaitComplete()
            }
        }

    @Test
    fun `refreshVideoDetails IOException returns Left with NetworkError`() =
        runTest {
            coEvery { api.getVideoDetails("uuid-err") } throws IOException("No internet")

            val result = repository.refreshVideoDetails("uuid-err")

            assertTrue(result.isLeft())
            result.onLeft { error ->
                assertTrue(error is AppError.NetworkError)
                assertEquals("No internet", error.message)
            }
        }

    @Test
    fun `savePlaybackPosition calls updatePlaybackPosition on dao`() =
        runTest {
            coEvery {
                database.videoDetailsDao.updatePlaybackPosition(
                    "uuid-pos",
                    12345L
                )
            } returns Unit

            val result = repository.savePlaybackPosition("uuid-pos", 12345L)

            assertTrue(result.isRight())
            coVerify { database.videoDetailsDao.updatePlaybackPosition("uuid-pos", 12345L) }
        }

    @Test
    fun `getPlaybackPosition returns position from dao`() =
        runTest {
            coEvery { database.videoDetailsDao.getPlaybackPosition("uuid-pos") } returns 54321L

            val result = repository.getPlaybackPosition("uuid-pos")

            assertTrue(result.isRight())
            result.onRight { pos ->
                assertEquals(54321L, pos)
            }
        }

    @Test
    fun `refreshVideoDetails preserves existing playbackPosition and lastWatchedAt`() =
        runTest {
            val dummyDetails = createDummyDetails("uuid-preserve")
            val existingEntity = VideoDetailsEntity(
                uuid = "uuid-preserve",
                id = 1,
                title = "Old",
                description = "Old",
                durationText = "05:00",
                viewsCount = "50",
                publishedAt = "2026-01-01",
                authorName = "Author",
                authorAvatarUrl = null,
                thumbnailUrl = "thumb.jpg",
                streamUrl = null,
                playbackPosition = 42000L,
                lastWatchedAt = 99999L
            )
            coEvery { api.getVideoDetails("uuid-preserve") } returns dummyDetails
            coEvery { database.videoDetailsDao.getVideoDetails("uuid-preserve") } returns existingEntity

            val result = repository.refreshVideoDetails("uuid-preserve")

            assertTrue(result.isRight())
            coVerify {
                database.videoDetailsDao.upsertVideoDetails(match {
                    it.uuid == "uuid-preserve" && it.playbackPosition == 42000L && it.lastWatchedAt == 99999L
                })
            }
        }

    @Test
    fun `savePlaybackPosition updates playbackPosition and lastWatchedAt when position is greater than zero`() =
        runTest {
            coEvery {
                database.videoDetailsDao.updatePlaybackPosition(
                    "uuid-pos",
                    12345L
                )
            } returns Unit
            coEvery { database.videoDetailsDao.updateLastWatched("uuid-pos", any()) } returns Unit

            val result = repository.savePlaybackPosition("uuid-pos", 12345L)

            assertTrue(result.isRight())
            coVerify {
                database.videoDetailsDao.updatePlaybackPosition("uuid-pos", 12345L)
                database.videoDetailsDao.updateLastWatched("uuid-pos", any())
            }
        }

    @Test
    fun `observeWatchHistory maps dao entities to domain models`() = runTest {
        val entity = VideoDetailsEntity(
            uuid = "uuid-hist",
            id = 42,
            title = "History Video",
            description = "Desc",
            durationText = "10:00",
            viewsCount = "100",
            publishedAt = "2026-01-01",
            authorName = "Author",
            authorAvatarUrl = null,
            thumbnailUrl = "thumb.jpg",
            streamUrl = "stream.m3u8",
            playbackPosition = 30000L,
            lastWatchedAt = 123456789L,
        )
        every { database.videoDetailsDao.observeWatchHistory() } returns flowOf(listOf(entity))

        repository.observeWatchHistory().test {
            val result = awaitItem()
            assertEquals(1, result.size)
            assertEquals("uuid-hist", result[0].uuid)
            assertEquals("History Video", result[0].title)
            assertEquals(30000L, result[0].playbackPosition)
            assertEquals(123456789L, result[0].lastWatchedAt)
            awaitComplete()
        }
    }

    @Test
    fun `updateLastWatched calls dao updateLastWatched`() = runTest {
        coEvery { database.videoDetailsDao.updateLastWatched("uuid-watch", 55555L) } returns Unit

        val result = repository.updateLastWatched("uuid-watch", 55555L)

        assertTrue(result.isRight())
        coVerify { database.videoDetailsDao.updateLastWatched("uuid-watch", 55555L) }
    }

    @Test
    fun `removeFromWatchHistory calls dao removeFromWatchHistory`() = runTest {
        coEvery { database.videoDetailsDao.removeFromWatchHistory("uuid-rem") } returns Unit

        val result = repository.removeFromWatchHistory("uuid-rem")

        assertTrue(result.isRight())
        coVerify { database.videoDetailsDao.removeFromWatchHistory("uuid-rem") }
    }

    @Test
    fun `clearWatchHistory calls dao clearWatchHistory`() = runTest {
        coEvery { database.videoDetailsDao.clearWatchHistory() } returns Unit

        val result = repository.clearWatchHistory()

        assertTrue(result.isRight())
        coVerify { database.videoDetailsDao.clearWatchHistory() }
    }

    @Test
    fun `rateVideo succeeds with like rating`() = runTest {
        val mockResponse = mockk<HttpResponse>()
        every { mockResponse.status } returns HttpStatusCode.NoContent
        coEvery {
            api.rateVideo(
                id = "uuid-rate",
                request = RatingRequest(rating = "like"),
                authorization = "Bearer test-token",
            )
        } returns mockResponse

        val result = repository.rateVideo("uuid-rate", VideoRating.LIKE)

        assertTrue(result.isRight())
        assertEquals(VideoRating.LIKE, result.getOrNull())
    }

    @Test
    fun `rateVideo fails when user not authenticated`() = runTest {
        every { settingsRepository.userTokenFlow } returns flowOf(None)

        val result = repository.rateVideo("uuid-rate", VideoRating.LIKE)

        assertTrue(result.isLeft())
    }

    @Test
    fun `getUserVideoRating returns correct rating`() = runTest {
        coEvery {
            api.getUserVideoRating(
                id = "uuid-rate",
                authorization = "Bearer test-token",
            )
        } returns UserRatingResponse(id = 1, rating = "like")

        val result = repository.getUserVideoRating("uuid-rate")

        assertTrue(result.isRight())
        assertEquals(VideoRating.LIKE, result.getOrNull())
    }

    private fun createDummyDetails(uuid: String): VideoDetails =
        VideoDetails(
            blacklisted = false,
            comments = 0,
            createdAt = "2026-01-01",
            dislikes = 0,
            downloadEnabled = true,
            duration = 100,
            embedPath = "",
            likes = 0,
            nsfw = false,
            nsfwFlags = 0,
            previewPath = "",
            publishedAt = "2026-01-01",
            shortUUID = "123",
            state = State(id = 1, label = "Published"),
            streamingPlaylists = emptyList(),
            tags = emptyList(),
            thumbnailPath = "",
            trackerUrls = emptyList(),
            updatedAt = "2026-01-01",
            url = "",
            uuid = uuid,
            viewers = 0,
            views = 100,
            waitTranscoding = false,
        )
}
