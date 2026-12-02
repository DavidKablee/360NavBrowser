package com.ceexplorer.browser.web

import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import com.ceexplorer.browser.data.BrowserSettings
import com.ceexplorer.browser.data.ProxyMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import java.net.URL

/**
 * Routes traffic through Tor (via Orbot), I2P, or a proxy you type in: pages through WebView's proxy override, and the
 * app's own connections (downloads, icons, news, list updates, userscripts) through [open] and [selector].
 * When a proxy is chosen nothing falls back to a direct connection.
 */
object ProxyManager {
    const val ORBOT_PACKAGE = "org.torproject.android"
    const val I2P_PACKAGE = "net.i2p.android"
    private const val I2P_ROUTER_PACKAGE = "net.i2p.android.router"
    const val TOR_SOCKS = "socks5://127.0.0.1:9050"
    const val I2P_HTTP = "127.0.0.1:4444"

    /** Nothing listens here: used so that an unfinished proxy setting fails instead of connecting directly. */
    private const val DEAD_END = "127.0.0.1:9"

    private val _error = MutableStateFlow<String?>(null)
    /** Why the last attempt to apply the proxy failed, or null when it is working (or off). */
    val error: StateFlow<String?> = _error.asStateFlow()

    /** The proxy for the app's own connections; null means connect directly. */
    @Volatile
    private var appProxy: Proxy? = null

    /** Called after the proxy changes, so idle connections made the old way can be dropped. */
    @Volatile
    var onChanged: () -> Unit = {}

    fun isSupported(): Boolean = WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)

    fun isInstalled(context: Context, pkg: String): Boolean {
        val names = if (pkg == I2P_PACKAGE) listOf(I2P_PACKAGE, I2P_ROUTER_PACKAGE) else listOf(pkg)
        return names.any { name -> runCatching { context.packageManager.getPackageInfo(name, 0) }.isSuccess }
    }

    /** The proxy rule WebView understands for [settings], or null for "no proxy" / an incomplete custom proxy. */
    fun ruleFor(settings: BrowserSettings): String? = when (settings.proxyMode) {
        ProxyMode.NONE -> null
        ProxyMode.TOR -> TOR_SOCKS
        ProxyMode.I2P -> I2P_HTTP
        ProxyMode.HTTP -> hostPort(settings.proxyHost, settings.proxyPort)
        ProxyMode.SOCKS -> hostPort(settings.proxyHost, settings.proxyPort)?.let { "socks5://$it" }
    }

    fun hostPort(rawHost: String, port: Int): String? {
        val host = rawHost.trim()
        if (host.isEmpty() || host.any { it.isWhitespace() || it == '/' } || port !in 1..65535) return null
        return "$host:$port"
    }

    private fun javaProxy(rule: String): Proxy {
        val socks = rule.startsWith("socks5://")
        val address = rule.removePrefix("socks5://")
        val socket = InetSocketAddress.createUnresolved(address.substringBeforeLast(':'), address.substringAfterLast(':').toInt())
        return Proxy(if (socks) Proxy.Type.SOCKS else Proxy.Type.HTTP, socket)
    }

    /** Only this device and the local network are reached without the proxy. */
    fun bypasses(hostIn: String): Boolean {
        val host = hostIn.lowercase().removePrefix("[").removeSuffix("]")
        if (host == "localhost" || host == "::1" || host.endsWith(".localhost") || host.endsWith(".local")) return true
        val parts = host.split('.').mapNotNull { it.toIntOrNull() }
        if (parts.size != 4 || host.split('.').size != 4) return false
        return parts[0] == 127 || parts[0] == 10 || (parts[0] == 192 && parts[1] == 168) ||
            (parts[0] == 172 && parts[1] in 16..31) || (parts[0] == 169 && parts[1] == 254)
    }

    /**
     * Opens an app connection the chosen way. Naming the proxy here matters: Android's HttpURLConnection otherwise
     * quietly tries a direct connection when a proxy picked by a selector fails.
     */
    fun open(url: URL): HttpURLConnection {
        val proxy = appProxy
        val connection = if (proxy == null || bypasses(url.host)) url.openConnection() else url.openConnection(proxy)
        return connection as HttpURLConnection
    }

    /** For OkHttp (pictures and site icons), which honours a selector without any direct fallback. */
    val selector: ProxySelector = object : ProxySelector() {
        override fun select(uri: URI): List<Proxy> {
            val proxy = appProxy ?: return getDefault()?.select(uri) ?: listOf(Proxy.NO_PROXY)
            return listOf(if (bypasses(uri.host.orEmpty())) Proxy.NO_PROXY else proxy)
        }

        override fun connectFailed(uri: URI?, address: SocketAddress?, failure: IOException?) = Unit
    }

    fun apply(context: Context, settings: BrowserSettings) {
        val chosen = settings.proxyMode != ProxyMode.NONE
        val rule = ruleFor(settings)
        appProxy = if (chosen) javaProxy(rule ?: DEAD_END) else null
        onChanged()

        if (!isSupported()) {
            _error.value = if (chosen) "This device's WebView doesn't support proxies, so web pages connect directly" else null
            return
        }
        val executor = ContextCompat.getMainExecutor(context)
        if (!chosen) {
            _error.value = null
            runCatching { ProxyController.getInstance().clearProxyOverride(executor) { } }
            return
        }
        runCatching {
            ProxyController.getInstance().setProxyOverride(ProxyConfig.Builder().addProxyRule(rule ?: DEAD_END).build(), executor) { }
            _error.value = if (rule == null) "Nothing will load until you enter a host and a port, or choose No proxy" else null
        }.onFailure { _error.value = it.message ?: "Couldn't set the proxy" }
    }
}
