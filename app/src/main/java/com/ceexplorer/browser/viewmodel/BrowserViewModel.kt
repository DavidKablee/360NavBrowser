package com.ceexplorer.browser.viewmodel

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.ceexplorer.browser.data.Bookmark
import com.ceexplorer.browser.data.BrowserRepository
import com.ceexplorer.browser.data.BrowserSettings
import com.ceexplorer.browser.data.ContactAddress
import com.ceexplorer.browser.data.DownloadEntry
import com.ceexplorer.browser.data.DownloadStatus
import com.ceexplorer.browser.data.HOME_URL
import com.ceexplorer.browser.data.HistoryEntry
import com.ceexplorer.browser.data.NewsArticle
import com.ceexplorer.browser.data.NewsFeed
import com.ceexplorer.browser.data.DefaultBookmarkFolder
import com.ceexplorer.browser.data.IdentityDocument
import com.ceexplorer.browser.data.IdentityDocumentType
import com.ceexplorer.browser.data.NtpShortcut
import com.ceexplorer.browser.data.PasswordEntry
import com.ceexplorer.browser.data.PaymentCard
import com.ceexplorer.browser.data.SitePermission
import com.ceexplorer.browser.data.SiteSettings
import com.ceexplorer.browser.data.UserScript
import com.ceexplorer.browser.data.parseUserScript
import com.ceexplorer.browser.data.filter.ContentBlocker
import com.ceexplorer.browser.data.SitePermissionResource
import com.ceexplorer.browser.data.Tab
import com.ceexplorer.browser.data.TabGroup
import com.ceexplorer.browser.data.VaultRepository
import com.ceexplorer.browser.web.DownloadEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

class BrowserViewModel(
    application: Application,
    private val savedStateHandle: SavedStateHandle
) : AndroidViewModel(application) {

    private val repository = BrowserRepository(application)
    private val vaultRepository = VaultRepository(application)
    private val nextTabId = AtomicLong(0)
    private val nextVaultId = AtomicLong(System.currentTimeMillis())
    private val nextGroupId = AtomicLong(System.currentTimeMillis())

    private val _tabs = MutableStateFlow(restoreTabsOrDefault())
    val tabs: StateFlow<List<Tab>> = _tabs.asStateFlow()

    private val _tabGroups = MutableStateFlow(repository.loadTabGroups())
    val tabGroups: StateFlow<Map<Long, TabGroup>> = _tabGroups.asStateFlow()

    private val _recentlyClosedTabs = MutableStateFlow<List<Tab>>(emptyList())
    val recentlyClosedTabs: StateFlow<List<Tab>> = _recentlyClosedTabs.asStateFlow()

    private val _activeTabId = MutableStateFlow(
        repository.loadActiveTabId()?.takeIf { id -> _tabs.value.any { it.id == id } }
            ?: _tabs.value.first().id
    )
    val activeTabId: StateFlow<Long> = _activeTabId.asStateFlow()

    init {
        // Resuming on relaunch counts as using the restored tab, so it doesn't
        // immediately start aging toward the 5-day inactive threshold.
        _tabs.update { list ->
            list.map { if (it.id == _activeTabId.value) it.copy(lastAccessedAt = System.currentTimeMillis()) else it }
        }
    }

    private val _history = MutableStateFlow(repository.loadHistory())
    val history: StateFlow<List<HistoryEntry>> = _history.asStateFlow()

    private val _bookmarkFolders = MutableStateFlow(repository.loadBookmarkFolders())
    val bookmarkFolders: StateFlow<List<String>> = _bookmarkFolders.asStateFlow()

    fun addBookmarkFolder(name: String) {
        val trimmed = name.trim()
        if (trimmed.isBlank() || trimmed in _bookmarkFolders.value) return
        _bookmarkFolders.update { it + trimmed }
        repository.saveBookmarkFolders(_bookmarkFolders.value)
    }

    fun updateBookmark(id: Long, title: String, url: String) {
        _bookmarks.update { list -> list.map { if (it.id == id) it.copy(title = title, url = url) else it } }
        repository.saveBookmarks(_bookmarks.value)
    }

    fun markBookmarkOpened(id: Long) {
        _bookmarks.update { list -> list.map { if (it.id == id) it.copy(lastOpenedAt = System.currentTimeMillis()) else it } }
        repository.saveBookmarks(_bookmarks.value)
    }

    private val _bookmarks = MutableStateFlow(repository.loadBookmarks())
    val bookmarks: StateFlow<List<Bookmark>> = _bookmarks.asStateFlow()

    private val _settings = MutableStateFlow(repository.loadSettings())
    val settings: StateFlow<BrowserSettings> = _settings.asStateFlow()

    // The download engine owns the list so transfers keep updating it after this ViewModel is gone.
    val downloads: StateFlow<List<DownloadEntry>> = DownloadEngine.also { it.init(application) }.entries

    // Points at whichever download should currently surface the transient
    // in-app banner (start of a new download, or a status change on one
    // already in flight); the banner composable looks up live bytes/status
    // from `downloads` by this id so progress updates without extra plumbing.
    private val _downloadBannerId = MutableStateFlow<Long?>(null)
    val downloadBannerId: StateFlow<Long?> = _downloadBannerId.asStateFlow()

    init {
        viewModelScope.launch { DownloadEngine.events.collect { _downloadBannerId.value = it } }
    }

    private val _shortcuts = MutableStateFlow(repository.loadShortcuts())
    val shortcuts: StateFlow<List<NtpShortcut>> = _shortcuts.asStateFlow()

    private val _newsArticles = MutableStateFlow(
        if (_settings.value.newsFeedEnabled) repository.loadNewsArticles() else emptyList()
    )
    val newsArticles: StateFlow<List<NewsArticle>> = _newsArticles.asStateFlow()

    private val _newsLoading = MutableStateFlow(false)
    val newsLoading: StateFlow<Boolean> = _newsLoading.asStateFlow()

    private var newsJob: Job? = null

    private val _sitePermissions = MutableStateFlow(repository.loadSitePermissions())
    val sitePermissions: StateFlow<List<SitePermission>> = _sitePermissions.asStateFlow()

    private val _zoomLevels = MutableStateFlow(repository.loadZoomLevels())
    val zoomLevels: StateFlow<Map<String, Int>> = _zoomLevels.asStateFlow()

    private val _isVideoFullscreen = MutableStateFlow(false)
    val isVideoFullscreen: StateFlow<Boolean> = _isVideoFullscreen.asStateFlow()

    fun setVideoFullscreen(fullscreen: Boolean) {
        _isVideoFullscreen.value = fullscreen
    }

    fun getSitePermission(origin: String, resource: SitePermissionResource): Boolean? =
        _sitePermissions.value.firstOrNull { it.origin == origin && it.resource == resource }?.granted

    fun setSitePermission(origin: String, resource: SitePermissionResource, granted: Boolean) {
        _sitePermissions.update { list ->
            list.filterNot { it.origin == origin && it.resource == resource } +
                SitePermission(origin, resource, granted)
        }
        repository.saveSitePermissions(_sitePermissions.value)
    }

    fun removeSitePermission(origin: String, resource: SitePermissionResource) {
        _sitePermissions.update { list -> list.filterNot { it.origin == origin && it.resource == resource } }
        repository.saveSitePermissions(_sitePermissions.value)
    }

    init {
        ContentBlocker.init(application)
        com.ceexplorer.browser.web.ProxyManager.apply(application, _settings.value)
    }

    // --- Per-site customisation ---
    private val _siteSettings = MutableStateFlow(repository.loadSiteSettings())
    val siteSettings: StateFlow<Map<String, SiteSettings>> = _siteSettings.asStateFlow()

    fun siteSettingsFor(host: String): SiteSettings = _siteSettings.value[host] ?: SiteSettings(host)

    fun updateSiteSettings(host: String, transform: (SiteSettings) -> SiteSettings) {
        if (host.isBlank()) return
        val next = transform(siteSettingsFor(host))
        _siteSettings.update { if (next.isDefault) it - host else it + (host to next) }
        repository.saveSiteSettings(_siteSettings.value)
    }

    fun resetSiteSettings(host: String) {
        _siteSettings.update { it - host }
        repository.saveSiteSettings(_siteSettings.value)
    }

    // --- Userscripts ---
    private val _userScripts = MutableStateFlow(repository.loadUserScripts())
    val userScripts: StateFlow<List<UserScript>> = _userScripts.asStateFlow()

    /** Parses and installs [code]; returns the installed script, or null when it is empty. */
    fun installUserScript(code: String, sourceUrl: String?): UserScript? {
        val parsed = parseUserScript(code, sourceUrl, nextVaultId.getAndIncrement(), System.currentTimeMillis()) ?: return null
        _userScripts.update { list ->
            // Reinstalling from the same URL or with the same name replaces the old copy.
            val clash = list.firstOrNull { (sourceUrl != null && it.sourceUrl == sourceUrl) || it.name == parsed.name }
            if (clash != null) list.map { if (it.id == clash.id) parsed.copy(id = clash.id, enabled = clash.enabled) else it } else list + parsed
        }
        repository.saveUserScripts(_userScripts.value)
        return parsed
    }

    fun setUserScriptEnabled(id: Long, enabled: Boolean) {
        _userScripts.update { list -> list.map { if (it.id == id) it.copy(enabled = enabled) else it } }
        repository.saveUserScripts(_userScripts.value)
    }

    fun removeUserScript(id: Long) {
        _userScripts.update { list -> list.filterNot { it.id == id } }
        repository.saveUserScripts(_userScripts.value)
    }

    fun getZoomLevel(host: String): Int? = _zoomLevels.value[host]

    fun setZoomLevel(host: String, scalePercent: Int) {
        _zoomLevels.update { it + (host to scalePercent) }
        repository.saveZoomLevels(_zoomLevels.value)
    }

    fun removeZoomLevel(host: String) {
        _zoomLevels.update { it - host }
        repository.saveZoomLevels(_zoomLevels.value)
    }

    // --- Autofill vault: passwords, payment cards, addresses, ID documents ---

    private val _passwords = MutableStateFlow(vaultRepository.loadPasswords())
    val passwords: StateFlow<List<PasswordEntry>> = _passwords.asStateFlow()

    fun addPassword(origin: String, username: String, password: String) {
        _passwords.update {
            it + PasswordEntry(nextVaultId.getAndIncrement(), origin, username, password, System.currentTimeMillis())
        }
        vaultRepository.savePasswords(_passwords.value)
    }

    fun updatePassword(id: Long, origin: String, username: String, password: String) {
        _passwords.update { list ->
            list.map { if (it.id == id) it.copy(origin = origin, username = username, password = password) else it }
        }
        vaultRepository.savePasswords(_passwords.value)
    }

    fun removePassword(id: Long) {
        _passwords.update { list -> list.filterNot { it.id == id } }
        vaultRepository.savePasswords(_passwords.value)
    }

    private val _paymentCards = MutableStateFlow(vaultRepository.loadPaymentCards())
    val paymentCards: StateFlow<List<PaymentCard>> = _paymentCards.asStateFlow()

    fun addPaymentCard(nickname: String, cardholderName: String, cardNumber: String, expiryMonth: Int, expiryYear: Int) {
        _paymentCards.update {
            it + PaymentCard(nextVaultId.getAndIncrement(), nickname, cardholderName, cardNumber, expiryMonth, expiryYear)
        }
        vaultRepository.savePaymentCards(_paymentCards.value)
    }

    fun updatePaymentCard(id: Long, nickname: String, cardholderName: String, cardNumber: String, expiryMonth: Int, expiryYear: Int) {
        _paymentCards.update { list ->
            list.map {
                if (it.id == id) {
                    it.copy(nickname = nickname, cardholderName = cardholderName, cardNumber = cardNumber, expiryMonth = expiryMonth, expiryYear = expiryYear)
                } else it
            }
        }
        vaultRepository.savePaymentCards(_paymentCards.value)
    }

    fun removePaymentCard(id: Long) {
        _paymentCards.update { list -> list.filterNot { it.id == id } }
        vaultRepository.savePaymentCards(_paymentCards.value)
    }

    private val _addresses = MutableStateFlow(vaultRepository.loadAddresses())
    val addresses: StateFlow<List<ContactAddress>> = _addresses.asStateFlow()

    fun addAddress(address: ContactAddress) {
        _addresses.update { it + address.copy(id = nextVaultId.getAndIncrement()) }
        vaultRepository.saveAddresses(_addresses.value)
    }

    fun updateAddress(address: ContactAddress) {
        _addresses.update { list -> list.map { if (it.id == address.id) address else it } }
        vaultRepository.saveAddresses(_addresses.value)
    }

    fun removeAddress(id: Long) {
        _addresses.update { list -> list.filterNot { it.id == id } }
        vaultRepository.saveAddresses(_addresses.value)
    }

    private val _identityDocuments = MutableStateFlow(vaultRepository.loadIdentityDocuments())
    val identityDocuments: StateFlow<List<IdentityDocument>> = _identityDocuments.asStateFlow()

    fun addIdentityDocument(type: IdentityDocumentType, documentNumber: String, fullName: String, issuingCountry: String, expiryDate: String) {
        _identityDocuments.update {
            it + IdentityDocument(nextVaultId.getAndIncrement(), type, documentNumber, fullName, issuingCountry, expiryDate)
        }
        vaultRepository.saveIdentityDocuments(_identityDocuments.value)
    }

    fun updateIdentityDocument(id: Long, type: IdentityDocumentType, documentNumber: String, fullName: String, issuingCountry: String, expiryDate: String) {
        _identityDocuments.update { list ->
            list.map {
                if (it.id == id) {
                    it.copy(type = type, documentNumber = documentNumber, fullName = fullName, issuingCountry = issuingCountry, expiryDate = expiryDate)
                } else it
            }
        }
        vaultRepository.saveIdentityDocuments(_identityDocuments.value)
    }

    fun removeIdentityDocument(id: Long) {
        _identityDocuments.update { list -> list.filterNot { it.id == id } }
        vaultRepository.saveIdentityDocuments(_identityDocuments.value)
    }

    fun exportBackup(): String = repository.exportBackup(_bookmarks.value, _history.value)

    /** Merges an imported backup into current bookmarks/history, deduping by URL. Returns the counts imported. */
    fun importBackup(json: String): Pair<Int, Int> {
        val (importedBookmarks, importedHistory) = repository.parseBackup(json)
        val existingBookmarkUrls = _bookmarks.value.map { it.url }.toSet()
        val newBookmarks = importedBookmarks.filterNot { it.url in existingBookmarkUrls }
        _bookmarks.update { it + newBookmarks }
        repository.saveBookmarks(_bookmarks.value)

        val existingHistoryUrls = _history.value.map { it.url }.toSet()
        val newHistory = importedHistory.filterNot { it.url in existingHistoryUrls }
        _history.update { it + newHistory }
        repository.saveHistory(_history.value)

        return newBookmarks.size to newHistory.size
    }

    /** Adds bookmarks from an exported HTML file, skipping any URL already saved. Returns how many were new. */
    fun importBookmarksHtml(html: String): Int {
        val parsed = com.ceexplorer.browser.data.parseBookmarksHtml(html, System.currentTimeMillis())
        val known = _bookmarks.value.map { it.url }.toSet()
        val fresh = parsed.filter { it.url !in known }.distinctBy { it.url }
        if (fresh.isEmpty()) return 0
        _bookmarks.update { it + fresh }
        repository.saveBookmarks(_bookmarks.value)
        val newFolders = fresh.map { it.folder }.distinct()
            .filter { it != DefaultBookmarkFolder && it != com.ceexplorer.browser.data.BookmarksBarFolder && it !in _bookmarkFolders.value }
        if (newFolders.isNotEmpty()) {
            _bookmarkFolders.update { it + newFolders }
            repository.saveBookmarkFolders(_bookmarkFolders.value)
        }
        return fresh.size
    }

    fun moveBookmarkToFolder(id: Long, folder: String) {
        _bookmarks.update { list ->
            list.map { if (it.id == id) it.copy(folder = folder.ifBlank { DefaultBookmarkFolder }) else it }
        }
        repository.saveBookmarks(_bookmarks.value)
    }

    data class ReaderContent(val title: String, val content: String)

    private val _readerContent = MutableStateFlow<ReaderContent?>(null)
    val readerContent: StateFlow<ReaderContent?> = _readerContent.asStateFlow()

    fun openReader(title: String, content: String) {
        _readerContent.value = ReaderContent(title, content)
    }

    // Lets screens that don't hold a WebView reference (History, Bookmarks) ask
    // the active tab to navigate; BrowserScreen observes this and drives the WebView.
    private val _pendingNavigation = MutableStateFlow<String?>(null)
    val pendingNavigation: StateFlow<String?> = _pendingNavigation.asStateFlow()

    fun requestNavigation(url: String) {
        _pendingNavigation.value = url
    }

    fun consumePendingNavigation() {
        _pendingNavigation.value = null
    }

    private fun restoreTabsOrDefault(): List<Tab> {
        val restored = repository.loadTabs()
        restored.forEach { nextTabId.updateAndGetMax(it.id) }
        return restored.takeIf { it.isNotEmpty() } ?: listOf(Tab(id = nextTabId.getAndIncrement()))
    }

    private fun AtomicLong.updateAndGetMax(candidate: Long) {
        updateAndGet { current -> maxOf(current, candidate + 1) }
    }

    private fun persistTabs() {
        repository.saveTabs(_tabs.value)
        // An incognito tab being in front is itself something that mustn't be written down.
        if (_tabs.value.any { it.id == _activeTabId.value && !it.isIncognito }) repository.saveActiveTabId(_activeTabId.value)
    }

    /** Incognito pages are never photographed to disk. */
    fun savePreview(tabId: Long, bitmap: Bitmap): String? =
        if (_tabs.value.any { it.id == tabId && it.isIncognito }) null else repository.savePreview(tabId, bitmap)

    private fun endIncognitoIfNoneLeft() {
        if (_tabs.value.none { it.isIncognito }) {
            com.ceexplorer.browser.web.IncognitoSession.end(getApplication())
            com.ceexplorer.browser.security.PrivacyLock.incognitoUnlocked = false
        }
    }

    /** Empties what is held in memory when "clear data on exit" runs as the app closes. */
    fun clearForExit() {
        _history.value = emptyList()
        _recentlyClosedTabs.value = emptyList()
        val home = Tab(id = nextTabId.getAndIncrement())
        _tabs.value = listOf(home)
        _activeTabId.value = home.id
        com.ceexplorer.browser.web.IncognitoSession.end(getApplication())
    }

    fun addTab(url: String = HOME_URL, switchToIt: Boolean = true, isIncognito: Boolean = false): Long {
        val id = nextTabId.getAndIncrement()
        _tabs.update { it + Tab(id = id, url = url, isIncognito = isIncognito) }
        if (switchToIt) _activeTabId.value = id
        persistTabs()
        return id
    }

    fun closeTab(id: Long) {
        val current = _tabs.value
        val closing = current.firstOrNull { it.id == id }
        if (closing != null && !closing.isIncognito && !closing.isHome) {
            _recentlyClosedTabs.update { (listOf(closing.copy(webViewState = null)) + it).take(15) }
        }
        closing?.previewPath?.let { repository.deletePreview(it) }
        if (current.size <= 1) {
            // Never close the last tab outright — reset it to the home page instead.
            // A new id, so the screen can't mistake the fresh page for the tab it replaces.
            val home = Tab(id = nextTabId.getAndIncrement())
            _tabs.value = listOf(home)
            _activeTabId.value = home.id
            persistTabs()
            endIncognitoIfNoneLeft()
            return
        }
        val closingIndex = current.indexOfFirst { it.id == id }
        val updated = current.filterNot { it.id == id }
        _tabs.value = updated
        if (_activeTabId.value == id) {
            val fallbackIndex = closingIndex.coerceAtMost(updated.size - 1)
            val fallbackId = updated[fallbackIndex].id
            _activeTabId.value = fallbackId
            _tabs.update { list -> list.map { if (it.id == fallbackId) it.copy(lastAccessedAt = System.currentTimeMillis()) else it } }
        }
        persistTabs()
        endIncognitoIfNoneLeft()
    }

    /** Closes every incognito tab, leaving normal tabs untouched (or a fresh home tab if none remain). */
    fun closeAllIncognitoTabs() {
        val current = _tabs.value
        if (current.none { it.isIncognito }) return
        current.filter { it.isIncognito }.forEach { t -> t.previewPath?.let { repository.deletePreview(it) } }
        var remaining = current.filterNot { it.isIncognito }
        if (remaining.isEmpty()) remaining = listOf(Tab(id = nextTabId.getAndIncrement()))
        _tabs.value = remaining
        if (remaining.none { it.id == _activeTabId.value }) {
            _activeTabId.value = remaining.last().id
        }
        persistTabs()
        endIncognitoIfNoneLeft()
    }

    /** Reopens a recently-closed tab as a new live tab, switching to it. Returns its new tab id, or null if not found. */
    fun reopenClosedTab(id: Long): Long? {
        val entry = _recentlyClosedTabs.value.firstOrNull { it.id == id } ?: return null
        _recentlyClosedTabs.update { list -> list.filterNot { it.id == id } }
        return addTab(url = entry.url)
    }

    fun removeRecentlyClosedTab(id: Long) {
        _recentlyClosedTabs.update { list -> list.filterNot { it.id == id } }
    }

    fun clearRecentlyClosedTabs() {
        _recentlyClosedTabs.value = emptyList()
    }

    /** Creates a new named group and assigns [tabId] to it, returning the new group id. */
    fun createTabGroup(name: String, colorIndex: Int, tabId: Long): Long {
        val groupId = nextGroupId.getAndIncrement()
        _tabGroups.update { it + (groupId to TabGroup(name, colorIndex)) }
        repository.saveTabGroups(_tabGroups.value)
        updateTab(tabId) { it.copy(groupId = groupId) }
        return groupId
    }

    fun deleteTabGroup(groupId: Long) {
        _tabs.update { list -> list.map { if (it.groupId == groupId) it.copy(groupId = null) else it } }
        _tabGroups.update { it - groupId }
        repository.saveTabGroups(_tabGroups.value)
        persistTabs()
    }

    fun renameTabGroup(groupId: Long, name: String) {
        _tabGroups.update { map -> map[groupId]?.let { map + (groupId to it.copy(name = name)) } ?: map }
        repository.saveTabGroups(_tabGroups.value)
    }

    fun addTabToGroup(tabId: Long, groupId: Long) {
        updateTab(tabId) { it.copy(groupId = groupId) }
    }

    fun removeTabFromGroup(tabId: Long) {
        updateTab(tabId) { it.copy(groupId = null) }
    }

    fun clearHistorySince(cutoff: Long) {
        _history.update { list -> list.filter { it.visitedAt < cutoff } }
        repository.saveHistory(_history.value)
    }

    fun closeTabsSince(cutoff: Long) {
        _tabs.value.filter { it.lastAccessedAt >= cutoff }.map { it.id }.forEach { closeTab(it) }
        _recentlyClosedTabs.update { list -> list.filter { it.lastAccessedAt < cutoff } }
    }

    fun clearAllSitePermissions() {
        _sitePermissions.value = emptyList()
        repository.saveSitePermissions(emptyList())
    }

    fun switchToTab(id: Long) {
        if (_tabs.value.any { it.id == id }) {
            _activeTabId.value = id
            _tabs.update { list -> list.map { if (it.id == id) it.copy(lastAccessedAt = System.currentTimeMillis()) else it } }
            persistTabs()
        }
    }

    fun updateTab(id: Long, transform: (Tab) -> Tab) {
        _tabs.update { tabs -> tabs.map { if (it.id == id) transform(it) else it } }
        persistTabs()
    }

    fun addHistoryEntry(url: String, title: String) {
        if (url == HOME_URL) return
        val activeTab = _tabs.value.firstOrNull { it.id == _activeTabId.value }
        if (activeTab?.isIncognito == true) return
        val entry = HistoryEntry(id = System.currentTimeMillis(), url = url, title = title, visitedAt = System.currentTimeMillis())
        _history.update { listOf(entry) + it }
        repository.saveHistory(_history.value)
    }

    fun removeHistoryEntry(id: Long) {
        _history.update { list -> list.filterNot { it.id == id } }
        repository.saveHistory(_history.value)
    }

    fun clearHistory() {
        _history.value = emptyList()
        repository.saveHistory(emptyList())
        com.ceexplorer.browser.web.SiteIcons.clear(getApplication())
    }

    fun toggleBookmark(url: String, title: String) {
        val existing = _bookmarks.value.firstOrNull { it.url == url }
        _bookmarks.update { list ->
            if (existing != null) {
                list.filterNot { it.url == url }
            } else {
                list + Bookmark(id = System.currentTimeMillis(), url = url, title = title, createdAt = System.currentTimeMillis())
            }
        }
        repository.saveBookmarks(_bookmarks.value)
    }

    /** Saves the page into the "Reading list" folder. Returns false if it was already there. */
    fun addToReadingList(url: String, title: String): Boolean {
        if (url.isBlank() || _bookmarks.value.any { it.url == url && it.folder == com.ceexplorer.browser.data.ReadingListFolder }) return false
        val now = System.currentTimeMillis()
        _bookmarks.update { it + Bookmark(id = now, url = url, title = title, createdAt = now, folder = com.ceexplorer.browser.data.ReadingListFolder) }
        repository.saveBookmarks(_bookmarks.value)
        return true
    }

    fun removeBookmark(id: Long) {
        _bookmarks.update { list -> list.filterNot { it.id == id } }
        repository.saveBookmarks(_bookmarks.value)
    }

    fun hasSeenOnboarding(): Boolean = repository.hasSeenOnboarding()

    fun markOnboardingSeen() = repository.markOnboardingSeen()

    fun updateSettings(transform: (BrowserSettings) -> BrowserSettings) {
        val before = _settings.value
        _settings.update(transform)
        val after = _settings.value
        if (before.proxyMode != after.proxyMode || before.proxyHost != after.proxyHost || before.proxyPort != after.proxyPort) {
            com.ceexplorer.browser.web.ProxyManager.apply(getApplication(), after)
        }
        if (before.newsFeedEnabled && !after.newsFeedEnabled) {
            _newsArticles.value = emptyList()
            repository.clearNewsArticles()
        } else if (!before.newsFeedEnabled && after.newsFeedEnabled) {
            refreshNews()
        }
        repository.saveSettings(_settings.value)
    }

    fun startDownload(url: String, userAgent: String, contentDisposition: String, mimeType: String) {
        DownloadEngine.enqueue(url, userAgent, contentDisposition, mimeType)
    }

    fun pauseDownload(id: Long) = DownloadEngine.pause(id)

    /** Continues a paused or failed download from where it stopped. */
    fun resumeDownload(id: Long) = DownloadEngine.resume(id)

    fun deleteDownload(id: Long) {
        DownloadEngine.delete(id)
        if (_downloadBannerId.value == id) _downloadBannerId.value = null
    }

    fun dismissDownloadBanner() {
        _downloadBannerId.value = null
    }

    fun clearFinishedDownloads() = DownloadEngine.clearFinished()

    fun retryDownload(entry: DownloadEntry) = DownloadEngine.resume(entry.downloadManagerId)

    fun addShortcut(label: String, url: String) {
        _shortcuts.update { it + NtpShortcut(label = label, url = url) }
        repository.saveShortcuts(_shortcuts.value)
    }

    fun removeShortcut(url: String) {
        _shortcuts.update { list -> list.filterNot { it.url == url } }
        repository.saveShortcuts(_shortcuts.value)
    }

    /**
     * Loads home-screen stories when the stored batch has gone stale. Called whenever the
     * new tab page appears, so the feed keeps itself current with no action from the user.
     * [force] is the pull-to-refresh path and ignores the stored batch's age.
     */
    fun refreshNews(force: Boolean = false) {
        if (!_settings.value.newsFeedEnabled) return
        if (newsJob?.isActive == true) return
        val age = System.currentTimeMillis() - repository.loadNewsFetchedAt()
        if (!force && _newsArticles.value.isNotEmpty() && age < NewsFeed.FRESH_FOR_MS) return

        newsJob = viewModelScope.launch {
            _newsLoading.value = true
            try {
                val articles = NewsFeed.fetch(smallImages = _settings.value.dataSaverEnabled)
                if (articles.isNotEmpty()) {
                    _newsArticles.value = articles
                    repository.saveNewsArticles(articles, System.currentTimeMillis())
                }
                // On failure the stored batch stays on screen rather than blanking the home page.
            } finally {
                _newsLoading.value = false
            }
        }
    }
}
