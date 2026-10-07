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

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import timber.log.Timber
import java.security.GeneralSecurityException
import java.security.InvalidKeyException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Encrypts and decrypts sensitive settings tokens persisted in DataStore.
 */
interface TokenCipher {
    fun encrypt(plaintext: String): String
    fun decrypt(stored: String): String?
}

@Singleton
class AndroidKeyStoreTokenCipher @Inject constructor() : TokenCipher {

    private val keyStoreLock = Any()

    override fun encrypt(plaintext: String): String {
        return try {
            encryptWithKey(plaintext, getOrCreateKey())
        } catch (e: KeyPermanentlyInvalidatedException) {
            Timber.w(e, "Keystore token key permanently invalidated, regenerating")
            regenerateAndEncrypt(plaintext)
        } catch (e: InvalidKeyException) {
            Timber.w(e, "Keystore token key invalid, regenerating")
            regenerateAndEncrypt(plaintext)
        }
    }

    override fun decrypt(stored: String): String? {
        if (!stored.startsWith(PREFIX)) {
            return stored.takeIf { it.isNotBlank() }
        }

        val encoded = stored.removePrefix(PREFIX)
        val payload = try {
            Base64.decode(encoded, Base64.NO_WRAP)
        } catch (e: IllegalArgumentException) {
            Timber.w(e, "Failed to Base64-decode stored token")
            return null
        }

        if (payload.size <= IV_SIZE_BYTES + GCM_TAG_BYTES) {
            Timber.w("Stored encrypted token payload too short")
            return null
        }

        return try {
            val key = getOrCreateKey()
            val iv = payload.copyOfRange(0, IV_SIZE_BYTES)
            val ciphertext = payload.copyOfRange(IV_SIZE_BYTES, payload.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (e: GeneralSecurityException) {
            Timber.w(e, "Failed to decrypt stored token; failing closed")
            null
        }
    }

    private fun regenerateAndEncrypt(plaintext: String): String {
        val newKey = synchronized(keyStoreLock) {
            deleteKeyIfPresent()
            generateKey()
        }
        return encryptWithKey(plaintext, newKey)
    }

    private fun encryptWithKey(plaintext: String, key: SecretKey): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val payload = ByteArray(iv.size + ciphertext.size)
        iv.copyInto(payload, destinationOffset = 0)
        ciphertext.copyInto(payload, destinationOffset = iv.size)
        return PREFIX + Base64.encodeToString(payload, Base64.NO_WRAP)
    }

    private fun getOrCreateKey(): SecretKey = synchronized(keyStoreLock) {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existingKey = (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
        existingKey ?: generateKey()
    }

    private fun deleteKeyIfPresent() {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        if (keyStore.containsAlias(KEY_ALIAS)) {
            keyStore.deleteEntry(KEY_ALIAS)
        }
    }

    private fun generateKey(): SecretKey {
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    companion object {
        const val PREFIX = "enc:v1:"
        private const val KEY_ALIAS = "cathode_user_token_aes_gcm_v1"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_SIZE_BYTES = 12
        private const val GCM_TAG_BITS = 128
        private const val GCM_TAG_BYTES = GCM_TAG_BITS / 8
    }
}
