package com.ceexplorer.browser.web

import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import com.ceexplorer.browser.BuildConfig
import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * The browser's own search engine. Its results page only answers requests carrying the app's key,
 * so the browser fetches that page itself. This covers typed searches, reload, back/forward and the
 * search box on the results page alike.
 */
object Search360 {

    private val base: Uri? = BuildConfig.SEARCH360_URL.takeIf { it.isNotBlank() }?.let(Uri::parse)

    /** True only for the results page on our own server, never for any other address. */
    fun matches(url: String): Boolean = runCatching { matches(Uri.parse(url)) }.getOrDefault(false)

    private fun matches(uri: Uri): Boolean {
        val server = base ?: return false
        return uri.scheme == server.scheme &&
            uri.host.equals(server.host, ignoreCase = true) &&
            uri.port == server.port &&
            uri.path == "/search"
    }

    /** Called from the WebView's network thread. Returns null for anything that isn't a results page. */
    fun intercept(request: WebResourceRequest): WebResourceResponse? {
        // Top-level loads only, so a web page can't make the app send the key on its behalf.
        if (!request.isForMainFrame || request.method != "GET" || !matches(request.url)) return null
        val url = request.url.toString()
        return runCatching {
            val connection = ProxyManager.open(URL(url))
            try {
                connection.connectTimeout = 5_000
                connection.readTimeout = 30_000
                connection.instanceFollowRedirects = false // the key must never follow a redirect elsewhere
                connection.setRequestProperty("X-App-Key", BuildConfig.SEARCH360_KEY)
                check(connection.responseCode == HttpURLConnection.HTTP_OK)
                html(connection.inputStream.use { it.readBytes() })
            } finally {
                connection.disconnect()
            }
        }.getOrElse { html(unreachablePage(url).toByteArray()) }
    }

    private fun html(body: ByteArray) = WebResourceResponse("text/html", "utf-8", ByteArrayInputStream(body))

    private fun unreachablePage(url: String): String {
        val href = url.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;")
        return """
            <!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
            <title>360search</title>
            <style>body{font-family:sans-serif;margin:0;padding:48px 24px;text-align:center;color:#1b1b1f;background:#fafafa}
            a{display:inline-block;margin-top:16px;padding:10px 22px;border-radius:999px;background:#1b1b1f;color:#fff;text-decoration:none}</style>
            </head><body><h2>360search can't be reached</h2><p>Check your connection and try again.</p>
            <a href="$href">Try again</a></body></html>
        """.trimIndent()
    }
}
