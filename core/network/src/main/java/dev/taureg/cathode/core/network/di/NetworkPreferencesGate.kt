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

package dev.taureg.cathode.core.network.di

import arrow.core.None
import arrow.core.Option
import dev.taureg.cathode.core.common.ApplicationScope
import dev.taureg.cathode.core.domain.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds

/**
 * Ensures initial network preferences (`useTor` and `instanceUrl`) have been loaded from disk
 * before any OkHttp interceptor, ProxySelector, or DNS lookup acts on in-memory StateFlow defaults.
 */
@Singleton
class NetworkPreferencesGate @Inject constructor(
    settingsRepository: SettingsRepository,
    @ApplicationScope scope: CoroutineScope,
) {
    private val initialUseTor = CompletableDeferred<Boolean>()
    private val initialInstanceUrl = CompletableDeferred<Option<String>>()

    @Volatile
    private var useTorSynced = false

    @Volatile
    private var instanceUrlSynced = false

    init {
        scope.launch {
            val resolved = try {
                settingsRepository.useTorFlow.first()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
            initialUseTor.complete(resolved)
        }
        scope.launch {
            val resolved = try {
                settingsRepository.instanceUrlFlow.first()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                None
            }
            initialInstanceUrl.complete(resolved)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun resolveUseTor(liveFlow: StateFlow<Boolean>): Boolean {
        if (useTorSynced) return liveFlow.value

        val initial = if (initialUseTor.isCompleted) {
            initialUseTor.getCompleted()
        } else {
            runBlocking { initialUseTor.await() }
        }

        if (initial && !liveFlow.value) {
            runBlocking {
                withTimeoutOrNull(SYNC_TIMEOUT) {
                    liveFlow.first { it }
                }
            }
            useTorSynced = true
            return if (liveFlow.value) true else initial
        }

        useTorSynced = true
        return liveFlow.value
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun resolveInstanceUrl(liveFlow: StateFlow<Option<String>>): Option<String> {
        if (instanceUrlSynced) return liveFlow.value

        val initial = if (initialInstanceUrl.isCompleted) {
            initialInstanceUrl.getCompleted()
        } else {
            runBlocking { initialInstanceUrl.await() }
        }

        if (initial.isSome() && liveFlow.value.isNone()) {
            runBlocking {
                withTimeoutOrNull(SYNC_TIMEOUT) {
                    liveFlow.first { it.isSome() }
                }
            }
            instanceUrlSynced = true
            return if (liveFlow.value.isSome()) liveFlow.value else initial
        }

        instanceUrlSynced = true
        return liveFlow.value
    }

    private companion object {
        val SYNC_TIMEOUT = 3.seconds
    }
}
