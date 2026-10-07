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

import dev.taureg.cathode.data.proxy.ProxyManager
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import okhttp3.Call
import okhttp3.Interceptor
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import org.junit.Test
import java.io.IOException

class TorConnectionInterceptorTest {

    private val proxyManager: ProxyManager = mockk()
    private val useTorFlow = MutableStateFlow(false)

    private val sampleRequest = Request.Builder()
        .url("https://video.infosec.exchange/api/v1/videos")
        .build()

    private fun createChain(): Interceptor.Chain {
        val call = mockk<Call>()
        every { call.isCanceled() } returns false
        val chain = mockk<Interceptor.Chain>()
        every { chain.request() } returns sampleRequest
        every { chain.call() } returns call
        every { chain.proceed(any()) } answers {
            val req = it.invocation.args[0] as Request
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .build()
        }
        return chain
    }

    @Test
    fun `intercept proceeds immediately when useTor is false`() {
        useTorFlow.value = false
        val interceptor = TorConnectionInterceptor(proxyManager, useTorFlow)
        val chain = createChain()

        val response = interceptor.intercept(chain)

        response.code shouldBe 200
        coVerify(exactly = 0) { proxyManager.awaitReady(any()) }
    }

    @Test
    fun `intercept awaits tor readiness and proceeds when proxy is ready`() {
        useTorFlow.value = true
        coEvery { proxyManager.awaitReady(any()) } returns true
        val interceptor = TorConnectionInterceptor(proxyManager, useTorFlow)
        val chain = createChain()

        val response = interceptor.intercept(chain)

        response.code shouldBe 200
        coVerify(exactly = 1) { proxyManager.awaitReady(any()) }
    }

    @Test
    fun `intercept throws IOException when useTor is true but proxy is not ready`() {
        useTorFlow.value = true
        coEvery { proxyManager.awaitReady(any()) } returns false
        val interceptor = TorConnectionInterceptor(proxyManager, useTorFlow)
        val chain = createChain()

        val exception = shouldThrow<IOException> {
            interceptor.intercept(chain)
        }

        exception.message shouldBe "Tor proxy connection is not ready. Request aborted to protect privacy."
    }
}
