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

package dev.taureg.cathode.data.proxy

import dev.taureg.cathode.core.domain.TorState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import java.net.ProxySelector
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Abstraction over network proxy configuration.
 * The :app module depends on this interface only.
 * The concrete implementation lives in the :tor module.
 */
interface ProxyManager {
    /** The current state of the proxy connection. */
    val torState: StateFlow<TorState>

    /** Returns the [ProxySelector] to be used by OkHttpClient. */
    fun proxySelector(): ProxySelector

    /** Starts the underlying proxy service. No-op if already running. */
    fun start()

    /** Stops the underlying proxy service. No-op if already stopped. */
    fun stop()

    /** Waits until the proxy is ready to accept connections, or times out. */
    suspend fun awaitReady(timeout: Duration = 60.seconds): Boolean

    /** A flow that emits when the proxy encounters a fatal error and gives up. */
    val fatalErrors: Flow<Throwable>
}

