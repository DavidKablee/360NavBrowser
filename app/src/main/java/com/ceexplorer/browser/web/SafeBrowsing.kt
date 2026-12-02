package com.ceexplorer.browser.web

import android.content.Context
import android.net.Uri
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Family-safe browsing: blocks adult sites (a bundled domain list plus keyword checks on the host name) and
 * forces SafeSearch on the big search engines. Everything runs on the device; nothing is sent anywhere.
 */
object SafeBrowsing {
    @Volatile
    var enabled: Boolean = false
        private set

    @Volatile
    private var domains: Set<String>? = null
    private var loading = false

    /** Number of domains in the bundled list once loaded (0 until then). */
    val listSize: Int get() = domains?.size ?: 0

    fun setEnabled(context: Context, on: Boolean) {
        enabled = on
        if (on) load(context)
    }

    private const val LIST_URL = "https://raw.githubusercontent.com/StevenBlack/hosts/master/alternates/porn-only/hosts"
    private const val MAX_AGE_MS = 30L * 24 * 60 * 60 * 1000

    /**
     * Loads the adult-site list. It isn't shipped inside the app: the first time Safe Browsing is on it's downloaded
     * once (about 1.5 MB), stored privately, and refreshed monthly. Until it arrives, the name checks still apply.
     */
    @Synchronized
    private fun load(context: Context) {
        if (domains != null || loading) return
        loading = true
        val app = context.applicationContext
        Thread {
            val file = java.io.File(app.filesDir, "adult_domains.txt")
            val set = HashSet<String>(100_000)
            fun readFile(): Boolean = runCatching {
                set.clear()
                file.bufferedReader().useLines { lines -> lines.forEach { l -> if (l.isNotEmpty() && l[0] != '#') set.add(l.trim()) } }
                set.isNotEmpty()
            }.getOrDefault(false)

            val fresh = file.exists() && System.currentTimeMillis() - file.lastModified() < MAX_AGE_MS
            if (!(fresh && readFile())) {
                val downloaded = runCatching {
                    val conn = ProxyManager.open(java.net.URL(LIST_URL))
                    conn.connectTimeout = 20_000; conn.readTimeout = 60_000
                    val out = StringBuilder()
                    val seen = HashSet<String>(100_000)
                    conn.inputStream.bufferedReader().useLines { lines ->
                        lines.forEach { l ->
                            if (l.startsWith("0.0.0.0 ")) {
                                val d = l.substring(8).trim().lowercase()
                                if (d.contains('.') && d != "0.0.0.0" && seen.add(d)) out.append(d).append('\n')
                            }
                        }
                    }
                    conn.disconnect()
                    if (seen.size > 1000) { file.writeText(out.toString()); true } else false
                }.getOrDefault(false)
                // A failed refresh keeps using the old copy if there is one.
                if (downloaded || file.exists()) readFile()
            }
            domains = set
            loading = false
            // If it failed and nothing is stored, try again the next time it's switched on.
            if (set.isEmpty()) domains = null
        }.apply { priority = Thread.MIN_PRIORITY; start() }
    }

    private val keywordSubstrings = listOf("porn", "xxx", "hentai", "xvideos", "xnxx", "redtube", "youporn", "xhamster")
    private val keywordTokens = setOf("sex", "nude", "nudes", "nsfw", "camgirl", "camgirls", "erotic", "erotica", "milf", "fetish")

    /** Whether [hostIn] (or any parent domain of it) is on the adult list, or its name is plainly adult. */
    fun isBlockedHost(hostIn: String?): Boolean {
        if (!enabled) return false
        val host = hostIn?.lowercase()?.trimEnd('.')?.let { h -> WebTranslate.originalHost("https://$h/") ?: h } ?: return false
        if (host.isEmpty() || host.all { it.isDigit() || it == '.' }) return false
        val set = domains
        if (set != null) {
            var h = host
            while (true) {
                if (h in set) return true
                val dot = h.indexOf('.')
                if (dot < 0) break
                h = h.substring(dot + 1)
                if (!h.contains('.')) break // never test a bare TLD
            }
        }
        if (keywordSubstrings.any { host.contains(it) }) return true
        val tokens = host.split('.', '-')
        return tokens.any { it in keywordTokens }
    }

    // ---- SafeSearch ----

    /** Adds the strict SafeSearch switch to search-result URLs of the common engines; other URLs are returned unchanged. */
    fun safeSearchUrl(url: String): String {
        if (!enabled || !url.startsWith("http")) return url
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return url
        val host = uri.host?.lowercase() ?: return url
        val path = uri.path.orEmpty()
        val (param, value) = when {
            host.contains("google.") && path == "/search" -> "safe" to "active"
            host.endsWith("bing.com") && (path == "/search" || path.startsWith("/images/search") || path.startsWith("/videos/search")) -> "adlt" to "strict"
            host.endsWith("duckduckgo.com") && (path == "/" || path == "/html" || path == "/html/" || path == "/lite" || path == "/lite/") && uri.getQueryParameter("q") != null -> "kp" to "1"
            host.endsWith("search.yahoo.com") && path.startsWith("/search") -> "vm" to "r"
            else -> return url
        }
        if (uri.getQueryParameter(param) == value) return url
        val rebuilt = Uri.Builder().scheme(uri.scheme).encodedAuthority(uri.encodedAuthority).encodedPath(uri.encodedPath)
        uri.queryParameterNames.filter { it != param }.forEach { name ->
            uri.getQueryParameters(name).forEach { rebuilt.appendQueryParameter(name, it) }
        }
        rebuilt.appendQueryParameter(param, value)
        uri.encodedFragment?.let { rebuilt.encodedFragment(it) }
        return rebuilt.build().toString()
    }

    // ---- Blocked responses ----

    fun emptyResponse(): WebResourceResponse =
        WebResourceResponse("text/plain", "utf-8", 403, "Blocked", emptyMap(), ByteArrayInputStream(ByteArray(0)))

    fun blockedPage(host: String): WebResourceResponse {
        val safeHost = host.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        val html = """
            <!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
            <title>Site blocked</title>
            <style>
              :root{color-scheme:light dark;--bg:#f4f6fb;--fg:#151a2d;--muted:#596280;--card:#fff;--accent:#2f5bea}
              @media (prefers-color-scheme:dark){:root{--bg:#202124;--fg:#e8eaed;--muted:#9aa0a6;--card:#2a2b2f;--accent:#8ab4f8}}
              html,body{height:100%;margin:0;background:var(--bg);color:var(--fg);font-family:-apple-system,Roboto,sans-serif}
              body{display:flex;align-items:center;justify-content:center;padding:24px;box-sizing:border-box}
              .card{max-width:420px;background:var(--card);border-radius:24px;padding:32px 28px;text-align:center;box-shadow:0 8px 30px rgba(0,0,0,.08)}
              .icon{width:64px;height:64px;border-radius:20px;background:var(--accent);color:#fff;display:flex;align-items:center;justify-content:center;margin:0 auto 18px;font-size:32px}
              h1{font-size:22px;margin:0 0 8px}p{margin:0 0 6px;color:var(--muted);line-height:1.45}
              .host{font-weight:600;color:var(--fg);word-break:break-all}
              button{margin-top:22px;border:0;border-radius:999px;background:var(--accent);color:#fff;font-size:16px;padding:12px 28px}
            </style></head><body><div class="card">
              <div class="icon">&#128737;</div>
              <h1>This site is blocked</h1>
              <p class="host">$safeHost</p>
              <p>Safe Browsing is turned on, and this site isn't suitable for all ages.</p>
              <button onclick="history.length>1?history.back():window.close()">Go back</button>
            </div></body></html>
        """.trimIndent()
        return WebResourceResponse("text/html", "utf-8", 403, "Blocked", mapOf("Cache-Control" to "no-store"), ByteArrayInputStream(html.toByteArray()))
    }

    // ---- PIN ----

    private fun sha(salt: String, pin: String): String =
        MessageDigest.getInstance("SHA-256").digest((salt + pin).toByteArray()).joinToString("") { "%02x".format(it) }

    /** "salt:hash" for storing in settings. */
    fun hashPin(pin: String): String {
        val salt = ByteArray(8).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
        return "$salt:${sha(salt, pin)}"
    }

    fun verifyPin(pin: String, stored: String): Boolean {
        if (stored.isBlank()) return true
        val salt = stored.substringBefore(':', "")
        return salt.isNotEmpty() && sha(salt, pin) == stored.substringAfter(':')
    }
}
