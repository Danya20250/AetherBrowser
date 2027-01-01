package com.himinima.aetherbrowser.net

import android.content.Context
import com.himinima.aetherbrowser.data.Settings
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicInteger

object AdBlocker {

    private val hosts = HashSet<String>(131072)
    private val allow = HashSet<String>(4096)
    private val pathRules = HashMap<String, MutableList<String>>(8192)
    private val generic = ArrayList<String>(512)
    private val cosmetic = StringBuilder(220_000)

    @Volatile
    private var loaded = false

    @Volatile
    private var loading = false

    val blockedCount = AtomicInteger(0)

    val isReady: Boolean get() = loaded

    fun init(context: Context) {
        if (loaded || loading) return
        loading = true
        Thread {
            runCatching { loadAll(context) }
            loaded = true
            loading = false
        }.apply { priority = Thread.NORM_PRIORITY - 1 }.start()
    }

    private fun loadAll(context: Context) {
        readLines(context, "ad_hosts.txt") { line ->
            if (line.isNotBlank() && !line.startsWith("#")) hosts.add(line.trim().lowercase())
        }
        readLines(context, "ad_paths.txt") { line ->
            val tab = line.indexOf('\t')
            if (tab > 0) {
                val host = line.substring(0, tab).lowercase()
                val path = line.substring(tab + 1).trim().lowercase()
                if (path.isNotEmpty()) pathRules.getOrPut(host) { ArrayList(2) }.add(path)
            }
        }
        readLines(context, "ad_generic.txt") { line ->
            val v = line.trim().lowercase()
            if (v.length >= 4) generic.add(v)
        }
        readLines(context, "blocklist.txt") { line ->
            val v = line.trim().lowercase()
            if (v.isNotEmpty() && !v.startsWith("#")) hosts.add(v)
        }
        readLines(context, "ad_cosmetic.txt") { line ->
            val v = line.trim()
            if (v.isNotEmpty() && cosmetic.length < 400_000) {
                if (cosmetic.isNotEmpty()) cosmetic.append(',')
                cosmetic.append(v)
            }
        }
    }

    private inline fun readLines(context: Context, name: String, action: (String) -> Unit) {
        runCatching {
            context.assets.open(name).bufferedReader().useLines { seq -> seq.forEach(action) }
        }
    }

    val ruleCount: Int
        get() = hosts.size + allow.size + pathRules.values.sumOf { it.size } + generic.size

    fun hostOf(url: String): String = runCatching {
        android.net.Uri.parse(url).host?.lowercase().orEmpty()
    }.getOrDefault("")

    // домены, без которых ломаются сами сайты (Google, YouTube и т.п.) — не трогаем
    private val criticalHosts = listOf(
        "google.com", "gstatic.com", "googleapis.com", "googleusercontent.com",
        "ggpht.com", "googlevideo.com", "youtube.com", "ytimg.com", "yt3.ggpht.com",
        "google.ru", "google.kz", "google.by", "yandex.ru", "yandex.net", "ya.ru"
    )

    private fun isCritical(host: String): Boolean =
        criticalHosts.any { host == it || host.endsWith(".$it") }

    fun shouldBlock(url: String): Boolean {
        if (!Settings.adBlockEnabled) return false
        if (!loaded) return false
        if (!url.startsWith("http")) return false
        val host = hostOf(url)
        if (host.isEmpty()) return false
        if (isCritical(host)) return false
        if (isAllowed(host)) return false

        var candidate = host
        while (candidate.contains('.')) {
            if (hosts.contains(candidate)) {
                val rules = pathRules[candidate]
                if (rules == null) {
                    blockedCount.incrementAndGet()
                    return true
                }
                val path = url.lowercase()
                if (rules.any { path.contains(it) }) {
                    blockedCount.incrementAndGet()
                    return true
                }
            } else {
                val rules = pathRules[candidate]
                if (rules != null) {
                    val path = url.lowercase()
                    if (rules.any { path.contains(it) }) {
                        blockedCount.incrementAndGet()
                        return true
                    }
                }
            }
            val dot = candidate.indexOf('.')
            if (dot < 0) break
            candidate = candidate.substring(dot + 1)
        }

        val path = runCatching {
            val u = android.net.Uri.parse(url)
            (u.path ?: "").lowercase() + "?" + (u.query ?: "").lowercase()
        }.getOrDefault("")
        if (path.length > 1) {
            for (token in generic) {
                if (matchesPathToken(path, token)) {
                    blockedCount.incrementAndGet()
                    return true
                }
            }
        }
        return false
    }

    private fun matchesPathToken(path: String, token: String): Boolean {
        var from = 0
        while (true) {
            val idx = path.indexOf(token, from)
            if (idx < 0) return false
            val before = if (idx == 0) '/' else path[idx - 1]
            val afterIdx = idx + token.length
            val after = if (afterIdx >= path.length) '/' else path[afterIdx]
            val leftOk = before == '/' || before == '-' || before == '.' || before == '_'
            val rightOk = after == '/' || after == '-' || after == '.' || after == '_' || after == '?' || after == '&'
            if (leftOk && rightOk) return true
            from = idx + 1
        }
    }

    private fun isAllowed(host: String): Boolean = false

    fun emptyResponse(): android.webkit.WebResourceResponse =
        android.webkit.WebResourceResponse(
            "text/plain",
            "utf-8",
            204,
            "No Content",
            emptyMap(),
            ByteArrayInputStream(ByteArray(0))
        )

    private val curatedSelectors = listOf(
        "ins.adsbygoogle",
        ".adsbygoogle",
        "[id^=\"google_ads\"]",
        "[id^=\"div-gpt-ad\"]",
        "[data-ad-slot]",
        "[data-ad-client]",
        "iframe[src*=\"doubleclick.net\"]",
        "iframe[src*=\"googlesyndication.com\"]",
        "iframe[src*=\"adfox\"]",
        "object[data*=\"/banners/\"]",
        "embed[src*=\"/banners/\"]",
        "img[src*=\"/banners/\"]",
        "img[src*=\"banner_\"]",
        "[class*=\"advert\"]",
        "[id*=\"advert\"]",
        "[class*=\"adsbygoogle\"]",
        ".includeWrapper",
        ".include",
        "[data-ads]",
        "[id^=\"yandex_rtb\"]",
        "[id^=\"adfox\"]",
        "[class*=\"adfox\"]",
        ".tm-ads",
        ".tm-ads__container",
        ".header-banner-wrapper",
        ".header-banner",
        ".ad-banner",
        ".banner-ad"
    ).joinToString(",")

    val cosmeticCss: String
        get() {
            val base = if (cosmetic.isEmpty()) "" else cosmetic.toString()
            val all = if (base.isEmpty()) curatedSelectors else base + "," + curatedSelectors
            return "$all{display:none !important;height:0 !important;width:0 !important;}"
        }

    fun cosmeticScript(css: String): String {
        if (css.isEmpty()) return ""
        val escaped = css.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ")
        return """
            (function(){
              try {
                if (!window.__aetherCosmetic) {
                  window.__aetherCosmetic = true;
                  var s = document.createElement('style');
                  s.type = 'text/css';
                  s.textContent = "$escaped";
                  (document.head || document.documentElement).appendChild(s);
                }
              } catch (e) {}

              function collapseEmptyAds() {
                try {
                  var selectors = [
                    '[class*="advert"]', '[id*="advert"]', '[class*="adfox"]', '[id*="adfox"]',
                    '[data-ad]', '[data-ad-slot]', '[data-ad-client]', '[id^="div-gpt-ad"]',
                    '[id^="google_ads"]', '.tm-ads', '.tm-ads__container',
                    '.header-banner-wrapper', '.header-banner', '.tm-banner',
                    '[data-test-id*="ad"]'
                  ];
                  var nodes = [];
                  for (var i = 0; i < selectors.length; i++) {
                    var list;
                    try { list = document.querySelectorAll(selectors[i]); } catch (e) { continue; }
                    for (var j = 0; j < list.length; j++) nodes.push(list[j]);
                  }
                  for (var k = 0; k < nodes.length; k++) {
                    var el = nodes[k];
                    if (!el || el.__aetherCollapsed) continue;
                    if (el === document.body || el === document.documentElement) continue;
                    var text = (el.innerText || el.textContent || '').trim();
                    if (text.length > 0) continue;
                    var media = el.querySelectorAll('img,video,canvas,picture');
                    var hasMedia = false;
                    for (var m = 0; m < media.length; m++) {
                      var r = media[m].getBoundingClientRect();
                      if (r.width > 4 && r.height > 4) { hasMedia = true; break; }
                    }
                    if (hasMedia) continue;
                    el.style.setProperty('display', 'none', 'important');
                    el.style.setProperty('height', '0', 'important');
                    el.style.setProperty('min-height', '0', 'important');
                    el.style.setProperty('margin', '0', 'important');
                    el.style.setProperty('padding', '0', 'important');
                    el.__aetherCollapsed = true;
                  }
                } catch (e) {}
              }
              collapseEmptyAds();
              setTimeout(collapseEmptyAds, 600);
              setTimeout(collapseEmptyAds, 1500);
              setTimeout(collapseEmptyAds, 3000);
            })();
        """.trimIndent()
    }

    fun elementPickerScript(): String = """
        (function(){
          try {
            var s = document.createElement('style');
            s.textContent = 'ins.adsbygoogle,iframe[src*="doubleclick"],iframe[src*="googlesyndication"],[id^="google_ads"],[id^="div-gpt-ad"],[data-ad-slot],[class*="advert"],[class*="-ad-"],[id*="banner-ad"]{display:none!important;height:0!important}';
            (document.head || document.documentElement).appendChild(s);
          } catch(e) {}
        })();
    """.trimIndent()
}
