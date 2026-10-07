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

package dev.taureg.cathode.ui.navigation

import io.kotest.matchers.shouldBe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NavTargetTest {

    @Test
    fun `test all NavTarget instances and properties`() {
        NavTarget.Initialization shouldBe NavTarget.Initialization
        NavTarget.VideoList shouldBe NavTarget.VideoList
        NavTarget.Search shouldBe NavTarget.Search
        NavTarget.Playlists shouldBe NavTarget.Playlists
        NavTarget.Settings shouldBe NavTarget.Settings
        NavTarget.Setup shouldBe NavTarget.Setup

        val detail1 = NavTarget.PlaylistDetail(playlistId = 123L)
        val detail2 = NavTarget.PlaylistDetail(playlistId = 123L)
        val detail3 = NavTarget.PlaylistDetail(playlistId = 456L)
        assertEquals(123L, detail1.playlistId)
        assertEquals(detail1, detail2)
        assertEquals(detail1.hashCode(), detail2.hashCode())
        assertNotEquals(detail1, detail3)

        val videoDetail1 = NavTarget.VideoDetails(uuid = "uuid-1", playlistId = 5L)
        val videoDetail2 = NavTarget.VideoDetails(uuid = "uuid-1", playlistId = 5L)
        val videoDetail3 = NavTarget.VideoDetails(uuid = "uuid-2", playlistId = 5L)
        assertEquals("uuid-1", videoDetail1.uuid)
        assertEquals(5L, videoDetail1.playlistId)
        assertEquals(videoDetail1, videoDetail2)
        assertEquals(videoDetail1.hashCode(), videoDetail2.hashCode())
        assertNotEquals(videoDetail1, videoDetail3)

        val videoDetailNoPlaylist = NavTarget.VideoDetails(uuid = "uuid-3")
        assertEquals("uuid-3", videoDetailNoPlaylist.uuid)
        assertNull(videoDetailNoPlaylist.playlistId)
    }
}
