package com.ceexplorer.browser

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import coil3.util.DebugLogger
import com.ceexplorer.browser.data.BrowserRepository
import com.ceexplorer.browser.web.BrowsingData
import com.ceexplorer.browser.web.IncognitoSession
import com.ceexplorer.browser.web.ProxyManager
import okhttp3.OkHttpClient

/** How the app identifies itself when it fetches something for itself rather than for a page. */
val APP_USER_AGENT = "360NavBrowser/${BuildConfig.VERSION_NAME}"

/**
 * Builds the app's one image loader. The network fetcher is registered here rather than
 * left to automatic discovery, which does not survive release builds' code shrinking —
 * without it every remote picture (site icons, news thumbnails) silently stays blank.
 */
class BrowserApplication : Application(), SingletonImageLoader.Factory {

    override fun onCreate() {
        super.onCreate()
        val repository = BrowserRepository(this)
        val settings = repository.loadSettings()
        // Before anything can connect.
        ProxyManager.apply(this, settings)
        runCatching { IncognitoSession.deleteLeftovers() }
        com.ceexplorer.browser.push.Announcements.ensureChannel(this)
        com.ceexplorer.browser.push.Announcements.register(this)
        // Android often closes an app without telling it, so "clear data on exit" is also honoured on the way back in.
        if (settings.clearDataOnExit) BrowsingData.clearForExit(this, repository)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                // Several sites answer 403 to a bare library user-agent, so pictures are
                // requested under the app's own name.
                add(
                    OkHttpNetworkFetcherFactory(callFactory = {
                        OkHttpClient.Builder()
                            .proxySelector(ProxyManager.selector)
                            .addInterceptor { chain ->
                                chain.proceed(
                                    chain.request().newBuilder()
                                        .header("User-Agent", APP_USER_AGENT)
                                        .build()
                                )
                            }
                            .build()
                            .also { client -> ProxyManager.onChanged = { client.connectionPool.evictAll() } }
                    })
                )
            }
            .memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.2).build() }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil3_disk_cache"))
                    .maxSizeBytes(48L * 1024 * 1024)
                    .build()
            }
            .crossfade(true)
            .apply { if (BuildConfig.DEBUG) logger(DebugLogger()) }
            .build()
}
