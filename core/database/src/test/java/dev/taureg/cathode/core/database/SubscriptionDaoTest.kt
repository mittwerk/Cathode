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
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SubscriptionDaoTest {

    private lateinit var database: CathodeDatabase
    private lateinit var subscriptionDao: SubscriptionDao

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            CathodeDatabase::class.java
        ).allowMainThreadQueries().build()

        subscriptionDao = database.subscriptionDao
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `insert and observeAll returns subscriptions sorted by subscribedAt desc`() = runTest {
        val sub1 = SubscriptionEntity(
            channelHandle = "chan1",
            displayName = "Channel 1",
            avatarUrl = "avatar1.png",
            bannerUrl = "banner1.png",
            description = "Desc 1",
            followersCount = 10,
            subscribedAt = 1000L,
        )
        val sub2 = SubscriptionEntity(
            channelHandle = "chan2",
            displayName = "Channel 2",
            avatarUrl = "avatar2.png",
            bannerUrl = "banner2.png",
            description = "Desc 2",
            followersCount = 20,
            subscribedAt = 2000L,
        )

        subscriptionDao.upsert(sub1)
        subscriptionDao.upsert(sub2)

        subscriptionDao.observeAll().test {
            val list = awaitItem()
            list shouldHaveSize 2
            list[0].channelHandle shouldBe "chan2"
            list[1].channelHandle shouldBe "chan1"
        }
    }

    @Test
    fun `isSubscribed and observeIsSubscribed reflect subscription state`() = runTest {
        subscriptionDao.isSubscribed("chan1") shouldBe false

        subscriptionDao.observeIsSubscribed("chan1").test {
            awaitItem() shouldBe false

            val sub = SubscriptionEntity(
                channelHandle = "chan1",
                displayName = "Channel 1",
                avatarUrl = null,
                bannerUrl = null,
                subscribedAt = 1000L,
            )
            subscriptionDao.upsert(sub)
            awaitItem() shouldBe true

            subscriptionDao.delete("chan1")
            awaitItem() shouldBe false
        }

        subscriptionDao.isSubscribed("chan1") shouldBe false
    }

    @Test
    fun `clearAll removes all subscriptions`() = runTest {
        subscriptionDao.upsert(
            SubscriptionEntity(
                channelHandle = "chan1",
                displayName = "Channel 1",
                avatarUrl = null,
                bannerUrl = null,
            )
        )
        subscriptionDao.clearAll()
        subscriptionDao.isSubscribed("chan1") shouldBe false
    }

    @Test
    fun `getAll returns all subscriptions sorted by subscribedAt desc`() = runTest {
        subscriptionDao.upsert(
            SubscriptionEntity(
                channelHandle = "chan1",
                displayName = "Channel 1",
                avatarUrl = null,
                bannerUrl = null,
                subscribedAt = 100L,
            )
        )
        subscriptionDao.upsert(
            SubscriptionEntity(
                channelHandle = "chan2",
                displayName = "Channel 2",
                avatarUrl = null,
                bannerUrl = null,
                subscribedAt = 200L,
            )
        )

        val list = subscriptionDao.getAll()
        list shouldHaveSize 2
        list[0].channelHandle shouldBe "chan2"
        list[1].channelHandle shouldBe "chan1"
    }

    @Test
    fun `isSubscribed and delete match both federated handle and short name`() = runTest {
        subscriptionDao.upsert(
            SubscriptionEntity(
                channelHandle = "blender_channel@video.blender.org",
                displayName = "Blender",
                avatarUrl = null,
                bannerUrl = null,
                subscribedAt = 100L,
            )
        )

        // Query with full handle
        subscriptionDao.isSubscribed("blender_channel@video.blender.org") shouldBe true
        // Query with short name
        subscriptionDao.isSubscribed("blender_channel") shouldBe true

        // Delete with short name deletes full handle
        subscriptionDao.delete("blender_channel")
        subscriptionDao.isSubscribed("blender_channel@video.blender.org") shouldBe false
        subscriptionDao.isSubscribed("blender_channel") shouldBe false
    }

    @Test
    fun `wildcard characters in channel handle do not cross-match unrelated handles`() = runTest {
        subscriptionDao.upsert(
            SubscriptionEntity(
                channelHandle = "techXnews@peertube.example.com",
                displayName = "Tech X News",
                avatarUrl = null,
                bannerUrl = null,
                subscribedAt = 100L,
            )
        )

        subscriptionDao.isSubscribed("tech_news") shouldBe false
        subscriptionDao.isSubscribed("tech%") shouldBe false

        subscriptionDao.delete("tech_news")
        subscriptionDao.isSubscribed("techXnews@peertube.example.com") shouldBe true
    }
}
