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
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PlaylistDaoTest {

    private lateinit var database: CathodeDatabase
    private lateinit var playlistDao: PlaylistDao
    private lateinit var videoDao: VideoDao

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            CathodeDatabase::class.java
        ).allowMainThreadQueries().build()

        playlistDao = database.playlistDao
        videoDao = database.videoDao
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `insertPlaylist generates ID and observeAllPlaylists emits playlist`() = runTest {
        playlistDao.observeAllPlaylists().test {
            awaitItem() shouldBe emptyList()

            val id = playlistDao.insertPlaylist(
                PlaylistEntity(title = "Watch Later", description = "My playlist")
            )
            id shouldBe 1L

            val playlists = awaitItem()
            playlists shouldHaveSize 1
            playlists.first().title shouldBe "Watch Later"

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `observeAllPlaylistsWithCount calculates video count correctly`() = runTest {
        val p1 = playlistDao.insertPlaylist(PlaylistEntity(title = "P1", description = null))
        val p2 = playlistDao.insertPlaylist(PlaylistEntity(title = "P2", description = null))

        // p1 gets 2 videos, p2 gets 0 videos
        playlistDao.upsertVideoIntoPlaylist(
            PlaylistVideoCrossRef(
                playlistId = p1,
                videoUuid = "v1"
            )
        )
        playlistDao.upsertVideoIntoPlaylist(
            PlaylistVideoCrossRef(
                playlistId = p1,
                videoUuid = "v2"
            )
        )

        val result = playlistDao.observeAllPlaylistsWithCount().first()
        result shouldHaveSize 2

        val p1WithCount = result.find { it.playlist.id == p1 }
        p1WithCount.shouldNotBeNull()
        p1WithCount.videoCount shouldBe 2

        val p2WithCount = result.find { it.playlist.id == p2 }
        p2WithCount.shouldNotBeNull()
        p2WithCount.videoCount shouldBe 0
    }

    @Test
    fun `video membership in playlist check and removal work as expected`() = runTest {
        val pId = playlistDao.insertPlaylist(PlaylistEntity(title = "Music", description = null))

        playlistDao.isVideoInPlaylist(pId, "vid-xyz") shouldBe false

        playlistDao.upsertVideoIntoPlaylist(
            PlaylistVideoCrossRef(
                playlistId = pId,
                videoUuid = "vid-xyz"
            )
        )
        playlistDao.isVideoInPlaylist(pId, "vid-xyz") shouldBe true

        playlistDao.removeVideoFromPlaylist(pId, "vid-xyz")
        playlistDao.isVideoInPlaylist(pId, "vid-xyz") shouldBe false
    }

    @Test
    fun `observePlaylistWithVideos retrieves playlist along with associated videos`() = runTest {
        // Insert video entities into video table
        val v1 = VideoEntity(uuid = "v1", name = "Track 1", duration = 180, thumbnailPath = "/thumb/v1.jpg", views = 100, publishedAt = "2026-01-01", channelDisplayName = "Artist 1")
        val v2 = VideoEntity(uuid = "v2", name = "Track 2", duration = 200, thumbnailPath = "/thumb/v2.jpg", views = 200, publishedAt = "2026-01-02", channelDisplayName = "Artist 2")
        videoDao.upsertAll(listOf(v1, v2))

        val pId = playlistDao.insertPlaylist(
            PlaylistEntity(
                title = "Mixtape",
                description = "Cool tracks"
            )
        )
        playlistDao.upsertVideoIntoPlaylist(
            PlaylistVideoCrossRef(
                playlistId = pId,
                videoUuid = "v1"
            )
        )
        playlistDao.upsertVideoIntoPlaylist(
            PlaylistVideoCrossRef(
                playlistId = pId,
                videoUuid = "v2"
            )
        )

        val playlistWithVideos = playlistDao.observePlaylistWithVideos(pId).first()
        playlistWithVideos.shouldNotBeNull()
        playlistWithVideos.playlist.title shouldBe "Mixtape"
        playlistWithVideos.videos shouldHaveSize 2
        playlistWithVideos.videos.map { it.uuid } shouldBe listOf("v1", "v2")
    }

    @Test
    fun `deletePlaylist deletes playlist and cascades deletion to cross refs`() = runTest {
        // ID 1 is reserved for Watch Later and protected from deletion
        playlistDao.insertPlaylist(
            PlaylistEntity(
                id = 1,
                title = "Watch Later",
                description = null
            )
        )
        val pId =
            playlistDao.insertPlaylist(PlaylistEntity(title = "Temporary", description = null))
        playlistDao.upsertVideoIntoPlaylist(
            PlaylistVideoCrossRef(
                playlistId = pId,
                videoUuid = "v1"
            )
        )

        playlistDao.isVideoInPlaylist(pId, "v1") shouldBe true

        playlistDao.deletePlaylist(pId)

        playlistDao.observePlaylistWithVideos(pId).first().shouldBeNull()
        playlistDao.isVideoInPlaylist(pId, "v1") shouldBe false
    }

    @Test
    fun `updatePlaylist updates existing playlist without affecting associated cross refs`() =
        runTest {
            val v1 =
                VideoEntity(uuid = "v1", name = "Track 1", duration = 180, thumbnailPath = "/thumb/v1.jpg", views = 100, publishedAt = "2026-01-01", channelDisplayName = "Artist 1")
            videoDao.upsertAll(listOf(v1))

            val pId = playlistDao.insertPlaylist(
                PlaylistEntity(
                    title = "Initial Title",
                    description = "Initial Desc"
                )
            )
            playlistDao.upsertVideoIntoPlaylist(
                PlaylistVideoCrossRef(
                    playlistId = pId,
                    videoUuid = "v1"
                )
            )

            playlistDao.updatePlaylist(
                PlaylistEntity(
                    id = pId,
                    title = "Updated Title",
                    description = "Updated Desc"
                )
            )

            val updated = playlistDao.observePlaylistWithVideos(pId).first()
            updated.shouldNotBeNull()
            updated.playlist.title shouldBe "Updated Title"
            updated.playlist.description shouldBe "Updated Desc"
            updated.videos shouldHaveSize 1
            updated.videos.first().uuid shouldBe "v1"
        }

    @Test
    fun `getPlaylistIdsForVideo returns all playlist IDs containing the given video`() = runTest {
        val p1 =
            playlistDao.insertPlaylist(PlaylistEntity(title = "Playlist 1", description = null))
        val p2 =
            playlistDao.insertPlaylist(PlaylistEntity(title = "Playlist 2", description = null))
        val p3 =
            playlistDao.insertPlaylist(PlaylistEntity(title = "Playlist 3", description = null))

        val videoUuid = "v-shared"
        playlistDao.upsertVideoIntoPlaylist(
            PlaylistVideoCrossRef(
                playlistId = p1,
                videoUuid = videoUuid
            )
        )
        playlistDao.upsertVideoIntoPlaylist(
            PlaylistVideoCrossRef(
                playlistId = p3,
                videoUuid = videoUuid
            )
        )

        val result = playlistDao.getPlaylistIdsForVideo(videoUuid)
        result shouldBe listOf(p1, p3)

        val emptyResult = playlistDao.getPlaylistIdsForVideo("non-existing")
        emptyResult shouldBe emptyList()
    }
}

