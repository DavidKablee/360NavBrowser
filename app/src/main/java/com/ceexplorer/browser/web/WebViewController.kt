package com.ceexplorer.browser.web

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.webkit.WebView
import com.ceexplorer.browser.data.Tab
import org.json.JSONObject
import org.json.JSONTokener

private const val READER_EXTRACT_JS = """
(function(){
  function textLen(el){return el && el.innerText ? el.innerText.length : 0;}
  var candidates = Array.from(document.querySelectorAll('article, main, [role=main], .post, .article, #content, .content'));
  var best = null, bestLen = 0;
  candidates.forEach(function(el){ var l = textLen(el); if (l > bestLen) { bestLen = l; best = el; } });
  if (!best || bestLen < 200) { best = document.body; }
  var paras = Array.from(best.querySelectorAll('p')).map(function(p){ return p.innerText.trim(); }).filter(function(t){ return t.length > 40; });
  var content = paras.join('\n\n');
  if (!content) { content = best.innerText || ''; }
  return JSON.stringify({ title: document.title, content: content });
})()
"""

const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
        "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

/**
 * Imperative handle around the single long-lived [WebView] that the active tab
 * renders into. The app keeps one WebView alive and re-points it at whichever
 * tab is active (saving/restoring navigation state across switches) rather than
 * paying to create/destroy a WebView per tab.
 */
class WebViewController(val webView: WebView, val incognito: Boolean) {

    /** The tab id this WebView currently represents; read by listener callbacks. */
    var activeTabId: Long = -1L

    /** Applies HTTPS upgrade and the site's remembered user agent just before a top-level load. Set by the container. */
    var prepareLoad: (String) -> String = { it }

    /** Whether the WebView is currently presenting itself as a desktop browser. */
    var desktopActive: Boolean = false

    /** The user-agent override currently set on the WebView (null = the WebView default). */
    var uaApplied: String? = null

    /** The user's own user-agent string, used whenever desktop mode is off. */
    var customUserAgent: () -> String? = { null }

    /** Extra headers (Do Not Track, Global Privacy Control) sent with top-level loads. */
    var requestHeaders: () -> Map<String, String> = { emptyMap() }

    /** Lets the user open this host over plain http for the rest of the session. Set by the container. */
    var allowHttpFor: (String) -> Unit = {}

    /** Closes the window.open() overlay, if one is showing. Set by the container. */
    var closePopup: () -> Unit = {}

    fun navigateToTab(tabId: Long, tab: Tab) {
        activeTabId = tabId
        when {
            tab.isHome -> webView.loadUrl("about:blank")
            tab.webViewState != null -> { prepareLoad(tab.url); webView.restoreState(tab.webViewState) }
            else -> webView.loadUrl(prepareLoad(tab.url), requestHeaders())
        }
    }

    fun loadUrl(url: String) = webView.loadUrl(prepareLoad(url), requestHeaders())

    fun goBack() {
        if (webView.canGoBack()) webView.goBack()
    }

    fun goForward() {
        if (webView.canGoForward()) webView.goForward()
    }

    fun reload() = webView.reload()

    fun stopLoading() = webView.stopLoading()

    fun setDesktopMode(enabled: Boolean) {
        desktopActive = enabled
        uaApplied = if (enabled) DESKTOP_USER_AGENT else customUserAgent()
        webView.settings.userAgentString = uaApplied
        webView.reload()
    }

    fun findAll(query: String) {
        if (query.isEmpty()) webView.clearMatches() else webView.findAllAsync(query)
    }

    fun findNext(forward: Boolean) = webView.findNext(forward)

    fun clearMatches() = webView.clearMatches()

    fun setFindListener(onMatches: (activeIndex: Int, total: Int) -> Unit) {
        webView.setFindListener { activeMatchOrdinal, numberOfMatches, _ ->
            onMatches(activeMatchOrdinal, numberOfMatches)
        }
    }

    fun saveState(): Bundle = Bundle().also { webView.saveState(it) }

    /** Snapshots the currently-rendered page into a bitmap for the tab switcher preview. */
    fun capturePreview(): Bitmap? {
        val width = webView.width
        val height = webView.height
        if (width <= 0 || height <= 0) return null
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        webView.draw(Canvas(bitmap))
        return bitmap
    }

    /** Heuristic reader-mode extraction: largest content block's paragraph text, not a full Readability port. */
    fun extractReaderContent(onResult: (title: String, content: String) -> Unit) {
        webView.evaluateJavascript(READER_EXTRACT_JS) { raw ->
            runCatching {
                val jsonString = JSONTokener(raw).nextValue() as String
                val obj = JSONObject(jsonString)
                onResult(obj.optString("title"), obj.optString("content"))
            }
        }
    }

    /** Chrome-style text zoom: enlarges page text live without scaling the whole layout. */
    fun setZoomPercent(percent: Int) {
        webView.settings.textZoom = percent
    }
}
