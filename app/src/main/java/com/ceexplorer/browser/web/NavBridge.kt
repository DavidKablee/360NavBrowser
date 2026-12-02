package com.ceexplorer.browser.web

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebView
import androidx.webkit.JavaScriptReplyProxy
import androidx.webkit.WebMessageCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Receives messages from the injected page runtime. Unlike addJavascriptInterface this tells us the real origin and
 * frame of every message, so notification permissions are checked against the page that actually asked.
 */
class NavBridge(
    private val context: Context,
    private val onMedia: (MediaInfo) -> Unit,
    private val onSource: (url: String, isVideo: Boolean) -> Unit,
    private val notifState: (origin: String) -> String,
    private val onNotifRequest: (origin: String, reply: (String) -> Unit) -> Unit,
    private val onOpenTab: (String) -> Unit,
    private val onFillFocus: (kind: String, field: String) -> Unit,
    private val incognito: Boolean
) : WebViewCompat.WebMessageListener {

    private val io = Executors.newCachedThreadPool()

    override fun onPostMessage(
        view: WebView,
        message: WebMessageCompat,
        sourceOrigin: Uri,
        isMainFrame: Boolean,
        replyProxy: JavaScriptReplyProxy
    ) {
        val raw = message.data ?: return
        if (raw.length > 200_000) return
        val o = runCatching { JSONObject(raw) }.getOrNull() ?: return
        val origin = WebNotifications.normaliseOrigin(sourceOrigin.toString())
        when (o.optString("t")) {
            "media" -> onMedia(
                MediaInfo(
                    playing = o.optBoolean("playing"),
                    title = o.optString("title").take(160),
                    artist = o.optString("artist").take(120),
                    artUrl = o.optString("art").take(500),
                    isVideo = o.optBoolean("video"),
                    durationSec = o.optDouble("dur", 0.0),
                    positionSec = o.optDouble("pos", 0.0),
                    host = o.optString("host")
                )
            )
            "src" -> onSource(o.optString("url"), o.optBoolean("video"))
            "notif-req" -> {
                val id = o.optString("id")
                onNotifRequest(origin) { state -> reply(replyProxy, JSONObject().put("id", id).put("state", state)) }
            }
            "notif" -> if (notifState(origin) == "granted") {
                WebNotifications.post(context, origin, o.optString("title"), o.optString("body"), o.optString("tag"))
            }
            "fill-focus" -> if (isMainFrame) onFillFocus(o.optString("kind"), o.optString("field"))
        }
    }

    /**
     * Requests from userscripts. They arrive on a channel pages can't see, as the per-process token on the first line
     * followed by the request.
     */
    private val userScriptListener = WebViewCompat.WebMessageListener { _, message, _, isMainFrame, replyProxy ->
        val raw = message.data
        if (!isMainFrame || raw == null || raw.length > 200_000 || raw.substringBefore('\n') != PageScripts.gmToken) return@WebMessageListener
        val o = runCatching { JSONObject(raw.substringAfter('\n')) }.getOrNull() ?: return@WebMessageListener
        when (o.optString("t")) {
            "gm-clip" -> {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Userscript", o.optString("text").take(100_000)))
            }
            "gm-tab" -> {
                val url = o.optString("url")
                if (url.startsWith("http://") || url.startsWith("https://")) onOpenTab(url)
            }
            "gm-xhr" -> {
                // Looked up here, on the main thread, so an incognito tab's request carries only incognito cookies.
                val cookies = IncognitoSession.cookies(incognito)
                io.execute { reply(replyProxy, runXhr(o, cookies)) }
            }
        }
    }

    private fun reply(proxy: JavaScriptReplyProxy, json: JSONObject) {
        val text = json.toString()
        android.os.Handler(android.os.Looper.getMainLooper()).post { runCatching { proxy.postMessage(text) } }
    }

    /** Cross-origin request for GM_xmlhttpRequest: sends the user's cookies for that site, like a userscript manager does. */
    private fun runXhr(o: JSONObject, cookies: CookieManager): JSONObject {
        val id = o.optString("id")
        val result = JSONObject().put("id", id).put("status", 0).put("statusText", "").put("responseText", "").put("finalUrl", o.optString("url"))
        return try {
            val url = o.optString("url")
            require(url.startsWith("http://") || url.startsWith("https://")) { "Only http(s) is allowed" }
            val conn = ProxyManager.open(URL(url))
            conn.connectTimeout = 15_000
            conn.readTimeout = 25_000
            conn.requestMethod = o.optString("method", "GET").uppercase()
            conn.instanceFollowRedirects = true
            cookies.getCookie(url)?.let { conn.setRequestProperty("Cookie", it) }
            o.optJSONObject("headers")?.let { h -> h.keys().forEach { k -> if (!k.equals("cookie", true)) conn.setRequestProperty(k, h.optString(k)) } }
            if (!o.isNull("data") && conn.requestMethod != "GET") {
                conn.doOutput = true
                conn.outputStream.use { it.write(o.optString("data").toByteArray()) }
            }
            val status = conn.responseCode
            val stream = if (status >= 400) conn.errorStream else conn.inputStream
            val body = stream?.use { s ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(16 * 1024)
                while (out.size() < 5 * 1024 * 1024) {
                    val n = s.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                }
                out.toString("UTF-8")
            }.orEmpty()
            val headers = conn.headerFields.filterKeys { it != null }.entries.joinToString("\r\n") { "${it.key}: ${it.value.joinToString(", ")}" }
            result.put("status", status).put("statusText", conn.responseMessage ?: "").put("responseText", body)
                .put("finalUrl", conn.url.toString()).put("headers", headers)
        } catch (e: Exception) {
            result.put("statusText", e.message ?: "Request failed")
        }
    }

    companion object {
        const val NAME = "NavBridge"

        fun install(webView: WebView, bridge: NavBridge): Boolean {
            if (!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) return false
            WebViewCompat.addWebMessageListener(webView, NAME, setOf("*"), bridge)
            // Only where it can be taken off the page before the page runs.
            if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                WebViewCompat.addWebMessageListener(webView, PageScripts.gmChannel, setOf("*"), bridge.userScriptListener)
            }
            return true
        }
    }
}
