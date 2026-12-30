package com.himinima.aetherbrowser.data

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class Credential(
    val host: String,
    val username: String,
    val password: String,
    val savedAt: Long
)

object PasswordStore {

    private lateinit var prefs: SharedPreferences
    private var key: SecretKey? = null
    private const val ALIAS = "aether_passwords_key"
    private const val GCM = "AES/GCM/NoPadding"
    private val lock = Any()

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences("aether_passwords", Context.MODE_PRIVATE)
        key = runCatching { loadOrCreateKey() }.getOrNull()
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

    private fun encrypt(plain: String): String? = runCatching {
        val k = key ?: return@runCatching null
        val cipher = Cipher.getInstance(GCM)
        cipher.init(Cipher.ENCRYPT_MODE, k)
        val iv = cipher.iv
        val data = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        Base64.encodeToString(iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(data, Base64.NO_WRAP)
    }.getOrNull()

    private fun decrypt(payload: String): String? = runCatching {
        val k = key ?: return@runCatching null
        val parts = payload.split(":")
        if (parts.size != 2) return@runCatching null
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val data = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipher = Cipher.getInstance(GCM)
        cipher.init(Cipher.DECRYPT_MODE, k, GCMParameterSpec(128, iv))
        String(cipher.doFinal(data), Charsets.UTF_8)
    }.getOrNull()

    private fun readAll(): JSONArray {
        val raw = prefs.getString("items", null) ?: return JSONArray()
        val json = decrypt(raw) ?: return JSONArray()
        return runCatching { JSONArray(json) }.getOrDefault(JSONArray())
    }

    private fun writeAll(items: JSONArray) {
        val enc = encrypt(items.toString()) ?: return
        prefs.edit().putString("items", enc).apply()
    }

    fun all(): List<Credential> = synchronized(lock) {
        val arr = readAll()
        (0 until arr.length()).mapNotNull { i ->
            arr.optJSONObject(i)?.let {
                Credential(
                    host = it.optString("host"),
                    username = it.optString("user"),
                    password = it.optString("pass"),
                    savedAt = it.optLong("ts")
                )
            }
        }
    }

    fun find(host: String): List<Credential> = all().filter { sameHost(it.host, host) }

    fun hasAny(host: String): Boolean = find(host).isNotEmpty()

    private fun sameHost(saved: String, current: String): Boolean {
        val a = saved.lowercase().removePrefix("www.")
        val b = current.lowercase().removePrefix("www.")
        return a == b || b.endsWith(".$a") || a.endsWith(".$b")
    }

    fun save(host: String, username: String, password: String) {
        if (host.isBlank() || password.isBlank()) return
        synchronized(lock) {
            val items = readAll()
            val next = JSONArray()
            for (i in 0 until items.length()) {
                val o = items.optJSONObject(i) ?: continue
                if (!(o.optString("host").equals(host, true) && o.optString("user") == username)) next.put(o)
            }
            next.put(JSONObject().apply {
                put("host", host)
                put("user", username)
                put("pass", password)
                put("ts", System.currentTimeMillis())
            })
            writeAll(next)
        }
    }

    fun remove(host: String, username: String) {
        synchronized(lock) {
            val items = readAll()
            val next = JSONArray()
            for (i in 0 until items.length()) {
                val o = items.optJSONObject(i) ?: continue
                if (!(o.optString("host").equals(host, true) && o.optString("user") == username)) next.put(o)
            }
            writeAll(next)
        }
    }

    fun clear() {
        synchronized(lock) { writeAll(JSONArray()) }
    }
}
