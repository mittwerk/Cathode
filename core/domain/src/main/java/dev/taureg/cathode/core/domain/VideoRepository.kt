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

package dev.taureg.cathode.core.domain

import androidx.paging.PagingData
import arrow.core.Either
import dev.taureg.cathode.core.common.AppError
import kotlinx.coroutines.flow.Flow

/**
 * Domain contract for video data access.
 * Implementations live in :core:network (or repository module).
 */
interface VideoRepository {
    fun getTrendingVideos(): Flow<PagingData<CathodeVideoList>>
    fun observeVideoDetails(uuid: String): Flow<CathodeVideoDetails?>
    suspend fun refreshVideoDetails(uuid: String): Either<AppError, Unit>
    suspend fun refreshVideoDetailsWithRelated(uuid: String): Either<AppError, Unit>
    suspend fun checkServerConnection(): Either<AppError, Unit>
    suspend fun getRelatedVideos(
        uuid: String,
        start: Int = 0,
        count: Int = 15,
    ): Either<AppError, List<CathodeVideoList>>

    suspend fun savePlaybackPosition(uuid: String, positionMs: Long): Either<AppError, Unit>
    suspend fun getPlaybackPosition(uuid: String): Either<AppError, Long>
    fun observeWatchHistory(): Flow<List<CathodeVideoDetails>>
    suspend fun updateLastWatched(
        uuid: String,
        timestamp: Long = System.currentTimeMillis()
    ): Either<AppError, Unit>

    suspend fun removeFromWatchHistory(uuid: String): Either<AppError, Unit>
    suspend fun clearWatchHistory(): Either<AppError, Unit>
    fun searchVideos(
        query: String,
        filter: SearchFilter = SearchFilter()
    ): Flow<PagingData<CathodeVideoList>>

    suspend fun rateVideo(uuid: String, rating: VideoRating): Either<AppError, VideoRating>
    suspend fun getUserVideoRating(uuid: String): Either<AppError, VideoRating>
}
