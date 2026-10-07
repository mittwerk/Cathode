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

import arrow.core.Either
import dev.taureg.cathode.core.common.AppError
import dev.taureg.cathode.core.network.dto.videolist.Account
import dev.taureg.cathode.core.network.dto.videolist.Avatar
import dev.taureg.cathode.core.network.dto.videolist.Data
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapperTest {

    @Test
    fun `toDomain maps full data correctly`() {
        val data = Data(
            id = 1,
            uuid = "123-abc",
            name = "Test Video",
            thumbnailPath = "/static/thumbnails/123.jpg",
            account = Account(
                displayName = "Test User",
                avatars = listOf(Avatar(path = "/static/avatars/user.jpg"))
            ),
            duration = 125, // 2:05
            views = 1000,
            publishedAt = "2023-01-01T12:00:00Z"
        )

        val domainResult = data.toDomain()
        assertTrue(domainResult is Either.Right)
        val domain = (domainResult as Either.Right).value

        assertEquals(1, domain.id)
        assertEquals("123-abc", domain.uuid)
        assertEquals("Test Video", domain.title)
        assertEquals(
            "https://video.infosec.exchange/static/thumbnails/123.jpg",
            domain.thumbnailUrl
        )
        assertEquals("Test User", domain.authorName)
        assertEquals(
            "https://video.infosec.exchange/static/avatars/user.jpg",
            domain.authorAvatarUrl
        )
        assertEquals("2:05", domain.durationText)
        assertEquals("1000", domain.viewsCount)
        assertEquals("2023-01-01T12:00:00Z", domain.publishedAt)
    }

    @Test
    fun `toDomain returns Error when required fields are missing`() {
        val data = Data(
            id = null,
            uuid = "123",
            name = null,
            thumbnailPath = null,
            account = null,
            duration = null,
            views = null,
            publishedAt = null
        )

        val domainResult = data.toDomain()
        assertTrue(domainResult is Either.Left)
        assertTrue((domainResult as Either.Left).value is AppError.Validation)
    }
}
