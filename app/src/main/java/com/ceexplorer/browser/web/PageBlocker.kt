package com.ceexplorer.browser.web

import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import com.ceexplorer.browser.data.filter.BlockStats
import com.ceexplorer.browser.data.filter.ContentBlocker
import com.ceexplorer.browser.data.filter.ResourceType
import com.ceexplorer.browser.data.filter.registrableDomain
import com.ceexplorer.browser.data.isAdBlockedHost
import com.ceexplorer.browser.data.isAdBlockedUrl
import java.io.ByteArrayInputStream

private val VIDEO_EXT = setOf("mp4", "webm", "m4v", "mov", "mkv", "ogv")
private val AUDIO_EXT = setOf("mp3", "m4a", "aac", "ogg", "oga", "wav", "flac")

/** True for hosts that should never be force-upgraded to HTTPS: local names, private ranges and bare IPs. */
fun isLocalOrPrivateHost(host: String): Boolean {
    val h = host.lowercase()
    if (h.isEmpty() || !h.contains('.') || h == "localhost") return true
    if (h.endsWith(".local") || h.endsWith(".lan") || h.endsWith(".internal") || h.endsWith(".test") ||
        h.endsWith(".localhost") || h.endsWith(".home.arpa")
    ) return true
    if (h.contains(':')) return true
    val parts = h.split('.')
    if (parts.size == 4 && parts.all { p -> p.isNotEmpty() && p.all { it.isDigit() } }) return true
    return false
}

/**
 * Decides, for each sub-resource a page asks for, whether to block it (ads, trackers) and whether it is a downloadable
 * media file. Runs on WebView's network threads, so it only reads immutable snapshots.
 */
class PageBlocker(
    private val blockingEnabled: () -> Boolean,
    private val siteBlockingOff: (host: String) -> Boolean,
    private val onBlocked: (requestHost: String) -> Unit,
    private val onMedia: (url: String, isVideo: Boolean) -> Unit,
    /** Off for incognito: the dashboard lists domain names. */
    private val countInStatistics: Boolean = true
) {
    /** Host of the top-level page the requests belong to; updated when its main-frame request is seen. */
    @Volatile
    var topHost: String = ""

    @Volatile
    var topIsEncrypted: Boolean = false

    fun intercept(request: WebResourceRequest): WebResourceResponse? {
        val uri = request.url
        if (uri.scheme != "http" && uri.scheme != "https") return null
        val host = uri.host.orEmpty().lowercase()
        if (request.isForMainFrame) {
            topHost = host
            topIsEncrypted = uri.scheme == "https"
            return null
        }
        val url = uri.toString()
        if (blockingEnabled() && !siteBlockingOff(topHost)) {
            val firstParty = topHost.isNotEmpty() && registrableDomain(host) == registrableDomain(topHost)
            val headers = request.requestHeaders
            val type = ResourceType.guess(uri.path.orEmpty(), headers?.get("Accept"), false, headers?.get("X-Requested-With"))
            val blocked = (!firstParty && (isAdBlockedHost(host) || isAdBlockedUrl(url))) ||
                ContentBlocker.engine.shouldBlock(url, host, topHost, type)
            if (blocked) {
                if (countInStatistics) BlockStats.record(host)
                onBlocked(host)
                return WebResourceResponse("text/plain", "utf-8", 403, "Blocked", emptyMap(), ByteArrayInputStream(ByteArray(0)))
            }
        }
        val ext = uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase().orEmpty()
        if (ext in VIDEO_EXT) onMedia(url, true) else if (ext in AUDIO_EXT) onMedia(url, false)
        return null
    }
}
