package com.himinima.aetherbrowser.data

import android.content.Context
import android.content.SharedPreferences

enum class SearchEngine(val id: String, val title: String, val queryUrl: String, val homeUrl: String) {
    GOOGLE("google", "Google", "https://www.google.com/search?q=%s", "https://www.google.com/"),
    DUCKDUCKGO("duckduckgo", "DuckDuckGo", "https://duckduckgo.com/?q=%s", "https://duckduckgo.com/"),
    YANDEX("yandex", "Яндекс", "https://yandex.ru/search/?text=%s", "https://yandex.ru/"),
    STARTPAGE("startpage", "StartPage", "https://www.startpage.com/sp/search?query=%s", "https://www.startpage.com/");

    fun searchUrl(query: String): String =
        queryUrl.format(java.net.URLEncoder.encode(query, "UTF-8"))

    companion object {
        fun fromId(id: String): SearchEngine = entries.firstOrNull { it.id == id } ?: GOOGLE
    }
}

enum class HeaderButton(val id: String, val title: String) {
    DOWNLOADS("downloads", "Загрузки"),
    TABS("tabs", "Вкладки"),
    HISTORY("history", "История"),
    NEW_TAB("newtab", "Новая вкладка");

    companion object {
        fun fromId(id: String): HeaderButton = entries.firstOrNull { it.id == id } ?: NEW_TAB
    }
}

enum class HeaderHoldAction(val id: String, val title: String) {
    RELOAD("reload", "Обновить страницу"),
    HOME("home", "На главную"),
    BACK("back", "Назад"),
    BOOKMARKS("bookmarks", "Закладки"),
    TRANSLATE("translate", "Перевод страницы"),
    SETTINGS("settings", "Настройки");

    companion object {
        fun fromId(id: String): HeaderHoldAction = entries.firstOrNull { it.id == id } ?: RELOAD
    }
}

enum class UpdateFrequency(val id: String) {
    OFF("off"),
    DAILY("daily"),
    WEEKLY("weekly");

    companion object {
        fun fromId(id: String): UpdateFrequency = entries.firstOrNull { it.id == id } ?: DAILY
    }
}

object Settings {
    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences("aether_settings", Context.MODE_PRIVATE)
    }

    private val e: SharedPreferences.Editor get() = prefs.edit()

    var engine: SearchEngine
        get() = SearchEngine.fromId(prefs.getString("engine", SearchEngine.GOOGLE.id) ?: SearchEngine.GOOGLE.id)
        set(value) { e.putString("engine", value.id).apply() }

    var adBlockEnabled: Boolean
        get() = prefs.getBoolean("adblock", true)
        set(value) { e.putBoolean("adblock", value).apply() }

    var jsEnabled: Boolean
        get() = prefs.getBoolean("js", true)
        set(value) { e.putBoolean("js", value).apply() }

    var imagesEnabled: Boolean
        get() = prefs.getBoolean("images", true)
        set(value) { e.putBoolean("images", value).apply() }

    var saveHistory: Boolean
        get() = prefs.getBoolean("save_history", true)
        set(value) { e.putBoolean("save_history", value).apply() }

    var historyTtlMinutes: Int
        get() = prefs.getInt("history_ttl", 60)
        set(value) { e.putInt("history_ttl", value).apply() }

    var tabTtlHours: Int
        get() = prefs.getInt("tab_ttl", 24)
        set(value) { e.putInt("tab_ttl", value).apply() }

    var desktopMode: Boolean
        get() = prefs.getBoolean("desktop", false)
        set(value) { e.putBoolean("desktop", value).apply() }

    var followSystemTheme: Boolean
        get() = prefs.getBoolean("follow_system_theme", true)
        set(value) { e.putBoolean("follow_system_theme", value).apply() }

    var darkModePref: Boolean
        get() = prefs.getBoolean("dark", true)
        set(value) { e.putBoolean("dark", value).apply() }

    fun isDark(context: Context): Boolean {
        if (followSystemTheme) {
            val mode = context.resources.configuration.uiMode and
                android.content.res.Configuration.UI_MODE_NIGHT_MASK
            return mode == android.content.res.Configuration.UI_MODE_NIGHT_YES
        }
        return darkModePref
    }

    var translateTarget: String
        get() = prefs.getString("translate_target", "ru") ?: "ru"
        set(value) { e.putString("translate_target", value).apply() }

    /** Язык интерфейса: system / ru / en / es. */
    var appLanguage: String
        get() = prefs.getString("app_language", "system") ?: "system"
        set(value) { e.putString("app_language", value).apply() }

    var sitesDarkMode: Boolean
        get() = prefs.getBoolean("sites_dark", true)
        set(value) { e.putBoolean("sites_dark", value).apply() }

    var headerButton: HeaderButton
        get() = HeaderButton.fromId(prefs.getString("header_button", HeaderButton.NEW_TAB.id) ?: HeaderButton.NEW_TAB.id)
        set(value) { e.putString("header_button", value.id).apply() }

    var headerHoldEnabled: Boolean
        get() = prefs.getBoolean("header_hold", true)
        set(value) { e.putBoolean("header_hold", value).apply() }

    var headerHoldAction: HeaderHoldAction
        get() = HeaderHoldAction.fromId(prefs.getString("header_hold_action", HeaderHoldAction.RELOAD.id) ?: HeaderHoldAction.RELOAD.id)
        set(value) { e.putString("header_hold_action", value.id).apply() }

    var nickname: String
        get() = prefs.getString("nickname", "") ?: ""
        set(value) { e.putString("nickname", value.trim().take(24)).apply() }

    var onboardingDone: Boolean
        get() = prefs.getBoolean("onboarding_done", false)
        set(value) { e.putBoolean("onboarding_done", value).apply() }

    var hapticsEnabled: Boolean
        get() = prefs.getBoolean("haptics", true)
        set(value) { e.putBoolean("haptics", value).apply() }

    var homepageShowsBookmarks: Boolean
        get() = prefs.getBoolean("home_bookmarks", true)
        set(value) { e.putBoolean("home_bookmarks", value).apply() }

    var textZoom: Int
        get() = prefs.getInt("text_zoom", 92)
        set(value) { e.putInt("text_zoom", value.coerceIn(70, 130)).apply() }

    var updateFrequency: UpdateFrequency
        get() = UpdateFrequency.fromId(prefs.getString("update_frequency", UpdateFrequency.DAILY.id) ?: UpdateFrequency.DAILY.id)
        set(value) { e.putString("update_frequency", value.id).apply() }

    var lastUpdateCheckAt: Long
        get() = prefs.getLong("update_last_check", 0L)
        set(value) { e.putLong("update_last_check", value).apply() }

    var dismissedUpdateTag: String
        get() = prefs.getString("update_dismissed_tag", "") ?: ""
        set(value) { e.putString("update_dismissed_tag", value).apply() }

    /** Темы интересов, выбранные в онбординге: tech,games,sport... */
    var interests: String
        get() = prefs.getString("interests", "") ?: ""
        set(value) { e.putString("interests", value).apply() }

    var interestsAsked: Boolean
        get() = prefs.getBoolean("interests_asked", false)
        set(value) { e.putBoolean("interests_asked", value).apply() }

    fun clearAll() {
        e.clear().apply()
    }
}
