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
import dev.taureg.cathode.core.common.AppConstants
import kotlinx.coroutines.flow.StateFlow
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class InstanceUrlInterceptor : Interceptor {

    private val instanceUrlFlow: StateFlow<Option<String>>
    private val preferencesGate: NetworkPreferencesGate?

    @Inject
    constructor(
        @InstanceUrlFlow instanceUrlFlow: @JvmSuppressWildcards StateFlow<Option<String>>,
        preferencesGate: NetworkPreferencesGate,
    ) {
        this.instanceUrlFlow = instanceUrlFlow
        this.preferencesGate = preferencesGate
    }

    constructor(
        @InstanceUrlFlow instanceUrlFlow: @JvmSuppressWildcards StateFlow<Option<String>>,
    ) {
        this.instanceUrlFlow = instanceUrlFlow
        this.preferencesGate = null
    }

    private val defaultBaseHttpUrl: HttpUrl? = AppConstants.BASE_URL.toHttpUrlOrNull()
    private val defaultHost: String? = defaultBaseHttpUrl?.host

    override fun intercept(chain: Interceptor.Chain): Response {
        var request = chain.request()

        if (request.header(AppConstants.HEADER_SKIP_INSTANCE_REWRITE) != null) {
            request = request.newBuilder()
                .removeHeader(AppConstants.HEADER_SKIP_INSTANCE_REWRITE)
                .build()
            return chain.proceed(request)
        }

        val currentUrl = request.url

        if (currentUrl.host == defaultHost) {
            val resolvedOption = preferencesGate?.resolveInstanceUrl(instanceUrlFlow) ?: instanceUrlFlow.value
            val customUrlStr = resolvedOption.getOrNull()

            if (!customUrlStr.isNullOrBlank()) {
                val targetBaseUrl = customUrlStr.toHttpUrlOrNull()

                if (targetBaseUrl != null) {
                    val defaultBasePath = defaultBaseHttpUrl?.encodedPath?.trimEnd('/') ?: ""
                    val originalPath = currentUrl.encodedPath

                    val relativePath =
                        if (defaultBasePath.isNotEmpty() && originalPath.startsWith(defaultBasePath)) {
                            originalPath.removePrefix(defaultBasePath).removePrefix("/")
                        } else {
                            originalPath.removePrefix("/")
                        }

                    val resolvedUrlBuilder = targetBaseUrl.newBuilder()

                    val cleanTargetPath = targetBaseUrl.encodedPath.trimEnd('/')
                    if (cleanTargetPath.isNotEmpty()) {
                        resolvedUrlBuilder.encodedPath(cleanTargetPath)
                    }

                    if (relativePath.isNotEmpty()) {
                        relativePath.split('/').filter { it.isNotEmpty() }.forEach { segment ->
                            resolvedUrlBuilder.addEncodedPathSegment(segment)
                        }
                    }

                    resolvedUrlBuilder.encodedQuery(currentUrl.encodedQuery)

                    val newUrl = resolvedUrlBuilder.build()

                    request = request.newBuilder()
                        .url(newUrl)
                        .removeHeader("Host")
                        .build()
                }
            }
        }

        return chain.proceed(request)
    }
}
