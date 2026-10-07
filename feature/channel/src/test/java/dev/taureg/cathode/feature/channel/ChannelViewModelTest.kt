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

package dev.taureg.cathode.feature.channel

import app.cash.turbine.test
import dev.taureg.cathode.core.domain.CathodeChannel
import dev.taureg.cathode.core.domain.CathodeVideoList
import dev.taureg.cathode.core.domain.testing.FakeChannelRepository
import dev.taureg.cathode.core.domain.testing.FakePlaylistRepository
import dev.taureg.cathode.core.domain.testing.FakeSettingsRepository
import dev.taureg.cathode.core.domain.testing.FakeVideoRepository
import dev.taureg.cathode.core.domain.usecases.playlist.AddVideoToPlaylistUseCase
import dev.taureg.cathode.core.domain.usecases.video.PlaybackQueueManager
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
@OptIn(ExperimentalCoroutinesApi::class)
class ChannelViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val channelRepository = FakeChannelRepository()
    private val playlistRepository = FakePlaylistRepository()
    private val videoRepository = FakeVideoRepository()
    private val settingsRepository = FakeSettingsRepository()
    private val playbackQueueManager = PlaybackQueueManager()
    private val addVideoToPlaylistUseCase =
        AddVideoToPlaylistUseCase(playlistRepository, videoRepository)

    private lateinit var viewModel: ChannelViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)

        channelRepository.channelsMap["peertube"] = CathodeChannel(
            id = 1,
            name = "peertube",
            displayName = "PeerTube Channel",
            description = "Channel description",
            avatarUrl = "avatar.png",
            bannerUrl = "banner.png",
            followersCount = 42,
        )

        viewModel = ChannelViewModel(
            channelRepository = channelRepository,
            playbackQueueManager = playbackQueueManager,
            addVideoToPlaylistUseCase = addVideoToPlaylistUseCase,
            settingsRepository = settingsRepository,
        )
        testDispatcher.scheduler.advanceUntilIdle()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `loadChannel updates state with channel details and not subscribed initially`() = runTest(testDispatcher) {
        viewModel.container.stateFlow.test {
            awaitItem().channel shouldBe null

            viewModel.loadChannel("peertube")
            advanceUntilIdle()

            var state = awaitItem()
            while (state.isLoading || state.channel == null) {
                state = awaitItem()
            }
            state.isLoading.shouldBeFalse()
            state.channel.name shouldBe "peertube"
            state.channel.displayName shouldBe "PeerTube Channel"
            state.isSubscribed.shouldBeFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `toggleSubscription from unsubscribed calls subscribe and emits ShowMessage`() = runTest(testDispatcher) {
        viewModel.loadChannel("peertube")
        advanceUntilIdle()

        viewModel.container.sideEffectFlow.test {
            viewModel.toggleSubscription()
            advanceUntilIdle()

            val effect = awaitItem()
            effect.shouldBeInstanceOf<ChannelSideEffect.ShowMessage>()
        }

        channelRepository.observeIsSubscribed("peertube").test {
            awaitItem().shouldBeTrue()
        }
    }

    @Test
    fun `toggleSubscription from subscribed calls unsubscribe and emits ShowMessage`() = runTest(testDispatcher) {
        val channel = channelRepository.channelsMap["peertube"]!!
        channelRepository.subscribe(channel)

        viewModel.loadChannel("peertube")
        advanceUntilIdle()

        viewModel.container.stateFlow.value.isSubscribed.shouldBeTrue()

        viewModel.container.sideEffectFlow.test {
            viewModel.toggleSubscription()
            advanceUntilIdle()

            val effect = awaitItem()
            effect.shouldBeInstanceOf<ChannelSideEffect.ShowMessage>()
        }

        channelRepository.observeIsSubscribed("peertube").test {
            awaitItem().shouldBeFalse()
        }
    }

    @Test
    fun `onVideoClick updates playback queue and emits NavigateToVideo`() = runTest(testDispatcher) {
        val video = CathodeVideoList(
            id = 1,
            uuid = "uuid-1",
            title = "Video 1",
            thumbnailUrl = "thumb.png",
            authorName = "Author",
            authorAvatarUrl = null,
            durationText = "10:00",
            viewsCount = "100",
            publishedAt = "2026-01-01",
        )

        viewModel.container.sideEffectFlow.test {
            viewModel.onVideoClick("uuid-1", listOf(video))
            advanceUntilIdle()

            val effect = awaitItem()
            effect shouldBe ChannelSideEffect.NavigateToVideo("uuid-1")
            playbackQueueManager.queue.value.shouldContainExactly(video)
        }
    }
}
