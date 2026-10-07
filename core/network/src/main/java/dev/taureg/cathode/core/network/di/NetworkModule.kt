/*
 * Copyright (c) 2025-2026 mittwerk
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

import android.content.Context
import arrow.core.None
import arrow.core.Option
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import de.jensklingenberg.ktorfit.Ktorfit
import de.jensklingenberg.ktorfit.ktorfit
import dev.taureg.cathode.core.common.ApplicationScope
import dev.taureg.cathode.core.domain.SettingsRepository
import dev.taureg.cathode.core.network.PeerTubeApi
import dev.taureg.cathode.core.network.createPeerTubeApi
import dev.taureg.cathode.data.proxy.ProxyManager
import dev.taureg.cathode.data.proxy.UseTorFlow
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    @UseTorFlow
    fun provideUseTorFlow(
        settingsRepository: SettingsRepository,
        @ApplicationScope scope: CoroutineScope,
    ): StateFlow<Boolean> =
        settingsRepository.useTorFlow.stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = false,
        )

    @Provides
    @Singleton
    @InstanceUrlFlow
    fun provideInstanceUrlFlow(
        settingsRepository: SettingsRepository,
        @ApplicationScope scope: CoroutineScope,
    ): StateFlow<Option<String>> =
        settingsRepository.instanceUrlFlow.stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = None,
        )

    @Provides
    @Singleton
    fun provideOkHttpClient(
        @ApplicationContext context: Context,
        proxyManager: ProxyManager,
        torSafeDns: TorSafeDns,
        instanceUrlInterceptor: InstanceUrlInterceptor,
        torConnectionInterceptor: TorConnectionInterceptor,
        settingsRepository: SettingsRepository,
        @ApplicationScope scope: CoroutineScope,
    ): OkHttpClient {
        val cacheSize = 50L * 1024 * 1024 // 50 MiB
        val cacheDir = File(context.cacheDir, "http_cache")
        val client = OkHttpClient.Builder()
            .cache(Cache(cacheDir, cacheSize))
            .proxySelector(proxyManager.proxySelector())
            .dns(torSafeDns)
            .addInterceptor(torConnectionInterceptor)
            .addInterceptor(instanceUrlInterceptor)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .callTimeout(60, TimeUnit.SECONDS)
            .build()

        scope.launch {
            merge(
                settingsRepository.useTorFlow.drop(1).map { Unit },
                settingsRepository.instanceUrlFlow.drop(1).map { Unit },
            ).collect {
                client.connectionPool.evictAll()
                runCatching { client.cache?.evictAll() }
            }
        }

        return client
    }

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
    }

    @Provides
    @Singleton
    fun provideHttpClient(okHttpClient: OkHttpClient, json: Json): HttpClient =
        HttpClient(OkHttp) {
            expectSuccess = true
            engine {
                preconfigured = okHttpClient
            }
            install(ContentNegotiation) {
                json(json)
            }
            install(HttpTimeout)
        }

    @Provides
    @Singleton
    fun provideKtorfit(httpClient: HttpClient): Ktorfit =
        ktorfit {
            baseUrl(PeerTubeApi.BASE_URL)
            httpClient(httpClient)
        }

    @Provides
    @Singleton
    fun providePeerTubeApi(ktorfit: Ktorfit): PeerTubeApi = ktorfit.createPeerTubeApi()
}