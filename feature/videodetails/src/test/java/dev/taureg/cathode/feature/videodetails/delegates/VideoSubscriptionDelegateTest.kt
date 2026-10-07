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

package dev.taureg.cathode.feature.videodetails.delegates

import arrow.core.Either
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.domain.CathodeVideoDetails
import dev.taureg.cathode.core.domain.testing.FakeChannelRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoSubscriptionDelegateTest {

    private val channelRepository = FakeChannelRepository()
    private val delegate = VideoSubscriptionDelegate(channelRepository)

    @Test
    fun `toggleSubscription when unsubscribed subscribes and returns subscribed success`() = runTest {
        val details = CathodeVideoDetails(
            id = 1,
            uuid = "uuid-1",
            title = "Test",
            description = "Desc",
            durationText = "1:00",
            viewsCount = "10",
            publishedAt = "2026",
            authorName = "Author",
            authorAvatarUrl = null,
            thumbnailUrl = "thumb",
            streamUrl = "stream",
            channelHandle = "author@instance.tv",
        )

        val result = delegate.toggleSubscription(details, isCurrentlySubscribed = false)
        assertEquals(Either.Right(R.string.channel_subscribed_success), result)
        assertTrue(channelRepository.observeIsSubscribed("author@instance.tv").first())
    }

    @Test
    fun `toggleSubscription when subscribed unsubscribes and returns unsubscribed success`() = runTest {
        val details = CathodeVideoDetails(
            id = 1,
            uuid = "uuid-1",
            title = "Test",
            description = "Desc",
            durationText = "1:00",
            viewsCount = "10",
            publishedAt = "2026",
            authorName = "Author",
            authorAvatarUrl = null,
            thumbnailUrl = "thumb",
            streamUrl = "stream",
            channelHandle = "author@instance.tv",
        )

        delegate.toggleSubscription(details, isCurrentlySubscribed = false)
        assertTrue(channelRepository.observeIsSubscribed("author@instance.tv").first())

        val result = delegate.toggleSubscription(details, isCurrentlySubscribed = true)
        assertEquals(Either.Right(R.string.channel_unsubscribed_success), result)
        assertFalse(channelRepository.observeIsSubscribed("author@instance.tv").first())
    }

    @Test
    fun `observeIsSubscribed emits false for blank handle`() = runTest {
        val isSub = delegate.observeIsSubscribed(flowOf("")).first()
        assertFalse(isSub)
    }

    @Test
    fun `toggleSubscription when handle and author are blank returns Validation error`() = runTest {
        val details = CathodeVideoDetails(
            id = 1,
            uuid = "uuid-1",
            title = "Test",
            description = "Desc",
            durationText = "1:00",
            viewsCount = "10",
            publishedAt = "2026",
            authorName = "",
            authorAvatarUrl = null,
            thumbnailUrl = "thumb",
            streamUrl = "stream",
            channelHandle = null,
        )

        val result = delegate.toggleSubscription(details, isCurrentlySubscribed = false)
        assertTrue(result.isLeft())
        result.onLeft { error ->
            assertTrue(error is dev.taureg.cathode.core.common.AppError.Validation)
        }
    }
}
