package com.ceexplorer.browser.web

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import com.ceexplorer.browser.data.BrowserRepository

/** The one place that knows everything "browsing data" means, so every clear button removes the same things. */
object BrowsingData {

    /** Cookies, site storage and the page cache of normal tabs. */
    fun clearSiteData(context: Context) {
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        WebStorage.getInstance().deleteAllData()
        clearCache(context)
    }

    /** The cache belongs to the profile rather than to one view, so a temporary view can empty it. */
    fun clearCache(context: Context) {
        runCatching {
            WebView(context.applicationContext).apply {
                clearCache(true)
                destroy()
            }
        }
    }

    /** "Clear data on exit": history, open tabs, their previews, site icons, cookies, storage and cache. */
    fun clearForExit(context: Context, repository: BrowserRepository) {
        repository.clearBrowsingTraces()
        SiteIcons.clear(context)
        clearSiteData(context)
    }
}
