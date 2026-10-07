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

import androidx.media3.common.util.UnstableApi
import arrow.core.Either
import dev.taureg.cathode.core.domain.CathodePlaylist
import dev.taureg.cathode.core.domain.CathodeVideoList
import dev.taureg.cathode.core.domain.PlaylistRepository
import dev.taureg.cathode.core.domain.VideoRepository
import dev.taureg.cathode.core.domain.usecases.video.PlaybackQueueManager
import dev.taureg.cathode.feature.videodetails.player.PlayerControllerManager
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

@androidx.annotation.OptIn(UnstableApi::class)
class PlaybackSessionCoordinatorTest {

    private val testDispatcher = StandardTestDispatcher()
    private val videoRepository: VideoRepository = mockk(relaxed = true)
    private val playlistRepository: PlaylistRepository = mockk(relaxed = true)
    private val playbackQueueManager: PlaybackQueueManager = mockk(relaxed = true)
    private val playerControllerManager: PlayerControllerManager = mockk(relaxed = true)

    private lateinit var coordinator: PlaybackSessionCoordinator

    @Before
    fun setUp() {
        coordinator = PlaybackSessionCoordinator(
            videoRepository = videoRepository,
            playlistRepository = playlistRepository,
            playbackQueueManager = playbackQueueManager,
            playerControllerManager = playerControllerManager,
            externalScope = CoroutineScope(testDispatcher),
        )
    }

    @Test
    fun `saveCurrentPlaybackPosition saves 0 if progress is over 95 percent`() = runTest(testDispatcher) {
        every { playerControllerManager.getCurrentPosition() } returns 96000L
        every { playerControllerManager.getDuration() } returns 100000L
        coEvery { videoRepository.savePlaybackPosition("uuid-1", 0L) } returns Either.Right(Unit)

        coordinator.saveCurrentPlaybackPosition("uuid-1", this)
        testScheduler.advanceUntilIdle()

        coVerify { videoRepository.savePlaybackPosition("uuid-1", 0L) }
    }

    @Test
    fun `saveCurrentPlaybackPosition saves position if progress is below 95 percent`() = runTest(testDispatcher) {
        every { playerControllerManager.getCurrentPosition() } returns 50000L
        every { playerControllerManager.getDuration() } returns 100000L
        coEvery { videoRepository.savePlaybackPosition("uuid-1", 50000L) } returns Either.Right(Unit)

        coordinator.saveCurrentPlaybackPosition("uuid-1", this)
        testScheduler.advanceUntilIdle()

        coVerify { videoRepository.savePlaybackPosition("uuid-1", 50000L) }
    }

    @Test
    fun `clearSavedPlaybackPosition saves 0L`() = runTest {
        coEvery { videoRepository.savePlaybackPosition("uuid-1", 0L) } returns Either.Right(Unit)

        coordinator.clearSavedPlaybackPosition("uuid-1")
        coVerify { videoRepository.savePlaybackPosition("uuid-1", 0L) }
    }

    @Test
    fun `detachListener calls playerControllerManager detachListener`() {
        val listener = mockk<androidx.media3.common.Player.Listener>()
        coordinator.detachListener(listener)
        verify { playerControllerManager.detachListener(listener) }
    }

    @Test
    fun `syncPlaylist sets queue when queue is empty`() = runTest {
        every { playbackQueueManager.queue } returns MutableStateFlow(emptyList())
        val video = CathodeVideoList(
            id = 1,
            uuid = "uuid-1",
            title = "Title",
            durationText = "1:00",
            viewsCount = "1",
            publishedAt = "2026",
            authorName = "Author",
            authorAvatarUrl = null,
            thumbnailUrl = "thumb",
        )
        val playlist = CathodePlaylist(
            id = 10L,
            title = "Playlist",
            description = "Playlist description",
            isLocalOnly = false,
            videoCount = 1,
            videos = listOf(video),
        )
        every { playlistRepository.observePlaylistDetails(10L) } returns flowOf(playlist)

        coordinator.syncPlaylist(10L, "uuid-1")

        verify { playbackQueueManager.setQueue(listOf(video), startUuid = "uuid-1") }
    }
}
