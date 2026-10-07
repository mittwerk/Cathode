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

package dev.taureg.cathode.core.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import arrow.core.Either
import arrow.core.Option
import arrow.core.raise.catch
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.core.raise.ensureNotNull
import arrow.core.toOption
import dagger.Lazy
import dev.taureg.cathode.core.common.AppConstants
import dev.taureg.cathode.core.common.AppError
import dev.taureg.cathode.core.common.UrlUtils
import dev.taureg.cathode.core.common.toEnumOrDefault
import dev.taureg.cathode.core.domain.SettingsRepository
import dev.taureg.cathode.core.domain.ThemeMode
import dev.taureg.cathode.core.domain.TorState
import dev.taureg.cathode.data.proxy.ProxyManager
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.request
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import timber.log.Timber
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds

private val IP_REGEX =
    Regex("\"(?:ip|query)\"\\s*:\\s*\"([^\"]+)\"", RegexOption.IGNORE_CASE)
private val COUNTRY_CODE_REGEX =
    Regex("\"(?:country_code|countryCode|country)\"\\s*:\\s*\"([A-Za-z]{2})\"", RegexOption.IGNORE_CASE)
private val IS_TOR_REGEX =
    Regex("\"IsTor\"\\s*:\\s*(true|false)", RegexOption.IGNORE_CASE)

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val proxyManagerLazy: Lazy<ProxyManager>,
    private val httpClientLazy: Lazy<HttpClient>,
    private val tokenCipher: TokenCipher,
) : SettingsRepository {

    private object Keys {
        val USE_TOR = booleanPreferencesKey("use_tor")
        val INSTANCE_URL = stringPreferencesKey("instance_url")
        val LANGUAGE = stringPreferencesKey("language")
        val THEME = stringPreferencesKey("theme")
        val USER_TOKEN = stringPreferencesKey("user_token")
        val BACKGROUND_PLAYBACK = booleanPreferencesKey("background_playback")
    }

    override val useTorFlow: Flow<Boolean> =
        dataStore.data
            .catchIOException()
            .map { preferences -> preferences[Keys.USE_TOR] ?: false }
            .distinctUntilChanged()

    override val instanceUrlFlow: Flow<Option<String>> =
        dataStore.data
            .catchIOException()
            .map { preferences ->
                preferences[Keys.INSTANCE_URL]?.takeIf { it.isNotBlank() }.toOption()
            }
            .distinctUntilChanged()

    override val languageFlow: Flow<String> =
        dataStore.data
            .catchIOException()
            .map { preferences -> preferences[Keys.LANGUAGE] ?: AppConstants.DEFAULT_LANGUAGE }
            .distinctUntilChanged()

    override val themeFlow: Flow<ThemeMode> =
        dataStore.data
            .catchIOException()
            .map { preferences ->
                preferences[Keys.THEME].toEnumOrDefault(ThemeMode.SYSTEM)
            }
            .distinctUntilChanged()

    override val userTokenFlow: Flow<Option<String>> =
        dataStore.data
            .catchIOException()
            .map { preferences ->
                preferences[Keys.USER_TOKEN]
                    ?.takeIf { it.isNotBlank() }
                    ?.let(tokenCipher::decrypt)
                    ?.takeIf { it.isNotBlank() }
                    .toOption()
            }
            .distinctUntilChanged()

    override val backgroundPlaybackFlow: Flow<Boolean> =
        dataStore.data
            .catchIOException()
            .map { preferences -> preferences[Keys.BACKGROUND_PLAYBACK] ?: false }
            .distinctUntilChanged()

    override suspend fun setUserToken(token: String?): Either<AppError, Unit> = either {
        catch({
            val encrypted = token?.trim()?.takeIf { it.isNotBlank() }?.let(tokenCipher::encrypt)
            dataStore.edit { preferences ->
                if (encrypted != null) {
                    preferences[Keys.USER_TOKEN] = encrypted
                } else {
                    preferences.remove(Keys.USER_TOKEN)
                }
            }
        }) { e ->
            Timber.e(e, "Error saving User Token setting")
            raise(AppError.DataStoreError("Failed to save User Token", e))
        }
    }

    override suspend fun setUseTor(enabled: Boolean): Either<AppError, Unit> = either {
        catch({
            dataStore.edit { preferences ->
                preferences[Keys.USE_TOR] = enabled
            }
        }) { e ->
            Timber.e(e, "Error saving Tor setting")
            raise(AppError.DataStoreError("Failed to save Tor settings", e))
        }
    }

    override suspend fun setInstanceUrl(url: String): Either<AppError, Unit> = either {
        catch({
            val normalized = UrlUtils.normalizeInstanceUrl(url)
            dataStore.edit { preferences ->
                val previous = preferences[Keys.INSTANCE_URL]
                if (normalized.isNotBlank()) {
                    if (previous != null && previous != normalized) {
                        preferences.remove(Keys.USER_TOKEN)
                    }
                    preferences[Keys.INSTANCE_URL] = normalized
                } else {
                    preferences.remove(Keys.INSTANCE_URL)
                    preferences.remove(Keys.USER_TOKEN)
                }
            }
        }) { e ->
            Timber.e(e, "Error saving Instance URL setting")
            raise(AppError.DataStoreError("Failed to save Instance URL", e))
        }
    }

    override suspend fun validateAndSetInstanceUrl(url: String): Either<AppError, Unit> = either {
        val normalizedInput = UrlUtils.normalizeInstanceUrl(url)
        ensure(normalizedInput.isNotEmpty()) {
            AppError.Validation("Instance URL cannot be empty")
        }

        val parsedInputUrl = ensureNotNull(normalizedInput.toHttpUrlOrNull()) {
            AppError.Validation("Invalid URL format")
        }
        ensure(parsedInputUrl.host.isNotBlank() && parsedInputUrl.username.isEmpty() && parsedInputUrl.password.isEmpty()) {
            AppError.Validation("Invalid host or credentials in URL")
        }

        val hostPart = parsedInputUrl.host
        val isDarknet = hostPart.endsWith(".onion", ignoreCase = true) ||
                hostPart.endsWith(".i2p", ignoreCase = true)

        if (!isDarknet) {
            ensure(parsedInputUrl.scheme.equals("https", ignoreCase = true)) {
                AppError.Validation("HTTPS is required for clearnet instances")
            }
        }

        if (isDarknet && !useTorFlow.first()) {
            setUseTor(true).bind()
            val proxyManager = proxyManagerLazy.get()
            proxyManager.start()
            if (proxyManager.torState.value == TorState.DISABLED) {
                withTimeoutOrNull(3.seconds) {
                    proxyManager.torState.first { it != TorState.DISABLED }
                }
            }
            val torReady = catch({
                proxyManager.awaitReady(60.seconds)
            }) { e ->
                Timber.e(e, "Error waiting for Tor proxy")
                raise(AppError.TorError("Tor proxy error", e))
            }
            ensure(torReady) {
                AppError.TorError("Tor proxy is not ready after 60 seconds.")
            }
        }

        val inputWithoutScheme = normalizedInput
            .removePrefix(AppConstants.HTTPS_PREFIX)
            .removePrefix(AppConstants.HTTP_PREFIX)

        val primaryUrl = normalizedInput
        val fallbackUrl = if (isDarknet && primaryUrl.startsWith(AppConstants.HTTP_PREFIX)) {
            "https://$inputWithoutScheme"
        } else {
            null
        }

        val requestTimeout = if (useTorFlow.first() || isDarknet) 25.seconds else 8.seconds
        val httpClient = httpClientLazy.get()

        suspend fun checkUrl(targetUrl: String): String? = try {
            withTimeoutOrNull(requestTimeout) {
                val resp = httpClient.get("$targetUrl/api/v1/config") {
                    header(AppConstants.HEADER_SKIP_INSTANCE_REWRITE, "true")
                }
                if (resp.status.isSuccess()) {
                    val body = resp.bodyAsText()
                    if (body.contains("\"instance\"") || body.contains("\"serverVersion\"")) {
                        resp.request.url.toString().substringBefore("/api/v1/config").trimEnd('/')
                    } else {
                        null
                    }
                } else {
                    null
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

        val successfulUrl = checkUrl(primaryUrl) ?: fallbackUrl?.let { checkUrl(it) }

        val validUrl = ensureNotNull(successfulUrl) {
            AppError.NetworkError("Failed to connect to PeerTube instance")
        }

        val parsedValidUrl = ensureNotNull(validUrl.toHttpUrlOrNull()) {
            AppError.Validation("Invalid URL format")
        }
        ensure(parsedValidUrl.host.isNotBlank() && parsedValidUrl.username.isEmpty() && parsedValidUrl.password.isEmpty()) {
            AppError.Validation("Invalid URL host")
        }
        if (!isDarknet) {
            ensure(parsedValidUrl.scheme.equals("https", ignoreCase = true)) {
                AppError.Validation("HTTPS is required for clearnet instances")
            }
        }

        val standardizedUrl = UrlUtils.normalizeInstanceUrl(validUrl)
        setInstanceUrl(standardizedUrl).bind()
    }

    override suspend fun setLanguage(language: String): Either<AppError, Unit> = either {
        catch({
            dataStore.edit { preferences ->
                preferences[Keys.LANGUAGE] = language
            }
        }) { e ->
            Timber.e(e, "Error saving language setting")
            raise(AppError.DataStoreError("Failed to save language", e))
        }
    }

    override suspend fun setTheme(theme: ThemeMode): Either<AppError, Unit> = either {
        catch({
            dataStore.edit { preferences ->
                preferences[Keys.THEME] = theme.name
            }
        }) { e ->
            Timber.e(e, "Error saving theme setting")
            raise(AppError.DataStoreError("Failed to save theme", e))
        }
    }

    override suspend fun setBackgroundPlayback(enabled: Boolean): Either<AppError, Unit> = either {
        catch({
            dataStore.edit { preferences ->
                preferences[Keys.BACKGROUND_PLAYBACK] = enabled
            }
        }) { e ->
            Timber.e(e, "Error saving background playback setting")
            raise(AppError.DataStoreError("Failed to save background playback setting", e))
        }
    }

    override suspend fun checkTorConnection(): Either<AppError, String> = either {
        ensure(useTorFlow.first()) {
            AppError.TorError("Tor is disabled")
        }

        val proxyManager = proxyManagerLazy.get()
        if (proxyManager.torState.value == TorState.DISABLED) {
            withTimeoutOrNull(3.seconds) {
                proxyManager.torState.first { it != TorState.DISABLED }
            }
        }

        val isReady = catch({
            proxyManager.awaitReady(60.seconds)
        }) { e ->
            Timber.e(e, "Error waiting for Tor proxy")
            raise(AppError.TorError("Tor proxy error: ${e.message}", e))
        }

        ensure(isReady) {
            AppError.TorError("Tor proxy is not ready after 60 seconds.")
        }

        val httpClient = httpClientLazy.get()

        suspend fun fetchGeoJson(url: String): String? = try {
            withTimeoutOrNull(6.seconds) {
                httpClient.get(url).bodyAsText()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

        val (torResp, geoResp) = coroutineScope {
            val torDeferred = async {
                try {
                    withTimeoutOrNull(10.seconds) {
                        httpClient.get("https://check.torproject.org/api/ip").bodyAsText()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            }

            val geoDeferred = async {
                fetchGeoJson("https://api.country.is/")
                    ?: fetchGeoJson("https://ipwho.is/")
                    ?: fetchGeoJson("https://ipwhois.app/json/")
            }

            torDeferred.await() to geoDeferred.await()
        }

        ensure(torResp != null || geoResp != null) {
            AppError.TorError("Failed to reach Tor check service or geo IP service")
        }

        val parsedIsTor = torResp?.let { IS_TOR_REGEX.find(it)?.groupValues?.get(1)?.lowercase() }
        val torStatus = when (parsedIsTor) {
            "true" -> "Tor Enabled"
            "false" -> "Not Tor"
            else -> "Tor Unverified"
        }

        val ip = geoResp?.let { IP_REGEX.find(it)?.groupValues?.get(1) }
            ?: torResp?.let { IP_REGEX.find(it)?.groupValues?.get(1) }
            ?: "Unknown"

        val countryCode = geoResp?.let { COUNTRY_CODE_REGEX.find(it)?.groupValues?.get(1) } ?: ""
        val flag = getFlagEmoji(countryCode)

        "$flag $ip ($torStatus)".trim()
    }

    private fun getFlagEmoji(countryCode: String): String {
        if (countryCode.length != 2 || !countryCode.all { it in 'A'..'Z' || it in 'a'..'z' }) return ""
        val upper = countryCode.uppercase()
        val firstLetter = Character.codePointAt(upper, 0) - 0x41 + 0x1F1E6
        val secondLetter = Character.codePointAt(upper, 1) - 0x41 + 0x1F1E6
        return String(Character.toChars(firstLetter)) + String(Character.toChars(secondLetter))
    }
}

private fun Flow<Preferences>.catchIOException(): Flow<Preferences> = this.catch { exception ->
    if (exception is IOException) {
        Timber.e(exception, "Error reading preferences.")
        emit(emptyPreferences())
    } else {
        throw exception
    }
}
