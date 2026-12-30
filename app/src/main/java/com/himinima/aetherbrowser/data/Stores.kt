package com.himinima.aetherbrowser.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

data class HistoryEntry(
    val url: String,
    val title: String,
    val timestamp: Long
)

data class BookmarkEntry(
    val url: String,
    val title: String,
    val timestamp: Long
)

data class TabEntry(
    val id: String,
    val url: String,
    val title: String,
    val updatedAt: Long
)

object HistoryStore {
    private lateinit var prefs: SharedPreferences
    private val lock = Any()

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences("aether_history", Context.MODE_PRIVATE)
    }

    private fun raw(): JSONArray = runCatching {
        JSONArray(SecureStore.decode(prefs.getString("items", null)) ?: "[]")
    }.getOrDefault(JSONArray())

    private fun save(items: JSONArray) {
        SecureStore.encode(items.toString())?.let {
            prefs.edit().putString("items", it).apply()
        }
    }

    private fun ttlMs(): Long = Settings.historyTtlMinutes.coerceAtLeast(1) * 60_000L

    fun add(url: String, title: String) {
        if (!Settings.saveHistory) return
        if (url.isBlank()) return
        if (url.startsWith("data:") || url.startsWith("about:")) return
        synchronized(lock) {
            val now = System.currentTimeMillis()
            val items = JSONArray()
            items.put(JSONObject().apply {
                put("url", url)
                put("title", title)
                put("ts", now)
            })
            val existing = raw()
            for (i in 0 until existing.length()) {
                val o = existing.optJSONObject(i) ?: continue
                if (now - o.optLong("ts", 0L) > ttlMs()) continue
                if (o.optString("url") == url && now - o.optLong("ts") < 5000) continue
                items.put(o)
            }
            while (items.length() > 400) items.remove(items.length() - 1)
            save(items)
        }
    }

    fun purge(maxAgeMs: Long) {
        synchronized(lock) {
            val now = System.currentTimeMillis()
            val existing = raw()
            val kept = JSONArray()
            for (i in 0 until existing.length()) {
                val o = existing.optJSONObject(i) ?: continue
                if (now - o.optLong("ts", 0L) <= maxAgeMs) kept.put(o)
            }
            save(kept)
        }
    }

    fun autoPurge() {
        if (Settings.historyTtlMinutes <= 0) return
        purge(ttlMs())
    }

    fun all(): List<HistoryEntry> {
        autoPurge()
        val out = ArrayList<HistoryEntry>()
        synchronized(lock) {
            val items = raw()
            for (i in 0 until items.length()) {
                val o = items.optJSONObject(i) ?: continue
                out.add(
                    HistoryEntry(
                        url = o.optString("url"),
                        title = o.optString("title", o.optString("url")),
                        timestamp = o.optLong("ts", 0L)
                    )
                )
            }
        }
        return out
    }

    fun clear() {
        synchronized(lock) { save(JSONArray()) }
    }
}

object BookmarkStore {
    private lateinit var prefs: SharedPreferences
    private val lock = Any()

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences("aether_bookmarks", Context.MODE_PRIVATE)
    }

    private fun raw(): JSONArray = runCatching {
        JSONArray(SecureStore.decode(prefs.getString("items", null)) ?: "[]")
    }.getOrDefault(JSONArray())

    private fun save(items: JSONArray) {
        SecureStore.encode(items.toString())?.let {
            prefs.edit().putString("items", it).apply()
        }
    }

    fun all(): List<BookmarkEntry> {
        val out = ArrayList<BookmarkEntry>()
        synchronized(lock) {
            val items = raw()
            for (i in 0 until items.length()) {
                val o = items.optJSONObject(i) ?: continue
                out.add(
                    BookmarkEntry(
                        url = o.optString("url"),
                        title = o.optString("title", o.optString("url")),
                        timestamp = o.optLong("ts", 0L)
                    )
                )
            }
        }
        return out
    }

    fun isBookmarked(url: String): Boolean = all().any { it.url == url }

    fun toggle(url: String, title: String): Boolean {
        if (url.isBlank()) return false
        synchronized(lock) {
            val items = raw()
            var removed = false
            val kept = JSONArray()
            for (i in 0 until items.length()) {
                val o = items.optJSONObject(i) ?: continue
                if (o.optString("url") == url) {
                    removed = true
                } else {
                    kept.put(o)
                }
            }
            if (!removed) {
                val fresh = JSONArray()
                fresh.put(JSONObject().apply {
                    put("url", url)
                    put("title", if (title.isBlank()) url else title)
                    put("ts", System.currentTimeMillis())
                })
                for (i in 0 until kept.length()) fresh.put(kept.getJSONObject(i))
                save(fresh)
            } else {
                save(kept)
            }
            return !removed
        }
    }

    fun remove(url: String) {
        synchronized(lock) {
            val items = raw()
            val kept = JSONArray()
            for (i in 0 until items.length()) {
                val o = items.optJSONObject(i) ?: continue
                if (o.optString("url") != url) kept.put(o)
            }
            save(kept)
        }
    }

    fun clear() {
        synchronized(lock) { save(JSONArray()) }
    }
}

object SessionStore {
    private lateinit var prefs: SharedPreferences
    private val lock = Any()

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences("aether_session", Context.MODE_PRIVATE)
    }

    private fun raw(): JSONArray = runCatching {
        JSONArray(SecureStore.decode(prefs.getString("tabs", null)) ?: "[]")
    }.getOrDefault(JSONArray())

    fun tabs(): List<TabEntry> {
        purgeIfStale()
        val out = ArrayList<TabEntry>()
        synchronized(lock) {
            val items = raw()
            for (i in 0 until items.length()) {
                val o = items.optJSONObject(i) ?: continue
                out.add(
                    TabEntry(
                        id = o.optString("id"),
                        url = o.optString("url"),
                        title = o.optString("title", ""),
                        updatedAt = o.optLong("ts", 0L)
                    )
                )
            }
        }
        return out
    }

    fun saveTabs(tabs: List<TabEntry>) {
        synchronized(lock) {
            val items = JSONArray()
            tabs.forEach { t ->
                items.put(JSONObject().apply {
                    put("id", t.id)
                    put("url", t.url)
                    put("title", t.title)
                    put("ts", if (t.updatedAt == 0L) System.currentTimeMillis() else t.updatedAt)
                })
            }
            SecureStore.encode(items.toString())?.let {
                prefs.edit().putString("tabs", it).apply()
            }
        }
    }

    fun purgeIfStale() {
        if (Settings.tabTtlHours <= 0) return
        val ttlHours = Settings.tabTtlHours.coerceAtLeast(1)
        val lastDay = prefs.getLong("last_day", 0L)
        val now = System.currentTimeMillis()
        val changedDay = now - lastDay > ttlHours * 3_600_000L
        if (changedDay) {
            val empty = SecureStore.encode("[]") ?: "[]"
            prefs.edit().putString("tabs", empty).putLong("last_day", now).apply()
        } else if (lastDay == 0L) {
            prefs.edit().putLong("last_day", now).apply()
        }
    }

    fun clearTabs() {
        val empty = SecureStore.encode("[]") ?: "[]"
        prefs.edit().putString("tabs", empty).putLong("last_day", System.currentTimeMillis()).apply()
    }
}
