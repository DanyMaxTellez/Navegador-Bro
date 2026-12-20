package com.danymaxapps.navegadorbro.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Persists Bro AI preferences: Cloud vs Gemini Nano mode, Keystore-encrypted Gemini API key,
 * and live web search toggle.
 */
class BroAiConfig(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("bro_ai_prefs", Context.MODE_PRIVATE)

    var apiKey: String
        get() {
            val enc = prefs.getString(KEY_API_ENC, null)
            if (!enc.isNullOrBlank()) {
                val dec = decrypt(enc)
                if (dec != null) return dec
            }
            // Transparent one-time migration from legacy plaintext preference
            val legacy = prefs.getString(KEY_API_PLAIN, "").orEmpty().trim()
            if (legacy.isNotEmpty()) {
                val migrated = encrypt(legacy)
                if (migrated != null) {
                    prefs.edit().putString(KEY_API_ENC, migrated).remove(KEY_API_PLAIN).apply()
                }
                return legacy
            }
            return ""
        }
        set(value) {
            val clean = value.trim()
            val prev = apiKey
            val ed = prefs.edit()
            if (clean.isEmpty()) {
                ed.remove(KEY_API_ENC).remove(KEY_API_PLAIN)
            } else {
                val encrypted = encrypt(clean)
                if (encrypted != null) {
                    ed.putString(KEY_API_ENC, encrypted).remove(KEY_API_PLAIN)
                } else {
                    // Fallback only if hardware/Keystore is broken on the device
                    ed.putString(KEY_API_PLAIN, clean).remove(KEY_API_ENC)
                }
            }
            if (prev != clean) ed.remove("cached_model")
            ed.apply()
        }

    var cachedModel: String
        get() = prefs.getString("cached_model", "").orEmpty()
        set(value) { prefs.edit().putString("cached_model", value.trim()).apply() }

    var engineMode: AiEngineMode
        get() = if (prefs.getBoolean("use_nano", false)) AiEngineMode.NANO else AiEngineMode.CLOUD
        set(value) { prefs.edit().putBoolean("use_nano", value == AiEngineMode.NANO).apply() }

    var webSearchEnabled: Boolean
        get() = prefs.getBoolean("web_search", true)
        set(value) { prefs.edit().putBoolean("web_search", value).apply() }

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        gen.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    private fun encrypt(plain: String): String? = try {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(1 + iv.size + ct.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(ct, 0, combined, 1 + iv.size, ct.size)
        Base64.encodeToString(combined, Base64.NO_WRAP)
    } catch (e: Exception) {
        Log.w(TAG, "Keystore encrypt failed", e)
        null
    }

    private fun decrypt(encoded: String): String? = try {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        val ivLen = combined[0].toInt() and 0xFF
        val iv = combined.copyOfRange(1, 1 + ivLen)
        val ct = combined.copyOfRange(1 + ivLen, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        String(cipher.doFinal(ct), Charsets.UTF_8)
    } catch (e: Exception) {
        Log.w(TAG, "Keystore decrypt failed", e)
        null
    }

    companion object {
        private const val TAG = "BroAiConfig"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "bro_ai_api_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KEY_API_PLAIN = "api_key"
        private const val KEY_API_ENC = "api_key_enc"
    }
}
