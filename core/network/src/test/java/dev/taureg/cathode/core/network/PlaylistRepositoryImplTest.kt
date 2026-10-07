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

import app.cash.turbine.test
import dev.taureg.cathode.core.database.CathodeDatabase
import dev.taureg.cathode.core.database.PlaylistDao
import dev.taureg.cathode.core.database.PlaylistEntity
import dev.taureg.cathode.core.database.PlaylistWithCount
import dev.taureg.cathode.core.database.PlaylistWithVideos
import dev.taureg.cathode.core.database.VideoEntity
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistRepositoryImplTest {

    private val playlistDao: PlaylistDao = mockk()
    private val database: CathodeDatabase = mockk {
        every { playlistDao } returns this@PlaylistRepositoryImplTest.playlistDao
    }
    private val repository = PlaylistRepositoryImpl(database)

    @Test
    fun `observeAllPlaylists maps entities to domain models`() = runTest {
        val entity1 = PlaylistEntity(id = 1, title = "Playlist 1", description = null)
        val entity2 = PlaylistEntity(id = 2, title = "Playlist 2", description = "Desc 2")
        val withCount1 = PlaylistWithCount(playlist = entity1, videoCount = 0)
        val withCount2 = PlaylistWithCount(playlist = entity2, videoCount = 5)
        every { playlistDao.observeAllPlaylistsWithCount() } returns flowOf(
            listOf(
                withCount1,
                withCount2
            )
        )

        repository.observeAllPlaylists().test {
            val result = awaitItem()
            assertEquals(2, result.size)
            assertEquals("Playlist 1", result[0].title)
            assertEquals(0, result[0].videoCount)
            assertEquals("Playlist 2", result[1].title)
            assertEquals("Desc 2", result[1].description)
            assertEquals(5, result[1].videoCount)
            awaitComplete()
        }
    }

    @Test
    fun `observePlaylistDetails maps relation to domain model`() = runTest {
        val playlistEntity = PlaylistEntity(id = 1, title = "Playlist 1", description = null)
        val videoEntity = VideoEntity(
            uuid = "video-1",
            name = "Video 1",
            thumbnailPath = "",
            channelDisplayName = "Channel",
            duration = 120,
            views = 100,
            publishedAt = "2024"
        )
        val relation = PlaylistWithVideos(playlist = playlistEntity, videos = listOf(videoEntity))

        every { playlistDao.observePlaylistWithVideos(1L) } returns flowOf(relation)

        repository.observePlaylistDetails(1L).test {
            val result = awaitItem()
            assertEquals("Playlist 1", result?.title)
            assertEquals(1, result?.videoCount)
            assertEquals("Video 1", result?.videos?.first()?.title)
            assertEquals("video-1", result?.videos?.first()?.uuid)
            awaitComplete()
        }
    }

    @Test
    fun `createPlaylist inserts entity and returns id`() = runTest {
        coEvery { playlistDao.insertPlaylist(any()) } returns 10L

        val result = repository.createPlaylist("New Playlist", "Desc")

        assertTrue(result.isRight())
        result.onRight { id -> assertEquals(10L, id) }
        coVerify {
            playlistDao.insertPlaylist(match {
                it.title == "New Playlist" && it.description == "Desc"
            })
        }
    }

    @Test
    fun `deletePlaylist deletes entity for non-system playlist`() = runTest {
        coEvery { playlistDao.deletePlaylist(2L) } returns Unit

        val result = repository.deletePlaylist(2L)

        assertTrue(result.isRight())
        coVerify { playlistDao.deletePlaylist(2L) }
    }

    @Test
    fun `deletePlaylist returns Error for system playlist Watch Later`() = runTest {
        val result = repository.deletePlaylist(1L)

        assertTrue(result.isLeft())
        coVerify(exactly = 0) { playlistDao.deletePlaylist(any()) }
    }

    @Test
    fun `addVideoToPlaylist inserts cross ref`() = runTest {
        coEvery { playlistDao.addVideoToPlaylist(1L, "video-1") } returns Unit

        val result = repository.addVideoToPlaylist(1L, "video-1")

        assertTrue(result.isRight())
        coVerify { playlistDao.addVideoToPlaylist(1L, "video-1") }
    }

    @Test
    fun `removeVideoFromPlaylist removes cross ref`() = runTest {
        coEvery { playlistDao.removeVideoFromPlaylist(1L, "video-1") } returns Unit

        val result = repository.removeVideoFromPlaylist(1L, "video-1")

        assertTrue(result.isRight())
        coVerify { playlistDao.removeVideoFromPlaylist(1L, "video-1") }
    }

    @Test
    fun `checkVideoInPlaylist returns boolean`() = runTest {
        coEvery { playlistDao.isVideoInPlaylist(1L, "video-1") } returns true

        val result = repository.checkVideoInPlaylist(1L, "video-1")

        assertTrue(result.isRight())
        result.onRight { inPlaylist -> assertTrue(inPlaylist) }
        coVerify { playlistDao.isVideoInPlaylist(1L, "video-1") }
    }
}
