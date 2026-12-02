package com.ceexplorer.browser.data

import android.graphics.Bitmap
import android.os.Bundle

/** A media file the page loaded that can be downloaded or opened elsewhere. */
data class SniffedMedia(val url: String, val isVideo: Boolean, val label: String)

/** Sentinel URL representing a fresh tab showing the new-tab home page. */
const val HOME_URL = "about:home"

/** A tab not switched to in this many milliseconds is considered inactive. */
const val TAB_INACTIVE_AFTER_MS = 5L * 24 * 60 * 60 * 1000

data class Tab(
    val id: Long,
    val url: String = HOME_URL,
    val title: String = "",
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isDesktopMode: Boolean = false,
    val isSecure: Boolean = false,
    val hasError: Boolean = false,
    val favicon: Bitmap? = null,
    val webViewState: Bundle? = null,
    val isIncognito: Boolean = false,
    val lastAccessedAt: Long = System.currentTimeMillis(),
    val previewPath: String? = null,
    val groupId: Long? = null,
    /** Ads/trackers blocked on the current page. Not persisted. */
    val blockedCount: Int = 0,
    /** Set when an HTTPS upgrade failed: the original http:// address the user may choose to continue to. */
    val insecureFallbackUrl: String? = null,
    val sniffedMedia: List<SniffedMedia> = emptyList()
) {
    val isHome: Boolean get() = url == HOME_URL

    val displayTitle: String
        get() = when {
            isHome -> "New tab"
            title.isNotBlank() -> title
            else -> url
        }

    fun isInactive(now: Long = System.currentTimeMillis()): Boolean =
        !isHome && (now - lastAccessedAt) >= TAB_INACTIVE_AFTER_MS
}
