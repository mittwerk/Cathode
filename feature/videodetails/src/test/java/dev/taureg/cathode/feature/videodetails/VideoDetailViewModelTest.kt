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

package dev.taureg.cathode.feature.videodetails

import app.cash.turbine.test
import arrow.core.Either
import arrow.core.None
import arrow.core.Some
import dev.taureg.cathode.core.common.AppConstants
import dev.taureg.cathode.core.common.AppError
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.designsystem.core.UiText
import dev.taureg.cathode.core.domain.CathodeComment
import dev.taureg.cathode.core.domain.CathodePlaylist
import dev.taureg.cathode.core.domain.CathodeVideoDetails
import dev.taureg.cathode.core.domain.CathodeVideoList
import dev.taureg.cathode.core.domain.PlaylistRepository
import dev.taureg.cathode.core.domain.SettingsRepository
import dev.taureg.cathode.core.domain.VideoQuality
import dev.taureg.cathode.core.domain.VideoRating
import dev.taureg.cathode.core.domain.VideoRepository
import dev.taureg.cathode.core.domain.testing.FakeChannelRepository
import dev.taureg.cathode.core.domain.testing.FakeCommentRepository
import dev.taureg.cathode.core.domain.usecases.playlist.AddVideoToPlaylistUseCase
import dev.taureg.cathode.core.domain.usecases.video.PlaybackQueueManager
import dev.taureg.cathode.feature.videodetails.player.PlayerControllerManager
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
@OptIn(ExperimentalCoroutinesApi::class)
class VideoDetailViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private val videoRepository: VideoRepository = mockk()
    private var commentRepository = FakeCommentRepository()
    private var channelRepository = FakeChannelRepository()
    private val settingsRepository: SettingsRepository = mockk(relaxed = true)
    private val playlistRepository: PlaylistRepository =
        mockk(relaxed = true)
    private val addVideoToPlaylistUseCase: AddVideoToPlaylistUseCase = mockk(relaxed = true)
    private val playbackQueueManager: PlaybackQueueManager = mockk(relaxed = true)
    private val playerControllerManager: PlayerControllerManager = mockk(relaxed = true)

    private fun createViewModel(
        scope: CoroutineScope = CoroutineScope(testDispatcher)
    ): VideoDetailViewModel =
        VideoDetailViewModel(
            videoRepository,
            commentRepository,
            channelRepository,
            settingsRepository,
            playlistRepository,
            addVideoToPlaylistUseCase,
            playbackQueueManager,
            playerControllerManager,
            externalScope = scope
        )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        commentRepository = FakeCommentRepository()
        channelRepository = FakeChannelRepository()

        every { playerControllerManager.player } returns MutableStateFlow(
            null
        )
        every { settingsRepository.instanceUrlFlow } returns flowOf(None)
        every { settingsRepository.userTokenFlow } returns flowOf(None)
        every { playbackQueueManager.queue } returns MutableStateFlow(
            emptyList()
        )
        coEvery { videoRepository.getRelatedVideos(any()) } returns Either.Right(emptyList())
        coEvery { videoRepository.updateLastWatched(any(), any()) } returns Either.Right(Unit)
        coEvery { videoRepository.savePlaybackPosition(any(), any()) } returns Either.Right(Unit)
        coEvery { videoRepository.getUserVideoRating(any()) } returns Either.Right(VideoRating.NONE)
        coEvery {
            playerControllerManager.preparePlayer(
                url = any(),
                startPositionMs = any(),
                playbackSpeed = any(),
                listener = any(),
                activeVideo = any(),
                mediaTitle = any(),
                mediaArtist = any(),
                artworkUri = any(),
            )
        } returns true
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        unmockkAll()
    }

    private fun TestCoroutineScheduler.idleAll() {
        repeat(3) {
            ShadowLooper.idleMainLooper()
            advanceUntilIdle()
            Thread.sleep(5)
            ShadowLooper.idleMainLooper()
            advanceUntilIdle()
        }
    }

    @Test
    fun `loadVideo success loads details and prepares stream URL`() =
        runTest {
            val videoUuid = "video-123"
            val dummyDetails = CathodeVideoDetails(
                id = 1,
                uuid = videoUuid,
                title = "Test Video",
                description = "Description",
                durationText = "10:00",
                viewsCount = "100",
                publishedAt = "2026-01-01",
                authorName = "Author",
                authorAvatarUrl = null,
                thumbnailUrl = "thumb.jpg",
                streamUrl = "/static/streaming-playlists/hls/123/master.m3u8"
            )

            every { videoRepository.observeVideoDetails(videoUuid) } returns flowOf(dummyDetails)
            coEvery { videoRepository.refreshVideoDetails(videoUuid) } returns Either.Right(Unit)

            val viewModel = createViewModel()
            testScheduler.idleAll()

            viewModel.container.stateFlow.test {
                awaitItem() // Initial

                viewModel.loadVideo(videoUuid)
                testScheduler.idleAll()

                val loadingState = awaitItem()
                assertEquals(true, loadingState.isLoading)

                val successState = awaitItem()
                assertEquals(false, successState.isLoading)
                assertEquals(videoUuid, successState.videoDetails?.uuid)
                assertEquals(
                    "${AppConstants.BASE_URL.removeSuffix("/")}/static/streaming-playlists/hls/123/master.m3u8",
                    successState.streamUrl
                )
            }
        }

    @Test
    fun `loadVideo failure sets error in state and posts side effect`() =
        runTest {
            val videoUuid = "video-err"
            val appError = AppError.NetworkError("Network error")

            every { videoRepository.observeVideoDetails(videoUuid) } returns flowOf(null)
            coEvery { videoRepository.refreshVideoDetails(videoUuid) } returns Either.Left(appError)

            val viewModel = createViewModel()
            testScheduler.idleAll()

            viewModel.container.sideEffectFlow.test {
                viewModel.loadVideo(videoUuid)
                testScheduler.idleAll()

                val sideEffect = awaitItem()
                assertTrue(sideEffect is VideoDetailSideEffect.ShowError)
            }
        }

    @Test
    fun `loadVideo stops and clears previous player before loading new video`() =
        runTest {
            val videoUuid = "video-456"
            val dummyDetails = CathodeVideoDetails(
                id = 2,
                uuid = videoUuid,
                title = "Video 2",
                description = "Desc",
                durationText = "5:00",
                viewsCount = "50",
                publishedAt = "2026-01-01",
                authorName = "Author",
                authorAvatarUrl = null,
                thumbnailUrl = "thumb.jpg",
                streamUrl = "/static/streaming-playlists/hls/456/master.m3u8"
            )

            every { videoRepository.observeVideoDetails(videoUuid) } returns flowOf(dummyDetails)
            coEvery { videoRepository.refreshVideoDetails(videoUuid) } returns Either.Right(Unit)

            val viewModel = createViewModel()
            testScheduler.idleAll()

            viewModel.container.stateFlow.test {
                awaitItem() // initial

                viewModel.loadVideo(videoUuid)
                testScheduler.idleAll()

                awaitItem() // loading
                awaitItem() // loaded

                // pause() вместо stop() — stop() вызывал IllegalStateException в MediaCodecAudioRenderer
                verify(atLeast = 1) { playerControllerManager.pause() }
                verify(atLeast = 1) { playerControllerManager.clearMediaItems() }
            }
        }

    @Test
    fun `playNext loads next video from playbackQueueManager`() =
        runTest {
            val currentUuid = "video-current"
            val nextUuid = "video-next"

            val currentDetails = CathodeVideoDetails(
                id = 1,
                uuid = currentUuid,
                title = "Current",
                description = "",
                durationText = "1:00",
                viewsCount = "1",
                publishedAt = "2026-01-01",
                authorName = "Author",
                authorAvatarUrl = null,
                thumbnailUrl = "",
                streamUrl = "/stream/current.m3u8"
            )
            val nextDetails = CathodeVideoDetails(
                id = 2,
                uuid = nextUuid,
                title = "Next",
                description = "",
                durationText = "2:00",
                viewsCount = "2",
                publishedAt = "2026-01-01",
                authorName = "Author",
                authorAvatarUrl = null,
                thumbnailUrl = "",
                streamUrl = "/stream/next.m3u8"
            )

            val nextVideoItem = CathodeVideoList(
                id = 2,
                uuid = nextUuid,
                title = "Next",
                authorName = "Author",
                authorAvatarUrl = null,
                thumbnailUrl = "",
                viewsCount = "2",
                publishedAt = "2026-01-01",
                durationText = "2:00"
            )

            every { videoRepository.observeVideoDetails(currentUuid) } returns flowOf(currentDetails)
            every { videoRepository.observeVideoDetails(nextUuid) } returns flowOf(nextDetails)
            coEvery { videoRepository.refreshVideoDetails(any()) } returns Either.Right(Unit)
            every { playbackQueueManager.getNextVideo(currentUuid) } returns nextVideoItem

            val viewModel = createViewModel()
            testScheduler.idleAll()

            viewModel.container.stateFlow.test {
                awaitItem() // Initial

                viewModel.loadVideo(currentUuid)
                testScheduler.idleAll()

                awaitItem() // loading
                val currentLoaded = awaitItem() // current loaded
                assertEquals(currentUuid, currentLoaded.videoDetails?.uuid)

                viewModel.playNext()
                testScheduler.idleAll()

                awaitItem() // loading next
                val nextLoaded = awaitItem() // next loaded
                assertEquals(nextUuid, nextLoaded.videoDetails?.uuid)
            }
        }

    @Test
    fun `playPrevious loads previous video from playbackQueueManager`() =
        runTest {
            val currentUuid = "video-current"
            val prevUuid = "video-prev"

            val currentDetails = CathodeVideoDetails(
                id = 2,
                uuid = currentUuid,
                title = "Current",
                description = "",
                durationText = "1:00",
                viewsCount = "1",
                publishedAt = "2026-01-01",
                authorName = "Author",
                authorAvatarUrl = null,
                thumbnailUrl = "",
                streamUrl = "/stream/current.m3u8"
            )
            val prevDetails = CathodeVideoDetails(
                id = 1,
                uuid = prevUuid,
                title = "Prev",
                description = "",
                durationText = "2:00",
                viewsCount = "2",
                publishedAt = "2026-01-01",
                authorName = "Author",
                authorAvatarUrl = null,
                thumbnailUrl = "",
                streamUrl = "/stream/prev.m3u8"
            )

            val prevVideoItem = CathodeVideoList(
                id = 1,
                uuid = prevUuid,
                title = "Prev",
                authorName = "Author",
                authorAvatarUrl = null,
                thumbnailUrl = "",
                viewsCount = "2",
                publishedAt = "2026-01-01",
                durationText = "2:00"
            )

            every { videoRepository.observeVideoDetails(currentUuid) } returns flowOf(currentDetails)
            every { videoRepository.observeVideoDetails(prevUuid) } returns flowOf(prevDetails)
            coEvery { videoRepository.refreshVideoDetails(any()) } returns Either.Right(Unit)
            every { playbackQueueManager.getPreviousVideo(currentUuid) } returns prevVideoItem

            val viewModel = createViewModel()
            testScheduler.idleAll()

            viewModel.container.stateFlow.test {
                awaitItem() // Initial

                viewModel.loadVideo(currentUuid)
                testScheduler.idleAll()

                awaitItem() // loading
                val currentLoaded = awaitItem() // current loaded
                assertEquals(currentUuid, currentLoaded.videoDetails?.uuid)

                viewModel.playPrevious()
                testScheduler.idleAll()

                awaitItem() // loading prev
                val prevLoaded = awaitItem() // prev loaded
                assertEquals(prevUuid, prevLoaded.videoDetails?.uuid)
            }
        }

    @Test
    fun `addToWatchLater triggers addVideoToPlaylistUseCase and posts side effect`() = runTest {
        val videoUuid = "test-uuid"
        val dummyDetails = CathodeVideoDetails(
            id = 1,
            uuid = videoUuid,
            title = "Title",
            description = "Desc",
            durationText = "10:00",
            viewsCount = "100",
            publishedAt = "2026-01-01",
            authorName = "Author",
            authorAvatarUrl = null,
            thumbnailUrl = "thumb.jpg",
            streamUrl = "/static/streaming-playlists/hls/123/master.m3u8"
        )

        every { videoRepository.observeVideoDetails(videoUuid) } returns flowOf(dummyDetails)
        coEvery { videoRepository.refreshVideoDetails(videoUuid) } returns Either.Right(Unit)
        coEvery { addVideoToPlaylistUseCase(1L, videoUuid) } returns Either.Right(Unit)

        val viewModel = createViewModel()
        testScheduler.idleAll()

        viewModel.container.stateFlow.test {
            awaitItem() // Initial

            viewModel.loadVideo(videoUuid)
            testScheduler.idleAll()

            awaitItem() // loading
            val loaded = awaitItem() // loaded
            assertEquals(videoUuid, loaded.videoDetails?.uuid)

            viewModel.container.sideEffectFlow.test {
                viewModel.addToWatchLater()
                testScheduler.idleAll()

                val sideEffect = awaitItem()
                assertTrue(sideEffect is VideoDetailSideEffect.ShowMessage)
            }
        }
    }

    @Test
    fun `addToWatchLater with specific uuid adds related video directly`() = runTest {
        val relatedUuid = "related-uuid-999"
        coEvery {
            addVideoToPlaylistUseCase(
                PlaylistRepository.WATCH_LATER_PLAYLIST_ID,
                relatedUuid
            )
        } returns Either.Right(Unit)

        val viewModel = createViewModel()
        testScheduler.idleAll()

        viewModel.container.sideEffectFlow.test {
            viewModel.addToWatchLater(relatedUuid)
            testScheduler.idleAll()

            val sideEffect = awaitItem()
            assertTrue(sideEffect is VideoDetailSideEffect.ShowMessage)
            coVerify {
                addVideoToPlaylistUseCase(
                    PlaylistRepository.WATCH_LATER_PLAYLIST_ID,
                    relatedUuid
                )
            }
        }
    }

    @Test
    fun `loadVideo with playlistId populates playbackQueueManager when queue is empty`() = runTest {
        val videoUuid = "video-p1"
        val playlistId = 42L
        val playlistVideos = listOf(
            CathodeVideoList(
                id = 1,
                uuid = videoUuid,
                title = "Video 1",
                thumbnailUrl = "",
                authorName = "Author",
                authorAvatarUrl = null,
                durationText = "1:00",
                viewsCount = "10",
                publishedAt = "2026-01-01"
            )
        )

        val dummyPlaylist = CathodePlaylist(
            id = playlistId,
            title = "My Playlist",
            description = null,
            isLocalOnly = false,
            videoCount = 1,
            videos = playlistVideos
        )

        every { videoRepository.observeVideoDetails(videoUuid) } returns flowOf(null)
        coEvery { videoRepository.refreshVideoDetails(videoUuid) } returns Either.Right(Unit)
        every { playlistRepository.observePlaylistDetails(playlistId) } returns flowOf(dummyPlaylist)
        every { playbackQueueManager.queue } returns MutableStateFlow(
            emptyList()
        )

        val viewModel = createViewModel()
        testScheduler.idleAll()

        viewModel.container.stateFlow.test {
            awaitItem() // initial

            viewModel.loadVideo(videoUuid, playlistId)
            testScheduler.idleAll()

            val loading = awaitItem()
            assertTrue(loading.isLoading)

            testScheduler.idleAll()

            verify { playbackQueueManager.setQueue(playlistVideos, startUuid = videoUuid) }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `loadVideo with playbackPosition over 3000ms auto-seeks without showing dialog`() =
        runTest {
            val videoUuid = "video-resume"
            val dummyDetails = CathodeVideoDetails(
                id = 1,
                uuid = videoUuid,
                title = "Test Video",
                description = "Description",
                durationText = "10:00",
                viewsCount = "100",
                publishedAt = "2026-01-01",
                authorName = "Author",
                authorAvatarUrl = null,
                thumbnailUrl = "thumb.jpg",
                streamUrl = "/stream.m3u8",
                playbackPosition = 45000L
            )

            every { videoRepository.observeVideoDetails(videoUuid) } returns flowOf(dummyDetails)
            coEvery { videoRepository.refreshVideoDetails(videoUuid) } returns Either.Right(Unit)

            val viewModel = createViewModel()
            testScheduler.idleAll()

            viewModel.container.stateFlow.test {
                awaitItem() // Initial

                viewModel.loadVideo(videoUuid)
                testScheduler.idleAll()

                awaitItem() // Loading
                val loadedState = awaitItem()
                // Диалог не показывается — авто-перемотка выполняется автоматически
                assertEquals(false, loadedState.showResumePrompt)
                assertEquals(null, loadedState.resumePositionMs)
                // setMediaItem с начальной позицией должен быть вызван автоматически
                coVerify {
                    playerControllerManager.preparePlayer(
                        url = any(),
                        startPositionMs = 45000L,
                        playbackSpeed = any(),
                        listener = any(),
                        activeVideo = any(),
                        mediaTitle = any(),
                        mediaArtist = any(),
                        artworkUri = any(),
                    )
                }
            }
        }

    @Test
    fun `resumePlayback is no-op since auto-seek handles position on load`() = runTest {
        val videoUuid = "video-resume-action"
        val dummyDetails = CathodeVideoDetails(
            id = 1,
            uuid = videoUuid,
            title = "Test Video",
            description = "Description",
            durationText = "10:00",
            viewsCount = "100",
            publishedAt = "2026-01-01",
            authorName = "Author",
            authorAvatarUrl = null,
            thumbnailUrl = "thumb.jpg",
            streamUrl = "/stream.m3u8",
            playbackPosition = 60000L
        )

        every { videoRepository.observeVideoDetails(videoUuid) } returns flowOf(dummyDetails)
        coEvery { videoRepository.refreshVideoDetails(videoUuid) } returns Either.Right(Unit)

        val viewModel = createViewModel()
        testScheduler.idleAll()

        viewModel.container.stateFlow.test {
            awaitItem() // Initial

            viewModel.loadVideo(videoUuid)
            testScheduler.idleAll()

            awaitItem() // Loading
            val loadedState = awaitItem() // Loaded
            // Диалог не показывается, позиция null — авто-сик уже прошёл
            assertEquals(false, loadedState.showResumePrompt)
            assertEquals(null, loadedState.resumePositionMs)
            // setMediaItem вызван автоматически во время загрузки
            coVerify {
                playerControllerManager.preparePlayer(
                    url = any(),
                    startPositionMs = 60000L,
                    playbackSpeed = any(),
                    listener = any(),
                    activeVideo = any(),
                    mediaTitle = any(),
                    mediaArtist = any(),
                    artworkUri = any(),
                )
            }
        }
    }

    @Test
    fun `dismissResumePrompt with clearPosition resets position in repository`() =
        runTest(testDispatcher) {
            val videoUuid = "video-dismiss-prompt"
            val dummyDetails = CathodeVideoDetails(
                id = 1,
                uuid = videoUuid,
                title = "Test Video",
                description = "Description",
                durationText = "10:00",
                viewsCount = "100",
                publishedAt = "2026-01-01",
                authorName = "Author",
                authorAvatarUrl = null,
                thumbnailUrl = "thumb.jpg",
                streamUrl = "/stream.m3u8",
                playbackPosition = 25000L
            )

            every { videoRepository.observeVideoDetails(videoUuid) } returns flowOf(dummyDetails)
            coEvery { videoRepository.refreshVideoDetails(videoUuid) } returns Either.Right(Unit)
            coEvery { videoRepository.savePlaybackPosition(videoUuid, 0L) } returns Either.Right(
                Unit
            )

            val viewModel = createViewModel(backgroundScope)
            testScheduler.idleAll()

            viewModel.container.stateFlow.test {
                awaitItem() // Initial

                viewModel.loadVideo(videoUuid)
                testScheduler.idleAll()

                awaitItem() // Loading
                val loadedState = awaitItem() // Loaded — диалог уже не показывается
                assertEquals(false, loadedState.showResumePrompt)
                assertEquals(null, loadedState.resumePositionMs)

                // dismissResumePrompt с clearPosition=true должен сохранить 0 в репозитории
                viewModel.dismissResumePrompt(clearPosition = true)
                testScheduler.idleAll()

                // Нового state emit нет (state не изменился), проверяем только side effect
                coVerify { videoRepository.savePlaybackPosition(videoUuid, 0L) }
            }
        }

    @Test
    fun `setPlaybackSpeed updates player speed and state`() = runTest {
        val viewModel = createViewModel()
        testScheduler.idleAll()

        viewModel.container.stateFlow.test {
            val initial = awaitItem()
            assertEquals(1.0f, initial.playbackSpeed)

            viewModel.setPlaybackSpeed(1.5f)
            testScheduler.idleAll()

            val updatedState = awaitItem()
            assertEquals(1.5f, updatedState.playbackSpeed)
            verify { playerControllerManager.setPlaybackSpeed(1.5f) }
        }
    }

    @Test
    fun `saveCurrentPlaybackPosition saves position to repository`() = runTest {
        val videoUuid = "video-save-pos"
        val dummyDetails = CathodeVideoDetails(
            id = 1,
            uuid = videoUuid,
            title = "Test Video",
            description = "Description",
            durationText = "10:00",
            viewsCount = "100",
            publishedAt = "2026-01-01",
            authorName = "Author",
            authorAvatarUrl = null,
            thumbnailUrl = "thumb.jpg",
            streamUrl = "/stream.m3u8"
        )

        every { videoRepository.observeVideoDetails(videoUuid) } returns flowOf(dummyDetails)
        coEvery { videoRepository.refreshVideoDetails(videoUuid) } returns Either.Right(Unit)
        coEvery {
            videoRepository.savePlaybackPosition(
                videoUuid,
                any()
            )
        } returns Either.Right(Unit)
        every { playerControllerManager.getCurrentPosition() } returns 12000L
        every { playerControllerManager.getDuration() } returns 60000L

        val viewModel = createViewModel()
        testScheduler.idleAll()

        viewModel.container.stateFlow.test {
            awaitItem() // Initial

            viewModel.loadVideo(videoUuid)
            testScheduler.idleAll()

            awaitItem() // Loading
            awaitItem() // Loaded

            viewModel.saveCurrentPlaybackPosition()
            testScheduler.idleAll()

            coVerify { videoRepository.savePlaybackPosition(videoUuid, 12000L) }
        }
    }

    @Test
    fun `setVideoQuality updates selected quality and available qualities`() = runTest {
        val viewModel = createViewModel()
        testScheduler.idleAll()

        val qAuto = VideoQuality(0, "Auto", isSelected = true)
        val q720 = VideoQuality(720, "720p", isSelected = false)
        val q1080 = VideoQuality(1080, "1080p", isSelected = false)

        viewModel.container.stateFlow.test {
            awaitItem() // Initial

            viewModel.intent {
                reduce {
                    state.copy(
                        availableQualities = listOf(qAuto, q720, q1080),
                        selectedQuality = qAuto
                    )
                }
            }
            testScheduler.idleAll()
            awaitItem()

            viewModel.setVideoQuality(q720)
            testScheduler.idleAll()

            val updated = awaitItem()
            assertEquals(720, updated.selectedQuality?.height)
            assertTrue(updated.selectedQuality?.isSelected == true)
            assertEquals(true, updated.availableQualities.find { it.height == 720 }?.isSelected)
            assertEquals(false, updated.availableQualities.find { it.height == 0 }?.isSelected)
        }
    }

    @Test
    fun `seekBy seeks player position within valid duration bounds`() = runTest {
        val viewModel = createViewModel()
        testScheduler.idleAll()

        viewModel.seekBy(10000L)
        verify { playerControllerManager.seekBy(10000L) }

        viewModel.seekBy(-20000L)
        verify { playerControllerManager.seekBy(-20000L) }
    }

    @Test
    fun `loadVideo updates lastWatchedAt timestamp in repository`() = runTest {
        val videoUuid = "video-history-test"
        val dummyDetails = CathodeVideoDetails(
            id = 1,
            uuid = videoUuid,
            title = "History Test Video",
            description = "Description",
            durationText = "10:00",
            viewsCount = "100",
            publishedAt = "2026-01-01",
            authorName = "Author",
            authorAvatarUrl = null,
            thumbnailUrl = "thumb.jpg",
            streamUrl = "/stream.m3u8"
        )

        every { videoRepository.observeVideoDetails(videoUuid) } returns flowOf(dummyDetails)
        coEvery { videoRepository.refreshVideoDetails(videoUuid) } returns Either.Right(Unit)

        val viewModel = createViewModel()
        testScheduler.idleAll()

        viewModel.container.stateFlow.test {
            awaitItem() // Initial

            viewModel.loadVideo(videoUuid)
            testScheduler.idleAll()

            awaitItem() // Loading
            awaitItem() // Loaded

            coVerify { videoRepository.updateLastWatched(videoUuid, any()) }
        }
    }

    @Test
    fun `loadVideo preserves playback queue in state`() = runTest {
        val videoUuid = "video-queue-1"
        val queueItem1 = CathodeVideoList(
            id = 1,
            uuid = videoUuid,
            title = "Queue Video 1",
            durationText = "10:00",
            viewsCount = "100",
            publishedAt = "2026-01-01",
            thumbnailUrl = "thumb1.jpg",
            authorName = "Author 1",
            authorAvatarUrl = null
        )
        val queueItem2 = CathodeVideoList(
            id = 2,
            uuid = "video-queue-2",
            title = "Queue Video 2",
            durationText = "5:00",
            viewsCount = "200",
            publishedAt = "2026-01-01",
            thumbnailUrl = "thumb2.jpg",
            authorName = "Author 2",
            authorAvatarUrl = null
        )
        val initialQueue = listOf(queueItem1, queueItem2)
        every { playbackQueueManager.queue } returns MutableStateFlow(
            initialQueue
        )

        val dummyDetails = CathodeVideoDetails(
            id = 1,
            uuid = videoUuid,
            title = "Queue Video 1",
            description = "Desc",
            durationText = "10:00",
            viewsCount = "100",
            publishedAt = "2026-01-01",
            authorName = "Author 1",
            authorAvatarUrl = null,
            thumbnailUrl = "thumb1.jpg",
            streamUrl = "/stream.m3u8"
        )
        every { videoRepository.observeVideoDetails(videoUuid) } returns flowOf(dummyDetails)
        coEvery { videoRepository.refreshVideoDetails(videoUuid) } returns Either.Right(Unit)

        val viewModel = createViewModel()
        testScheduler.idleAll()

        viewModel.container.stateFlow.test {
            val initial = awaitItem()
            assertEquals(initialQueue, initial.queue)

            viewModel.loadVideo(videoUuid)
            testScheduler.idleAll()

            val loadingState = awaitItem()
            assertEquals(true, loadingState.isLoading)
            assertEquals(videoUuid, loadingState.currentVideoUuid)
            assertEquals(initialQueue, loadingState.queue)

            val loadedState = awaitItem()
            assertEquals(false, loadedState.isLoading)
            assertEquals(initialQueue, loadedState.queue)
        }
    }

    @Test
    fun `onCommentTextChanged updates state with entered text`() = runTest {
        val viewModel = createViewModel()
        testScheduler.idleAll()

        viewModel.container.stateFlow.test {
            val initial = awaitItem()
            assertEquals("", initial.commentInputText)

            viewModel.onCommentTextChanged("Hello world")
            testScheduler.idleAll()

            val updated = awaitItem()
            assertEquals("Hello world", updated.commentInputText)
        }
    }

    @Test
    fun `postComment with blank text posts ShowError side effect`() = runTest {
        val viewModel = createViewModel()
        val videoUuid = "test-video-uuid"
        val dummyDetails = CathodeVideoDetails(
            id = 1,
            uuid = videoUuid,
            title = "Video Title",
            description = "Desc",
            durationText = "10:00",
            viewsCount = "100",
            publishedAt = "2026-01-01",
            authorName = "Author",
            authorAvatarUrl = null,
            thumbnailUrl = "thumb.jpg",
            streamUrl = "/stream.m3u8"
        )
        every { videoRepository.observeVideoDetails(videoUuid) } returns flowOf(dummyDetails)
        coEvery { videoRepository.refreshVideoDetails(videoUuid) } returns Either.Right(Unit)

        viewModel.loadVideo(videoUuid)
        testScheduler.idleAll()

        viewModel.container.sideEffectFlow.test {
            viewModel.onCommentTextChanged("   ")
            viewModel.postComment()
            testScheduler.idleAll()

            val sideEffect = awaitItem()
            assertTrue(sideEffect is VideoDetailSideEffect.ShowError)
            val errorMsg = (sideEffect as VideoDetailSideEffect.ShowError).message
            assertTrue(errorMsg is UiText.StringResource)
            assertEquals(R.string.comment_empty_error, (errorMsg as UiText.StringResource).resId)
        }
    }

    @Test
    fun `postComment successfully posts comment and clears input`() = runTest {
        every { settingsRepository.userTokenFlow } returns flowOf(Some("mock-token"))
        val viewModel = createViewModel()
        val videoUuid = "test-video-uuid"
        val dummyDetails = CathodeVideoDetails(
            id = 1,
            uuid = videoUuid,
            title = "Video Title",
            description = "Desc",
            durationText = "10:00",
            viewsCount = "100",
            publishedAt = "2026-01-01",
            authorName = "Author",
            authorAvatarUrl = null,
            thumbnailUrl = "thumb.jpg",
            streamUrl = "/stream.m3u8"
        )
        every { videoRepository.observeVideoDetails(videoUuid) } returns flowOf(dummyDetails)
        coEvery { videoRepository.refreshVideoDetails(videoUuid) } returns Either.Right(Unit)

        viewModel.loadVideo(videoUuid)
        testScheduler.idleAll()

        viewModel.container.sideEffectFlow.test {
            viewModel.onCommentTextChanged("Great video!")
            viewModel.postComment()
            testScheduler.idleAll()

            val sideEffect = awaitItem()
            assertTrue(sideEffect is VideoDetailSideEffect.ShowMessage)
            val successMsg = (sideEffect as VideoDetailSideEffect.ShowMessage).message
            assertTrue(successMsg is UiText.StringResource)
            assertEquals(R.string.comment_success, (successMsg as UiText.StringResource).resId)
        }

        assertEquals("", viewModel.container.stateFlow.value.commentInputText)
        assertEquals(false, viewModel.container.stateFlow.value.isPostingComment)
        val postedComments = commentRepository.getStoredComments(videoUuid)
        assertEquals(1, postedComments.size)
        assertEquals(videoUuid, postedComments.first().videoUuid)
        assertEquals("Great video!", postedComments.first().text)
    }

    @Test
    fun `postComment when not logged in emits RequireAuth side effect without calling repository`() = runTest {
        val viewModel = createViewModel()
        val videoUuid = "test-video-uuid"
        val dummyDetails = CathodeVideoDetails(
            id = 1,
            uuid = videoUuid,
            title = "Video Title",
            description = "Desc",
            durationText = "10:00",
            viewsCount = "100",
            publishedAt = "2026-01-01",
            authorName = "Author",
            authorAvatarUrl = null,
            thumbnailUrl = "thumb.jpg",
            streamUrl = "/stream.m3u8"
        )
        every { videoRepository.observeVideoDetails(videoUuid) } returns flowOf(dummyDetails)
        coEvery { videoRepository.refreshVideoDetails(videoUuid) } returns Either.Right(Unit)

        viewModel.loadVideo(videoUuid)
        testScheduler.idleAll()

        viewModel.container.sideEffectFlow.test {
            viewModel.onCommentTextChanged("Valid comment")
            viewModel.postComment()
            testScheduler.idleAll()

            val sideEffect = awaitItem()
            assertTrue(sideEffect is VideoDetailSideEffect.RequireAuth)
            val errorMsg = (sideEffect as VideoDetailSideEffect.RequireAuth).message
            assertTrue(errorMsg is UiText.StringResource)
            assertEquals(R.string.comment_auth_required, (errorMsg as UiText.StringResource).resId)
        }

        assertEquals(false, viewModel.container.stateFlow.value.isPostingComment)
        assertEquals(0, commentRepository.getStoredComments(videoUuid).size)
    }

    @Test
    fun `postComment with AuthError emits comment_auth_required error`() = runTest {
        every { settingsRepository.userTokenFlow } returns flowOf(Some("mock-token"))
        val viewModel = createViewModel()
        val videoUuid = "test-video-uuid"
        val dummyDetails = CathodeVideoDetails(
            id = 1,
            uuid = videoUuid,
            title = "Video Title",
            description = "Desc",
            durationText = "10:00",
            viewsCount = "100",
            publishedAt = "2026-01-01",
            authorName = "Author",
            authorAvatarUrl = null,
            thumbnailUrl = "thumb.jpg",
            streamUrl = "/stream.m3u8"
        )
        every { videoRepository.observeVideoDetails(videoUuid) } returns flowOf(dummyDetails)
        coEvery { videoRepository.refreshVideoDetails(videoUuid) } returns Either.Right(Unit)

        commentRepository.shouldFail = true
        commentRepository.errorToReturn =
            AppError.AuthError(isExpired = false, message = "Unauthorized")

        viewModel.loadVideo(videoUuid)
        testScheduler.idleAll()

        viewModel.container.sideEffectFlow.test {
            viewModel.onCommentTextChanged("Valid comment")
            viewModel.postComment()
            testScheduler.idleAll()

            val sideEffect = awaitItem()
            assertTrue(sideEffect is VideoDetailSideEffect.RequireAuth)
            val errorMsg = (sideEffect as VideoDetailSideEffect.RequireAuth).message
            assertTrue(errorMsg is UiText.StringResource)
            assertEquals(R.string.comment_auth_required, (errorMsg as UiText.StringResource).resId)
        }

        assertEquals(false, viewModel.container.stateFlow.value.isPostingComment)
    }

    @Test
    fun `deleteComment successfully calls repository and posts ShowMessage side effect`() =
        runTest {
            val viewModel = createViewModel()
            val videoUuid = "test-video-uuid"
            val dummyDetails = CathodeVideoDetails(
                id = 1,
                uuid = videoUuid,
                title = "Video Title",
                description = "Desc",
                durationText = "10:00",
                viewsCount = "100",
                publishedAt = "2026-01-01",
                authorName = "Author",
                authorAvatarUrl = null,
                thumbnailUrl = "thumb.jpg",
                streamUrl = "/stream.m3u8"
            )
            every { videoRepository.observeVideoDetails(videoUuid) } returns flowOf(dummyDetails)
            coEvery { videoRepository.refreshVideoDetails(videoUuid) } returns Either.Right(Unit)

            val initialComment = CathodeComment(
                id = 42,
                text = "To be deleted",
                threadId = 42,
                inReplyToCommentId = null,
                videoId = 1,
                videoUuid = videoUuid,
                createdAt = "2026-09-22T18:00:00Z",
                isDeleted = false,
                totalReplies = 0,
                accountName = "user",
                accountDisplayName = "User",
                accountAvatarUrl = null,
            )
            commentRepository.setComments(videoUuid, listOf(initialComment))

            viewModel.loadVideo(videoUuid)
            testScheduler.idleAll()

            viewModel.container.sideEffectFlow.test {
                viewModel.deleteComment(42)
                testScheduler.idleAll()

                val sideEffect = awaitItem()
                assertTrue(sideEffect is VideoDetailSideEffect.ShowMessage)
                val msg = (sideEffect as VideoDetailSideEffect.ShowMessage).message
                assertTrue(msg is UiText.StringResource)
                assertEquals(R.string.comment_deleted_success, (msg as UiText.StringResource).resId)
            }

            assertEquals(0, commentRepository.getStoredComments(videoUuid).size)
        }

    @Test
    fun `deleteComment with failure posts ShowError side effect`() = runTest {
        val viewModel = createViewModel()
        val videoUuid = "test-video-uuid"
        val dummyDetails = CathodeVideoDetails(
            id = 1,
            uuid = videoUuid,
            title = "Video Title",
            description = "Desc",
            durationText = "10:00",
            viewsCount = "100",
            publishedAt = "2026-01-01",
            authorName = "Author",
            authorAvatarUrl = null,
            thumbnailUrl = "thumb.jpg",
            streamUrl = "/stream.m3u8"
        )
        every { videoRepository.observeVideoDetails(videoUuid) } returns flowOf(dummyDetails)
        coEvery { videoRepository.refreshVideoDetails(videoUuid) } returns Either.Right(Unit)

        commentRepository.shouldFail = true
        commentRepository.errorToReturn = AppError.HttpError(
            statusCode = 403,
            message = "You are not authorized to delete this comment"
        )

        viewModel.loadVideo(videoUuid)
        testScheduler.idleAll()

        viewModel.container.sideEffectFlow.test {
            viewModel.deleteComment(42)
            testScheduler.idleAll()

            val sideEffect = awaitItem()
            assertTrue(sideEffect is VideoDetailSideEffect.ShowError)
            val errorMsg = (sideEffect as VideoDetailSideEffect.ShowError).message
            val stringRes = errorMsg as UiText.StringResource
            assertEquals(R.string.error_server, stringRes.resId)
            assertEquals(403, stringRes.args.firstOrNull())
        }
    }

    @Test
    fun `deleteComment with AuthError emits comment_auth_required error`() = runTest {
        val viewModel = createViewModel()
        val videoUuid = "test-video-uuid"
        val dummyDetails = CathodeVideoDetails(
            id = 1,
            uuid = videoUuid,
            title = "Video Title",
            description = "Desc",
            durationText = "10:00",
            viewsCount = "100",
            publishedAt = "2026-01-01",
            authorName = "Author",
            authorAvatarUrl = null,
            thumbnailUrl = "thumb.jpg",
            streamUrl = "/stream.m3u8"
        )
        every { videoRepository.observeVideoDetails(videoUuid) } returns flowOf(dummyDetails)
        coEvery { videoRepository.refreshVideoDetails(videoUuid) } returns Either.Right(Unit)

        commentRepository.shouldFail = true
        commentRepository.errorToReturn =
            AppError.AuthError(isExpired = false, message = "Unauthorized")

        viewModel.loadVideo(videoUuid)
        testScheduler.idleAll()

        viewModel.container.sideEffectFlow.test {
            viewModel.deleteComment(42)
            testScheduler.idleAll()

            val sideEffect = awaitItem()
            assertTrue(sideEffect is VideoDetailSideEffect.RequireAuth)
            val errorMsg = (sideEffect as VideoDetailSideEffect.RequireAuth).message
            val stringRes = errorMsg as UiText.StringResource
            assertEquals(R.string.comment_auth_required, stringRes.resId)
        }
    }

    @Test
    fun `toggleLike when not logged in emits video_rate_auth_required error`() = runTest {
        val viewModel = createViewModel()
        val videoUuid = "test-video-uuid"
        val dummyDetails = CathodeVideoDetails(
            id = 1,
            uuid = videoUuid,
            title = "Video Title",
            description = "Desc",
            durationText = "10:00",
            viewsCount = "100",
            publishedAt = "2026-01-01",
            authorName = "Author",
            authorAvatarUrl = null,
            thumbnailUrl = "thumb.jpg",
            streamUrl = "/stream.m3u8",
            likes = 10,
            dislikes = 2,
        )
        every { videoRepository.observeVideoDetails(videoUuid) } returns flowOf(dummyDetails)
        coEvery { videoRepository.refreshVideoDetails(videoUuid) } returns Either.Right(Unit)

        viewModel.loadVideo(videoUuid)
        testScheduler.idleAll()

        viewModel.container.sideEffectFlow.test {
            viewModel.toggleLike()
            testScheduler.idleAll()

            val sideEffect = awaitItem()
            assertTrue(sideEffect is VideoDetailSideEffect.RequireAuth)
            val errorMsg = (sideEffect as VideoDetailSideEffect.RequireAuth).message
            val stringRes = errorMsg as UiText.StringResource
            assertEquals(R.string.video_rate_auth_required, stringRes.resId)
        }
    }

    @Test
    fun `toggleLike when logged in toggles like and updates count optimistically`() = runTest {
        every { settingsRepository.userTokenFlow } returns flowOf(Some("mock-token"))
        val viewModel = createViewModel()
        val videoUuid = "test-video-uuid"
        val dummyDetails = CathodeVideoDetails(
            id = 1,
            uuid = videoUuid,
            title = "Video Title",
            description = "Desc",
            durationText = "10:00",
            viewsCount = "100",
            publishedAt = "2026-01-01",
            authorName = "Author",
            authorAvatarUrl = null,
            thumbnailUrl = "thumb.jpg",
            streamUrl = "/stream.m3u8",
            likes = 5,
            dislikes = 1,
        )
        every { videoRepository.observeVideoDetails(videoUuid) } returns flowOf(dummyDetails)
        coEvery { videoRepository.refreshVideoDetails(videoUuid) } returns Either.Right(Unit)
        coEvery { videoRepository.getUserVideoRating(videoUuid) } returns Either.Right(VideoRating.NONE)
        coEvery { videoRepository.rateVideo(videoUuid, VideoRating.LIKE) } returns Either.Right(
            VideoRating.LIKE
        )
        coEvery { videoRepository.rateVideo(videoUuid, VideoRating.NONE) } returns Either.Right(
            VideoRating.NONE
        )

        viewModel.loadVideo(videoUuid)
        testScheduler.idleAll()

        viewModel.container.stateFlow.test {
            val initialState = awaitItem()
            assertEquals(VideoRating.NONE, initialState.userRating)
            assertEquals(5L, initialState.likesCount)

            viewModel.toggleLike()
            testScheduler.idleAll()

            val likedState = awaitItem()
            assertEquals(VideoRating.LIKE, likedState.userRating)
            assertEquals(6L, likedState.likesCount)

            viewModel.toggleLike()
            testScheduler.idleAll()

            val unlikedState = awaitItem()
            assertEquals(VideoRating.NONE, unlikedState.userRating)
            assertEquals(5L, unlikedState.likesCount)
        }
    }

    @Test
    fun `toggleDislike when logged in toggles dislike and updates count`() = runTest {
        every { settingsRepository.userTokenFlow } returns flowOf(Some("mock-token"))
        val viewModel = createViewModel()
        val videoUuid = "test-video-uuid"
        val dummyDetails = CathodeVideoDetails(
            id = 1,
            uuid = videoUuid,
            title = "Video Title",
            description = "Desc",
            durationText = "10:00",
            viewsCount = "100",
            publishedAt = "2026-01-01",
            authorName = "Author",
            authorAvatarUrl = null,
            thumbnailUrl = "thumb.jpg",
            streamUrl = "/stream.m3u8",
            likes = 5,
            dislikes = 1,
        )
        every { videoRepository.observeVideoDetails(videoUuid) } returns flowOf(dummyDetails)
        coEvery { videoRepository.refreshVideoDetails(videoUuid) } returns Either.Right(Unit)
        coEvery { videoRepository.getUserVideoRating(videoUuid) } returns Either.Right(VideoRating.NONE)
        coEvery { videoRepository.rateVideo(videoUuid, VideoRating.DISLIKE) } returns Either.Right(
            VideoRating.DISLIKE
        )

        viewModel.loadVideo(videoUuid)
        testScheduler.idleAll()

        viewModel.container.stateFlow.test {
            val initialState = awaitItem()
            assertEquals(VideoRating.NONE, initialState.userRating)
            assertEquals(1L, initialState.dislikesCount)

            viewModel.toggleDislike()
            testScheduler.idleAll()

            val dislikedState = awaitItem()
            assertEquals(VideoRating.DISLIKE, dislikedState.userRating)
            assertEquals(2L, dislikedState.dislikesCount)
        }
    }

    @Test
    fun `startReplyToComment and cancelReply manage reply state`() = runTest {
        val viewModel = createViewModel()
        val comment = CathodeComment(
            id = 42,
            text = "Nice video",
            threadId = 42,
            inReplyToCommentId = null,
            videoId = 1,
            videoUuid = "uuid",
            createdAt = "2026-01-01",
            isDeleted = false,
            totalReplies = 0,
            accountName = "alice",
            accountDisplayName = "Alice",
            accountAvatarUrl = null,
        )

        viewModel.container.stateFlow.test {
            val s0 = awaitItem()
            assertEquals(null, s0.replyingToComment)

            viewModel.startReplyToComment(comment)
            testScheduler.idleAll()

            val s1 = awaitItem()
            assertEquals(comment, s1.replyingToComment)

            viewModel.cancelReply()
            testScheduler.idleAll()

            val s2 = awaitItem()
            assertEquals(null, s2.replyingToComment)
        }
    }

    @Test
    fun `postComment when replyingToComment is set calls postCommentReply and clears reply state`() =
        runTest {
            every { settingsRepository.userTokenFlow } returns flowOf(Some("mock-token"))
            val viewModel = createViewModel()
            val videoUuid = "test-video-uuid"
            val dummyDetails = CathodeVideoDetails(
                id = 1,
                uuid = videoUuid,
                title = "Video Title",
                description = "Desc",
                durationText = "10:00",
                viewsCount = "100",
                publishedAt = "2026-01-01",
                authorName = "Author",
                authorAvatarUrl = null,
                thumbnailUrl = "thumb.jpg",
                streamUrl = "/stream.m3u8"
            )
            every { videoRepository.observeVideoDetails(videoUuid) } returns flowOf(dummyDetails)
            coEvery { videoRepository.refreshVideoDetails(videoUuid) } returns Either.Right(Unit)

            val parentComment = CathodeComment(
                id = 101,
                text = "Great point",
                threadId = 101,
                inReplyToCommentId = null,
                videoId = 1,
                videoUuid = videoUuid,
                createdAt = "2026-01-01",
                isDeleted = false,
                totalReplies = 0,
                accountName = "bob",
                accountDisplayName = "Bob",
                accountAvatarUrl = null,
            )

            viewModel.loadVideo(videoUuid)
            testScheduler.idleAll()

            viewModel.startReplyToComment(parentComment)
            viewModel.onCommentTextChanged("Thanks Bob!")
            testScheduler.idleAll()

            viewModel.container.sideEffectFlow.test {
                viewModel.postComment()
                testScheduler.idleAll()

                val sideEffect = awaitItem()
                assertTrue(sideEffect is VideoDetailSideEffect.ShowMessage)
                val msg =
                    (sideEffect as VideoDetailSideEffect.ShowMessage).message as UiText.StringResource
                assertEquals(R.string.comment_reply_success, msg.resId)
            }

            val state = viewModel.container.stateFlow.value
            assertEquals("", state.commentInputText)
            assertEquals(null, state.replyingToComment)
            val stored = commentRepository.getStoredComments(videoUuid)
            assertTrue(stored.any { it.inReplyToCommentId == 101 && it.text == "Thanks Bob!" })
        }

    @Test
    fun `toggleChannelSubscription subscribes when not subscribed and emits success message`() =
        runTest {
            val videoUuid = "sub-test-uuid"
            val testDetails = CathodeVideoDetails(
                id = 1,
                uuid = videoUuid,
                title = "Test Video",
                description = "Description",
                durationText = "10:00",
                viewsCount = "100",
                publishedAt = "2026-01-01",
                authorName = "Blender Channel",
                authorAvatarUrl = null,
                thumbnailUrl = "thumb.jpg",
                streamUrl = "https://peertube.example/stream.mp4",
                channelHandle = "blender_channel@video.blender.org",
            )

            every { videoRepository.observeVideoDetails(videoUuid) } returns flowOf(testDetails)
            coEvery { videoRepository.refreshVideoDetails(videoUuid) } returns Either.Right(Unit)

            val viewModel = createViewModel()
            viewModel.loadVideo(videoUuid)
            testScheduler.idleAll()

            assertEquals(false, viewModel.container.stateFlow.value.isSubscribed)

            viewModel.container.sideEffectFlow.test {
                viewModel.toggleChannelSubscription()
                testScheduler.idleAll()

                val sideEffect = awaitItem()
                assertTrue(sideEffect is VideoDetailSideEffect.ShowMessage)
                val msg =
                    (sideEffect as VideoDetailSideEffect.ShowMessage).message as UiText.StringResource
                assertEquals(R.string.channel_subscribed_success, msg.resId)
            }

            assertEquals(true, viewModel.container.stateFlow.value.isSubscribed)
            assertTrue(channelRepository.isSubscribed("blender_channel@video.blender.org"))
        }

    @Test
    fun `toggleChannelSubscription unsubscribes when subscribed and emits success message`() =
        runTest {
            val videoUuid = "unsub-test-uuid"
            val channelHandle = "blender_channel@video.blender.org"
            val testDetails = CathodeVideoDetails(
                id = 1,
                uuid = videoUuid,
                title = "Test Video",
                description = "Description",
                durationText = "10:00",
                viewsCount = "100",
                publishedAt = "2026-01-01",
                authorName = "Blender Channel",
                authorAvatarUrl = null,
                thumbnailUrl = "thumb.jpg",
                streamUrl = "https://peertube.example/stream.mp4",
                channelHandle = channelHandle,
            )

            val channel = dev.taureg.cathode.core.domain.CathodeChannel(
                name = "blender_channel",
                displayName = "Blender Channel",
                host = "video.blender.org",
            )
            channelRepository.subscribe(channel)

            every { videoRepository.observeVideoDetails(videoUuid) } returns flowOf(testDetails)
            coEvery { videoRepository.refreshVideoDetails(videoUuid) } returns Either.Right(Unit)

            val viewModel = createViewModel()
            viewModel.loadVideo(videoUuid)
            testScheduler.idleAll()

            assertEquals(true, viewModel.container.stateFlow.value.isSubscribed)

            viewModel.container.sideEffectFlow.test {
                viewModel.toggleChannelSubscription()
                testScheduler.idleAll()

                val sideEffect = awaitItem()
                assertTrue(sideEffect is VideoDetailSideEffect.ShowMessage)
                val msg =
                    (sideEffect as VideoDetailSideEffect.ShowMessage).message as UiText.StringResource
                assertEquals(R.string.channel_unsubscribed_success, msg.resId)
            }

            assertEquals(false, viewModel.container.stateFlow.value.isSubscribed)
            assertEquals(false, channelRepository.isSubscribed(channelHandle))
        }

    @Test
    fun `loadVideo with forceReload true reloads same video after player error`() = runTest {
        val videoUuid = "video-retry-1"
        val details = CathodeVideoDetails(
            id = 10,
            uuid = videoUuid,
            title = "Retry Video",
            description = "Desc",
            durationText = "5:00",
            viewsCount = "10",
            publishedAt = "2026-01-01",
            authorName = "Author",
            authorAvatarUrl = null,
            thumbnailUrl = "thumb.jpg",
            streamUrl = "/static/streaming-playlists/hls/10/master.m3u8"
        )
        val listenerSlot = io.mockk.slot<androidx.media3.common.Player.Listener>()
        coEvery {
            playerControllerManager.preparePlayer(
                url = any(),
                startPositionMs = any(),
                playbackSpeed = any(),
                listener = capture(listenerSlot),
                activeVideo = any(),
                mediaTitle = any(),
                mediaArtist = any(),
                artworkUri = any(),
            )
        } returns true

        every { videoRepository.observeVideoDetails(videoUuid) } returns flowOf(details)
        coEvery { videoRepository.refreshVideoDetails(videoUuid) } returns Either.Right(Unit)

        val viewModel = createViewModel()
        viewModel.loadVideo(videoUuid)
        testScheduler.idleAll()

        listenerSlot.captured.onPlayerError(
            androidx.media3.common.PlaybackException(
                "Decoder failed",
                null,
                androidx.media3.common.PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            )
        )
        testScheduler.idleAll()
        assertTrue(viewModel.container.stateFlow.value.error != null)

        // Calling without forceReload skips because video & streamUrl already match
        viewModel.loadVideo(videoUuid)
        testScheduler.idleAll()
        assertTrue(viewModel.container.stateFlow.value.error != null)

        // Calling with forceReload = true clears error and prepares again
        viewModel.loadVideo(videoUuid, forceReload = true)
        testScheduler.idleAll()
        assertEquals(null, viewModel.container.stateFlow.value.error)
        coVerify(exactly = 2) { videoRepository.refreshVideoDetails(videoUuid) }
        coVerify(exactly = 2) {
            playerControllerManager.preparePlayer(
                url = any(),
                startPositionMs = any(),
                playbackSpeed = any(),
                listener = any(),
                activeVideo = any(),
                mediaTitle = any(),
                mediaArtist = any(),
                artworkUri = any(),
            )
        }
    }

    @Test
    fun `onCleared detaches listener and clears callbacks without releasing player`() = runTest {
        val viewModel = createViewModel()
        viewModel.onCleared()

        verify { playerControllerManager.detachListener(any()) }
        verify { playerControllerManager.clearCallbacks() }
        verify(exactly = 0) { playerControllerManager.release() }
    }
}



