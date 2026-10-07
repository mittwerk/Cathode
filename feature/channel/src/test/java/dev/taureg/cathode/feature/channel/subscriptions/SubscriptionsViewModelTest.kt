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

package dev.taureg.cathode.feature.channel.subscriptions

import app.cash.turbine.test
import dev.taureg.cathode.core.domain.CathodeChannel
import dev.taureg.cathode.core.domain.CathodeVideoList
import dev.taureg.cathode.core.domain.PlaylistRepository
import dev.taureg.cathode.core.domain.testing.FakeChannelRepository
import dev.taureg.cathode.core.domain.testing.FakePlaylistRepository
import dev.taureg.cathode.core.domain.testing.FakeSettingsRepository
import dev.taureg.cathode.core.domain.testing.FakeVideoRepository
import dev.taureg.cathode.core.domain.usecases.playlist.AddVideoToPlaylistUseCase
import dev.taureg.cathode.core.domain.usecases.video.PlaybackQueueManager
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldHaveSize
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
class SubscriptionsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val channelRepository = FakeChannelRepository()
    private val playlistRepository = FakePlaylistRepository()
    private val videoRepository = FakeVideoRepository()
    private val settingsRepository = FakeSettingsRepository()
    private val playbackQueueManager = PlaybackQueueManager()
    private val addVideoToPlaylistUseCase =
        AddVideoToPlaylistUseCase(playlistRepository, videoRepository)

    private lateinit var viewModel: SubscriptionsViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        viewModel = SubscriptionsViewModel(
            channelRepository = channelRepository,
            playbackQueueManager = playbackQueueManager,
            addVideoToPlaylistUseCase = addVideoToPlaylistUseCase,
            settingsRepository = settingsRepository,
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `observes subscriptions and reflects in state`() = runTest(testDispatcher) {
        val channel1 = CathodeChannel(
            id = 1,
            name = "channel1",
            displayName = "Channel 1",
            description = "Channel 1 description",
            avatarUrl = null,
            bannerUrl = null,
            followersCount = 10,
        )

        viewModel.container.stateFlow.test {
            awaitItem().subscriptions shouldHaveSize 0

            channelRepository.subscribe(channel1)
            advanceUntilIdle()

            val updatedState = awaitItem()
            updatedState.subscriptions shouldHaveSize 1
            updatedState.subscriptions[0].name shouldBe "channel1"
        }
    }

    @Test
    fun `onChannelClick emits NavigateToChannel side effect`() = runTest(testDispatcher) {
        viewModel.container.sideEffectFlow.test {
            viewModel.onChannelClick("channel1")
            advanceUntilIdle()

            val effect = awaitItem()
            effect.shouldBeInstanceOf<SubscriptionsSideEffect.NavigateToChannel>()
            effect.channelHandle shouldBe "channel1"
        }
    }

    @Test
    fun `onVideoClick sets queue and emits NavigateToVideo side effect`() =
        runTest(testDispatcher) {
            val video = CathodeVideoList(
                id = 1,
                uuid = "uuid_123",
                title = "Video 1",
                thumbnailUrl = "thumb.png",
                authorName = "Channel 1",
                authorAvatarUrl = null,
                durationText = "03:45",
                viewsCount = "100",
                publishedAt = "2026-01-01",
            )

            viewModel.container.sideEffectFlow.test {
                viewModel.onVideoClick("uuid_123", listOf(video))
                advanceUntilIdle()

                val effect = awaitItem()
                effect.shouldBeInstanceOf<SubscriptionsSideEffect.NavigateToVideo>()
                effect.videoUuid shouldBe "uuid_123"
                playbackQueueManager.queue.value.shouldContainExactly(video)
            }
        }

    @Test
    fun `syncSubscriptions when logged in syncs and emits message`() = runTest(testDispatcher) {
        settingsRepository.setUserToken("user_token")
        advanceUntilIdle()

        viewModel.container.sideEffectFlow.test {
            viewModel.syncSubscriptions()
            advanceUntilIdle()

            val effect = awaitItem()
            effect.shouldBeInstanceOf<SubscriptionsSideEffect.ShowMessage>()
        }
    }

    @Test
    fun `onSaveToWatchLater saves video to watch later playlist`() = runTest(testDispatcher) {
        viewModel.container.sideEffectFlow.test {
            viewModel.onSaveToWatchLater("uuid_123")
            advanceUntilIdle()

            val effect = awaitItem()
            effect.shouldBeInstanceOf<SubscriptionsSideEffect.ShowMessage>()
            val isSaved = playlistRepository.checkVideoInPlaylist(
                PlaylistRepository.WATCH_LATER_PLAYLIST_ID,
                "uuid_123"
            )
            isSaved.isRight().shouldBeTrue()
            isSaved.getOrNull()?.shouldBeTrue()
        }
    }
}
