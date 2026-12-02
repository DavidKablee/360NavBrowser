package com.ceexplorer.browser.data

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

/**
 * Lightweight on-device persistence for history, bookmarks, settings and tabs.
 * Backed by SharedPreferences + JSON so the app needs no extra storage
 * dependency (Room/DataStore) for what is otherwise a handful of small lists.
 */
class BrowserRepository(context: Context) {

    private val appContext = context.applicationContext

    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadTabs(): List<Tab> {
        val raw = prefs.getString(KEY_TABS, null) ?: return emptyList()
        val array = JSONArray(raw)
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                // Older versions saved incognito tabs; drop them and their pictures.
                if (obj.optBoolean("isIncognito", false)) {
                    obj.optString("previewPath", "").takeIf { it.isNotBlank() }?.let { deletePreview(it) }
                    continue
                }
                add(
                    Tab(
                        id = obj.getLong("id"),
                        url = obj.getString("url"),
                        title = obj.optString("title", ""),
                        lastAccessedAt = obj.optLong("lastAccessedAt", System.currentTimeMillis()),
                        previewPath = obj.optString("previewPath", "").ifBlank { null },
                        groupId = obj.optLong("groupId", -1L).takeIf { it != -1L }
                    )
                )
            }
        }
    }

    fun saveTabs(tabs: List<Tab>) {
        val array = JSONArray()
        tabs.filterNot { it.isIncognito }.forEach { tab ->
            array.put(
                JSONObject().apply {
                    put("id", tab.id)
                    put("url", tab.url)
                    put("title", tab.title)
                    put("lastAccessedAt", tab.lastAccessedAt)
                    put("previewPath", tab.previewPath ?: "")
                    put("groupId", tab.groupId ?: -1L)
                }
            )
        }
        prefs.edit().putString(KEY_TABS, array.toString()).apply()
    }

    fun loadTabGroups(): Map<Long, TabGroup> {
        val raw = prefs.getString(KEY_TAB_GROUPS, null) ?: return emptyMap()
        val obj = JSONObject(raw)
        return buildMap {
            obj.keys().forEach { key ->
                val value = obj.get(key)
                val group = if (value is JSONObject) {
                    TabGroup(value.optString("name"), value.optInt("color", 0))
                } else {
                    TabGroup(value.toString())
                }
                put(key.toLong(), group)
            }
        }
    }

    fun saveTabGroups(groups: Map<Long, TabGroup>) {
        val obj = JSONObject()
        groups.forEach { (id, g) ->
            obj.put(id.toString(), JSONObject().put("name", g.name).put("color", g.colorIndex))
        }
        prefs.edit().putString(KEY_TAB_GROUPS, obj.toString()).apply()
    }

    fun loadBookmarkFolders(): List<String> {
        val raw = prefs.getString(KEY_BOOKMARK_FOLDERS, null) ?: return emptyList()
        val array = JSONArray(raw)
        return List(array.length()) { array.getString(it) }
    }

    fun saveBookmarkFolders(folders: List<String>) {
        prefs.edit().putString(KEY_BOOKMARK_FOLDERS, JSONArray(folders).toString()).apply()
    }

    fun loadActiveTabId(): Long? =
        if (prefs.contains(KEY_ACTIVE_TAB_ID)) prefs.getLong(KEY_ACTIVE_TAB_ID, -1L) else null

    fun saveActiveTabId(id: Long) {
        prefs.edit().putLong(KEY_ACTIVE_TAB_ID, id).apply()
    }

    /** Downscales and writes a tab's page screenshot to cache, returning its path. */
    fun savePreview(tabId: Long, bitmap: Bitmap): String {
        val dir = File(appContext.cacheDir, "tab_previews").apply { mkdirs() }
        val file = File(dir, "tab_$tabId.jpg")
        val targetWidth = 300
        val targetHeight = (targetWidth.toFloat() * bitmap.height / bitmap.width)
            .toInt()
            .coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
        FileOutputStream(file).use { out -> scaled.compress(Bitmap.CompressFormat.JPEG, 70, out) }
        return file.absolutePath
    }

    fun deletePreview(path: String) {
        runCatching { File(path).delete() }
    }

    /** History, open tabs and tab pictures, for "clear data on exit". Bookmarks and saved details stay. */
    fun clearBrowsingTraces() {
        prefs.edit().remove(KEY_TABS).remove(KEY_ACTIVE_TAB_ID).apply()
        saveHistory(emptyList())
        runCatching { File(appContext.cacheDir, "tab_previews").deleteRecursively() }
    }

    /** Whether the first-run welcome tour has been shown (or skipped) already. */
    fun hasSeenOnboarding(): Boolean = prefs.getBoolean(KEY_ONBOARDING_SEEN, false)

    fun markOnboardingSeen() {
        prefs.edit().putBoolean(KEY_ONBOARDING_SEEN, true).apply()
    }

    fun loadHistory(): List<HistoryEntry> = parseHistory(prefs.getString(KEY_HISTORY, null))

    fun saveHistory(entries: List<HistoryEntry>) {
        prefs.edit().putString(KEY_HISTORY, historyToJson(entries)).apply()
    }

    fun loadBookmarks(): List<Bookmark> = parseBookmarks(prefs.getString(KEY_BOOKMARKS, null))

    fun saveBookmarks(bookmarks: List<Bookmark>) {
        prefs.edit().putString(KEY_BOOKMARKS, bookmarksToJson(bookmarks)).apply()
    }

    fun loadDownloads(): List<DownloadEntry> {
        val raw = prefs.getString(KEY_DOWNLOADS, null) ?: return emptyList()
        val array = JSONArray(raw)
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                add(
                    DownloadEntry(
                        downloadManagerId = obj.getLong("downloadManagerId"),
                        fileName = obj.getString("fileName"),
                        url = obj.getString("url"),
                        mimeType = obj.optString("mimeType", ""),
                        startedAt = obj.getLong("startedAt"),
                        status = runCatching { DownloadStatus.valueOf(obj.optString("status", "SUCCESSFUL")) }
                            .getOrDefault(DownloadStatus.SUCCESSFUL),
                        downloadedBytes = obj.optLong("downloadedBytes", 0L),
                        totalBytes = obj.optLong("totalBytes", -1L),
                        contentUri = obj.optString("contentUri", ""),
                        etag = obj.optString("etag", ""),
                        userAgent = obj.optString("userAgent", ""),
                        own = obj.optBoolean("own", false),
                        error = obj.optString("error", "")
                    )
                )
            }
        }
    }

    fun saveDownloads(downloads: List<DownloadEntry>) {
        val array = JSONArray()
        downloads.forEach { entry ->
            array.put(
                JSONObject().apply {
                    put("downloadManagerId", entry.downloadManagerId)
                    put("fileName", entry.fileName)
                    put("url", entry.url)
                    put("mimeType", entry.mimeType)
                    put("startedAt", entry.startedAt)
                    put("status", entry.status.name)
                    put("downloadedBytes", entry.downloadedBytes)
                    put("totalBytes", entry.totalBytes)
                    put("contentUri", entry.contentUri)
                    put("etag", entry.etag)
                    put("userAgent", entry.userAgent)
                    put("own", entry.own)
                    put("error", entry.error)
                }
            )
        }
        prefs.edit().putString(KEY_DOWNLOADS, array.toString()).apply()
    }

    fun loadShortcuts(): List<NtpShortcut> {
        val raw = prefs.getString(KEY_SHORTCUTS, null) ?: run {
            prefs.edit().putBoolean(KEY_LEGACY_SHORTCUTS_CLEARED, true).apply()
            return DefaultNtpShortcuts
        }
        val array = JSONArray(raw)
        val loaded = buildList {
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                add(NtpShortcut(label = obj.getString("label"), url = obj.getString("url")))
            }
        }
        if (prefs.getBoolean(KEY_LEGACY_SHORTCUTS_CLEARED, false)) return loaded
        val cleaned = loaded.filterNot { it in LegacyDefaultNtpShortcuts }
        saveShortcuts(cleaned)
        prefs.edit().putBoolean(KEY_LEGACY_SHORTCUTS_CLEARED, true).apply()
        return cleaned
    }

    fun saveShortcuts(shortcuts: List<NtpShortcut>) {
        val array = JSONArray()
        shortcuts.forEach { shortcut ->
            array.put(
                JSONObject().apply {
                    put("label", shortcut.label)
                    put("url", shortcut.url)
                }
            )
        }
        prefs.edit().putString(KEY_SHORTCUTS, array.toString()).apply()
    }

    fun loadSitePermissions(): List<SitePermission> {
        val raw = prefs.getString(KEY_SITE_PERMISSIONS, null) ?: return emptyList()
        val array = JSONArray(raw)
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val resource = runCatching {
                    SitePermissionResource.valueOf(obj.getString("resource"))
                }.getOrNull() ?: continue
                add(
                    SitePermission(
                        origin = obj.getString("origin"),
                        resource = resource,
                        granted = obj.getBoolean("granted")
                    )
                )
            }
        }
    }

    fun saveSitePermissions(permissions: List<SitePermission>) {
        val array = JSONArray()
        permissions.forEach { permission ->
            array.put(
                JSONObject().apply {
                    put("origin", permission.origin)
                    put("resource", permission.resource.name)
                    put("granted", permission.granted)
                }
            )
        }
        prefs.edit().putString(KEY_SITE_PERMISSIONS, array.toString()).apply()
    }

    fun loadSiteSettings(): Map<String, SiteSettings> = siteSettingsFromJson(prefs.getString(KEY_SITE_SETTINGS, null))

    fun saveSiteSettings(map: Map<String, SiteSettings>) {
        prefs.edit().putString(KEY_SITE_SETTINGS, siteSettingsToJson(map)).apply()
    }

    fun loadUserScripts(): List<UserScript> = userScriptsFromJson(prefs.getString(KEY_USER_SCRIPTS, null))

    fun saveUserScripts(scripts: List<UserScript>) {
        prefs.edit().putString(KEY_USER_SCRIPTS, userScriptsToJson(scripts)).apply()
    }

    fun loadZoomLevels(): Map<String, Int> {
        val raw = prefs.getString(KEY_ZOOM_LEVELS, null) ?: return emptyMap()
        val obj = JSONObject(raw)
        return buildMap {
            obj.keys().forEach { host -> put(host, obj.getInt(host)) }
        }
    }

    fun saveZoomLevels(levels: Map<String, Int>) {
        val obj = JSONObject()
        levels.forEach { (host, scale) -> obj.put(host, scale) }
        prefs.edit().putString(KEY_ZOOM_LEVELS, obj.toString()).apply()
    }

    fun loadSettings(): BrowserSettings {
        val searchEngine = prefs.getString(KEY_SEARCH_ENGINE, null)
            ?.let { runCatching { SearchEngine.valueOf(it) }.getOrNull() }
            ?.takeIf { it.isAvailable }
            ?: SearchEngine.DUCK_DUCK_GO
        val themeMode = prefs.getString(KEY_THEME_MODE, null)
            ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
            ?: ThemeMode.SYSTEM
        val bottomSwipeAction = prefs.getString(KEY_BOTTOM_SWIPE_ACTION, null)
            ?.let { runCatching { BottomSwipeAction.valueOf(it) }.getOrNull() }
            ?: BottomSwipeAction.NONE
        val addressBarPosition = prefs.getString(KEY_ADDRESS_BAR_POSITION, null)
            ?.let { runCatching { AddressBarPosition.valueOf(it) }.getOrNull() }
            ?: AddressBarPosition.TOP
        val toolbarShortcutAction = prefs.getString(KEY_TOOLBAR_SHORTCUT_ACTION, null)
            ?.let { runCatching { ToolbarShortcutAction.valueOf(it) }.getOrNull() }
            ?: ToolbarShortcutAction.BASED_ON_USAGE
        return BrowserSettings(
            searchEngine = searchEngine,
            themeMode = themeMode,
            javaScriptEnabled = prefs.getBoolean(KEY_JS_ENABLED, true),
            homepageUrl = prefs.getString(KEY_HOMEPAGE_URL, "") ?: "",
            clearDataOnExit = prefs.getBoolean(KEY_CLEAR_DATA_ON_EXIT, false),
            forceZoomEnabled = prefs.getBoolean(KEY_FORCE_ZOOM, false),
            adBlockEnabled = prefs.getBoolean(KEY_AD_BLOCK, true),
            popupBlockerEnabled = prefs.getBoolean(KEY_POPUP_BLOCKER, true),
            redirectBlockerEnabled = prefs.getBoolean(KEY_REDIRECT_BLOCKER, true),
            httpsOnlyEnabled = prefs.getBoolean(KEY_HTTPS_ONLY, true),
            userScriptsEnabled = prefs.getBoolean(KEY_USER_SCRIPTS_ON, true),
            backgroundPlaybackEnabled = prefs.getBoolean(KEY_BG_PLAYBACK, true),
            webNotificationsEnabled = prefs.getBoolean(KEY_WEB_NOTIFS, true),
            darkenPagesEnabled = prefs.getBoolean(KEY_DARKEN_PAGES, false),
            dataSaverEnabled = prefs.getBoolean(KEY_DATA_SAVER, false),
            autofillEnabled = prefs.getBoolean(KEY_AUTOFILL, true),
            biometricLockApp = prefs.getBoolean(KEY_BIOMETRIC_LOCK_APP, false),
            biometricLockIncognito = prefs.getBoolean(KEY_BIOMETRIC_LOCK_INCOGNITO, false),
            bottomSwipeAction = bottomSwipeAction,
            addressBarPosition = addressBarPosition,
            toolbarShortcutEnabled = prefs.getBoolean(KEY_TOOLBAR_SHORTCUT_ENABLED, false),
            toolbarShortcutAction = toolbarShortcutAction,
            defaultZoomPercent = prefs.getInt(KEY_DEFAULT_ZOOM, 100),
            showZoomInMenu = prefs.getBoolean(KEY_SHOW_ZOOM_IN_MENU, true),
            bookmarkSort = prefs.getString(KEY_BOOKMARK_SORT, null)
                ?.let { runCatching { BookmarkSort.valueOf(it) }.getOrNull() } ?: BookmarkSort.MANUAL,
            bookmarkCompactView = prefs.getBoolean(KEY_BOOKMARK_COMPACT, false),
            renderingMode = runCatching { RenderingMode.valueOf(prefs.getString(KEY_RENDERING, null) ?: "") }.getOrDefault(RenderingMode.NORMAL),
            textReflowEnabled = prefs.getBoolean(KEY_REFLOW, false),
            doNotTrackEnabled = prefs.getBoolean(KEY_DNT, false),
            customUserAgent = prefs.getString(KEY_CUSTOM_UA, "") ?: "",
            hideStatusBar = prefs.getBoolean(KEY_HIDE_STATUS_BAR, false),
            proxyMode = runCatching { ProxyMode.valueOf(prefs.getString(KEY_PROXY_MODE, null) ?: "") }.getOrDefault(ProxyMode.NONE),
            proxyHost = prefs.getString(KEY_PROXY_HOST, "") ?: "",
            proxyPort = prefs.getInt(KEY_PROXY_PORT, 8080),
            colorTheme = runCatching { ColorTheme.valueOf(prefs.getString(KEY_COLOR_THEME, null) ?: "") }.getOrDefault(ColorTheme.BLUE),
            safeBrowsingEnabled = prefs.getBoolean(KEY_SAFE_BROWSING, false),
            safeBrowsingPinHash = prefs.getString(KEY_SAFE_PIN, "") ?: "",
            translateTarget = prefs.getString(KEY_TR_TARGET, "") ?: "",
            newsFeedEnabled = prefs.getBoolean(KEY_NEWS_FEED, true)
        )
    }

    /** The last loaded batch of home-screen stories, so a new tab shows news instantly. */
    fun loadNewsArticles(): List<NewsArticle> = NewsFeed.fromJson(prefs.getString(KEY_NEWS_CACHE, null))

    /** When the stored batch was loaded, as milliseconds since the epoch. */
    fun loadNewsFetchedAt(): Long = prefs.getLong(KEY_NEWS_FETCHED_AT, 0L)

    fun saveNewsArticles(articles: List<NewsArticle>, fetchedAt: Long) {
        prefs.edit()
            .putString(KEY_NEWS_CACHE, NewsFeed.toJson(articles))
            .putLong(KEY_NEWS_FETCHED_AT, fetchedAt)
            .apply()
    }

    fun clearNewsArticles() {
        prefs.edit().remove(KEY_NEWS_CACHE).remove(KEY_NEWS_FETCHED_AT).apply()
    }

    fun saveSettings(settings: BrowserSettings) {
        prefs.edit()
            .putString(KEY_SEARCH_ENGINE, settings.searchEngine.name)
            .putString(KEY_THEME_MODE, settings.themeMode.name)
            .putBoolean(KEY_JS_ENABLED, settings.javaScriptEnabled)
            .putString(KEY_HOMEPAGE_URL, settings.homepageUrl)
            .putBoolean(KEY_CLEAR_DATA_ON_EXIT, settings.clearDataOnExit)
            .putBoolean(KEY_FORCE_ZOOM, settings.forceZoomEnabled)
            .putBoolean(KEY_AD_BLOCK, settings.adBlockEnabled)
            .putBoolean(KEY_POPUP_BLOCKER, settings.popupBlockerEnabled)
            .putBoolean(KEY_REDIRECT_BLOCKER, settings.redirectBlockerEnabled)
            .putBoolean(KEY_HTTPS_ONLY, settings.httpsOnlyEnabled)
            .putBoolean(KEY_USER_SCRIPTS_ON, settings.userScriptsEnabled)
            .putBoolean(KEY_BG_PLAYBACK, settings.backgroundPlaybackEnabled)
            .putBoolean(KEY_WEB_NOTIFS, settings.webNotificationsEnabled)
            .putBoolean(KEY_DARKEN_PAGES, settings.darkenPagesEnabled)
            .putBoolean(KEY_DATA_SAVER, settings.dataSaverEnabled)
            .putBoolean(KEY_AUTOFILL, settings.autofillEnabled)
            .putBoolean(KEY_BIOMETRIC_LOCK_APP, settings.biometricLockApp)
            .putBoolean(KEY_BIOMETRIC_LOCK_INCOGNITO, settings.biometricLockIncognito)
            .putString(KEY_BOTTOM_SWIPE_ACTION, settings.bottomSwipeAction.name)
            .putString(KEY_ADDRESS_BAR_POSITION, settings.addressBarPosition.name)
            .putBoolean(KEY_TOOLBAR_SHORTCUT_ENABLED, settings.toolbarShortcutEnabled)
            .putString(KEY_TOOLBAR_SHORTCUT_ACTION, settings.toolbarShortcutAction.name)
            .putInt(KEY_DEFAULT_ZOOM, settings.defaultZoomPercent)
            .putBoolean(KEY_SHOW_ZOOM_IN_MENU, settings.showZoomInMenu)
            .putString(KEY_BOOKMARK_SORT, settings.bookmarkSort.name)
            .putBoolean(KEY_BOOKMARK_COMPACT, settings.bookmarkCompactView)
            .putString(KEY_RENDERING, settings.renderingMode.name)
            .putBoolean(KEY_REFLOW, settings.textReflowEnabled)
            .putBoolean(KEY_DNT, settings.doNotTrackEnabled)
            .putString(KEY_CUSTOM_UA, settings.customUserAgent)
            .putBoolean(KEY_HIDE_STATUS_BAR, settings.hideStatusBar)
            .putString(KEY_PROXY_MODE, settings.proxyMode.name)
            .putString(KEY_PROXY_HOST, settings.proxyHost)
            .putInt(KEY_PROXY_PORT, settings.proxyPort)
            .putString(KEY_COLOR_THEME, settings.colorTheme.name)
            .putBoolean(KEY_SAFE_BROWSING, settings.safeBrowsingEnabled)
            .putString(KEY_SAFE_PIN, settings.safeBrowsingPinHash)
            .putString(KEY_TR_TARGET, settings.translateTarget)
            .putBoolean(KEY_NEWS_FEED, settings.newsFeedEnabled)
            .apply()
    }

    /** Bundles bookmarks + history into one JSON string for the user to export/back up. */
    fun exportBackup(bookmarks: List<Bookmark>, history: List<HistoryEntry>): String {
        val root = JSONObject()
        root.put("bookmarks", JSONArray(bookmarksToJson(bookmarks)))
        root.put("history", JSONArray(historyToJson(history)))
        return root.toString(2)
    }

    /** Parses a previously exported backup. Throws if the JSON is malformed. */
    fun parseBackup(json: String): Pair<List<Bookmark>, List<HistoryEntry>> {
        val root = JSONObject(json)
        val bookmarks = parseBookmarks(root.optJSONArray("bookmarks")?.toString())
        val history = parseHistory(root.optJSONArray("history")?.toString())
        return bookmarks to history
    }

    private fun bookmarksToJson(bookmarks: List<Bookmark>): String {
        val array = JSONArray()
        bookmarks.forEach { bookmark ->
            array.put(
                JSONObject().apply {
                    put("id", bookmark.id)
                    put("url", bookmark.url)
                    put("title", bookmark.title)
                    put("createdAt", bookmark.createdAt)
                    put("folder", bookmark.folder)
                    put("lastOpenedAt", bookmark.lastOpenedAt)
                }
            )
        }
        return array.toString()
    }

    private fun parseBookmarks(raw: String?): List<Bookmark> {
        if (raw == null) return emptyList()
        val array = JSONArray(raw)
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                add(
                    Bookmark(
                        id = obj.getLong("id"),
                        url = obj.getString("url"),
                        title = obj.getString("title"),
                        createdAt = obj.getLong("createdAt"),
                        folder = obj.optString("folder", DefaultBookmarkFolder),
                        lastOpenedAt = obj.optLong("lastOpenedAt", 0L)
                    )
                )
            }
        }
    }

    private fun historyToJson(entries: List<HistoryEntry>): String {
        val array = JSONArray()
        entries.forEach { entry ->
            array.put(
                JSONObject().apply {
                    put("id", entry.id)
                    put("url", entry.url)
                    put("title", entry.title)
                    put("visitedAt", entry.visitedAt)
                }
            )
        }
        return array.toString()
    }

    private fun parseHistory(raw: String?): List<HistoryEntry> {
        if (raw == null) return emptyList()
        val array = JSONArray(raw)
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                add(
                    HistoryEntry(
                        id = obj.getLong("id"),
                        url = obj.getString("url"),
                        title = obj.getString("title"),
                        visitedAt = obj.getLong("visitedAt")
                    )
                )
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "browser_prefs"
        private const val KEY_ONBOARDING_SEEN = "onboarding_seen"
        private const val KEY_TABS = "tabs"
        private const val KEY_ACTIVE_TAB_ID = "active_tab_id"
        private const val KEY_HISTORY = "history"
        private const val KEY_BOOKMARKS = "bookmarks"
        private const val KEY_DOWNLOADS = "downloads"
        private const val KEY_POPUP_BLOCKER = "popup_blocker"
        private const val KEY_REDIRECT_BLOCKER = "redirect_blocker"
        private const val KEY_HTTPS_ONLY = "https_only"
        private const val KEY_RENDERING = "rendering_mode"
        private const val KEY_REFLOW = "text_reflow"
        private const val KEY_DNT = "do_not_track"
        private const val KEY_CUSTOM_UA = "custom_user_agent"
        private const val KEY_HIDE_STATUS_BAR = "hide_status_bar"
        private const val KEY_PROXY_MODE = "proxy_mode"
        private const val KEY_PROXY_HOST = "proxy_host"
        private const val KEY_PROXY_PORT = "proxy_port"
        private const val KEY_COLOR_THEME = "color_theme"
        private const val KEY_SAFE_BROWSING = "safe_browsing"
        private const val KEY_SAFE_PIN = "safe_browsing_pin"
        private const val KEY_TR_TARGET = "tr_target"
        private const val KEY_USER_SCRIPTS_ON = "user_scripts_enabled"
        private const val KEY_BG_PLAYBACK = "bg_playback"
        private const val KEY_WEB_NOTIFS = "web_notifications"
        private const val KEY_SITE_SETTINGS = "site_settings"
        private const val KEY_USER_SCRIPTS = "user_scripts"
        private const val KEY_SHORTCUTS = "shortcuts"
        private const val KEY_SITE_PERMISSIONS = "site_permissions"
        private const val KEY_TAB_GROUPS = "tab_groups"
        private const val KEY_ZOOM_LEVELS = "zoom_levels"
        private const val KEY_SEARCH_ENGINE = "search_engine"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_JS_ENABLED = "js_enabled"
        private const val KEY_HOMEPAGE_URL = "homepage_url"
        private const val KEY_CLEAR_DATA_ON_EXIT = "clear_data_on_exit"
        private const val KEY_FORCE_ZOOM = "force_zoom"
        private const val KEY_AD_BLOCK = "ad_block"
        private const val KEY_DARKEN_PAGES = "darken_pages"
        private const val KEY_DATA_SAVER = "data_saver"
        private const val KEY_AUTOFILL = "autofill"
        private const val KEY_BIOMETRIC_LOCK_APP = "biometric_lock_app"
        private const val KEY_BIOMETRIC_LOCK_INCOGNITO = "biometric_lock_incognito"
        private const val KEY_BOTTOM_SWIPE_ACTION = "bottom_swipe_action"
        private const val KEY_ADDRESS_BAR_POSITION = "address_bar_position"
        private const val KEY_TOOLBAR_SHORTCUT_ENABLED = "toolbar_shortcut_enabled"
        private const val KEY_TOOLBAR_SHORTCUT_ACTION = "toolbar_shortcut_action"
        private const val KEY_DEFAULT_ZOOM = "default_zoom"
        private const val KEY_SHOW_ZOOM_IN_MENU = "show_zoom_in_menu"
        private const val KEY_LEGACY_SHORTCUTS_CLEARED = "legacy_shortcuts_cleared"
        private const val KEY_BOOKMARK_SORT = "bookmark_sort"
        private const val KEY_BOOKMARK_COMPACT = "bookmark_compact"
        private const val KEY_BOOKMARK_FOLDERS = "bookmark_folders"
        private const val KEY_NEWS_FEED = "news_feed_enabled"
        private const val KEY_NEWS_CACHE = "news_cache"
        private const val KEY_NEWS_FETCHED_AT = "news_fetched_at"
    }
}
