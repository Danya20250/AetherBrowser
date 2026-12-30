package com.himinima.aetherbrowser

import android.content.Context
import com.himinima.aetherbrowser.data.Settings
import com.himinima.aetherbrowser.data.UpdateFrequency
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(
    val tag: String,
    val version: String,
    val name: String,
    val notes: String,
    val pageUrl: String,
    val apkUrl: String?
)

object UpdateChecker {
    private const val RELEASES_URL =
        "https://api.github.com/repos/Danya20250/AetherBrowser/releases/latest"
    private const val DAY_MS = 24L * 60L * 60L * 1000L
    private const val WEEK_MS = 7L * DAY_MS

    fun currentVersion(context: Context): String {
        return runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "0"
    }

    fun shouldCheck(lastCheckAt: Long, frequency: UpdateFrequency, now: Long = System.currentTimeMillis()): Boolean {
        val interval = when (frequency) {
            UpdateFrequency.OFF -> return false
            UpdateFrequency.DAILY -> DAY_MS
            UpdateFrequency.WEEKLY -> WEEK_MS
        }
        if (lastCheckAt <= 0L) return true
        return now - lastCheckAt >= interval
    }

    /** Сравнивает версии вида 1.10.0 и 1.9.0; суффиксы после дефиса игнорируются. */
    fun isNewer(remote: String, current: String): Boolean {
        val a = parseVersion(remote)
        val b = parseVersion(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val left = a.getOrElse(i) { 0 }
            val right = b.getOrElse(i) { 0 }
            if (left != right) return left > right
        }
        return false
    }

    private fun parseVersion(value: String): List<Int> {
        val clean = value.trim().removePrefix("v").removePrefix("V").substringBefore('-')
        return clean.split('.').map { part -> part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
    }

    suspend fun check(context: Context): Result<ReleaseInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val connection = (URL(RELEASES_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "AetherBrowser/${currentVersion(context)}")
            }
            try {
                val code = connection.responseCode
                if (code !in 200..299) throw IOException("GitHub HTTP $code")
                val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val json = JSONObject(body)
                val tag = json.optString("tag_name").trim()
                val version = tag.removePrefix("v").removePrefix("V")
                if (version.isBlank()) throw IOException("Release without version")
                val assets = json.optJSONArray("assets")
                var apkUrl: String? = null
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name")
                        if (name.endsWith(".apk", ignoreCase = true)) {
                            apkUrl = asset.optString("browser_download_url").takeIf { it.isNotBlank() }
                            break
                        }
                    }
                }
                ReleaseInfo(
                    tag = tag,
                    version = version,
                    name = json.optString("name").ifBlank { "Aether Browser $version" },
                    notes = json.optString("body").orEmpty().trim(),
                    pageUrl = json.optString("html_url").ifBlank {
                        "https://github.com/Danya20250/AetherBrowser/releases/tag/$tag"
                    },
                    apkUrl = apkUrl
                )
            } finally {
                connection.disconnect()
            }
        }
    }

    /** Автоматическая проверка при запуске. Возвращает найденный релиз, если доступна новая версия. */
    suspend fun checkOnLaunch(context: Context): ReleaseInfo? {
        val frequency = Settings.updateFrequency
        if (!shouldCheck(Settings.lastUpdateCheckAt, frequency)) return null
        Settings.lastUpdateCheckAt = System.currentTimeMillis()
        val release = check(context).getOrNull() ?: return null
        if (!isNewer(release.version, currentVersion(context))) return null
        if (Settings.dismissedUpdateTag == release.tag) return null
        return release
    }
}
