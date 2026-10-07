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

package dev.taureg.cathode.core.database

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class VideoDetailsDaoTest {

    private lateinit var database: CathodeDatabase
    private lateinit var videoDetailsDao: VideoDetailsDao

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            CathodeDatabase::class.java
        ).allowMainThreadQueries().build()

        videoDetailsDao = database.videoDetailsDao
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `upsertVideoDetails and getVideoDetails work properly`() = runTest {
        val entity = createVideoDetailsEntity("v-123", title = "Sample")
        videoDetailsDao.upsertVideoDetails(entity)

        val retrieved = videoDetailsDao.getVideoDetails("v-123")
        retrieved shouldBe entity

        val notFound = videoDetailsDao.getVideoDetails("v-999")
        notFound.shouldBeNull()
    }

    @Test
    fun `observeVideoDetails emits changes as Flow`() = runTest {
        videoDetailsDao.observeVideoDetails("v-123").test {
            awaitItem().shouldBeNull()

            val entity = createVideoDetailsEntity("v-123", title = "v1")
            videoDetailsDao.upsertVideoDetails(entity)
            awaitItem() shouldBe entity

            val updatedEntity = createVideoDetailsEntity("v-123", title = "v2")
            videoDetailsDao.upsertVideoDetails(updatedEntity)
            awaitItem() shouldBe updatedEntity

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `deleteVideoDetails deletes specific entity by uuid`() = runTest {
        val e1 = createVideoDetailsEntity("v-1")
        val e2 = createVideoDetailsEntity("v-2")
        videoDetailsDao.upsertVideoDetails(e1)
        videoDetailsDao.upsertVideoDetails(e2)

        videoDetailsDao.deleteVideoDetails("v-1")

        videoDetailsDao.getVideoDetails("v-1").shouldBeNull()
        videoDetailsDao.getVideoDetails("v-2") shouldBe e2
    }

    @Test
    fun `clearAll deletes all video details`() = runTest {
        videoDetailsDao.upsertVideoDetails(createVideoDetailsEntity("v-1"))
        videoDetailsDao.upsertVideoDetails(createVideoDetailsEntity("v-2"))

        videoDetailsDao.clearAll()

        videoDetailsDao.getVideoDetails("v-1").shouldBeNull()
        videoDetailsDao.getVideoDetails("v-2").shouldBeNull()
    }

    @Test
    fun `updatePlaybackPosition and getPlaybackPosition update position correctly`() = runTest {
        val entity = createVideoDetailsEntity("v-pos", playbackPosition = 1000L)
        videoDetailsDao.upsertVideoDetails(entity)

        videoDetailsDao.getPlaybackPosition("v-pos") shouldBe 1000L

        videoDetailsDao.updatePlaybackPosition("v-pos", 45000L)
        videoDetailsDao.getPlaybackPosition("v-pos") shouldBe 45000L
        videoDetailsDao.getVideoDetails("v-pos")?.playbackPosition shouldBe 45000L
    }

    @Test
    fun `watch history observe, update, remove and clear operations work properly`() = runTest {
        val v1 = createVideoDetailsEntity("v-1", title = "Video 1", lastWatchedAt = 1000L)
        val v2 = createVideoDetailsEntity("v-2", title = "Video 2", lastWatchedAt = 2000L)
        val v3 = createVideoDetailsEntity("v-3", title = "Video 3", lastWatchedAt = 0L)

        videoDetailsDao.upsertVideoDetails(v1)
        videoDetailsDao.upsertVideoDetails(v2)
        videoDetailsDao.upsertVideoDetails(v3)

        videoDetailsDao.observeWatchHistory().test {
            val initial = awaitItem()
            initial.size shouldBe 2
            initial[0].uuid shouldBe "v-2" // sorted desc
            initial[1].uuid shouldBe "v-1"

            // Update lastWatched
            videoDetailsDao.updateLastWatched("v-1", 3000L)
            val updated = awaitItem()
            updated[0].uuid shouldBe "v-1" // now most recent
            updated[1].uuid shouldBe "v-2"

            // Remove from history
            videoDetailsDao.removeFromWatchHistory("v-1")
            val afterRemove = awaitItem()
            afterRemove.size shouldBe 1
            afterRemove[0].uuid shouldBe "v-2"

            // Clear history
            videoDetailsDao.clearWatchHistory()
            val afterClear = awaitItem()
            afterClear.size shouldBe 0

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `toDomain and toEntity convert bidirectionally without data loss`() {
        val entity = createVideoDetailsEntity(
            "v-bidirectional",
            playbackPosition = 12345L,
            lastWatchedAt = 98765L
        )
        val domain = entity.toDomain()
        domain.uuid shouldBe entity.uuid
        domain.id shouldBe entity.id
        domain.title shouldBe entity.title
        domain.description shouldBe entity.description
        domain.durationText shouldBe entity.durationText
        domain.viewsCount shouldBe entity.viewsCount
        domain.publishedAt shouldBe entity.publishedAt
        domain.authorName shouldBe entity.authorName
        domain.authorAvatarUrl shouldBe entity.authorAvatarUrl
        domain.thumbnailUrl shouldBe entity.thumbnailUrl
        domain.streamUrl shouldBe entity.streamUrl
        domain.playbackPosition shouldBe entity.playbackPosition
        domain.lastWatchedAt shouldBe entity.lastWatchedAt

        val roundTripEntity = domain.toEntity()
        roundTripEntity shouldBe entity
    }

    private fun createVideoDetailsEntity(
        uuid: String,
        title: String = "Title $uuid",
        description: String = "Desc",
        durationText: String = "10:00",
        viewsCount: String = "100",
        publishedAt: String = "2026-01-01",
        authorName: String = "Author",
        authorAvatarUrl: String? = "https://example.com/avatar.png",
        thumbnailUrl: String = "https://example.com/thumb.png",
        streamUrl: String? = "https://example.com/stream.m3u8",
        playbackPosition: Long = 0L,
        lastWatchedAt: Long = 0L,
    ) = VideoDetailsEntity(
        uuid = uuid,
        id = uuid.hashCode(),
        title = title,
        description = description,
        durationText = durationText,
        viewsCount = viewsCount,
        publishedAt = publishedAt,
        authorName = authorName,
        authorAvatarUrl = authorAvatarUrl,
        thumbnailUrl = thumbnailUrl,
        streamUrl = streamUrl,
        playbackPosition = playbackPosition,
        lastWatchedAt = lastWatchedAt,
    )
}
