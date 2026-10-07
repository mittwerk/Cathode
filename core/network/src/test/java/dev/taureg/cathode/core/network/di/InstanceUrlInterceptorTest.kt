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

import arrow.core.Option
import arrow.core.none
import arrow.core.some
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import okhttp3.Interceptor
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import org.junit.Assert.assertEquals
import org.junit.Test

class InstanceUrlInterceptorTest {
    private val instanceUrlFlow = MutableStateFlow<Option<String>>(none())

    @Test
    fun `intercept uses original url if instance url is null`() {
        instanceUrlFlow.value = none()

        val interceptor = InstanceUrlInterceptor(instanceUrlFlow)

        val originalRequest =
            Request
                .Builder()
                .url("https://video.infosec.exchange/api/v1/videos")
                .build()

        val chain = mockk<Interceptor.Chain>()
        every { chain.request() } returns originalRequest

        var capturedRequest: Request? = null
        every { chain.proceed(any()) } answers {
            val req = it.invocation.args[0] as Request
            capturedRequest = req
            Response
                .Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .build()
        }

        interceptor.intercept(chain)

        assertEquals(
            "https://video.infosec.exchange/api/v1/videos",
            capturedRequest?.url?.toString()
        )
    }

    @Test
    fun `intercept modifies scheme host and port when instance url is set`() {
        instanceUrlFlow.value = "http://my.custom.peertube.com:8080".some()

        val interceptor = InstanceUrlInterceptor(instanceUrlFlow)

        val originalRequest =
            Request
                .Builder()
                .url("https://video.infosec.exchange/api/v1/videos")
                .build()

        val chain = mockk<Interceptor.Chain>()
        every { chain.request() } returns originalRequest

        var capturedRequest: Request? = null
        every { chain.proceed(any()) } answers {
            val req = it.invocation.args[0] as Request
            capturedRequest = req
            Response
                .Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .build()
        }

        interceptor.intercept(chain)

        assertEquals(
            "http://my.custom.peertube.com:8080/api/v1/videos",
            capturedRequest?.url?.toString(),
        )
    }

    @Test
    fun `intercept uses original url if instance url is invalid`() {
        instanceUrlFlow.value = "invalid url format".some()

        val interceptor = InstanceUrlInterceptor(instanceUrlFlow)

        val originalRequest =
            Request
                .Builder()
                .url("https://video.infosec.exchange/api/v1/videos")
                .build()

        val chain = mockk<Interceptor.Chain>()
        every { chain.request() } returns originalRequest

        var capturedRequest: Request? = null
        every { chain.proceed(any()) } answers {
            val req = it.invocation.args[0] as Request
            capturedRequest = req
            Response
                .Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .build()
        }

        interceptor.intercept(chain)

        assertEquals(
            "https://video.infosec.exchange/api/v1/videos",
            capturedRequest?.url?.toString()
        )
    }
}
