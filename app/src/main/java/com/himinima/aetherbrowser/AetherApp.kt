package com.himinima.aetherbrowser

import android.app.Application
import android.content.Context
import android.os.Handler
import android.os.Looper
import com.himinima.aetherbrowser.data.BookmarkStore
import com.himinima.aetherbrowser.data.HistoryStore
import com.himinima.aetherbrowser.data.SessionStore
import com.himinima.aetherbrowser.data.Settings
import com.himinima.aetherbrowser.net.AdBlocker

class AetherApp : Application() {

    override fun onCreate() {
        super.onCreate()
        instance = this
        Settings.init(this)
        com.himinima.aetherbrowser.data.SecureStore.init(this)
        HistoryStore.init(this)
        BookmarkStore.init(this)
        SessionStore.init(this)
        com.himinima.aetherbrowser.data.PasswordStore.init(this)
        AdBlocker.init(this)
        startTicker()
    }

    private fun startTicker() {
        val handler = Handler(Looper.getMainLooper())
        handler.post(object : Runnable {
            override fun run() {
                HistoryStore.autoPurge()
                SessionStore.purgeIfStale()
                handler.postDelayed(this, 60_000L)
            }
        })
    }

    companion object {
        lateinit var instance: AetherApp
            private set

        fun ctx(): Context = instance
    }
}
