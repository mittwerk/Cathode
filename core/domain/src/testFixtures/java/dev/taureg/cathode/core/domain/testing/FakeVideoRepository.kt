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

package dev.taureg.cathode.core.domain.testing

import androidx.paging.PagingData
import arrow.core.Either
import dev.taureg.cathode.core.common.AppError
import dev.taureg.cathode.core.domain.CathodeVideoDetails
import dev.taureg.cathode.core.domain.CathodeVideoList
import dev.taureg.cathode.core.domain.SearchFilter
import dev.taureg.cathode.core.domain.VideoRating
import dev.taureg.cathode.core.domain.VideoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

class FakeVideoRepository : VideoRepository {
    var shouldFail: Boolean = false
    var errorToReturn: AppError = AppError.NetworkError("Fake error")

    val videoDetailsMap = mutableMapOf<String, CathodeVideoDetails>()
    val relatedVideosMap = mutableMapOf<String, List<CathodeVideoList>>()
    val playbackPositions = mutableMapOf<String, Long>()
    val trendingVideos = mutableListOf<CathodeVideoList>()

    private val watchHistoryState = MutableStateFlow<List<CathodeVideoDetails>>(emptyList())
    val watchHistory: List<CathodeVideoDetails> get() = watchHistoryState.value

    fun setWatchHistory(history: List<CathodeVideoDetails>) {
        watchHistoryState.value = history
        history.forEach { videoDetailsMap[it.uuid] = it }
    }

    override fun getTrendingVideos(): Flow<PagingData<CathodeVideoList>> =
        flowOf(PagingData.from(trendingVideos))

    override fun observeVideoDetails(uuid: String): Flow<CathodeVideoDetails?> =
        watchHistoryState.map { videoDetailsMap[uuid] }

    override suspend fun refreshVideoDetails(uuid: String): Either<AppError, Unit> {
        if (shouldFail) return Either.Left(errorToReturn)
        return Either.Right(Unit)
    }

    override suspend fun refreshVideoDetailsWithRelated(uuid: String): Either<AppError, Unit> {
        if (shouldFail) return Either.Left(errorToReturn)
        return Either.Right(Unit)
    }

    override suspend fun checkServerConnection(): Either<AppError, Unit> {
        if (shouldFail) return Either.Left(errorToReturn)
        return Either.Right(Unit)
    }

    override suspend fun getRelatedVideos(
        uuid: String,
        start: Int,
        count: Int,
    ): Either<AppError, List<CathodeVideoList>> {
        if (shouldFail) return Either.Left(errorToReturn)
        return Either.Right(relatedVideosMap[uuid] ?: emptyList())
    }

    override suspend fun savePlaybackPosition(
        uuid: String,
        positionMs: Long,
    ): Either<AppError, Unit> {
        if (shouldFail) return Either.Left(errorToReturn)
        playbackPositions[uuid] = positionMs
        val current = videoDetailsMap[uuid]
        if (current != null) {
            videoDetailsMap[uuid] = current.copy(playbackPosition = positionMs)
        }
        return Either.Right(Unit)
    }

    override suspend fun getPlaybackPosition(uuid: String): Either<AppError, Long> {
        if (shouldFail) return Either.Left(errorToReturn)
        return Either.Right(playbackPositions[uuid] ?: 0L)
    }

    override fun observeWatchHistory(): Flow<List<CathodeVideoDetails>> =
        watchHistoryState.asStateFlow()

    override suspend fun updateLastWatched(
        uuid: String,
        timestamp: Long,
    ): Either<AppError, Unit> {
        if (shouldFail) return Either.Left(errorToReturn)
        val details = videoDetailsMap[uuid]
        if (details != null) {
            val updated = details.copy(lastWatchedAt = timestamp)
            videoDetailsMap[uuid] = updated
            val currentList = watchHistoryState.value.filter { it.uuid != uuid }
            watchHistoryState.value = listOf(updated) + currentList
        }
        return Either.Right(Unit)
    }

    override suspend fun removeFromWatchHistory(uuid: String): Either<AppError, Unit> {
        if (shouldFail) return Either.Left(errorToReturn)
        watchHistoryState.value = watchHistoryState.value.filter { it.uuid != uuid }
        return Either.Right(Unit)
    }

    override suspend fun clearWatchHistory(): Either<AppError, Unit> {
        if (shouldFail) return Either.Left(errorToReturn)
        watchHistoryState.value = emptyList()
        return Either.Right(Unit)
    }

    override fun searchVideos(
        query: String,
        filter: SearchFilter,
    ): Flow<PagingData<CathodeVideoList>> {
        val filtered = trendingVideos.filter { it.title.contains(query, ignoreCase = true) }
        return flowOf(PagingData.from(filtered))
    }

    val userRatings = mutableMapOf<String, VideoRating>()

    override suspend fun rateVideo(
        uuid: String,
        rating: VideoRating,
    ): Either<AppError, VideoRating> {
        if (shouldFail) return Either.Left(errorToReturn)
        userRatings[uuid] = rating
        return Either.Right(rating)
    }

    override suspend fun getUserVideoRating(
        uuid: String,
    ): Either<AppError, VideoRating> {
        if (shouldFail) return Either.Left(errorToReturn)
        return Either.Right(userRatings[uuid] ?: VideoRating.NONE)
    }
}
