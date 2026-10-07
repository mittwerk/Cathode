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

package dev.taureg.cathode

import android.app.Application
import android.util.Log
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import dev.taureg.cathode.core.common.ApplicationScope
import dev.taureg.cathode.core.domain.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okio.Path.Companion.toOkioPath
import timber.log.Timber
import javax.inject.Inject

@HiltAndroidApp
class App : Application(), SingletonImageLoader.Factory {

    @Inject
    lateinit var okHttpClientLazy: Lazy<OkHttpClient>

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    @ApplicationScope
    lateinit var applicationScope: CoroutineScope

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        } else {
            Timber.plant(ReleaseTree())
        }

        applicationScope.launch(Dispatchers.IO) {
            settingsRepository.instanceUrlFlow
                .distinctUntilChanged()
                .drop(1)
                .collectLatest {
                    val loader = SingletonImageLoader.get(this@App)
                    loader.memoryCache?.clear()
                    runCatching { loader.diskCache?.clear() }
                }
        }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return ImageLoader.Builder(context)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, percent = 0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve("image_cache").toOkioPath())
                    .maxSizeBytes(100L * 1024 * 1024)
                    .build()
            }
            .components {
                add(
                    OkHttpNetworkFetcherFactory(
                        callFactory = { request -> okHttpClientLazy.get().newCall(request) }
                    )
                )
            }
            .build()
    }

    private class ReleaseTree : Timber.Tree() {
        override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
            if (priority < Log.WARN) return

            val logTag = tag ?: "Cathode"
            val fullMessage = if (t != null) {
                "$message\n${Log.getStackTraceString(t)}"
            } else {
                message
            }

            if (fullMessage.length < MAX_LOG_LENGTH) {
                Log.println(priority, logTag, fullMessage)
            } else {
                var i = 0
                val length = fullMessage.length
                while (i < length) {
                    var newline = fullMessage.indexOf('\n', i)
                    newline = if (newline != -1) newline else length
                    do {
                        val end = minOf(newline, i + MAX_LOG_LENGTH)
                        Log.println(priority, logTag, fullMessage.substring(i, end))
                        i = end
                    } while (i < newline)
                    i++
                }
            }
        }

        companion object {
            private const val MAX_LOG_LENGTH = 4000
        }
    }
}