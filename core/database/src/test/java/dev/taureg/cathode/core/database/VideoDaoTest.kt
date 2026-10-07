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

import androidx.paging.PagingSource
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class VideoDaoTest {

    private lateinit var database: CathodeDatabase
    private lateinit var videoDao: VideoDao
    private lateinit var remoteKeyDao: RemoteKeyDao
    private lateinit var playlistDao: PlaylistDao

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            CathodeDatabase::class.java
        ).allowMainThreadQueries().build()

        videoDao = database.videoDao
        remoteKeyDao = database.remoteKeyDao
        playlistDao = database.playlistDao
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `upsertVideo and upsertAll insert records properly`() = runTest {
        val video1 = createVideo("uuid-1", "Video 1", "2026-01-01")
        val video2 = createVideo("uuid-2", "Video 2", "2026-01-02")

        videoDao.upsertVideo(video1)
        videoDao.upsertAll(listOf(video2))

        // Link with remote_keys so pagingSource can read them
        remoteKeyDao.upsertAll(
            listOf(
                RemoteKey("uuid-1", null, 20),
                RemoteKey("uuid-2", null, 20),
            )
        )

        val pagingSource = videoDao.pagingSource()
        val loadResult = pagingSource.load(
            PagingSource.LoadParams.Refresh(
                key = null,
                loadSize = 10,
                placeholdersEnabled = false
            )
        ) as PagingSource.LoadResult.Page

        loadResult.data shouldHaveSize 2
        // Sorted by publishedAt DESC
        loadResult.data.map { it.uuid } shouldContainExactly listOf("uuid-2", "uuid-1")
    }

    @Test
    fun `clearAll deletes only videos NOT present in playlist cross ref`() = runTest {
        val videoInPlaylist = createVideo("uuid-saved", "Saved Video", "2026-01-01")
        val videoTrending = createVideo("uuid-trending", "Trending Video", "2026-01-02")

        videoDao.upsertAll(listOf(videoInPlaylist, videoTrending))
        remoteKeyDao.upsertAll(
            listOf(
                RemoteKey("uuid-saved", null, null),
                RemoteKey("uuid-trending", null, null),
            )
        )

        // Create a playlist and associate videoInPlaylist
        val playlistId = playlistDao.insertPlaylist(
            PlaylistEntity(
                title = "Favorites",
                description = "My favorite videos"
            )
        )
        playlistDao.upsertVideoIntoPlaylist(
            PlaylistVideoCrossRef(
                playlistId = playlistId,
                videoUuid = "uuid-saved"
            )
        )

        // Invoke clearAll
        videoDao.clearAll()

        // PagingSource query should now only find videoInPlaylist
        val pagingSource = videoDao.pagingSource()
        val loadResult = pagingSource.load(
            PagingSource.LoadParams.Refresh(
                key = null,
                loadSize = 10,
                placeholdersEnabled = false
            )
        ) as PagingSource.LoadResult.Page

        loadResult.data shouldHaveSize 1
        loadResult.data.first().uuid shouldBe "uuid-saved"
    }

    private fun createVideo(uuid: String, name: String, publishedAt: String) = VideoEntity(
        uuid = uuid,
        name = name,
        duration = 120,
        thumbnailPath = "/thumb/$uuid.jpg",
        views = 500,
        publishedAt = publishedAt,
        channelDisplayName = "Channel $name",
    )
}
