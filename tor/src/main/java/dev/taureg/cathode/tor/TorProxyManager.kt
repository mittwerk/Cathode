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

package dev.taureg.cathode.tor

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.ServiceConnection
import android.os.IBinder
import androidx.annotation.VisibleForTesting
import androidx.core.content.ContextCompat
import arrow.core.Either
import arrow.resilience.CircuitBreaker
import arrow.resilience.CircuitBreaker.OpeningStrategy
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.taureg.cathode.core.domain.TorState
import dev.taureg.cathode.data.proxy.ProxyManager
import dev.taureg.cathode.data.proxy.UseTorFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.torproject.jni.TorService
import timber.log.Timber
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.Socket
import java.net.SocketAddress
import java.net.URI
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

internal interface TorServiceBridge {
    val socksPort: Int
    fun isCircuitEstablished(): Boolean
}

private class RealTorServiceBridge(
    private val service: TorService,
) : TorServiceBridge {
    override val socksPort: Int
        get() = service.socksPort

    override fun isCircuitEstablished(): Boolean =
        service.getInfo("status/circuit-established")?.trim() == "1"
}

@Singleton
class TorProxyManager @Inject constructor(
    @ApplicationContext private val context: Context,
    @UseTorFlow private val useTorFlow: StateFlow<Boolean>,
) : ProxyManager {

    private val _fatalErrors = Channel<Throwable>(Channel.BUFFERED)
    override val fatalErrors: Flow<Throwable> = _fatalErrors.receiveAsFlow()

    private val _torState = MutableStateFlow(TorState.DISABLED)
    override val torState: StateFlow<TorState> = _torState.asStateFlow()

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val restartMutex = Mutex()
    private val serviceLock = Any()

    @Volatile
    private var isBindingRequested: Boolean = false

    @Volatile
    private var serviceBridge: TorServiceBridge? = null

    @Volatile
    private var circuitEstablished: Boolean = false

    @Volatile
    private var activeSocksPort: Int = TOR_SOCKS_PORT

    @Volatile
    private var torProxyList: List<Proxy> = buildSocksProxyList(TOR_SOCKS_PORT)

    private val noProxyList = listOf(Proxy.NO_PROXY)

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val torService = (service as? TorService.LocalBinder)?.service
            if (torService == null) {
                Timber.tag(TAG).w("TorService connected without LocalBinder")
                onTorServiceConnected(null)
                return
            }
            onTorServiceConnected(RealTorServiceBridge(torService))
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            onTorServiceDisconnected()
        }
    }

    private val statusReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent == null) return
            val servicePkg = intent.getStringExtra(TorService.EXTRA_SERVICE_PACKAGE_NAME)
            if (servicePkg != null && servicePkg != this@TorProxyManager.context.packageName) return

            when (intent.action) {
                TorService.ACTION_STATUS -> onTorStatusBroadcast(intent.getStringExtra(TorService.EXTRA_STATUS))
                TorService.ACTION_ERROR -> onTorErrorBroadcast()
            }
        }
    }

    init {
        registerStatusReceiver()
        scope.launch {
            useTorFlow.collectLatest { useTor ->
                if (useTor) {
                    if (isTorReady()) {
                        _torState.value = TorState.CONNECTED
                    } else {
                        if (
                            !circuitEstablished &&
                            _torState.value != TorState.CONNECTED &&
                            _torState.value != TorState.ERROR
                        ) {
                            _torState.value = TorState.CONNECTING
                        }
                        start()
                    }

                    while (isActive) {
                        val isConnected = _torState.value == TorState.CONNECTED
                        delay(if (isConnected) 15.seconds else 1.seconds)

                        if (_torState.value == TorState.ERROR) continue

                        val ready = isTorReady()
                        if (ready && _torState.value != TorState.CONNECTED) {
                            _torState.value = TorState.CONNECTED
                        } else if (!ready && _torState.value == TorState.CONNECTED) {
                            _torState.value = TorState.CONNECTING
                        }
                    }
                } else {
                    _torState.value = TorState.DISABLED
                    stop()
                }
            }
        }
    }

    private val circuitBreaker: CircuitBreaker by lazy {
        CircuitBreaker(
            openingStrategy = OpeningStrategy.Count(2),
            resetTimeout = 10.seconds,
            exponentialBackoffFactor = 2.0,
            maxResetTimeout = 60.seconds,
        )
    }

    private val selector: ProxySelector = object : ProxySelector() {
        override fun select(uri: URI?): List<Proxy> =
            if (useTorFlow.value || isDarknetHost(uri?.host)) torProxyList else noProxyList

        override fun connectFailed(
            uri: URI?,
            sa: SocketAddress?,
            ioe: IOException?,
        ) {
            Timber.tag(TAG).w(ioe, "Proxy connect failed")
        }
    }

    override fun proxySelector(): ProxySelector = selector

    override fun start() {
        Timber.tag(TAG).d("Starting Tor service")
        val intent = Intent(context, TorService::class.java)
        synchronized(serviceLock) {
            if (isBindingRequested) {
                Timber.tag(TAG).d("TorService bind already requested")
                return
            }
            try {
                val bound = context.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
                if (bound) {
                    isBindingRequested = true
                } else {
                    Timber.tag(TAG).e("bindService returned false for TorService")
                    _torState.value = TorState.ERROR
                }
            } catch (e: Exception) {
                Timber.tag(TAG).e(e, "Failed to bind TorService")
                _torState.value = TorState.ERROR
            }
        }
    }

    override fun stop() {
        Timber.tag(TAG).d("Stopping Tor service")
        synchronized(serviceLock) {
            if (isBindingRequested) {
                isBindingRequested = false
                try {
                    context.unbindService(serviceConnection)
                } catch (e: Exception) {
                    Timber.tag(TAG).w(e, "Failed to unbind TorService")
                }
            }
            try {
                context.stopService(Intent(context, TorService::class.java))
            } catch (e: Exception) {
                Timber.tag(TAG).w(e, "Failed to cleanly stop TorService")
            }
            serviceBridge = null
            circuitEstablished = false
            updateSocksPort(TOR_SOCKS_PORT)
        }
    }

    override suspend fun awaitReady(timeout: Duration): Boolean = withContext(Dispatchers.IO) {
        if (!useTorFlow.value) {
            return@withContext true
        }

        if (_torState.value == TorState.CONNECTED && isTorReady()) {
            return@withContext true
        }

        start()

        val startedAt = TimeSource.Monotonic.markNow()
        val initialBudget = minOf((timeout * 2) / 3, 40.seconds)
            .coerceAtLeast(minOf(1.seconds, timeout))

        if (waitForReady(initialBudget)) {
            return@withContext true
        }

        if (!useTorFlow.value) {
            return@withContext true
        }

        restartMutex.withLock {
            if (!useTorFlow.value) {
                return@withLock true
            }
            if (isTorReady()) {
                _torState.value = TorState.CONNECTED
                return@withLock true
            }

            val remaining = timeout - startedAt.elapsedNow()
            if (remaining <= Duration.ZERO) {
                Timber.tag(TAG).w("Tor awaitReady timed out after %s", timeout)
                return@withLock false
            }

            val restartResult = Either.catch {
                circuitBreaker.protectOrThrow {
                    Timber.tag(TAG).e("Tor failed to bootstrap in time. Attempting restart...")
                    stop()
                    delay(300.milliseconds)
                    start()

                    if (!waitForReady(remaining)) {
                        throw IllegalStateException("Tor not ready after restart")
                    }
                    true
                }
            }

            restartResult.fold(
                ifLeft = { fatal ->
                    if (fatal is CancellationException) throw fatal
                    Timber.tag(TAG).e(fatal, "Tor fatal error after restart attempt")
                    _fatalErrors.trySend(fatal)
                    _torState.value = TorState.ERROR
                    false
                },
                ifRight = {
                    _torState.value = TorState.CONNECTED
                    true
                }
            )
        }
    }

    private suspend fun waitForReady(budget: Duration): Boolean {
        if (budget <= Duration.ZERO) return false
        return withTimeoutOrNull(budget) {
            while (isActive) {
                if (!useTorFlow.value) {
                    return@withTimeoutOrNull true
                }
                if (isTorReady()) {
                    _torState.value = TorState.CONNECTED
                    return@withTimeoutOrNull true
                }
                if (_torState.value == TorState.ERROR) {
                    return@withTimeoutOrNull false
                }
                delay(250.milliseconds)
            }
            false
        } ?: false
    }

    @VisibleForTesting
    internal fun onTorServiceConnected(bridge: TorServiceBridge?) {
        serviceBridge = bridge
        if (bridge != null) {
            updateSocksPort(bridge.socksPort)
            if (bridge.isCircuitEstablished()) {
                circuitEstablished = true
                if (useTorFlow.value && isPortOpen(activeSocksPort)) {
                    _torState.value = TorState.CONNECTED
                }
            }
        }
    }

    @VisibleForTesting
    internal fun onTorServiceDisconnected() {
        serviceBridge = null
        circuitEstablished = false
        if (useTorFlow.value) {
            _torState.value = TorState.CONNECTING
        }
    }

    @VisibleForTesting
    internal fun onTorStatusBroadcast(status: String?) {
        when (status) {
            TorService.STATUS_ON -> {
                circuitEstablished = true
                serviceBridge?.socksPort?.let(::updateSocksPort)
                if (useTorFlow.value) {
                    _torState.value = TorState.CONNECTED
                }
            }

            TorService.STATUS_STARTING -> {
                circuitEstablished = false
                if (useTorFlow.value && _torState.value != TorState.CONNECTED) {
                    _torState.value = TorState.CONNECTING
                }
            }

            TorService.STATUS_OFF,
            TorService.STATUS_STOPPING -> {
                circuitEstablished = false
                updateSocksPort(TOR_SOCKS_PORT)
                _torState.value = if (useTorFlow.value) TorState.CONNECTING else TorState.DISABLED
            }
        }
    }

    @VisibleForTesting
    internal fun onTorErrorBroadcast() {
        circuitEstablished = false
        if (useTorFlow.value) {
            _torState.value = TorState.ERROR
        }
    }

    private fun registerStatusReceiver() {
        try {
            val filter = IntentFilter().apply {
                addAction(TorService.ACTION_STATUS)
                addAction(TorService.ACTION_ERROR)
            }
            ContextCompat.registerReceiver(
                context,
                statusReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        } catch (e: Exception) {
            Timber.tag(TAG).d(e, "Skipping Tor status receiver registration in non-Android environment")
        }
    }

    private fun updateSocksPort(port: Int) {
        if (port in 1..65535 && port != activeSocksPort) {
            activeSocksPort = port
            torProxyList = buildSocksProxyList(port)
            Timber.tag(TAG).d("Updated Tor SOCKS port to %d", port)
        }
    }

    private fun isTorReady(): Boolean {
        serviceBridge?.socksPort?.let(::updateSocksPort)
        val circuitReady = circuitEstablished || (serviceBridge?.isCircuitEstablished() == true).also {
            if (it) circuitEstablished = true
        }
        return circuitReady && isPortOpen(activeSocksPort)
    }

    private fun isPortOpen(port: Int): Boolean {
        return try {
            Socket().use { socket ->
                socket.soTimeout = 200
                socket.setSoLinger(true, 0)
                socket.connect(InetSocketAddress("127.0.0.1", port), 200)
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        private const val TAG = "TorProxyManager"
        const val TOR_SOCKS_PORT = 9050

        private fun buildSocksProxyList(port: Int): List<Proxy> =
            listOf(Proxy(Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", port)))

        private fun isDarknetHost(host: String?): Boolean =
            host != null && (host.endsWith(".onion", ignoreCase = true) || host.endsWith(".i2p", ignoreCase = true))
    }
}
