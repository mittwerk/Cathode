/*
 * Copyright (c) 2025-2026 mittwerk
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

import arrow.core.Either
import dev.taureg.cathode.core.common.AppError
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.domain.CathodeChannel
import dev.taureg.cathode.core.domain.CathodeVideoDetails
import dev.taureg.cathode.core.domain.ChannelRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject

/**
 * Delegate responsible for observing and toggling channel subscriptions.
 */
class VideoSubscriptionDelegate @Inject constructor(
    private val channelRepository: ChannelRepository,
) {

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeIsSubscribed(channelHandleFlow: Flow<String?>): Flow<Boolean> {
        return channelHandleFlow
            .distinctUntilChanged()
            .flatMapLatest { handle ->
                val cleanHandle = handle?.trim()?.removePrefix("@")
                if (!cleanHandle.isNullOrBlank()) {
                    channelRepository.observeIsSubscribed(cleanHandle)
                } else {
                    flowOf(false)
                }
            }
    }

    suspend fun toggleSubscription(
        details: CathodeVideoDetails,
        isCurrentlySubscribed: Boolean,
        onChannelSubscribed: suspend (String) -> Unit = {},
    ): Either<AppError, Int> {
        val rawHandle = details.channelHandle?.takeIf { it.isNotBlank() }
            ?: details.authorName.takeIf { it.isNotBlank() }
            ?: return Either.Left(AppError.Validation("Channel handle is missing"))
        val cleanHandle = rawHandle.trim().removePrefix("@")
        if (cleanHandle.isBlank()) {
            return Either.Left(AppError.Validation("Channel handle is missing"))
        }

        return if (isCurrentlySubscribed) {
            channelRepository.unsubscribe(cleanHandle).map {
                R.string.channel_unsubscribed_success
            }
        } else {
            val (name, host) = if (cleanHandle.contains("@")) {
                cleanHandle.substringBefore("@") to cleanHandle.substringAfter("@").ifBlank { null }
            } else {
                cleanHandle to null
            }
            val channel = CathodeChannel(
                name = name,
                displayName = details.authorName.ifBlank { name },
                avatarUrl = details.authorAvatarUrl,
                host = host,
            )
            channelRepository.subscribe(channel).map {
                onChannelSubscribed(channel.handle)
                R.string.channel_subscribed_success
            }
        }
    }

    suspend fun syncChannelDetails(handle: String) {
        val cleanHandle = handle.trim().removePrefix("@")
        if (cleanHandle.isBlank()) return
        val fullChannel = channelRepository.getChannelDetails(cleanHandle).getOrNull() ?: return
        val isStillSubscribed =
            channelRepository.observeIsSubscribed(cleanHandle).first() ||
                channelRepository.observeIsSubscribed(fullChannel.handle).first()
        if (isStillSubscribed) {
            channelRepository.subscribe(fullChannel)
        }
    }
}
