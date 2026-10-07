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

import androidx.paging.ExperimentalPagingApi
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.map
import androidx.room.withTransaction
import arrow.core.Either
import arrow.core.raise.catch
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.fx.coroutines.parZip
import arrow.resilience.Schedule
import arrow.resilience.retry
import dev.taureg.cathode.core.common.AppError
import dev.taureg.cathode.core.common.toAppError
import dev.taureg.cathode.core.database.CathodeDatabase
import dev.taureg.cathode.core.database.VideoEntity
import dev.taureg.cathode.core.database.toDomain
import dev.taureg.cathode.core.database.toEntity
import dev.taureg.cathode.core.domain.CathodeVideoDetails
import dev.taureg.cathode.core.domain.CathodeVideoList
import dev.taureg.cathode.core.domain.SearchFilter
import dev.taureg.cathode.core.domain.SettingsRepository
import dev.taureg.cathode.core.domain.UserToken
import dev.taureg.cathode.core.domain.VideoRating
import dev.taureg.cathode.core.domain.VideoRepository
import dev.taureg.cathode.core.network.dto.rating.RatingRequest
import dev.taureg.cathode.core.network.dto.videodetails.VideoDetails
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.ResponseException
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.milliseconds

@Singleton
class VideoRepositoryImpl @Inject constructor(
    private val api: PeerTubeApi,
    private val database: CathodeDatabase,
    private val settingsRepository: SettingsRepository,
) : VideoRepository {

    private val retrySchedule = Schedule
        .exponential<Throwable>(250.milliseconds)
        .and(Schedule.recurs(3))
        .doWhile { error, _ -> error.isRetryableNetworkFailure() }

    private fun Throwable.isRetryableNetworkFailure(): Boolean = when (this) {
        is CancellationException -> false
        is TimeoutCancellationException,
        is HttpRequestTimeoutException,
        is IOException -> true
        is ResponseException -> response.status.value in 500..599
        else -> false
    }

    @OptIn(ExperimentalPagingApi::class)
    override fun getTrendingVideos(): Flow<PagingData<CathodeVideoList>> =
        Pager(
            config = PagingConfig(
                pageSize = PAGE_SIZE,
                initialLoadSize = PAGE_SIZE * 3,
                prefetchDistance = 5,
                enablePlaceholders = false,
            ),
            remoteMediator = VideoRemoteMediator(
                api = api,
                database = database,
            ),
            pagingSourceFactory = { database.videoDao.pagingSource() },
        ).flow.map { pagingData ->
            pagingData.map { it.toDomain() }
        }

    override fun observeVideoDetails(uuid: String): Flow<CathodeVideoDetails?> =
        database.videoDetailsDao.observeVideoDetails(uuid).map { it?.toDomain() }

    override suspend fun refreshVideoDetails(uuid: String): Either<AppError, Unit> = either {
        catch({
            val details = retrySchedule.retry { api.getVideoDetails(uuid) }
            persistVideoDetails(uuid, details)
        }) { throwable ->
            raise(throwable.toAppError())
        }
    }

    override suspend fun refreshVideoDetailsWithRelated(uuid: String): Either<AppError, Unit> =
        either {
            catch({
                parZip(
                    { retrySchedule.retry { api.getVideoDetails(uuid) } },
                    {
                        try {
                            retrySchedule.retry { api.getRelatedVideos(uuid) }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            null
                        }
                    },
                ) { details, relatedResponse ->
                    database.withTransaction {
                        persistVideoDetailsInternal(uuid, details)
                        relatedResponse?.data?.let { relatedList ->
                            val entities = relatedList.map { it.toEntity() }
                            database.videoDao.upsertAll(entities)
                        }
                    }
                }
            }) { throwable ->
                raise(throwable.toAppError())
            }
        }

    private suspend fun persistVideoDetails(uuid: String, details: VideoDetails) {
        database.withTransaction {
            persistVideoDetailsInternal(uuid, details)
        }
    }

    private suspend fun persistVideoDetailsInternal(uuid: String, details: VideoDetails) {
        val existingDetails = database.videoDetailsDao.getVideoDetails(uuid)
        val existingPosition = existingDetails?.playbackPosition ?: 0L
        val existingLastWatched = existingDetails?.lastWatchedAt ?: 0L

        val domainDetails = details.toDomain().let {
            if (it.uuid.isEmpty()) it.copy(uuid = uuid) else it
        }.copy(
            playbackPosition = existingPosition,
            lastWatchedAt = existingLastWatched
        )

        database.videoDetailsDao.upsertVideoDetails(domainDetails.toEntity())
        database.videoDao.upsertVideo(
            VideoEntity(
                uuid = details.uuid ?: uuid,
                name = details.name ?: "Unknown",
                duration = details.duration ?: 0,
                thumbnailPath = details.thumbnailPath ?: "",
                views = details.views ?: 0L,
                publishedAt = details.publishedAt ?: "",
                channelDisplayName = details.channel?.displayName ?: "Unknown",
                channelAvatarUrl = details.channel?.avatars?.firstOrNull()?.let { it.path ?: it.fileUrl }
                    ?: details.account?.avatars?.firstOrNull()?.let { it.path ?: it.fileUrl },
                channelHandle = domainDetails.channelHandle,
            )
        )
    }

    override suspend fun savePlaybackPosition(
        uuid: String,
        positionMs: Long,
    ): Either<AppError, Unit> = either {
        catch({
            database.withTransaction {
                database.videoDetailsDao.updatePlaybackPosition(uuid, positionMs)
                database.videoDetailsDao.updateLastWatched(uuid, System.currentTimeMillis())
            }
        }) { throwable ->
            raise(throwable.toAppError())
        }
    }

    override suspend fun getPlaybackPosition(uuid: String): Either<AppError, Long> = either {
        catch({
            database.videoDetailsDao.getPlaybackPosition(uuid) ?: 0L
        }) { throwable ->
            raise(throwable.toAppError())
        }
    }

    override fun observeWatchHistory(): Flow<List<CathodeVideoDetails>> =
        database.videoDetailsDao.observeWatchHistory().map { list ->
            list.map { it.toDomain() }
        }

    override suspend fun updateLastWatched(uuid: String, timestamp: Long): Either<AppError, Unit> =
        either {
            catch({
                database.videoDetailsDao.updateLastWatched(uuid, timestamp)
            }) { throwable ->
                raise(throwable.toAppError())
            }
        }

    override suspend fun removeFromWatchHistory(uuid: String): Either<AppError, Unit> = either {
        catch({
            database.videoDetailsDao.removeFromWatchHistory(uuid)
        }) { throwable ->
            raise(throwable.toAppError())
        }
    }

    override suspend fun clearWatchHistory(): Either<AppError, Unit> = either {
        catch({
            database.videoDetailsDao.clearWatchHistory()
        }) { throwable ->
            raise(throwable.toAppError())
        }
    }

    override suspend fun getRelatedVideos(
        uuid: String,
        start: Int,
        count: Int,
    ): Either<AppError, List<CathodeVideoList>> =
        either {
            catch({
                retrySchedule.retry { api.getRelatedVideos(uuid, start, count) }.data.mapNotNull {
                    it.toDomainOrNull()
                }
            }) { throwable ->
                raise(throwable.toAppError())
            }
        }

    override suspend fun checkServerConnection(): Either<AppError, Unit> = either {
        val response = catch({
            api.checkServerConfig()
        }) { throwable ->
            raise(throwable.toAppError())
        }
        ensure(response.status.isSuccess()) {
            AppError.HttpError(
                statusCode = response.status.value,
                message = "Server returned ${response.status}",
            )
        }
    }

    override fun searchVideos(
        query: String,
        filter: SearchFilter,
    ): Flow<PagingData<CathodeVideoList>> =
        Pager(
            config = PagingConfig(
                pageSize = PAGE_SIZE,
                initialLoadSize = PAGE_SIZE * 3,
                prefetchDistance = 5,
                enablePlaceholders = false,
            ),
            pagingSourceFactory = {
                SearchVideoPagingSource(
                    api = api,
                    query = query,
                    filter = filter,
                )
            },
        ).flow

    override suspend fun rateVideo(
        uuid: String,
        rating: VideoRating
    ): Either<AppError, VideoRating> = either {
        val userToken = settingsRepository.userTokenFlow.first().getOrNull()?.let(::UserToken)
            ?: raise(AppError.AuthError(message = "Authentication required to rate videos"))
        val response = catch({
            api.rateVideo(
                id = uuid,
                request = RatingRequest(rating = rating.apiValue),
                authorization = userToken.bearer,
            )
        }) { throwable ->
            raise(throwable.toAppError())
        }
        if (!response.status.isSuccess()) {
            val code = response.status.value
            if (code == 401 || code == 403) {
                raise(
                    AppError.AuthError(
                        isExpired = code == 401,
                        message = "Authentication failed ($code)",
                    )
                )
            }
            raise(
                AppError.HttpError(
                    statusCode = code,
                    message = "Failed to rate video: ${response.status}",
                )
            )
        }
        rating
    }

    override suspend fun getUserVideoRating(uuid: String): Either<AppError, VideoRating> = either {
        val userToken = settingsRepository.userTokenFlow.first().getOrNull()?.let(::UserToken)
            ?: raise(AppError.AuthError(message = "Authentication required"))
        val response = catch({
            api.getUserVideoRating(
                id = uuid,
                authorization = userToken.bearer,
            )
        }) { throwable ->
            raise(throwable.toAppError())
        }
        VideoRating.fromApiValue(response.rating)
    }

    companion object {
        private const val PAGE_SIZE = 15
    }
}