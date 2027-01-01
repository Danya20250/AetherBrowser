package com.himinima.aetherbrowser

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.himinima.aetherbrowser.data.HistoryStore
import com.himinima.aetherbrowser.data.Settings
import com.himinima.aetherbrowser.download.DownloadWatchService
import com.himinima.aetherbrowser.net.AdBlocker
import java.util.UUID

enum class PageState { IDLE, LOADING, READY, ERROR }

class Tab(
    val id: String = UUID.randomUUID().toString(),
    url: String = "",
    title: String = "",
    val incognito: Boolean = false
) {
    var url by mutableStateOf(url)
    var title by mutableStateOf(title)
    var pageTitle by mutableStateOf(title)
    var progress by mutableStateOf(0)
    var state by mutableStateOf(PageState.IDLE)
    var canGoBack by mutableStateOf(false)
    var canGoForward by mutableStateOf(false)
    var errorText by mutableStateOf<String?>(null)
    var errorCode by mutableStateOf(0)
    var loadingUrl by mutableStateOf("")
    var icon by mutableStateOf<Bitmap?>(null)
    var webView: AetherWebView? = null
    /** Хост и обработчик ошибки SSL для кнопки «Всё равно остаться». */
    var sslHost by mutableStateOf<String?>(null)
    var pendingSslHandler: SslErrorHandler? = null
    val allowedSslHosts = mutableSetOf<String>()
}

class TabsController(private val context: Context, private val container: ViewGroup) {

    val tabs = androidx.compose.runtime.mutableStateListOf<Tab>()

    var activeIndex by mutableStateOf(0)
        private set

    val activeTab: Tab?
        get() = tabs.getOrNull(activeIndex)

    var onTabsChanged: (() -> Unit)? = null
    var onPageSampled: ((android.graphics.Bitmap?, android.graphics.Bitmap?) -> Unit)? = null
    var onPageSnapshot: ((android.graphics.Bitmap?) -> Unit)? = null
    var onScrollDelta: ((Int) -> Unit)? = null
    var onScrollState: ((Boolean) -> Unit)? = null
    var sitesDark: Boolean = false
    var incognitoSession: Boolean = false
    var insetsTop: Int = 0
    var insetsBottom: Int = 0
    var onPasswordPrompt: ((String) -> Unit)? = null
    var onPasswordSaved: ((String, String) -> Unit)? = null
    var onDownloadRequest: ((PendingDownload) -> Unit)? = null
    /** Долгий тап по ссылке: показать меню действий (копировать / новая вкладка). */
    var onLinkLongPress: ((LinkTap) -> Unit)? = null
    /** Поиск по странице: сколько совпадений и какое сейчас выбрано (-1 — нет). */
    var findTotal by mutableStateOf(0)
        private set
    var findCurrent by mutableStateOf(-1)
        private set
    var findQuery by mutableStateOf("")
        private set
    /** Ссылка, которую сайт хочет открыть в новом окне (target=_blank и т.п.). */
    var onNewWindowUrl: ((String) -> Unit)? = null
    /** Что сейчас играет на активной странице (для мини-плеера в шапке). */
    var nowPlaying by mutableStateOf<com.himinima.aetherbrowser.ui.MediaState?>(null)
        private set
    private val uiHandler = android.os.Handler(android.os.Looper.getMainLooper())
    var onNeedDownloadsService: (() -> Unit)? = null

    /** Полноэкранный видеослой, который запросил сайт (HTML5 video / fullscreen API). */
    var fullscreenView by mutableStateOf<android.view.View?>(null)
        private set
    private var fullscreenOwner: Tab? = null
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null
    var onFullscreenChanged: ((Boolean) -> Unit)? = null

    fun startFullscreen(tab: Tab, view: android.view.View, callback: WebChromeClient.CustomViewCallback?) {
        fullscreenOwner = tab
        fullscreenCallback = callback
        fullscreenView = view
        view.layoutParams = android.view.ViewGroup.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
            android.view.ViewGroup.LayoutParams.MATCH_PARENT
        )
        // слой кладём в корень окна поверх всей разметки (шапки, отступов), иначе видео
        // обрежется карточкой страницы
        val content = (context as? android.app.Activity)
            ?.findViewById<android.view.ViewGroup>(android.R.id.content)
        val root = content ?: (container.parent as? android.view.ViewGroup) ?: container
        (view.parent as? android.view.ViewGroup)?.removeView(view)
        root.addView(view)
        onFullscreenChanged?.invoke(true)
    }

    /** Выход из полного экрана; notifyPage=false вызывается из самой страницы (onHideCustomView). */
    fun stopFullscreen(notifyPage: Boolean = true) {
        val view = fullscreenView
        val cb = fullscreenCallback
        fullscreenOwner = null
        fullscreenCallback = null
        fullscreenView = null
        if (view != null) {
            runCatching { (view.parent as? android.view.ViewGroup)?.removeView(view) }
        }
        if (notifyPage) runCatching { cb?.onCustomViewHidden() }
        onFullscreenChanged?.invoke(false)
    }

    val isFullscreen: Boolean get() = fullscreenView != null

    init {
        ensureTab()
    }

    fun ensureTab(): Tab {
        if (tabs.isEmpty()) {
            tabs.add(Tab())
            activeIndex = 0
        }
        return tabs[activeIndex]
    }

    fun dropDuplicateEmptyTabs() {
        if (tabs.size <= 1) return
        val firstEmpty = tabs.indexOfFirst { it.url.isBlank() }
        val keep = if (firstEmpty >= 0) firstEmpty else 0
        val activeId = tabs.getOrNull(activeIndex)?.id
        val survivors = tabs.filterIndexed { index, tab -> tab.url.isNotBlank() || index == keep }
        if (survivors.size == tabs.size) return
        val removed = tabs.filter { it !in survivors }
        removed.forEach { detach(it); runCatching { it.webView?.destroy() }; it.webView = null }
        tabs.clear()
        tabs.addAll(survivors)
        activeIndex = tabs.indexOfFirst { it.id == activeId }.coerceAtLeast(0)
        attach(tabs[activeIndex])
        onTabsChanged?.invoke()
    }

    fun newIncognitoTab(url: String = ""): Tab {
        val tab = Tab(url = url, incognito = true)
        tabs.add(tab)
        activeIndex = tabs.lastIndex
        attach(tab)
        if (url.isNotBlank()) navigate(tab, url)
        onTabsChanged?.invoke()
        return tab
    }

    fun newTab(url: String = "", activate: Boolean = true): Tab {
        val tab = Tab(url = url)
        tabs.add(tab)
        if (activate) {
            activeIndex = tabs.lastIndex
            attach(tab)
        }
        onTabsChanged?.invoke()
        return tab
    }

    fun closeTab(index: Int) {
        if (index !in tabs.indices) return
        val tab = tabs[index]
        detach(tab)
        tabs.removeAt(index)
        if (tabs.isEmpty()) {
            tabs.add(Tab())
            activeIndex = 0
            attach(tabs[0])
        } else if (activeIndex >= tabs.size) {
            activeIndex = tabs.lastIndex
            attach(tabs[activeIndex])
        } else {
            attach(tabs[activeIndex])
        }
        onTabsChanged?.invoke()
    }

    fun select(index: Int) {
        if (index !in tabs.indices) return
        activeIndex = index
        attach(tabs[index])
        nowPlaying = null
        mediaRefresh()
        onTabsChanged?.invoke()
    }

    inner class HapticBridge {
        @android.webkit.JavascriptInterface
        fun tick() {
            if (!Settings.hapticsEnabled) return
            uiHandler.post {
                runCatching {
                    val wv = activeTab?.webView ?: return@post
                    if (android.os.Build.VERSION.SDK_INT >= 30) {
                        wv.performHapticFeedback(android.view.HapticFeedbackConstants.CONTEXT_CLICK)
                    } else {
                        wv.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                    }
                }
            }
        }
    }

    inner class MediaBridge(private val tab: Tab) {
        @android.webkit.JavascriptInterface
        fun state(json: String?) {
            uiHandler.post {
                if (tab !== activeTab) return@post
                nowPlaying = parseMediaState(json)
            }
        }
    }

    private fun parseMediaState(raw: String?): com.himinima.aetherbrowser.ui.MediaState? {
        if (raw.isNullOrBlank() || raw == "null") return null
        return runCatching {
            val o = org.json.JSONObject(raw)
            com.himinima.aetherbrowser.ui.MediaState(
                title = o.optString("title", ""),
                artist = o.optString("artist", ""),
                art = o.optString("art", ""),
                durationMs = o.optLong("dur", 0L),
                positionMs = o.optLong("pos", 0L),
                playing = o.optBoolean("playing", false),
                canPrev = o.optBoolean("canPrev", false),
                canNext = o.optBoolean("canNext", false)
            )
        }.getOrNull()
    }

    /** Сброс мини-плеера при уходе активной вкладки на новую страницу. */
    fun onPageStartMedia(tab: Tab) {
        if (tab === activeTab) {
            nowPlaying = null
        }
    }

    private fun evalActiveMedia(js: String) {
        activeTab?.webView?.let { wv -> runCatching { wv.evaluateJavascript(js, null) } }
    }

    fun mediaToggle() = evalActiveMedia("(function(){try{window.__aetherMedia&&window.__aetherMedia.toggle()}catch(e){}})()")
    fun mediaNext() = evalActiveMedia("(function(){try{window.__aetherMedia&&window.__aetherMedia.next()}catch(e){}})()")
    fun mediaPrev() = evalActiveMedia("(function(){try{window.__aetherMedia&&window.__aetherMedia.prev()}catch(e){}})()")
    fun mediaRefresh() = evalActiveMedia("(function(){try{window.__aetherMedia&&window.__aetherMedia.refresh()}catch(e){}})()")

    inner class AetherBridge {
        @android.webkit.JavascriptInterface
        fun focus(host: String) {
            uiHandler.post { onPasswordPrompt?.invoke(host) }
        }

        @android.webkit.JavascriptInterface
        fun submit(host: String, user: String, pass: String) {
            if (pass.isBlank() || host.isBlank()) return
            runCatching { com.himinima.aetherbrowser.data.PasswordStore.save(host, user, pass) }
            uiHandler.post { onPasswordSaved?.invoke(host, user) }
        }
    }

    fun isAppLikePage(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("udm=50") || lower.contains("/aimode") || lower.contains("/ai?")
    }

    private fun isGoogleHost(host: String): Boolean =
        host.startsWith("google.") || host.contains(".google.") || host == "googleusercontent.com"

    fun applySiteTheme(tab: Tab) {
        if (isAppLikePage(tab.url)) {
            runCatching {
                tab.webView?.evaluateJavascript(
                    "(function(){var s=document.getElementById('aether-site-theme');if(s)s.textContent='';})()",
                    null
                )
            }
            return
        }
        val js = SITE_THEME_JS.replace("DARK", if (sitesDark) "true" else "false")
        runCatching { tab.webView?.evaluateJavascript(js, null) }
    }

    fun setContentInsets(tab: Tab, top: Int, bottom: Int) {
        if (insetsTop == top && insetsBottom == bottom) return
        insetsTop = top
        insetsBottom = bottom
        applyContentInsets(tab)
    }

    fun applyContentInsets(tab: Tab) {
        val wv = tab.webView ?: return
        if (insetsTop == 0 && insetsBottom == 0) {
            val clear = "(function(){try{var s=document.getElementById('aether-inset-style');if(s)s.remove();var sp=document.getElementById('aether-bottom-spacer');if(sp)sp.remove();document.documentElement.style.removeProperty('--aether-top');}catch(e){}})();"
            runCatching { wv.evaluateJavascript(clear, null) }
            return
        }
        val bottom = if (isAppLikePage(tab.url)) 0 else insetsBottom
        val js = """
            (function(t,b){
              try{
                var d = window.devicePixelRatio || 1;
                var top = Math.round(t / d);
                var bottom = Math.round(b / d);
                var id='aether-inset-style';
                var s=document.getElementById(id);
                if(!s){ s=document.createElement('style'); s.id=id; (document.head||document.documentElement).appendChild(s); }
                s.textContent =
                  'body{padding-top:'+top+'px !important;padding-bottom:'+bottom+'px !important;box-sizing:border-box !important;}' +
                  'html{scroll-padding-bottom:'+bottom+'px !important;}';
                document.documentElement.style.setProperty('--aether-top', top+'px');
                var sp = document.getElementById('aether-bottom-spacer');
                if (!sp) {
                  sp = document.createElement('div');
                  sp.id = 'aether-bottom-spacer';
                  (document.body || document.documentElement).appendChild(sp);
                }
                sp.style.cssText = 'display:block !important;height:'+bottom+'px !important;width:100% !important;pointer-events:none !important;flex:0 0 auto !important;';
              }catch(e){}
            })(${insetsTop},${bottom});
        """.trimIndent()
        runCatching { wv.evaluateJavascript(js, null) }
    }

    fun fillCredentials(tab: Tab, user: String, pass: String) {
        val wv = tab.webView ?: return
        val u = user.replace("\\", "\\\\").replace("'", "\\'")
        val p = pass.replace("\\", "\\\\").replace("'", "\\'")
        val js = """
            (function(u,p){
              function set(el,v){
                if(!el) return false;
                try{
                  var d=Object.getOwnPropertyDescriptor(el.constructor.prototype,'value');
                  if(d && d.set){ d.set.call(el,v); } else { el.value=v; }
                }catch(e){ el.value=v; }
                el.dispatchEvent(new Event('input',{bubbles:true}));
                el.dispatchEvent(new Event('change',{bubbles:true}));
                return true;
              }
              var pws=document.querySelectorAll('input[type=password]');
              var pw=pws.length?pws[pws.length-1]:null;
              var un=document.querySelector('input[type=email],input[type=text],input[name*=user i],input[name*=login i]');
              set(un,u); set(pw,p);
              if(pw) pw.focus();
            })('$u','$p');
        """.trimIndent()
        runCatching { wv.evaluateJavascript(js, null) }
    }

    /** Пользователь нажал «Всё равно остаться»: разрешаем соединение только для этого хоста. */
    fun proceedSsl(tab: Tab) {
        val handler = tab.pendingSslHandler
        val host = tab.sslHost
        tab.pendingSslHandler = null
        tab.sslHost = null
        if (!host.isNullOrBlank()) tab.allowedSslHosts.add(host)
        tab.errorCode = 0
        tab.errorText = null
        tab.state = PageState.LOADING
        if (handler != null) {
            val proceeded = runCatching {
                handler.proceed()
                true
            }.getOrDefault(false)
            if (!proceeded) tab.webView?.reload()
        } else {
            tab.webView?.reload()
        }
        onTabsChanged?.invoke()
    }

    fun recoverTab(tab: Tab) {
        val url = tab.url
        detach(tab)
        runCatching { tab.webView?.destroy() }
        tab.webView = null
        tab.state = PageState.LOADING
        attach(tab)
        if (url.isNotBlank()) tab.webView?.loadUrl(url)
    }

    fun destroyAll() {
        tabs.forEach { detach(it) }
        tabs.forEach { runCatching { it.webView?.destroy() } }
        tabs.forEach { it.webView = null }
    }

    fun closeAll() {
        tabs.forEach { detach(it) }
        tabs.clear()
        tabs.add(Tab())
        activeIndex = 0
        attach(tabs[0])
        onTabsChanged?.invoke()
    }

    private fun detach(tab: Tab) {
        tab.pendingSslHandler = null
        tab.sslHost = null
        (tab.webView as? AetherWebView)?.dispose()
        tab.webView?.let { wv ->
            runCatching { container.removeView(wv) }
            runCatching { wv.stopLoading() }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun attach(tab: Tab) {
        tabs.forEach { other ->
            if (other !== tab) {
                other.webView?.let { wv ->
                    if (wv.parent != null) container.removeView(wv)
                }
            }
        }
        val existing = tab.webView
        if (existing != null) {
            if (existing.parent == null) {
                container.addView(existing, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            }
            existing.visibility = android.view.View.VISIBLE
            return
        }
        val wv = AetherWebView(context)
        wv.layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        wv.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        wv.settings.apply {
            javaScriptEnabled = Settings.jsEnabled
            domStorageEnabled = true
            databaseEnabled = true
            loadsImagesAutomatically = Settings.imagesEnabled
            blockNetworkImage = !Settings.imagesEnabled
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = true
            displayZoomControls = false
            setSupportZoom(true)
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = false
            allowContentAccess = true
            javaScriptCanOpenWindowsAutomatically = true
            setSupportMultipleWindows(true)
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            cacheMode = WebSettings.LOAD_DEFAULT
            userAgentString = aetherUserAgent(context, Settings.desktopMode)
            textZoom = Settings.textZoom
        }
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            runCatching { wv.settings.forceDark = WebSettings.FORCE_DARK_AUTO }
        }
        wv.isVerticalScrollBarEnabled = true
        CookieManager.getInstance().setAcceptCookie(true)
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true)
        }
        wv.addJavascriptInterface(AetherBridge(), "AetherPw")
        wv.addJavascriptInterface(HapticBridge(), "AetherHaptics")
        wv.addJavascriptInterface(MediaBridge(tab), "AetherMedia")
        // инжектим медиа-мост ДО скриптов страницы: иначе перехват mediaSession.setActionHandler
        // опаздывает и кнопки «назад/следующая» не знают о хендлерах сайта
        try {
            androidx.webkit.WebViewCompat.addDocumentStartJavaScript(
                wv,
                MEDIA_JS,
                setOf("*")
            )
        } catch (e: Throwable) {
            // на старых WebView document-start недоступен — остаётся инъекция из onPageStarted
        }
        wv.webViewClient = AetherWebViewClient(this, tab)
        wv.webChromeClient = AetherChromeClient(tab, this)
        wv.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            val name = com.himinima.aetherbrowser.data.Downloads.resolveFileName(url, contentDisposition, mimeType)
            val request = PendingDownload(
                url = url,
                fileName = name,
                userAgent = userAgent,
                contentDisposition = contentDisposition,
                mimeType = mimeType
            )
            if (onDownloadRequest != null) onDownloadRequest?.invoke(request)
            else {
                com.himinima.aetherbrowser.data.Downloads.enqueue(context, url, userAgent, contentDisposition, mimeType, name, null)
                DownloadWatchService.start(context)
            }
        }
        wv.onScrollIdle = { requestSample() }
        wv.onScrollState = { scrolling -> onScrollState?.invoke(scrolling) }
        wv.onScrollDelta = { dy -> onScrollDelta?.invoke(dy) }
        wv.onLinkLongPress = { tap -> onLinkLongPress?.invoke(tap) }
        wv.setFindListener { activeMatchOrdinal, numberOfMatches, _ ->
            if (tab === activeTab) {
                findTotal = numberOfMatches
                findCurrent = if (numberOfMatches > 0) activeMatchOrdinal else -1
            }
        }
        tab.webView = wv
        container.addView(wv)
        if (tab.url.isNotBlank()) {
            wv.loadUrl(tab.url)
        }
        tab.url.let { }
        onTabsChanged?.invoke()
    }

    private var lastSampleAt = 0L

    fun requestSample() {
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastSampleAt < 450L) return
        lastSampleAt = now
        val wv = activeTab?.webView ?: return
        samplePage(wv, 60L)
    }

    fun samplePage(wv: WebView, delayMs: Long = 450L) {
        uiHandler.postDelayed({
            runCatching {
                val w = wv.width
                val h = wv.height
                if (w <= 0 || h <= 0) return@postDelayed
                val tw = 96
                val th = (h.toFloat() / w * tw).toInt().coerceIn(64, 480)
                val bmp = android.graphics.Bitmap.createBitmap(tw, th, android.graphics.Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(bmp)
                canvas.scale(tw.toFloat() / w, th.toFloat() / h)
                wv.draw(canvas)
                val stripH = (th * 0.26f).toInt().coerceIn(12, th)
                val top = android.graphics.Bitmap.createBitmap(bmp, 0, 0, tw, stripH)
                val bottom = android.graphics.Bitmap.createBitmap(bmp, 0, th - stripH, tw, stripH)
                val blurredTop = com.himinima.aetherbrowser.ui.BlurUtils.blurSmall(top, 2)
                val blurredBottom = com.himinima.aetherbrowser.ui.BlurUtils.blurSmall(bottom, 2)
                onPageSampled?.invoke(blurredTop, blurredBottom)
                onPageSnapshot?.invoke(bmp)
            }
        }, delayMs)
    }

    /** Поиск по странице: подсвечивает совпадения и переходит к первому. */
    fun findInPage(tab: Tab, query: String) {
        val wv = tab.webView ?: return
        val q = query.trim()
        findQuery = q
        if (q.isEmpty()) {
            wv.clearMatches()
            findTotal = 0
            findCurrent = -1
            return
        }
        findTotal = 0
        findCurrent = -1
        wv.findAllAsync(q)
    }

    /** Следующее совпадение поиска (вперёд или назад). */
    fun findNext(forward: Boolean = true) {
        val wv = activeTab?.webView ?: return
        if (findQuery.isBlank()) return
        wv.findNext(forward)
    }

    /** Закрывает поиск по странице: снимает подсветку. */
    fun clearFind() {
        val wv = activeTab?.webView
        wv?.clearMatches()
        findQuery = ""
        findTotal = 0
        findCurrent = -1
    }

    /** Ссылка из window.open / target=_blank: открываем в новой вкладке текущего браузера. */
    fun handleNewWindow(url: String) {
        val target = url.trim().takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
        if (target == null) return
        onNewWindowUrl?.invoke(target)
    }

    fun navigate(tab: Tab, input: String) {
        val url = normalizeInput(input)
        if (url.isBlank()) return
        tab.url = url
        tab.state = PageState.LOADING
        tab.errorText = null
        val wv = tab.webView ?: run {
            attach(tab)
            tab.webView
        } ?: return
        tab.loadingUrl = url
        wv.loadUrl(url)
        onTabsChanged?.invoke()
    }

    fun reload(tab: Tab) {
        tab.webView?.reload()
    }

    fun stop(tab: Tab) {
        tab.webView?.stopLoading()
        tab.state = PageState.READY
    }

    fun goBack(tab: Tab): Boolean {
        val wv = tab.webView ?: return false
        if (wv.canGoBack()) {
            wv.goBack()
            return true
        }
        return false
    }

    fun goForward(tab: Tab) {
        val wv = tab.webView ?: return
        if (wv.canGoForward()) wv.goForward()
    }

    fun goHome(tab: Tab) {
        tab.url = ""
        tab.title = ""
        tab.pageTitle = ""
        tab.state = PageState.IDLE
        tab.errorText = null
        tab.webView?.let { wv ->
            wv.stopLoading()
            wv.loadUrl("about:blank")
        }
        onTabsChanged?.invoke()
    }

    fun applyTextZoom() {
        tabs.forEach { it.webView?.settings?.textZoom = Settings.textZoom }
    }

    fun updateSettings() {
        tabs.forEach { tab ->
            tab.webView?.settings?.apply {
                javaScriptEnabled = Settings.jsEnabled
                loadsImagesAutomatically = Settings.imagesEnabled
                blockNetworkImage = !Settings.imagesEnabled
                textZoom = Settings.textZoom
                userAgentString = aetherUserAgent(context, Settings.desktopMode)
            }
            tab.webView?.reload()
        }
    }

    fun snapshotTitles(): List<Triple<String, String, String>> =
        tabs.map { Triple(it.id, it.url, if (it.pageTitle.isNotBlank()) it.pageTitle else it.title) }

    companion object {
        /**
         * Собственный User-Agent: браузер представляется как AetherBrowser, а не как
         * стандартный Android WebView с версией системы и токеном wv. Версию Chrome
         * берём из установленного WebView, чтобы сайты не считали браузер устаревшим.
         */
        fun aetherUserAgent(context: Context, desktop: Boolean): String {
            val version = runCatching {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName
            }.getOrNull().orEmpty().ifBlank { "1.0" }
            val chrome = runCatching {
                Regex("Chrome/([0-9]+(?:\\.[0-9]+)*)")
                    .find(WebSettings.getDefaultUserAgent(context))
                    ?.groupValues
                    ?.getOrNull(1)
            }.getOrNull().orEmpty().ifBlank { "131.0.0.0" }
            return if (desktop) {
                "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) " +
                    "Chrome/$chrome Safari/537.36 AetherBrowser/$version"
            } else {
                "Mozilla/5.0 (Linux; Android 10; AetherBrowser) AppleWebKit/537.36 " +
                    "(KHTML, like Gecko) Chrome/$chrome Mobile Safari/537.36 AetherBrowser/$version"
            }
        }

        fun normalizeInput(input: String): String {
            val q = input.trim()
            if (q.isEmpty()) return ""
            if (q.startsWith("http://") || q.startsWith("https://")) return q
            if (q.startsWith("about:") || q.startsWith("file:")) return q
            if (q.contains(' ') || !q.contains('.')) {
                return Settings.engine.searchUrl(q)
            }
            val looksLikeDomain = Regex("^[a-zA-Zа-яА-Я0-9-]+(\\.[a-zA-Zа-яА-Я0-9-]+)+(/.*)?$").matches(q)
            if (looksLikeDomain || q.startsWith("localhost")) {
                return "https://$q"
            }
            return Settings.engine.searchUrl(q)
        }
    }
}

private val SITE_THEME_JS = """
(function(dark){
  try {
    var id = 'aether-site-theme';
    var st = document.getElementById(id);
    if (!st) { st = document.createElement('style'); st.id = id; (document.head || document.documentElement).appendChild(st); }
    if (!dark) { st.textContent = ''; return; }
    var bg = getComputedStyle(document.body).backgroundColor;
    if (!bg || bg === 'rgba(0, 0, 0, 0)' || bg === 'transparent') bg = getComputedStyle(document.documentElement).backgroundColor;
    var m = bg.match(/rgba?\(\s*(\d+)[,\s]+(\d+)[,\s]+(\d+)/);
    var L = 1;
    if (m) L = (0.299 * (+m[1]) + 0.587 * (+m[2]) + 0.114 * (+m[3])) / 255;
    if (L < 0.5) { st.textContent = ':root{color-scheme:dark}'; return; }
    st.textContent =
      'html{filter:invert(1) hue-rotate(180deg) !important;background:#0d0f13 !important}' +
      'img,video,picture,svg,canvas,[style*="background-image"]{filter:invert(1) hue-rotate(180deg) !important}';
  } catch(e) {}
})(DARK);
""".trimIndent()

private val HAPTICS_JS = """
(function(){
  if (window.__aetherHaptics) return;
  window.__aetherHaptics = true;
  var last = 0;
  function target(t){
    try {
      if (!t || !t.closest) return null;
      return t.closest('a,button,[role=button],input[type=submit],input[type=button],input[type=checkbox],input[type=radio],.btn');
    } catch(e) { return null; }
  }
  document.addEventListener('pointerdown', function(e){
    if (!target(e.target)) return;
    var now = Date.now();
    if (now - last < 90) return;
    last = now;
    try { AetherHaptics.tick(); } catch(err) {}
  }, true);
})();
""".trimIndent()

private val MEDIA_JS = """
(function(){
  if (window.__aetherMedia && window.__aetherMedia.refresh) {
    try { window.__aetherMedia.refresh(); } catch(e) {}
    return;
  }
  var handlers = {};
  try {
    var ms = navigator.mediaSession;
    if (ms) {
      // перехватываем setActionHandler и на объекте, и на прототипе — чтобы поймать
      // обработчики, назначенные как до, так и после нашей инъекции
      var patchProto = function(target, key) {
        try {
          var orig = target[key];
          if (!orig) return;
          var wrapper = function(action, handler) {
            try { handlers[action] = handler || null; } catch(e) {}
            try { return orig.call(ms, action, handler); } catch(e) { return undefined; }
          };
          try { target[key] = wrapper; } catch(e) {}
          try { Object.defineProperty(target, key, { value: wrapper, configurable: true }); } catch(e) {}
        } catch(e) {}
      };
      if (!ms.__aetherPatched) {
        try { Object.defineProperty(ms, '__aetherPatched', { value: true }); } catch(e) {}
        patchProto(ms, 'setActionHandler');
        try {
          var proto = Object.getPrototypeOf(ms);
          if (proto && proto !== Object.prototype) patchProto(proto, 'setActionHandler');
        } catch(e) {}
      }
    }
  } catch(e) {}
  var active = null;
  var lastSent = 0;
  function mediaEls() {
    try { return Array.prototype.slice.call(document.querySelectorAll('audio,video')); } catch(e) { return []; }
  }
  function pickActive() {
    var els = mediaEls();
    for (var i = 0; i < els.length; i++) {
      if (!els[i].paused && !els[i].ended) { active = els[i]; return active; }
    }
    // поставленный на паузу текущий элемент остаётся в плеере, чтобы его можно было продолжить
    if (active && els.indexOf(active) >= 0) return active;
    return null;
  }
  function metaInfo() {
    try {
      var m = navigator.mediaSession && navigator.mediaSession.metadata;
      if (m) {
        var art = '';
        try {
          if (m.artwork && m.artwork.length) art = m.artwork[m.artwork.length - 1].src || '';
        } catch(e) {}
        return { title: m.title || '', artist: m.artist || '', art: art };
      }
    } catch(e) {}
    return { title: '', artist: '', art: '' };
  }
  function send() {
    try {
      var el = pickActive();
      if (!el) {
        if (active) {
          active = null;
          try { AetherMedia.state('null'); } catch(e) {}
        }
        return;
      }
      var now = Date.now();
      var meta = metaInfo();
      var title = meta.title || document.title || 'Аудио';
      var artist = meta.artist || '';
      var art = meta.art;
      if (!art) {
        var poster = el.getAttribute && el.getAttribute('poster');
        if (poster) art = poster;
      }
      if (!art) {
        try {
          var icon = document.querySelector('link[rel~="icon"]');
          if (icon && icon.href) art = icon.href;
        } catch(e) {}
      }
      var dur = (isFinite(el.duration) && el.duration > 0) ? Math.round(el.duration * 1000) : 0;
      var pos = isFinite(el.currentTime) ? Math.round(el.currentTime * 1000) : 0;
      var state = JSON.stringify({
        title: title, artist: artist, art: art,
        dur: dur, pos: pos, playing: !el.paused,
        canPrev: !!(handlers['previoustrack'] || mediaEls().length > 0),
        canNext: !!(handlers['nexttrack'] || mediaEls().length > 0)
      });
      if (now - lastSent > 400 || el.paused) {
        lastSent = now;
        try { AetherMedia.state(state); } catch(e) {}
      }
    } catch(e) {}
  }
  var evs = ['play','pause','ended','loadedmetadata','durationchange','playing'];
  for (var i = 0; i < evs.length; i++) document.addEventListener(evs[i], send, true);
  setInterval(send, 1000);
  window.__aetherMedia = {
    refresh: send,
    toggle: function() {
      var el = pickActive() || mediaEls()[0];
      if (!el) return;
      try {
        if (el.paused) {
          var p = el.play();
          if (p && p.catch) p.catch(function(){});
        } else {
          el.pause();
        }
      } catch(e) {}
    },
    next: function() {
      if (handlers['nexttrack']) {
        try { handlers['nexttrack']({action:'nexttrack'}); return; } catch(e) {}
      }
      // fallback: если страница не дала nexttrack — переходим к следующему медиа в документе
      var els = mediaEls();
      if (els.length > 1) {
        var cur = pickActive();
        var i = els.indexOf(cur);
        var nx = els[(i + 1) % els.length];
        if (nx) {
          try { if (cur) cur.pause(); nx.currentTime = 0; nx.play().catch(function(){}); } catch(e) {}
        }
      }
    },
    prev: function() {
      if (handlers['previoustrack']) {
        try { handlers['previoustrack']({action:'previoustrack'}); return; } catch(e) {}
      }
      var el = pickActive() || mediaEls()[0];
      if (el) { try { el.currentTime = 0; } catch(e) {} }
    }
  };
})();
""".trimIndent()

private val PASSWORDS_JS = """
(function(){
  if (window.__aetherPwWatch) return;
  window.__aetherPwWatch = true;
  function isPw(el){ return el && el.tagName === 'INPUT' && el.type === 'password'; }
  document.addEventListener('focusin', function(e){
    var t = e.target;
    if (!t || t.tagName !== 'INPUT') return;
    if (isPw(t) || t.type === 'email' || (t.autocomplete && t.autocomplete.indexOf('username') >= 0)) {
      try { AetherPw.focus(location.hostname); } catch(err) {}
    }
  }, true);
  document.addEventListener('submit', function(e){
    try {
      var f = e.target;
      if (!f || !f.querySelector) return;
      var pw = f.querySelector('input[type=password]');
      if (!pw || !pw.value) return;
      var u = f.querySelector('input[type=email],input[type=text],input[name*=user i],input[name*=login i]');
      AetherPw.submit(location.hostname, u ? u.value : '', pw.value);
    } catch(err) {}
  }, true);
  document.addEventListener('click', function(e){
    var t = e.target;
    if (!t) return;
    var txt = (t.innerText || '').toLowerCase();
    if (t.tagName === 'BUTTON' && (t.type === 'submit' || txt.indexOf('войти') >= 0 || txt.indexOf('вход') >= 0 || txt.indexOf('sign in') >= 0 || txt.indexOf('log in') >= 0)) {
      var form = t.closest && t.closest('form');
      if (!form) return;
      var pw = form.querySelector('input[type=password]');
      if (!pw || !pw.value) return;
      var u = form.querySelector('input[type=email],input[type=text],input[name*=user i],input[name*=login i]');
      try { AetherPw.submit(location.hostname, u ? u.value : '', pw.value); } catch(err) {}
    }
  }, true);
})();
""".trimIndent()

private class AetherWebViewClient(
    private val controller: TabsController,
    private val tab: Tab
) : WebViewClient() {

    override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
        if (request == null) return null
        // документ никогда не блокируем — иначе страница «зависает» на белом экране
        if (request.isForMainFrame) return null
        val url = request.url?.toString() ?: return null
        return if (AdBlocker.shouldBlock(url)) AdBlocker.emptyResponse() else null
    }

    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
        val url = request?.url?.toString() ?: return false
        val scheme = Uri.parse(url).scheme?.lowercase()
        if (scheme == "http" || scheme == "https") {
            // адресную строку-переходы по http/https никогда не блокируем целиком:
            // блокировщик рекламы работает только на уровне подресурсов
            return false
        }
        if (scheme == "about" || scheme == "javascript" || scheme == "data") return false
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            view?.context?.startActivity(intent)
            true
        } catch (e: Exception) {
            true
        }
    }

    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        tab.state = PageState.LOADING
        tab.loadingUrl = url ?: ""
        tab.updateNav(view)
        if (!url.isNullOrBlank()) tab.url = url
        if (Settings.adBlockEnabled) {
            runCatching {
                view?.evaluateJavascript(AdBlocker.elementPickerScript(), null)
            }
        }
        controller.onPageStartMedia(tab)
        runCatching { view?.evaluateJavascript(MEDIA_JS, null) }
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url, )
        if (tab.state == PageState.ERROR) {
            tab.updateNav(view)
            return
        }
        tab.state = PageState.READY
        tab.url = url ?: tab.url
        tab.pageTitle = view?.title ?: tab.pageTitle
        tab.title = tab.pageTitle
        tab.updateNav(view)
        tab.icon = view?.favicon
        if (!url.isNullOrBlank() && Settings.saveHistory && !tab.incognito && !controller.incognitoSession) {
            HistoryStore.add(url, view?.title ?: url)
        }
        if (Settings.adBlockEnabled) {
            runCatching {
                view?.evaluateJavascript(AdBlocker.cosmeticScript(AdBlocker.cosmeticCss), null)
            }
        }
        runCatching { view?.evaluateJavascript(PASSWORDS_JS, null) }
        runCatching { view?.evaluateJavascript(HAPTICS_JS, null) }
        runCatching { view?.evaluateJavascript(MEDIA_JS, null) }
        controller.applyContentInsets(tab)
        controller.applySiteTheme(tab)
        if (view != null) controller.samplePage(view)
    }

    override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: android.webkit.WebResourceError?) {
        super.onReceivedError(view, request, error)
        if (request?.isForMainFrame != true) return
        val code = if (android.os.Build.VERSION.SDK_INT >= 23) error?.errorCode ?: 0 else 0
        val desc = if (android.os.Build.VERSION.SDK_INT >= 23) error?.description?.toString().orEmpty() else ""
        tab.errorCode = code
        tab.errorText = if (code == ERROR_HOST_LOOKUP || code == ERROR_CONNECT || code == ERROR_TIMEOUT || code == ERROR_IO) {
            "Нет интернета"
        } else if (desc.isNotBlank()) {
            desc
        } else {
            "Не удалось загрузить страницу"
        }
        tab.state = PageState.ERROR
        tab.updateNav(view)
    }

    override fun onReceivedHttpError(view: WebView?, request: WebResourceRequest?, errorResponse: WebResourceResponse?) {
        super.onReceivedHttpError(view, request, errorResponse)
        if (request?.isForMainFrame != true) return
        val code = errorResponse?.statusCode ?: 0
        if (code >= 400) {
            tab.errorCode = 1000 + code
            tab.errorText = when (code) {
                404 -> "Страница не найдена"
                403 -> "Доступ запрещён"
                in 500..599 -> "Ошибка сервера"
                else -> "Нет интернета"
            }
            tab.state = PageState.ERROR
            tab.updateNav(view)
        }
    }

    override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: android.net.http.SslError?) {
        val host = runCatching {
            Uri.parse(error?.url ?: view?.url ?: tab.url).host
        }.getOrNull().orEmpty()
        if (host.isNotBlank() && tab.allowedSslHosts.contains(host)) {
            handler?.proceed()
            return
        }
        tab.pendingSslHandler = handler
        tab.sslHost = host.ifBlank { null }
        tab.errorCode = -1
        tab.errorText = "Небезопасное соединение"
        tab.state = PageState.ERROR
        tab.updateNav(view)
    }

    override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
        runCatching { controller.recoverTab(tab) }
        return true
    }

    private fun Tab.updateNav(view: WebView?) {
        canGoBack = view?.canGoBack() == true
        canGoForward = view?.canGoForward() == true
        controller.onTabsChanged?.invoke()
    }
}

private class AetherChromeClient(
    private val tab: Tab,
    private val controller: TabsController
) : WebChromeClient() {
    private val main = Handler(Looper.getMainLooper())
    private var lastCosmeticProgress = 0

    // сайты открывают ссылки через window.open / target=_blank: не теряем такие переходы,
    // а открываем их в новой вкладке браузера. URL забираем через вспомогательный WebView:
    // hitTestResult в момент onCreateWindow часто пустой, из-за чего кнопки «не работали».
    override fun onCreateWindow(
        view: WebView?,
        isDialog: Boolean,
        isUserGesture: Boolean,
        resultMsg: android.os.Message?
    ): Boolean {
        val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
        val popup = WebView(view?.context ?: return false)
        popup.webViewClient = object : WebViewClient() {
            private var handled = false
            private fun open(url: String?): Boolean {
                if (handled) return true
                val target = url?.trim().orEmpty()
                if (target.startsWith("http://", true) || target.startsWith("https://", true)) {
                    handled = true
                    controller.handleNewWindow(target)
                    runCatching { popup.destroy() }
                }
                return true
            }

            override fun shouldOverrideUrlLoading(v: WebView?, request: WebResourceRequest?): Boolean =
                open(request?.url?.toString())

            @Deprecated("Deprecated in Java")
            override fun shouldOverrideUrlLoading(v: WebView?, url: String?): Boolean =
                open(url)

            override fun onPageStarted(v: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(v, url, favicon)
                open(url)
            }
        }
        transport.webView = popup
        resultMsg.sendToTarget()
        return true
    }

    override fun onProgressChanged(view: WebView?, newProgress: Int) {
        // Косметику применяем уже на раннем этапе загрузки, чтобы пустые рекламные
        // контейнеры не успевали пожить отдельным белым пятном до onPageFinished.
        val crossedEarly = newProgress >= 30 && lastCosmeticProgress < 30
        lastCosmeticProgress = newProgress
        if (crossedEarly && Settings.adBlockEnabled) {
            runCatching {
                view?.evaluateJavascript(AdBlocker.cosmeticScript(AdBlocker.cosmeticCss), null)
            }
        }
        main.post {
            tab.progress = newProgress
            if (newProgress >= 100 && tab.state == PageState.LOADING) tab.state = PageState.READY
        }
    }

    override fun onReceivedTitle(view: WebView?, title: String?) {
        if (!title.isNullOrBlank()) {
            tab.pageTitle = title
            tab.title = title
        }
    }

    override fun onReceivedIcon(view: WebView?, icon: Bitmap?) {
        if (icon != null) tab.icon = icon
    }

    // Сайт или видеоплеер просит полный экран (HTML5 video, Fullscreen API, iframes).
    override fun onShowCustomView(view: android.view.View?, callback: CustomViewCallback?) {
        if (view == null) return
        controller.startFullscreen(tab, view, callback)
    }

    override fun onHideCustomView() {
        controller.stopFullscreen(notifyPage = false)
    }

    override fun onPermissionRequest(request: PermissionRequest?) {
        request?.deny()
    }

    override fun onGeolocationPermissionsShowPrompt(origin: String?, callback: GeolocationPermissions.Callback?) {
        callback?.invoke(origin, false, false)
    }

    override fun onShowFileChooser(
        webView: WebView?,
        filePathCallback: android.webkit.ValueCallback<Array<Uri>>?,
        fileChooserParams: FileChooserParams?
    ): Boolean = try {
        val intent = fileChooserParams?.createIntent()
        if (intent != null) {
            if (webView != null) {
                com.himinima.aetherbrowser.ui.FileChooserHolder.pending = filePathCallback
                com.himinima.aetherbrowser.ui.FileChooserHolder.open(webView.context, intent)
            }
        }
        true
    } catch (e: Exception) {
        false
    }
}
