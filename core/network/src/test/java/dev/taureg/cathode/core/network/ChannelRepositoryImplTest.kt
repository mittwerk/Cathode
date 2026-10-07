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

import androidx.paging.PagingSource
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import dev.taureg.cathode.core.database.CathodeDatabase
import dev.taureg.cathode.core.domain.CathodeChannel
import dev.taureg.cathode.core.domain.testing.FakeSettingsRepository
import dev.taureg.cathode.core.network.dto.channel.ChannelDetailsDto
import dev.taureg.cathode.core.network.dto.channel.SubscriptionDto
import dev.taureg.cathode.core.network.dto.channel.SubscriptionsResponse
import dev.taureg.cathode.core.network.dto.videolist.Data
import dev.taureg.cathode.core.network.dto.videolist.VideoList
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.ktor.client.statement.HttpResponse
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ChannelRepositoryImplTest {

    private lateinit var database: CathodeDatabase
    private val api = mockk<PeerTubeApi>()
    private val settingsRepository = FakeSettingsRepository()
    private lateinit var repository: ChannelRepositoryImpl

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            CathodeDatabase::class.java
        ).allowMainThreadQueries().build()

        repository = ChannelRepositoryImpl(api, database, settingsRepository)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `getChannelDetails returns mapped channel and correctly reflects subscription status`() =
        runTest {
            val dto = ChannelDetailsDto(
                id = 12,
                name = "peertube",
                displayName = "PeerTube Official",
                description = "Channel description",
                followersCount = 42,
                host = "peertube.tv",
                url = "https://peertube.tv/c/peertube",
            )
            coEvery { api.getChannelDetails("peertube") } returns dto

            val result1 = repository.getChannelDetails("peertube")
            result1.isRight().shouldBeTrue()
            result1.getOrNull()?.isSubscribed?.shouldBeFalse()
            result1.getOrNull()?.displayName shouldBe "PeerTube Official"

            val channel = result1.getOrNull()!!
            repository.subscribe(channel)

            val result2 = repository.getChannelDetails("peertube")
            result2.isRight().shouldBeTrue()
            result2.getOrNull()?.isSubscribed?.shouldBeTrue()
        }

    @Test
    fun `subscribe saves locally for guest and syncs with api when authenticated`() = runTest {
        val dummyResponse = mockk<HttpResponse>(relaxed = true)
        coEvery { api.subscribeToChannel(any(), any()) } returns dummyResponse

        val channel = CathodeChannel(
            id = 10,
            name = "test_channel",
            displayName = "Test Channel",
            description = "Desc",
            avatarUrl = null,
            bannerUrl = null,
            followersCount = 5,
        )

        // Guest mode
        settingsRepository.setUserToken(null)
        val result = repository.subscribe(channel)
        result.isRight().shouldBeTrue()
        database.subscriptionDao.isSubscribed("test_channel").shouldBeTrue()
        coVerify(exactly = 0) { api.subscribeToChannel(any(), any()) }

        // Authenticated mode
        settingsRepository.setUserToken("auth_token_123")
        val result2 = repository.subscribe(channel)
        result2.isRight().shouldBeTrue()
        coVerify(exactly = 1) {
            api.subscribeToChannel(any(), "Bearer auth_token_123")
        }
    }

    @Test
    fun `unsubscribe deletes locally and notifies api when authenticated`() = runTest {
        val dummyResponse = mockk<HttpResponse>(relaxed = true)
        coEvery { api.unsubscribeFromChannel(any(), any()) } returns dummyResponse

        val channel = CathodeChannel(
            id = 10,
            name = "test_channel",
            displayName = "Test Channel",
            description = "Desc",
            avatarUrl = null,
            bannerUrl = null,
            followersCount = 5,
        )
        repository.subscribe(channel)
        database.subscriptionDao.isSubscribed("test_channel").shouldBeTrue()

        settingsRepository.setUserToken("auth_token_123")
        val result = repository.unsubscribe("test_channel")
        result.isRight().shouldBeTrue()
        database.subscriptionDao.isSubscribed("test_channel").shouldBeFalse()
        coVerify(exactly = 1) {
            api.unsubscribeFromChannel("test_channel", "Bearer auth_token_123")
        }
    }

    @Test
    fun `syncSubscriptions fetches remote subscriptions and saves to database`() = runTest {
        settingsRepository.setUserToken("auth_token_123")
        val dto = ChannelDetailsDto(
            id = 100,
            name = "remote_channel",
            displayName = "Remote Channel",
            followersCount = 50,
        )
        val response = SubscriptionsResponse(
            total = 1,
            data = listOf(SubscriptionDto(id = 1, channel = dto))
        )
        coEvery {
            api.getUserSubscriptions(
                start = 0,
                count = 100,
                authorization = "Bearer auth_token_123"
            )
        } returns response

        repository.syncSubscriptions().isRight().shouldBeTrue()
        database.subscriptionDao.isSubscribed("remote_channel").shouldBeTrue()

        repository.observeSubscriptions().test {
            val list = awaitItem()
            list shouldHaveSize 1
            list[0].name shouldBe "remote_channel"
        }
    }

    @Test
    fun `SubscriptionVideosPagingSource returns empty page in guest mode when no subscriptions`() =
        runTest {
            settingsRepository.setUserToken(null)
            val pagingSource =
                SubscriptionVideosPagingSource(api, database.subscriptionDao, settingsRepository)

            val result = pagingSource.load(
                PagingSource.LoadParams.Refresh(
                    key = null,
                    loadSize = 15,
                    placeholdersEnabled = false,
                )
            )

            result shouldBe PagingSource.LoadResult.Page(
                data = emptyList(),
                prevKey = null,
                nextKey = null,
            )
        }

    @Test
    fun `SubscriptionVideosPagingSource loads remote subscription videos when authenticated`() =
        runTest {
            settingsRepository.setUserToken("auth_token_123")
            val videoDto = Data(
                uuid = "uuid_1",
                name = "Subscribed Video 1",
                publishedAt = "2026-01-01T00:00:00Z",
            )
            val videoList = VideoList(
                total = 1,
                data = listOf(videoDto),
            )
            coEvery {
                api.getUserSubscriptionVideos(
                    start = 0,
                    count = 15,
                    sort = "-publishedAt",
                    authorization = "Bearer auth_token_123"
                )
            } returns videoList

            val pagingSource =
                SubscriptionVideosPagingSource(api, database.subscriptionDao, settingsRepository)
            val result = pagingSource.load(
                PagingSource.LoadParams.Refresh(
                    key = 0,
                    loadSize = 15,
                    placeholdersEnabled = false,
                )
            ) as PagingSource.LoadResult.Page

            result.data shouldHaveSize 1
            result.data[0].uuid shouldBe "uuid_1"
            result.data[0].title shouldBe "Subscribed Video 1"
        }

    @Test
    fun `syncSubscriptions paginates when total exceeds page size`() = runTest {
        settingsRepository.setUserToken("auth_token_123")
        val page1 = (1..100).map { index ->
            SubscriptionDto(
                id = index,
                channel = ChannelDetailsDto(
                    id = index,
                    name = "channel_$index",
                    displayName = "Channel $index",
                    followersCount = index,
                ),
            )
        }
        val page2 = (101..120).map { index ->
            SubscriptionDto(
                id = index,
                channel = ChannelDetailsDto(
                    id = index,
                    name = "channel_$index",
                    displayName = "Channel $index",
                    followersCount = index,
                ),
            )
        }

        coEvery {
            api.getUserSubscriptions(start = 0, count = 100, authorization = "Bearer auth_token_123")
        } returns SubscriptionsResponse(total = 120, data = page1)
        coEvery {
            api.getUserSubscriptions(start = 100, count = 100, authorization = "Bearer auth_token_123")
        } returns SubscriptionsResponse(total = 120, data = page2)

        repository.syncSubscriptions().isRight().shouldBeTrue()

        repository.observeSubscriptions().test {
            val list = awaitItem()
            list shouldHaveSize 120
            cancelAndIgnoreRemainingEvents()
        }
    }
}
