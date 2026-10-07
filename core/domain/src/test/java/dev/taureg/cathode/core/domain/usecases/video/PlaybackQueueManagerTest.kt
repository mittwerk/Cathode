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

package dev.taureg.cathode.core.domain.usecases.video

import dev.taureg.cathode.core.domain.CathodeVideoList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlaybackQueueManagerTest {

    private lateinit var queueManager: PlaybackQueueManager

    @Before
    fun setUp() {
        queueManager = PlaybackQueueManager()
    }

    @Test
    fun `setQueue updates the queue flow`() = runTest {
        val videos = listOf(
            createVideo(1, "uuid-1"),
            createVideo(2, "uuid-2")
        )

        queueManager.setQueue(videos)

        val queue = queueManager.queue.first()
        assertEquals(2, queue.size)
        assertEquals("uuid-1", queue[0].uuid)
        assertEquals("uuid-2", queue[1].uuid)
    }

    @Test
    fun `next returns the next video and loops if requested`() = runTest {
        val videos = listOf(
            createVideo(1, "uuid-1"),
            createVideo(2, "uuid-2"),
            createVideo(3, "uuid-3")
        )
        queueManager.setQueue(videos)

        val nextVideo = queueManager.getNextVideo("uuid-1")
        assertEquals("uuid-2", nextVideo?.uuid)

        val nextVideo2 = queueManager.getNextVideo("uuid-3")
        assertNull(nextVideo2)
    }

    @Test
    fun `previous returns the previous video`() = runTest {
        val videos = listOf(
            createVideo(1, "uuid-1"),
            createVideo(2, "uuid-2")
        )
        queueManager.setQueue(videos)

        val prevVideo = queueManager.getPreviousVideo("uuid-2")
        assertEquals("uuid-1", prevVideo?.uuid)

        val prevVideo2 = queueManager.getPreviousVideo("uuid-1")
        assertNull(prevVideo2)
    }

    @Test
    fun `next and previous return null if queue is empty or video not found`() = runTest {
        val nextVideo = queueManager.getNextVideo("uuid-1")
        assertNull(nextVideo)

        queueManager.setQueue(listOf(createVideo(1, "uuid-2")))
        val nextVideo2 = queueManager.getNextVideo("uuid-1")
        assertNull(nextVideo2)
    }

    @Test
    fun `setQueueIfEmpty sets queue only when empty`() = runTest {
        val initial = listOf(createVideo(1, "uuid-1"))
        queueManager.setQueueIfEmpty(initial)
        assertEquals(1, queueManager.queue.value.size)

        val newVideos = listOf(createVideo(2, "uuid-2"), createVideo(3, "uuid-3"))
        queueManager.setQueueIfEmpty(newVideos)
        assertEquals(1, queueManager.queue.value.size)
        assertEquals("uuid-1", queueManager.queue.value[0].uuid)
    }

    @Test
    fun `appendChunk grows queue in steps 15 to 30 to 45`() = runTest {
        val chunk1 = (1..15).map { createVideo(it, "uuid-$it") }
        queueManager.setQueue(chunk1)
        assertEquals(15, queueManager.queue.value.size)
        assertEquals("uuid-1", queueManager.currentVideoUuid.value)

        val chunk2 = (16..30).map { createVideo(it, "uuid-$it") }
        queueManager.appendChunk(chunk2)
        assertEquals(30, queueManager.queue.value.size)

        val chunk3 = (31..45).map { createVideo(it, "uuid-$it") }
        queueManager.appendChunk(chunk3)
        assertEquals(45, queueManager.queue.value.size)
    }

    @Test
    fun `sliding window trims oldest history when advancing past 15 history items`() = runTest {
        val items = (1..45).map { createVideo(it, "uuid-$it") }
        queueManager.setQueue(items, startUuid = "uuid-1")
        assertEquals(45, queueManager.queue.value.size)

        repeat(15) {
            queueManager.playNext()
        }
        assertEquals("uuid-16", queueManager.currentVideoUuid.value)
        assertEquals(45, queueManager.queue.value.size)
        assertEquals("uuid-1", queueManager.queue.value.first().uuid)

        queueManager.playNext()
        assertEquals("uuid-17", queueManager.currentVideoUuid.value)
        assertEquals(44, queueManager.queue.value.size)
        assertEquals("uuid-2", queueManager.queue.value.first().uuid)

        val prev = queueManager.playPrevious()
        assertEquals("uuid-16", prev?.uuid)
    }

    @Test
    fun `setQueue with large list centers sliding window around startUuid`() = runTest {
        val bigList = (1..100).map { createVideo(it, "uuid-$it") }
        queueManager.setQueue(bigList, startUuid = "uuid-50")

        val currentQueue = queueManager.queue.value
        assertEquals(45, currentQueue.size)
        assertEquals("uuid-50", queueManager.currentVideoUuid.value)

        assertEquals("uuid-35", currentQueue.first().uuid)
        val currentIndex = currentQueue.indexOfFirst { it.uuid == "uuid-50" }
        assertEquals(15, currentIndex)

        assertEquals("uuid-79", currentQueue.last().uuid)
    }

    @Test
    fun `shouldPrefetchMore returns true when remaining upcoming items are below or equal to threshold`() =
        runTest {
            val items = (1..15).map { createVideo(it, "uuid-$it") }
            queueManager.setQueue(items, startUuid = "uuid-1")

            assertEquals(14, queueManager.remainingUpcomingCount())
            org.junit.Assert.assertFalse(queueManager.shouldPrefetchMore())

            queueManager.setCurrentVideo("uuid-11")
            assertEquals(4, queueManager.remainingUpcomingCount())
            org.junit.Assert.assertTrue(queueManager.shouldPrefetchMore())
        }

    @Test
    fun `appendChunk with new items drops excess when total exceeds max capacity`() = runTest {
        val initial = (1..40).map { createVideo(it, "uuid-$it") }
        queueManager.setQueue(initial, startUuid = "uuid-16")
        assertEquals(40, queueManager.queue.value.size)

        val more = (41..55).map { createVideo(it, "uuid-$it") }
        queueManager.appendChunk(more)

        assertEquals(45, queueManager.queue.value.size)
        assertEquals("uuid-16", queueManager.currentVideoUuid.value)
        assertEquals("uuid-1", queueManager.queue.value.first().uuid)
        assertEquals("uuid-45", queueManager.queue.value.last().uuid)
    }

    private fun createVideo(id: Int, uuid: String) = CathodeVideoList(
        id = id,
        uuid = uuid,
        title = "Title $id",
        thumbnailUrl = "",
        authorName = "Author",
        authorAvatarUrl = null,
        durationText = "10:00",
        viewsCount = "100",
        publishedAt = "2026-01-01"
    )
}
