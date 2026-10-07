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

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import okhttp3.Dns
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.net.InetAddress
import java.net.UnknownHostException

class TorSafeDnsTest {

    @Test
    fun `blocks clearnet DNS lookup when Tor is enabled`() {
        val delegate = mockk<Dns>(relaxed = true)
        val dns = TorSafeDns(useTorFlow = MutableStateFlow(true), delegate = delegate)

        assertThrows(UnknownHostException::class.java) {
            dns.lookup("peertube.example.com")
        }

        verify(exactly = 0) { delegate.lookup(any()) }
    }

    @Test
    fun `blocks onion and i2p DNS lookups even when Tor is disabled`() {
        val delegate = mockk<Dns>(relaxed = true)
        val dns = TorSafeDns(useTorFlow = MutableStateFlow(false), delegate = delegate)

        assertThrows(UnknownHostException::class.java) {
            dns.lookup("examplepeertube.onion.")
        }
        assertThrows(UnknownHostException::class.java) {
            dns.lookup("example.i2p")
        }

        verify(exactly = 0) { delegate.lookup(any()) }
    }

    @Test
    fun `allows loopback DNS lookup when Tor is enabled`() {
        val loopback = listOf(InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1)))
        val delegate = mockk<Dns>()
        every { delegate.lookup("127.0.0.1") } returns loopback
        val dns = TorSafeDns(useTorFlow = MutableStateFlow(true), delegate = delegate)

        val result = dns.lookup("127.0.0.1")

        assertEquals(loopback, result)
        verify(exactly = 1) { delegate.lookup("127.0.0.1") }
    }

    @Test
    fun `delegates clearnet DNS lookup when Tor is disabled`() {
        val addr = listOf(InetAddress.getByAddress(byteArrayOf(93, 184.toByte(), 216.toByte(), 34)))
        val delegate = mockk<Dns>()
        every { delegate.lookup("peertube.example.com") } returns addr
        val dns = TorSafeDns(useTorFlow = MutableStateFlow(false), delegate = delegate)

        val result = dns.lookup("peertube.example.com")

        assertEquals(addr, result)
        verify(exactly = 1) { delegate.lookup("peertube.example.com") }
    }
}
