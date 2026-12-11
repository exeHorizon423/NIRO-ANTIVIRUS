package com.niro.antivirus.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.niro.antivirus.domain.repository.ApiKeyStore
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores the user's VirusTotal API key encrypted with an AES-256-GCM key that lives in the
 * Android Keystore (hardware backed where available) and never leaves it.
 * Only the ciphertext is written to app-private preferences. The key is never logged.
 */
class SecureApiKeyStore(context: Context) : ApiKeyStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    override fun hasKey(): Boolean = prefs.contains(KEY_CIPHERTEXT) && get() != null

    override fun get(): String? {
        val stored = prefs.getString(KEY_CIPHERTEXT, null) ?: return null
        return try {
            val raw = Base64.decode(stored, Base64.NO_WRAP)
            val iv = raw.copyOfRange(0, IV_SIZE)
            val cipherText = raw.copyOfRange(IV_SIZE, raw.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(TAG_BITS, iv))
            String(cipher.doFinal(cipherText), Charsets.UTF_8)
        } catch (e: Exception) {
            // Keystore entry lost (e.g. restore on another device) - treat as "no key" instead of crashing.
            prefs.edit().remove(KEY_CIPHERTEXT).apply()
            null
        }
    }

    override fun save(apiKey: String) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(apiKey.trim().toByteArray(Charsets.UTF_8))
        val packed = Base64.encodeToString(iv + encrypted, Base64.NO_WRAP)
        prefs.edit().putString(KEY_CIPHERTEXT, packed).apply()
    }

    override fun clear() {
        prefs.edit().remove(KEY_CIPHERTEXT).apply()
    }

    override fun masked(): String? {
        val key = get() ?: return null
        return "•".repeat(12) + key.takeLast(4)
    }

    private fun secretKey(): SecretKey {
        val store = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val PREFS = "niro_secure"
        const val KEY_CIPHERTEXT = "vt_api_key"
        const val ALIAS = "niro_vt_api_key"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
        const val TAG_BITS = 128
    }
}
