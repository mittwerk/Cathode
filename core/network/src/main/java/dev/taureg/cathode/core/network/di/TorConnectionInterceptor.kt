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

import arrow.core.raise.catch
import arrow.core.raise.either
import arrow.core.raise.ensure
import dev.taureg.cathode.data.proxy.ProxyManager
import dev.taureg.cathode.data.proxy.UseTorFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response
import timber.log.Timber
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds

@Singleton
class TorConnectionInterceptor : Interceptor {

    private val proxyManager: ProxyManager
    private val useTorFlow: StateFlow<Boolean>
    private val preferencesGate: NetworkPreferencesGate?

    @Inject
    constructor(
        proxyManager: ProxyManager,
        @UseTorFlow useTorFlow: StateFlow<Boolean>,
        preferencesGate: NetworkPreferencesGate,
    ) {
        this.proxyManager = proxyManager
        this.useTorFlow = useTorFlow
        this.preferencesGate = preferencesGate
    }

    constructor(
        proxyManager: ProxyManager,
        useTorFlow: StateFlow<Boolean>,
    ) {
        this.proxyManager = proxyManager
        this.useTorFlow = useTorFlow
        this.preferencesGate = null
    }

    override fun intercept(chain: Interceptor.Chain): Response =
        either {
            val request = chain.request()
            val useTor = preferencesGate?.resolveUseTor(useTorFlow) ?: useTorFlow.value

            if (useTor) {
                val call = chain.call()
                ensure(!call.isCanceled()) {
                    IOException("Request canceled before Tor connection check")
                }

                Timber.tag(TAG).d("Tor is enabled. Awaiting Tor readiness before request.")

                val ready = catch({
                    runBlocking {
                        proxyManager.awaitReady(30.seconds)
                    }
                }) { throwable ->
                    raise(IOException("Tor await interrupted: ${throwable.message}", throwable))
                }

                ensure(ready) {
                    IOException("Tor proxy connection is not ready. Request aborted to protect privacy.")
                }

                ensure(!call.isCanceled()) {
                    IOException("Request canceled while waiting for Tor proxy readiness")
                }
            }

            request
        }.fold(
            ifLeft = { throw it },
            ifRight = { request -> chain.proceed(request) }
        )

    companion object {
        private const val TAG = "TorInterceptor"
    }
}
