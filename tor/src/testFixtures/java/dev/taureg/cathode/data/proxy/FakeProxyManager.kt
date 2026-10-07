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
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import kotlin.time.Duration

class FakeProxyManager(
    initialState: TorState = TorState.DISABLED
) : ProxyManager {

    val torStateFlow = MutableStateFlow(initialState)
    override val torState: StateFlow<TorState> = torStateFlow.asStateFlow()

    private val fatalErrorsFlow = MutableSharedFlow<Throwable>(extraBufferCapacity = 1)
    override val fatalErrors: Flow<Throwable> = fatalErrorsFlow.asSharedFlow()

    var awaitReadyResult: Boolean = true
    var startCalled: Boolean = false
    var stopCalled: Boolean = false

    override fun proxySelector(): ProxySelector = object : ProxySelector() {
        override fun select(uri: URI?): List<Proxy> = listOf(Proxy.NO_PROXY)
        override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: IOException?) {}
    }

    override fun start() {
        startCalled = true
        torStateFlow.value = TorState.CONNECTED
    }

    override fun stop() {
        stopCalled = true
        torStateFlow.value = TorState.DISABLED
    }

    override suspend fun awaitReady(timeout: Duration): Boolean = awaitReadyResult

    fun emitFatalError(error: Throwable) {
        fatalErrorsFlow.tryEmit(error)
    }

    fun setState(state: TorState) {
        torStateFlow.value = state
    }
}
