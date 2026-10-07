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

import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import dev.taureg.cathode.core.domain.TorState
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.torproject.jni.TorService
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ServerSocket
import java.net.URI
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class TorProxyManagerTest {
    private val context: Context = mockk(relaxed = true)
    private val useTorFlow = MutableStateFlow(false)

    @Before
    fun setup() {
        every {
            context.bindService(
                any<Intent>(),
                any<ServiceConnection>(),
                any<Int>(),
            )
        } returns true
    }

    @Test
    fun `proxySelector returns NO_PROXY for clearnet when useTor is false`() {
        val manager = TorProxyManager(context, useTorFlow)

        val proxyList = manager.proxySelector().select(URI("https://example.com"))

        assertEquals(1, proxyList.size)
        assertEquals(Proxy.NO_PROXY, proxyList[0])
    }

    @Test
    fun `proxySelector always routes onion and i2p hosts through SOCKS even when useTor is false`() {
        useTorFlow.value = false
        val manager = TorProxyManager(context, useTorFlow)

        val onionProxies = manager.proxySelector().select(URI("http://exampleonionaddress123456.onion/api/v1/videos"))
        val i2pProxies = manager.proxySelector().select(URI("http://peertube.i2p/api/v1/videos"))

        assertEquals(Proxy.Type.SOCKS, onionProxies.single().type())
        assertEquals(Proxy.Type.SOCKS, i2pProxies.single().type())
    }

    @Test
    fun `proxySelector returns SOCKS proxy when useTor is true`() {
        useTorFlow.value = true

        val manager = TorProxyManager(context, useTorFlow)

        val proxyList = manager.proxySelector().select(URI("https://example.com"))

        assertEquals(1, proxyList.size)
        val proxy = proxyList[0]
        assertEquals(Proxy.Type.SOCKS, proxy.type())
        val address = proxy.address() as InetSocketAddress
        assertEquals("127.0.0.1", address.address.hostAddress)
        assertEquals(9050, address.port)
    }

    @Test
    fun `onTorServiceConnected updates dynamic SOCKS port used by ProxySelector`() {
        useTorFlow.value = true
        val manager = TorProxyManager(context, useTorFlow)

        manager.onTorServiceConnected(
            object : TorServiceBridge {
                override val socksPort: Int = 41234
                override fun isCircuitEstablished(): Boolean = true
            }
        )

        val proxy = manager.proxySelector().select(URI("https://example.com")).single()
        val address = proxy.address() as InetSocketAddress
        assertEquals(41234, address.port)
    }

    @Test
    fun `start calls bindService with BIND_AUTO_CREATE`() {
        val manager = TorProxyManager(context, useTorFlow)
        manager.start()

        verify {
            context.bindService(
                any<Intent>(),
                any<ServiceConnection>(),
                Context.BIND_AUTO_CREATE,
            )
        }
    }

    @Test
    fun `stop unbinds bound service and stops TorService`() {
        val manager = TorProxyManager(context, useTorFlow)
        manager.start()
        manager.stop()

        verify { context.unbindService(any<ServiceConnection>()) }
        verify { context.stopService(any<Intent>()) }
    }

    @Test
    fun `awaitReady returns true immediately when useTor is false`() =
        runTest {
            useTorFlow.value = false
            val manager = TorProxyManager(context, useTorFlow)

            val result = manager.awaitReady(Duration.parse("1s"))
            assertTrue(result)
        }

    @Test
    fun `open socket alone without circuit does not promote state to CONNECTED`() {
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { serverSocket ->
            useTorFlow.value = true
            val manager = TorProxyManager(context, useTorFlow)

            manager.onTorServiceConnected(
                object : TorServiceBridge {
                    override val socksPort: Int = serverSocket.localPort
                    override fun isCircuitEstablished(): Boolean = false
                }
            )

            assertNotEquals(TorState.CONNECTED, manager.torState.value)
        }
    }

    @Test
    fun `STATUS_ON broadcast promotes state to CONNECTED and awaitReady succeeds`() =
        runTest {
            ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { serverSocket ->
                useTorFlow.value = true
                val manager = TorProxyManager(context, useTorFlow)

                manager.onTorServiceConnected(
                    object : TorServiceBridge {
                        override val socksPort: Int = serverSocket.localPort
                        override fun isCircuitEstablished(): Boolean = false
                    }
                )
                manager.onTorStatusBroadcast(TorService.STATUS_ON)

                assertEquals(TorState.CONNECTED, manager.torState.value)
                assertTrue(manager.awaitReady(2.seconds))
            }
        }

    @Test
    fun `error broadcast moves state to ERROR while Tor is enabled`() {
        useTorFlow.value = true
        val manager = TorProxyManager(context, useTorFlow)

        manager.onTorErrorBroadcast()

        assertEquals(TorState.ERROR, manager.torState.value)
    }
}
