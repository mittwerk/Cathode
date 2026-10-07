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

import dev.taureg.cathode.data.proxy.UseTorFlow
import kotlinx.coroutines.flow.StateFlow
import okhttp3.Dns
import java.net.InetAddress
import java.net.UnknownHostException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Defense-in-depth [Dns] implementation preventing local ISP DNS leaks:
 * - Always blocks `.onion` and `.i2p` lookups from reaching the system resolver.
 * - Blocks all external DNS lookups when Tor routing is enabled (SOCKS5 resolves hostnames remotely).
 */
@Singleton
class TorSafeDns(
    private val useTorFlow: StateFlow<Boolean>,
    private val preferencesGate: NetworkPreferencesGate? = null,
    private val delegate: Dns = Dns.SYSTEM,
) : Dns {

    @Inject
    constructor(
        @UseTorFlow useTorFlow: StateFlow<Boolean>,
        preferencesGate: NetworkPreferencesGate,
    ) : this(
        useTorFlow = useTorFlow,
        preferencesGate = preferencesGate,
        delegate = Dns.SYSTEM,
    )

    override fun lookup(hostname: String): List<InetAddress> {
        val normalizedHost = hostname.trim().trimEnd('.')
        if (normalizedHost.endsWith(".onion", ignoreCase = true) ||
            normalizedHost.endsWith(".i2p", ignoreCase = true)
        ) {
            throw UnknownHostException("Blocked local DNS lookup for darknet hostname")
        }

        val useTor = preferencesGate?.resolveUseTor(useTorFlow) ?: useTorFlow.value
        val isLoopback = normalizedHost == "127.0.0.1" ||
            normalizedHost == "::1" ||
            normalizedHost.equals("localhost", ignoreCase = true)

        if (useTor && !isLoopback) {
            throw UnknownHostException("Blocked local DNS lookup while Tor is enabled")
        }

        return delegate.lookup(hostname)
    }
}
