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

package dev.taureg.cathode.core.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for managing local and federated channel subscriptions.
 */
@Dao
interface SubscriptionDao {

    @Query("SELECT * FROM subscriptions ORDER BY subscribedAt DESC")
    fun observeAll(): Flow<List<SubscriptionEntity>>

    @Query("SELECT * FROM subscriptions ORDER BY subscribedAt DESC")
    suspend fun getAll(): List<SubscriptionEntity>

    /**
     * Checks subscription status using exact match, fallback handle, or wildcard-safe short-name prefix match.
     */
    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM subscriptions 
            WHERE channelHandle = :canonicalHandle 
               OR channelHandle = :fallbackHandle
               OR (instr(channelHandle, '@') > 0 AND (
                   substr(channelHandle, 1, instr(channelHandle, '@') - 1) = :canonicalHandle
                   OR substr(channelHandle, 1, instr(channelHandle, '@') - 1) = :fallbackHandle
               ))
               OR (instr(:canonicalHandle, '@') > 0 AND channelHandle = substr(:canonicalHandle, 1, instr(:canonicalHandle, '@') - 1))
               OR (instr(:fallbackHandle, '@') > 0 AND channelHandle = substr(:fallbackHandle, 1, instr(:fallbackHandle, '@') - 1))
        )
        """
    )
    fun observeIsSubscribed(
        canonicalHandle: String,
        fallbackHandle: String = canonicalHandle
    ): Flow<Boolean>

    /**
     * Checks subscription status synchronously using exact match, fallback handle, or wildcard-safe short-name prefix match.
     */
    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM subscriptions 
            WHERE channelHandle = :canonicalHandle 
               OR channelHandle = :fallbackHandle
               OR (instr(channelHandle, '@') > 0 AND (
                   substr(channelHandle, 1, instr(channelHandle, '@') - 1) = :canonicalHandle
                   OR substr(channelHandle, 1, instr(channelHandle, '@') - 1) = :fallbackHandle
               ))
               OR (instr(:canonicalHandle, '@') > 0 AND channelHandle = substr(:canonicalHandle, 1, instr(:canonicalHandle, '@') - 1))
               OR (instr(:fallbackHandle, '@') > 0 AND channelHandle = substr(:fallbackHandle, 1, instr(:fallbackHandle, '@') - 1))
        )
        """
    )
    suspend fun isSubscribed(
        canonicalHandle: String,
        fallbackHandle: String = canonicalHandle
    ): Boolean

    @Upsert
    suspend fun upsert(subscription: SubscriptionEntity)

    @Upsert
    suspend fun upsertAll(subscriptions: List<SubscriptionEntity>)

    /**
     * Deletes a subscription by its exact canonical handle or wildcard-safe short name / federated handle.
     */
    @Query(
        """
        DELETE FROM subscriptions 
        WHERE channelHandle = :channelHandle 
           OR (instr(channelHandle, '@') > 0 AND substr(channelHandle, 1, instr(channelHandle, '@') - 1) = :channelHandle)
           OR (instr(:channelHandle, '@') > 0 AND channelHandle = substr(:channelHandle, 1, instr(:channelHandle, '@') - 1))
        """
    )
    suspend fun delete(channelHandle: String)

    /**
     * Deletes a subscription matching either canonical or short handle without SQL LIKE wildcards.
     */
    @Query(
        """
        DELETE FROM subscriptions 
        WHERE channelHandle = :canonicalHandle 
           OR channelHandle = :fallbackHandle
           OR (instr(channelHandle, '@') > 0 AND (
               substr(channelHandle, 1, instr(channelHandle, '@') - 1) = :canonicalHandle
               OR substr(channelHandle, 1, instr(channelHandle, '@') - 1) = :fallbackHandle
           ))
        """
    )
    suspend fun deleteByHandles(canonicalHandle: String, fallbackHandle: String)

    @Query("DELETE FROM subscriptions")
    suspend fun clearAll()
}
