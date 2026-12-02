package com.ceexplorer.browser.data

import com.ceexplorer.browser.BuildConfig
import java.net.URLEncoder

enum class SearchEngine(val label: String, private val queryTemplate: String) {
    SEARCH_360("360search", "${BuildConfig.SEARCH360_URL}/search?q=%s"),
    GOOGLE("Google", "https://www.google.com/search?q=%s"),
    BING("Bing", "https://www.bing.com/search?q=%s"),
    DUCK_DUCK_GO("DuckDuckGo", "https://duckduckgo.com/?q=%s");

    /** 360search is only offered in builds that know where it runs. */
    val isAvailable: Boolean get() = this != SEARCH_360 || BuildConfig.SEARCH360_URL.isNotBlank()

    fun buildSearchUrl(query: String): String =
        queryTemplate.format(URLEncoder.encode(query, "UTF-8"))
}

enum class ThemeMode(val label: String) {
    SYSTEM("System default"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class BottomSwipeAction(val label: String) {
    NONE("None"),
    NEW_TAB("New tab"),
    SHOW_TABS("Show tabs"),
    RELOAD("Reload page")
}

enum class AddressBarPosition(val label: String) {
    TOP("Top"),
    BOTTOM("Bottom")
}

enum class ToolbarShortcutAction(val label: String, val description: String) {
    BASED_ON_USAGE("Based on your usage", "Current recommendation: New tab"),
    NEW_TAB("New tab", "Opens a new tab"),
    SHARE("Share this page", "Shares the current page's link"),
    VOICE_SEARCH("Voice search", "Search by speaking"),
    TRANSLATE("Translate", "Translates the current page"),
    ADD_BOOKMARK("Add to bookmarks", "Bookmarks the current page"),
    READER_MODE("Listen to this page", "Opens reader mode")
}

/** How page colours are drawn, applied as a colour filter over the whole page. */
enum class RenderingMode(val label: String) {
    NORMAL("Normal"),
    INVERTED("Inverted"),
    GRAYSCALE("Grayscale"),
    INVERTED_GRAYSCALE("Inverted grayscale")
}

/** Where web traffic is routed. Tor and I2P expect their Android apps (Orbot, I2P) to be running. */
enum class ProxyMode(val label: String) {
    NONE("No proxy"),
    TOR("Tor (Orbot)"),
    I2P("I2P"),
    HTTP("HTTP proxy"),
    SOCKS("SOCKS5 proxy")
}

/** Accent palette for the browser chrome; light/dark neutrals stay shared, these drive the highlights and tints. */
enum class ColorTheme(val label: String) {
    BLUE("Daylight"),
    TEAL("Ocean"),
    GREEN("Forest"),
    VIOLET("Orchid"),
    ROSE("Blossom"),
    ORANGE("Sunset"),
    GRAPHITE("Graphite")
}

data class BrowserSettings(
    val searchEngine: SearchEngine = SearchEngine.DUCK_DUCK_GO,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val javaScriptEnabled: Boolean = true,
    val homepageUrl: String = "",
    val clearDataOnExit: Boolean = false,
    val forceZoomEnabled: Boolean = false,
    val adBlockEnabled: Boolean = true,
    val popupBlockerEnabled: Boolean = true,
    val redirectBlockerEnabled: Boolean = true,
    val httpsOnlyEnabled: Boolean = true,
    val userScriptsEnabled: Boolean = true,
    val backgroundPlaybackEnabled: Boolean = true,
    val webNotificationsEnabled: Boolean = true,
    val darkenPagesEnabled: Boolean = false,
    val dataSaverEnabled: Boolean = false,
    val autofillEnabled: Boolean = true,
    val biometricLockApp: Boolean = false,
    val biometricLockIncognito: Boolean = false,
    val bottomSwipeAction: BottomSwipeAction = BottomSwipeAction.NONE,
    val addressBarPosition: AddressBarPosition = AddressBarPosition.TOP,
    val toolbarShortcutEnabled: Boolean = false,
    val toolbarShortcutAction: ToolbarShortcutAction = ToolbarShortcutAction.BASED_ON_USAGE,
    val defaultZoomPercent: Int = 100,
    val showZoomInMenu: Boolean = true,
    val bookmarkSort: BookmarkSort = BookmarkSort.MANUAL,
    val bookmarkCompactView: Boolean = false,
    val renderingMode: RenderingMode = RenderingMode.NORMAL,
    val textReflowEnabled: Boolean = false,
    val doNotTrackEnabled: Boolean = false,
    val customUserAgent: String = "",
    val hideStatusBar: Boolean = false,
    val proxyMode: ProxyMode = ProxyMode.NONE,
    val proxyHost: String = "",
    val proxyPort: Int = 8080,
    val colorTheme: ColorTheme = ColorTheme.BLUE,
    val safeBrowsingEnabled: Boolean = false,
    /** SHA-256 of salt+PIN, or blank when no PIN is set. */
    val safeBrowsingPinHash: String = "",
    /** Last language the user translated into (language code), pre-selected next time. */
    val translateTarget: String = "",
    /** Show the news stories on the new tab page. */
    val newsFeedEnabled: Boolean = true
)
