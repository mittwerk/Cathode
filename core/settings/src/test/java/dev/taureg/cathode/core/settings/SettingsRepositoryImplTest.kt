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
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.cash.turbine.test
import arrow.core.Either
import arrow.core.none
import arrow.core.some
import dagger.Lazy
import dev.taureg.cathode.core.common.AppConstants
import dev.taureg.cathode.core.domain.ThemeMode
import dev.taureg.cathode.data.proxy.ProxyManager
import io.ktor.client.HttpClient
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsRepositoryImplTest {
    @get:Rule
    val tmpFolder: TemporaryFolder = TemporaryFolder.builder().assureDeletion().build()

    private val testDispatcher = UnconfinedTestDispatcher()
    private val testScope = TestScope(testDispatcher + Job())

    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var repository: SettingsRepositoryImpl
    private val proxyManager: ProxyManager = mockk(relaxed = true)
    private val httpClient: HttpClient = mockk(relaxed = true)
    private val tokenCipher: TokenCipher = TestAesGcmTokenCipher()

    @Before
    fun setUp() {
        dataStore =
            PreferenceDataStoreFactory.create(
                scope = testScope,
                produceFile = { tmpFolder.newFile("test.preferences_pb") },
            )
        val proxyManagerLazy = Lazy { proxyManager }
        val httpClientLazy = Lazy { httpClient }
        repository = SettingsRepositoryImpl(dataStore, proxyManagerLazy, httpClientLazy, tokenCipher)
    }

    @Test
    fun `useTorFlow emits false by default`() =
        runTest {
            repository.useTorFlow.test {
                assertEquals(false, awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `instanceUrlFlow emits null by default`() =
        runTest {
            repository.instanceUrlFlow.test {
                assertEquals(none<String>(), awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `languageFlow emits en by default`() =
        runTest {
            repository.languageFlow.test {
                assertEquals(AppConstants.DEFAULT_LANGUAGE, awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `setUseTor updates value successfully`() =
        runTest {
            val result = repository.setUseTor(true)

            assertTrue(result is Either.Right)

            repository.useTorFlow.test {
                assertEquals(true, awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `setInstanceUrl updates value successfully`() =
        runTest {
            val url = "https://peertube.example.com/"
            val expectedNormalized = "https://peertube.example.com"
            val result = repository.setInstanceUrl(url)

            assertTrue(result is Either.Right)

            repository.instanceUrlFlow.test {
                assertEquals(expectedNormalized.some(), awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `setLanguage updates value successfully`() =
        runTest {
            val language = "ru"
            val result = repository.setLanguage(language)

            assertTrue(result is Either.Right)

            repository.languageFlow.test {
                assertEquals(language, awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `themeFlow emits SYSTEM by default`() =
        runTest {
            repository.themeFlow.test {
                assertEquals(ThemeMode.SYSTEM, awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `setTheme updates value successfully`() =
        runTest {
            val result = repository.setTheme(ThemeMode.DARK)

            assertTrue(result is Either.Right)

            repository.themeFlow.test {
                assertEquals(ThemeMode.DARK, awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `setInstanceUrl with blank string removes key and instanceUrlFlow emits none`() =
        runTest {
            repository.setInstanceUrl("https://peertube.example.com")
            val clearResult = repository.setInstanceUrl("")

            assertTrue(clearResult is Either.Right)

            repository.instanceUrlFlow.test {
                assertEquals(none<String>(), awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `validateAndSetInstanceUrl fails with validation error when url is empty`() =
        runTest {
            val result = repository.validateAndSetInstanceUrl("   ")

            assertTrue(result is Either.Left)
        }

    @Test
    fun `backgroundPlaybackFlow emits false by default and updates when set`() =
        runTest {
            repository.backgroundPlaybackFlow.test {
                assertEquals(false, awaitItem())

                val setResult = repository.setBackgroundPlayback(true)
                assertTrue(setResult is Either.Right)

                assertEquals(true, awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `setInstanceUrl clears userToken when instance host changes`() =
        runTest {
            repository.setInstanceUrl("https://instance-a.example.com")
            repository.setUserToken("secret-token-a")

            // Switching to same URL preserves token
            repository.setInstanceUrl("https://instance-a.example.com/")
            repository.userTokenFlow.test {
                assertEquals("secret-token-a".some(), awaitItem())
                cancelAndIgnoreRemainingEvents()
            }

            // Switching to different instance clears token
            repository.setInstanceUrl("https://instance-b.example.com")
            repository.userTokenFlow.test {
                assertEquals(none<String>(), awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `checkTorConnection refuses to probe when Tor is disabled`() =
        runTest {
            repository.setUseTor(false)

            val result = repository.checkTorConnection()

            assertTrue(result is Either.Left)
            coVerify(exactly = 0) { proxyManager.awaitReady(any()) }
        }

    @Test
    fun `setUserToken encrypts token in DataStore and userTokenFlow decrypts it`() =
        runTest {
            val result = repository.setUserToken("  secret_oauth_token_123  ")
            assertTrue(result is Either.Right)

            val rawStored = dataStore.data.first()[stringPreferencesKey("user_token")]
            assertNotNull(rawStored)
            assertTrue(rawStored!!.startsWith(AndroidKeyStoreTokenCipher.PREFIX))
            assertFalse(rawStored.contains("secret_oauth_token_123"))

            repository.userTokenFlow.test {
                assertEquals("secret_oauth_token_123".some(), awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `userTokenFlow supports migrating legacy plaintext user_token entries`() =
        runTest {
            dataStore.edit { prefs ->
                prefs[stringPreferencesKey("user_token")] = "legacy_plaintext_token"
            }

            repository.userTokenFlow.test {
                assertEquals("legacy_plaintext_token".some(), awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `userTokenFlow fails closed on corrupted encrypted token`() =
        runTest {
            dataStore.edit { prefs ->
                prefs[stringPreferencesKey("user_token")] = "${AndroidKeyStoreTokenCipher.PREFIX}not-valid-cipher"
            }

            repository.userTokenFlow.test {
                assertEquals(none<String>(), awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    private class TestAesGcmTokenCipher : TokenCipher {
        private val keyBytes = ByteArray(32) { index -> (index + 1).toByte() }
        private val secretKey = SecretKeySpec(keyBytes, "AES")
        private val random = SecureRandom()

        override fun encrypt(plaintext: String): String {
            val iv = ByteArray(12).also(random::nextBytes)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
            val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
            val payload = iv + ciphertext
            return AndroidKeyStoreTokenCipher.PREFIX + Base64.getEncoder().encodeToString(payload)
        }

        override fun decrypt(stored: String): String? {
            if (!stored.startsWith(AndroidKeyStoreTokenCipher.PREFIX)) {
                return stored.takeIf { it.isNotBlank() }
            }
            return try {
                val payload = Base64.getDecoder().decode(stored.removePrefix(AndroidKeyStoreTokenCipher.PREFIX))
                if (payload.size <= 12 + 16) return null
                val iv = payload.copyOfRange(0, 12)
                val ciphertext = payload.copyOfRange(12, payload.size)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
                String(cipher.doFinal(ciphertext), Charsets.UTF_8)
            } catch (_: Exception) {
                null
            }
        }
    }
}
