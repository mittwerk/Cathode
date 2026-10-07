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
import dev.taureg.cathode.core.domain.CathodeChannel
import dev.taureg.cathode.core.domain.CathodeVideoList
import dev.taureg.cathode.core.domain.ChannelRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

class FakeChannelRepository : ChannelRepository {
    var shouldFail: Boolean = false
    var errorToReturn: AppError = AppError.NetworkError("Fake channel error")

    val channelsMap = mutableMapOf<String, CathodeChannel>()
    val channelVideosMap = mutableMapOf<String, List<CathodeVideoList>>()

    private val subscriptionsFlow = MutableStateFlow<Map<String, CathodeChannel>>(emptyMap())

    override suspend fun getChannelDetails(channelHandle: String): Either<AppError, CathodeChannel> {
        if (shouldFail) return Either.Left(errorToReturn)
        val channel = channelsMap[channelHandle]
            ?: return Either.Left(AppError.NotFoundError(message = "Channel not found"))
        val isSub = subscriptionsFlow.value.containsKey(channelHandle)
        return Either.Right(channel.copy(isSubscribed = isSub))
    }

    override fun getChannelVideos(channelHandle: String): Flow<PagingData<CathodeVideoList>> {
        val videos = channelVideosMap[channelHandle].orEmpty()
        return flowOf(PagingData.from(videos))
    }

    override fun observeIsSubscribed(channelHandle: String): Flow<Boolean> {
        return subscriptionsFlow.map { map ->
            map.containsKey(channelHandle) || map.containsKey(channelHandle.substringBefore('@'))
        }
    }

    override suspend fun subscribe(channel: CathodeChannel): Either<AppError, Unit> {
        if (shouldFail) return Either.Left(errorToReturn)
        val updated = channel.copy(isSubscribed = true)
        subscriptionsFlow.value =
            subscriptionsFlow.value + (channel.handle to updated) + (channel.name to updated)
        return Either.Right(Unit)
    }

    override suspend fun unsubscribe(channelHandle: String): Either<AppError, Unit> {
        if (shouldFail) return Either.Left(errorToReturn)
        val shortName = channelHandle.substringBefore('@')
        subscriptionsFlow.value = subscriptionsFlow.value - channelHandle - shortName
        return Either.Right(Unit)
    }

    override fun observeSubscriptions(): Flow<List<CathodeChannel>> {
        return subscriptionsFlow.map { it.values.toList() }
    }

    val subscriptionVideos = MutableStateFlow<List<CathodeVideoList>>(emptyList())

    override fun getSubscriptionVideos(): Flow<PagingData<CathodeVideoList>> {
        return subscriptionVideos.map { PagingData.from(it) }
    }

    override suspend fun syncSubscriptions(): Either<AppError, Unit> {
        if (shouldFail) return Either.Left(errorToReturn)
        return Either.Right(Unit)
    }

    fun isSubscribed(channelHandle: String): Boolean =
        subscriptionsFlow.value.containsKey(channelHandle) ||
                subscriptionsFlow.value.containsKey(channelHandle.substringBefore('@'))
}
