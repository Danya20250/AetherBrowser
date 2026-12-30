package com.himinima.aetherbrowser

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import android.webkit.WebView

/** Ссылка, по которой пользователь долго нажал в WebView. */
data class LinkTap(
    val url: String,
    val isImage: Boolean = false
)

class AetherWebView(context: Context) : WebView(context) {

    var onScrollIdle: (() -> Unit)? = null
    var onScrollState: ((Boolean) -> Unit)? = null
    var onScrollDelta: ((Int) -> Unit)? = null

    /** Долгое нажатие по ссылке: показываем меню действий (копировать / открыть в новой вкладке). */
    var onLinkLongPress: ((LinkTap) -> Unit)? = null

    private val handler = Handler(Looper.getMainLooper())
    private val idleRunnable = Runnable {
        onScrollState?.invoke(false)
        onScrollIdle?.invoke()
    }

    init {
        isLongClickable = true
        setOnLongClickListener {
            val res = hitTestResult
            val url = res?.extra.orEmpty()
            val isLink = res?.type == HitTestResult.SRC_ANCHOR_TYPE ||
                res?.type == HitTestResult.SRC_IMAGE_ANCHOR_TYPE ||
                res?.type == HitTestResult.IMAGE_TYPE
            if (isLink && (url.startsWith("http://", true) || url.startsWith("https://", true))) {
                onLinkLongPress?.invoke(
                    LinkTap(url = url, isImage = res?.type != HitTestResult.SRC_ANCHOR_TYPE)
                )
                true
            } else {
                // Текст: пусть WebView показывает системное меню выделения (Копировать / Поделиться)
                false
            }
        }
    }

    override fun onScrollChanged(l: Int, t: Int, oldl: Int, oldt: Int) {
        super.onScrollChanged(l, t, oldl, oldt)
        onScrollState?.invoke(true)
        val dy = t - oldt
        if (dy != 0) onScrollDelta?.invoke(dy)
        handler.removeCallbacks(idleRunnable)
        handler.postDelayed(idleRunnable, 300)
    }

    /**
     * Системное меню выделения (Копировать / Поделиться / Найти и т.п.) возвращено.
     * Наше меню действий с текстом в хрени убрано: пользователь попросил оставить нативное.
     */
    override fun startActionMode(callback: ActionMode.Callback?, type: Int): ActionMode? {
        val wrapped = object : ActionMode.Callback {
            override fun onCreateActionMode(mode: ActionMode, menu: Menu): Boolean {
                val ok = callback?.onCreateActionMode(mode, menu) ?: false
                menu.add(Menu.NONE, MENU_SHARE, Menu.NONE, "Поделиться")
                menu.add(Menu.NONE, MENU_SEARCH, Menu.NONE, "Найти")
                return ok
            }

            override fun onPrepareActionMode(mode: ActionMode, menu: Menu): Boolean =
                callback?.onPrepareActionMode(mode, menu) ?: false

            override fun onActionItemClicked(mode: ActionMode, item: MenuItem): Boolean {
                when (item.itemId) {
                    MENU_SHARE -> {
                        withSelection { text -> shareText(text) }
                        return true
                    }
                    MENU_SEARCH -> {
                        withSelection { text -> searchText(text) }
                        return true
                    }
                }
                return callback?.onActionItemClicked(mode, item) ?: false
            }

            override fun onDestroyActionMode(mode: ActionMode) {
                callback?.onDestroyActionMode(mode)
            }
        }
        return super.startActionMode(wrapped, type)
    }

    /** Снимает выделение на странице. */
    fun clearSelection() {
        runCatching {
            evaluateJavascript(
                "(function(){try{var s=window.getSelection();if(s&&s.removeAllRanges)s.removeAllRanges();}catch(e){}})();",
                null
            )
        }
    }

    /** Выделяет весь текст страницы (пункт «Выбрать всё»). */
    fun selectAllText(onDone: ((TextSelection?) -> Unit)? = null) {
        runCatching {
            evaluateJavascript(SELECT_ALL_JS) { raw ->
                val text = decodeJsString(raw)
                onDone?.invoke(TextSelection(text).takeIf { it.text.isNotBlank() })
            }
        }.onFailure { onDone?.invoke(null) }
    }

    private fun withSelection(block: (String) -> Unit) {
        runCatching {
            evaluateJavascript(SELECTION_JS) { raw ->
                val text = decodeJsString(raw)
                if (text.isNotBlank()) block(text)
            }
        }
    }

    private fun decodeJsString(raw: String?): String {
        if (raw.isNullOrBlank() || raw == "null") return ""
        return runCatching {
            org.json.JSONTokener(raw).nextValue() as? String ?: ""
        }.getOrDefault("")
    }

    fun copyToClipboard(label: String, text: String) {
        runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText(label, text))
        }
    }

    private fun shareText(text: String) {
        runCatching {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(
                Intent.createChooser(send, "Поделиться").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    private fun searchText(text: String) {
        runCatching {
            context.startActivity(
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(MainActivity.EXTRA_SEARCH_QUERY, text)
                }
            )
        }
    }

    private companion object {
        const val MENU_SHARE = 0x1001
        const val MENU_SEARCH = 0x1002

        const val SELECTION_JS =
            "(function(){try{return (window.getSelection()||'').toString();}catch(e){return '';}})()"

        const val SELECT_ALL_JS =
            "(function(){try{var r=document.createRange();r.selectNodeContents(document.body||document.documentElement);var s=window.getSelection();s.removeAllRanges();s.addRange(r);return (s.toString()||'');}catch(e){return '';}})()"
    }

    fun dispose() {
        handler.removeCallbacks(idleRunnable)
        onScrollIdle = null
        onScrollState = null
        onScrollDelta = null
        onLinkLongPress = null
    }
}
