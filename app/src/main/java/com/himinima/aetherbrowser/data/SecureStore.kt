package com.himinima.aetherbrowser.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Шифрование локальных данных браузера (история, закладки, вкладки) через Android Keystore.
 * В XML-файлах SharedPreferences теперь лежит только зашифрованный Base64-блоб, а не открытый JSON.
 * Ключ хранится в Android Keystore и не покидает устройство.
 */
object SecureStore {
    private const val ALIAS = "aether_secure_store_key"
    private const val GCM = "AES/GCM/NoPadding"
    private val lock = Any()
    @Volatile private var key: SecretKey? = null

    fun init(context: Context) {
        synchronized(lock) {
            if (key == null) {
                key = runCatching { loadOrCreateKey() }.getOrNull()
            }
        }
    }

    private fun loadOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return generator.generateKey()
    }

    fun encode(plain: String): String? = synchronized(lock) {
        runCatching {
            val k = key ?: loadOrCreateKey().also { key = it }
            val cipher = Cipher.getInstance(GCM)
            cipher.init(Cipher.ENCRYPT_MODE, k)
            val iv = cipher.iv
            val data = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
            Base64.encodeToString(iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(data, Base64.NO_WRAP)
        }.getOrNull()
    }

    fun decode(payload: String?): String? {
        if (payload.isNullOrEmpty()) return payload
        // Старые версии хранили открытый JSON — читаем его и при следующей записи зашифруем.
        if (payload.startsWith("[") || payload.startsWith("{")) return payload
        return synchronized(lock) {
            runCatching {
                val k = key ?: loadOrCreateKey().also { key = it }
                val parts = payload.split(":", limit = 2)
                if (parts.size != 2) return@runCatching null
                val iv = Base64.decode(parts[0], Base64.NO_WRAP)
                val data = Base64.decode(parts[1], Base64.NO_WRAP)
                val cipher = Cipher.getInstance(GCM)
                cipher.init(Cipher.DECRYPT_MODE, k, GCMParameterSpec(128, iv))
                String(cipher.doFinal(data), Charsets.UTF_8)
            }.getOrNull()
        }
    }
}
