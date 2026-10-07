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

package dev.taureg.cathode.core.domain.usecases.playlist

import arrow.core.Either
import dev.taureg.cathode.core.common.AppError
import dev.taureg.cathode.core.domain.CathodePlaylist
import dev.taureg.cathode.core.domain.testing.FakePlaylistRepository
import dev.taureg.cathode.core.domain.testing.FakeVideoRepository
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

class AddVideoToPlaylistUseCaseTest {

    private lateinit var playlistRepository: FakePlaylistRepository
    private lateinit var videoRepository: FakeVideoRepository
    private lateinit var useCase: AddVideoToPlaylistUseCase

    @Before
    fun setUp() {
        playlistRepository = FakePlaylistRepository(
            initialPlaylists = listOf(
                CathodePlaylist(
                    id = 42L,
                    title = "Test Playlist",
                    description = "Test Description",
                    isLocalOnly = true,
                    videoCount = 0,
                    videos = emptyList()
                )
            )
        )
        videoRepository = FakeVideoRepository()
        useCase = AddVideoToPlaylistUseCase(
            playlistRepository = playlistRepository,
            videoRepository = videoRepository,
        )
    }

    @Test
    fun `invoke refreshes video details and returns Right on successful playlist addition`() =
        runTest {
            val playlistId = 42L
            val videoUuid = "video-test-uuid"

            val result = useCase(playlistId, videoUuid)

            result shouldBe Either.Right(Unit)
            playlistRepository.playlists[playlistId]?.videos?.any { it.uuid == videoUuid } shouldBe true
            playlistRepository.playlists[playlistId]?.videoCount shouldBe 1
        }

    @Test
    fun `invoke returns Left when playlistRepository fails to add video`() = runTest {
        val playlistId = 42L
        val videoUuid = "video-test-uuid"
        val expectedError = AppError.NetworkError("Failed to add video")

        playlistRepository.shouldFail = true
        playlistRepository.errorToReturn = expectedError

        val result = useCase(playlistId, videoUuid)

        result shouldBe Either.Left(expectedError)
    }

    @Test
    fun `invoke still calls playlistRepository even if refreshVideoDetails returns Left`() =
        runTest {
            val playlistId = 42L
            val videoUuid = "video-test-uuid"

            videoRepository.shouldFail = true
            videoRepository.errorToReturn = AppError.NetworkError("Failed to fetch details")

            val result = useCase(playlistId, videoUuid)

            result shouldBe Either.Right(Unit)
            playlistRepository.playlists[playlistId]?.videos?.any { it.uuid == videoUuid } shouldBe true
        }
}
