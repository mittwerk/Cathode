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
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RemoteKeyDaoTest {

    private lateinit var database: CathodeDatabase
    private lateinit var remoteKeyDao: RemoteKeyDao

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            CathodeDatabase::class.java
        ).allowMainThreadQueries().build()

        remoteKeyDao = database.remoteKeyDao
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `upsertAll and remoteKeysId work correctly`() = runTest {
        val keys = listOf(
            RemoteKey(uuid = "video-1", prevKey = null, nextKey = 10),
            RemoteKey(uuid = "comment_101", prevKey = 0, nextKey = 20),
        )
        remoteKeyDao.upsertAll(keys)

        val retrievedVideoKey = remoteKeyDao.remoteKeysId("video-1")
        retrievedVideoKey shouldBe RemoteKey(uuid = "video-1", prevKey = null, nextKey = 10)

        val retrievedCommentKey = remoteKeyDao.remoteKeysId("comment_101")
        retrievedCommentKey shouldBe RemoteKey(uuid = "comment_101", prevKey = 0, nextKey = 20)

        val nonExistent = remoteKeyDao.remoteKeysId("video-999")
        nonExistent.shouldBeNull()
    }

    @Test
    fun `clearVideoRemoteKeys deletes only keys not starting with comment_`() = runTest {
        val keys = listOf(
            RemoteKey(uuid = "video-1", prevKey = null, nextKey = 10),
            RemoteKey(uuid = "video-2", prevKey = 10, nextKey = 20),
            RemoteKey(uuid = "comment_101", prevKey = null, nextKey = 15),
        )
        remoteKeyDao.upsertAll(keys)

        remoteKeyDao.clearVideoRemoteKeys()

        remoteKeyDao.remoteKeysId("video-1").shouldBeNull()
        remoteKeyDao.remoteKeysId("video-2").shouldBeNull()
        remoteKeyDao.remoteKeysId("comment_101") shouldBe RemoteKey(
            uuid = "comment_101",
            prevKey = null,
            nextKey = 15
        )
    }

    @Test
    fun `clearCommentRemoteKeys deletes only keys starting with comment_`() = runTest {
        val keys = listOf(
            RemoteKey(uuid = "video-1", prevKey = null, nextKey = 10),
            RemoteKey(uuid = "comment_101", prevKey = null, nextKey = 15),
            RemoteKey(uuid = "comment_102", prevKey = 15, nextKey = 30),
        )
        remoteKeyDao.upsertAll(keys)

        remoteKeyDao.clearCommentRemoteKeys()

        remoteKeyDao.remoteKeysId("video-1") shouldBe RemoteKey(
            uuid = "video-1",
            prevKey = null,
            nextKey = 10
        )
        remoteKeyDao.remoteKeysId("comment_101").shouldBeNull()
        remoteKeyDao.remoteKeysId("comment_102").shouldBeNull()
    }

    @Test
    fun `clearCommentRemoteKeysByVideo deletes only keys for the specified video`() = runTest {
        val keys = listOf(
            RemoteKey(uuid = "comment_videoA_101", prevKey = null, nextKey = 15),
            RemoteKey(uuid = "comment_videoA_102", prevKey = 15, nextKey = 30),
            RemoteKey(uuid = "comment_videoB_201", prevKey = null, nextKey = 10),
            RemoteKey(uuid = "video-1", prevKey = null, nextKey = 10),
        )
        remoteKeyDao.upsertAll(keys)

        remoteKeyDao.clearCommentRemoteKeysByVideo("videoA")

        remoteKeyDao.remoteKeysId("comment_videoA_101").shouldBeNull()
        remoteKeyDao.remoteKeysId("comment_videoA_102").shouldBeNull()
        remoteKeyDao.remoteKeysId("comment_videoB_201") shouldBe RemoteKey(
            uuid = "comment_videoB_201",
            prevKey = null,
            nextKey = 10
        )
        remoteKeyDao.remoteKeysId("video-1") shouldBe RemoteKey(
            uuid = "video-1",
            prevKey = null,
            nextKey = 10
        )
    }

    @Test
    fun `clearCommentRemoteKeysByVideo does not treat underscore or percent as SQL wildcard`() = runTest {
        val keys = listOf(
            RemoteKey(uuid = "comment_vid_1_101", prevKey = null, nextKey = 15),
            RemoteKey(uuid = "comment_vidX1_201", prevKey = null, nextKey = 15),
        )
        remoteKeyDao.upsertAll(keys)

        remoteKeyDao.clearCommentRemoteKeysByVideo("vid_1")

        remoteKeyDao.remoteKeysId("comment_vid_1_101").shouldBeNull()
        remoteKeyDao.remoteKeysId("comment_vidX1_201") shouldBe RemoteKey(
            uuid = "comment_vidX1_201",
            prevKey = null,
            nextKey = 15,
        )
    }

    @Test
    fun `clearRemoteKeys removes all entries`() = runTest {
        val keys = listOf(
            RemoteKey(uuid = "video-1", prevKey = null, nextKey = 10),
            RemoteKey(uuid = "comment_101", prevKey = null, nextKey = 15),
        )
        remoteKeyDao.upsertAll(keys)

        remoteKeyDao.clearRemoteKeys()

        remoteKeyDao.remoteKeysId("video-1").shouldBeNull()
        remoteKeyDao.remoteKeysId("comment_101").shouldBeNull()
    }
}
