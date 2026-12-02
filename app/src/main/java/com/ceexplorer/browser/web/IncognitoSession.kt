package com.ceexplorer.browser.web

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import java.util.UUID

/**
 * Incognito's own cookies, site storage and cache, kept in a throwaway WebView profile that is emptied when the last
 * incognito tab closes. A profile can't be deleted while this process has used it, so each session gets a new name and
 * the leftovers are deleted at the next start.
 *
 * Everything here must run on the main thread.
 */
object IncognitoSession {
    private const val PREFIX = "incognito-"
    private var name: String? = null

    /** False on an old WebView, where incognito has to share the normal storage and therefore refuses cookies. */
    val isIsolated: Boolean
        get() = runCatching { WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE) }.getOrDefault(false)

    private fun current(): String = name ?: (PREFIX + UUID.randomUUID()).also {
        ProfileStore.getInstance().getOrCreateProfile(it)
        name = it
    }

    /** Puts a brand-new WebView into the incognito profile. Must be the very first thing done to it. */
    fun attach(webView: WebView) {
        if (isIsolated) WebViewCompat.setProfile(webView, current())
    }

    fun cookies(incognito: Boolean): CookieManager =
        if (incognito && isIsolated) ProfileStore.getInstance().getOrCreateProfile(current()).cookieManager
        else CookieManager.getInstance()

    fun storage(incognito: Boolean): WebStorage =
        if (incognito && isIsolated) ProfileStore.getInstance().getOrCreateProfile(current()).webStorage
        else WebStorage.getInstance()

    /** Throws the session away: called when no incognito tab is left. */
    fun end(context: Context) {
        val old = name ?: return
        name = null
        val app = context.applicationContext
        // A moment's grace so the closing tab's WebView is gone and can't write anything back.
        Handler(Looper.getMainLooper()).postDelayed({
            runCatching {
                val profile = ProfileStore.getInstance().getProfile(old) ?: return@runCatching
                profile.cookieManager.removeAllCookies(null)
                profile.webStorage.deleteAllData()
                profile.geolocationPermissions.clearAll()
                WebView(app).apply {
                    WebViewCompat.setProfile(this, old)
                    clearCache(true)
                    destroy()
                }
            }
        }, 600)
    }

    /** Deletes profiles left behind by earlier runs, including ones the system killed mid-session. */
    fun deleteLeftovers() {
        if (!isIsolated) return
        runCatching {
            val store = ProfileStore.getInstance()
            store.allProfileNames.filter { it.startsWith(PREFIX) && it != name }
                .forEach { runCatching { store.deleteProfile(it) } }
        }
    }
}
