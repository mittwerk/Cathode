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

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import arrow.core.Either
import arrow.core.raise.catch
import arrow.core.raise.either
import dev.taureg.cathode.core.common.AppError
import dev.taureg.cathode.core.common.toAppError
import dev.taureg.cathode.core.database.CathodeDatabase
import dev.taureg.cathode.core.database.SubscriptionEntity
import dev.taureg.cathode.core.domain.CathodeChannel
import dev.taureg.cathode.core.domain.CathodeVideoList
import dev.taureg.cathode.core.domain.ChannelRepository
import dev.taureg.cathode.core.domain.SettingsRepository
import dev.taureg.cathode.core.domain.UserToken
import dev.taureg.cathode.core.network.dto.channel.SubscribeRequest
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ChannelRepositoryImpl @Inject constructor(
    private val api: PeerTubeApi,
    private val database: CathodeDatabase,
    private val settingsRepository: SettingsRepository,
) : ChannelRepository {

    override suspend fun getChannelDetails(channelHandle: String): Either<AppError, CathodeChannel> =
        either {
            val isSubscribed = catch({
                database.subscriptionDao.isSubscribed(channelHandle)
            }) { throwable ->
                raise(throwable.toAppError())
            }
            val dto = catch({
                api.getChannelDetails(channelHandle)
            }) { throwable ->
                raise(throwable.toAppError())
            }
            dto.toDomain(isSubscribed = isSubscribed)
        }

    override fun getChannelVideos(channelHandle: String): Flow<PagingData<CathodeVideoList>> {
        return Pager(
            config = PagingConfig(
                pageSize = ChannelVideosPagingSource.PAGE_SIZE,
                enablePlaceholders = false,
            ),
            pagingSourceFactory = { ChannelVideosPagingSource(api, channelHandle) }
        ).flow
    }

    override fun observeIsSubscribed(channelHandle: String): Flow<Boolean> {
        return database.subscriptionDao.observeIsSubscribed(channelHandle)
    }

    override suspend fun subscribe(channel: CathodeChannel): Either<AppError, Unit> = either {
        catch({
            database.subscriptionDao.upsert(channel.toEntity())
        }) { throwable ->
            raise(throwable.toAppError())
        }

        val token = settingsRepository.userTokenFlow.first().getOrNull()?.let(::UserToken)
        if (token != null) {
            try {
                val resp = api.subscribeToChannel(
                    request = SubscribeRequest(uri = channel.handle),
                    authorization = token.bearer,
                )
                if (!resp.status.isSuccess()) {
                    Timber.w("Remote subscribe returned status %d, kept locally", resp.status.value)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w("Failed to register subscription on remote server (%s), saved locally", e::class.simpleName)
            }
        }
    }

    override suspend fun unsubscribe(channelHandle: String): Either<AppError, Unit> = either {
        catch({
            database.subscriptionDao.delete(channelHandle)
        }) { throwable ->
            raise(throwable.toAppError())
        }

        val token = settingsRepository.userTokenFlow.first().getOrNull()?.let(::UserToken)
        if (token != null) {
            try {
                val resp = api.unsubscribeFromChannel(
                    uri = channelHandle,
                    authorization = token.bearer,
                )
                if (!resp.status.isSuccess()) {
                    Timber.w("Remote unsubscribe returned status %d, removed locally", resp.status.value)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w("Failed to delete subscription on remote server (%s), removed locally", e::class.simpleName)
            }
        }
    }

    override fun observeSubscriptions(): Flow<List<CathodeChannel>> {
        return database.subscriptionDao.observeAll().map { list ->
            list.map { it.toDomain() }
        }
    }

    override suspend fun syncSubscriptions(): Either<AppError, Unit> = either {
        val token = settingsRepository.userTokenFlow.first().getOrNull()?.let(::UserToken)
        if (token != null) {
            val collected = mutableListOf<SubscriptionEntity>()
            var start = 0
            while (start < MAX_SUBSCRIPTIONS_SYNC) {
                val response = catch({
                    api.getUserSubscriptions(
                        start = start,
                        count = SUBSCRIPTIONS_PAGE_SIZE,
                        authorization = token.bearer,
                    )
                }) { throwable ->
                    raise(throwable.toAppError())
                }

                val pageItems = response.data
                collected.addAll(
                    pageItems.mapNotNull { it.channel }.map { channelDto ->
                        channelDto.toDomain(isSubscribed = true).toEntity()
                    }
                )
                start += pageItems.size

                val total = response.total
                val reachedEnd = pageItems.isEmpty() ||
                    (total != null && total > 0 && start >= total) ||
                    pageItems.size < SUBSCRIPTIONS_PAGE_SIZE
                if (reachedEnd) break
            }

            if (collected.isNotEmpty()) {
                catch({
                    database.subscriptionDao.upsertAll(collected)
                }) { throwable ->
                    raise(throwable.toAppError())
                }
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun getSubscriptionVideos(): Flow<PagingData<CathodeVideoList>> {
        return combine(
            database.subscriptionDao.observeAll()
                .map { list -> list.map { it.channelHandle } }
                .distinctUntilChanged(),
            settingsRepository.userTokenFlow.distinctUntilChanged(),
            settingsRepository.instanceUrlFlow.distinctUntilChanged(),
        ) { _, _, _ -> Unit }
            .flatMapLatest {
                Pager(
                    config = PagingConfig(
                        pageSize = 15,
                        initialLoadSize = 45,
                        prefetchDistance = 5,
                        enablePlaceholders = false,
                    ),
                    pagingSourceFactory = {
                        SubscriptionVideosPagingSource(
                            api = api,
                            subscriptionDao = database.subscriptionDao,
                            settingsRepository = settingsRepository,
                        )
                    },
                ).flow
            }
    }

    private companion object {
        const val SUBSCRIPTIONS_PAGE_SIZE = 100
        const val MAX_SUBSCRIPTIONS_SYNC = 2000
    }
}
