package com.ceexplorer.browser.ui.screens

import androidx.compose.foundation.layout.statusBarsPadding
import com.ceexplorer.browser.security.PrivacyLock
import com.ceexplorer.browser.ui.components.LockScreen
import com.ceexplorer.browser.ui.components.FillChoice
import com.ceexplorer.browser.ui.components.AutofillBar
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ceexplorer.browser.data.AddressBarPosition
import com.ceexplorer.browser.data.BottomSwipeAction
import com.ceexplorer.browser.data.HOME_URL
import com.ceexplorer.browser.data.SitePermission
import com.ceexplorer.browser.data.SitePermissionResource
import com.ceexplorer.browser.data.ToolbarShortcutAction
import com.ceexplorer.browser.data.displayHost
import com.ceexplorer.browser.data.resolveInput
import com.ceexplorer.browser.security.requestBiometricAuth
import com.ceexplorer.browser.ui.components.BrowserBottomBar
import com.ceexplorer.browser.ui.components.BrowserMenuButton
import com.ceexplorer.browser.ui.components.HomeTabsButton
import com.ceexplorer.browser.ui.components.DownloadNotificationBanner
import com.ceexplorer.browser.ui.components.DeleteBrowsingDataDialog
import com.ceexplorer.browser.ui.components.ErrorContent
import com.ceexplorer.browser.ui.components.NewTabGroupDialog
import com.ceexplorer.browser.ui.components.SiteInfoPanel
import com.ceexplorer.browser.ui.components.SiteCustomizeDialog
import com.ceexplorer.browser.ui.components.MediaSniffDialog
import com.composables.icons.lucide.Download
import kotlinx.coroutines.launch
import com.ceexplorer.browser.ui.components.FindInPageBar
import com.ceexplorer.browser.ui.components.IncognitoHome
import com.ceexplorer.browser.ui.components.NewTabHome
import com.ceexplorer.browser.viewmodel.BrowserViewModel
import com.ceexplorer.browser.web.WebViewContainer
import com.ceexplorer.browser.web.WebViewController
import com.composables.icons.lucide.Bell
import com.composables.icons.lucide.Bookmark
import com.composables.icons.lucide.ExternalLink
import com.composables.icons.lucide.BookOpen
import com.composables.icons.lucide.ChevronLeft
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.ChevronUp
import com.composables.icons.lucide.Languages
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.MapPin
import com.composables.icons.lucide.Mic
import com.composables.icons.lucide.Minus
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.Share2
import com.composables.icons.lucide.Sparkles
import com.composables.icons.lucide.Video
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.delay
import com.ceexplorer.browser.web.WebTranslate
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
    viewModel: BrowserViewModel,
    onShowTabs: () -> Unit,
    onShowHistory: () -> Unit,
    onShowBookmarks: () -> Unit,
    onShowSettings: () -> Unit,
    onShowDownloads: () -> Unit,
    onShowReader: () -> Unit,
    onShowRecentTabs: () -> Unit,
    onShowHelpFeedback: () -> Unit,
    onShowPrivacyDashboard: () -> Unit = {},
    onShowSavedPages: () -> Unit = {}
) {
    val context = LocalContext.current
    val tabs by viewModel.tabs.collectAsStateWithLifecycle()
    val activeTabId by viewModel.activeTabId.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val shortcuts by viewModel.shortcuts.collectAsStateWithLifecycle()
    val newsArticles by viewModel.newsArticles.collectAsStateWithLifecycle()
    val newsLoading by viewModel.newsLoading.collectAsStateWithLifecycle()
    val sitePermissions by viewModel.sitePermissions.collectAsStateWithLifecycle()
    val siteSettings by viewModel.siteSettings.collectAsStateWithLifecycle()
    val userScripts by viewModel.userScripts.collectAsStateWithLifecycle()
    val pendingNavigation by viewModel.pendingNavigation.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val downloadBannerId by viewModel.downloadBannerId.collectAsStateWithLifecycle()
    val downloadBannerEntry = remember(downloadBannerId, downloads) {
        downloadBannerId?.let { id -> downloads.firstOrNull { it.downloadManagerId == id } }
    }

    val activeTab = remember(tabs, activeTabId) { tabs.first { it.id == activeTabId } }
    val isBookmarked = remember(bookmarks, activeTab.url) { val u = WebTranslate.originalUrl(activeTab.url) ?: activeTab.url; bookmarks.any { it.url == u } }

    var controller by remember { mutableStateOf<WebViewController?>(null) }
    var loadedTabId by remember { mutableStateOf<Long?>(null) }
    // Which web view [loadedTabId] is in: moving between normal and incognito tabs swaps the view.
    var loadedIn by remember { mutableStateOf<WebViewController?>(null) }

    var omniboxFocusTrigger by remember { mutableStateOf(0) }
    // True while the toolbar's address field is being edited. The page must not be resized by that keyboard.
    var omniboxEditing by remember { mutableStateOf(false) }

    var findActive by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var findActiveIndex by remember { mutableStateOf(0) }
    var findTotal by remember { mutableStateOf(0) }
    val findFocusRequester = remember { FocusRequester() }

    // Hides the bottom bar while the page scrolls down so its content isn't
    // obscured, and brings it back as soon as the user scrolls up a little.
    var bottomBarVisible by remember { mutableStateOf(true) }
    var scrollAccumulator by remember { mutableFloatStateOf(0f) }
    val hideThresholdPx = with(LocalDensity.current) { 24.dp.toPx() }
    val showThresholdPx = with(LocalDensity.current) { 56.dp.toPx() }
    var scrollUpAccumulator by remember { mutableFloatStateOf(0f) }
    var lastBarToggle by remember { mutableStateOf(0L) }

    // Re-point the single shared WebView at whichever tab becomes active,
    // saving the outgoing tab's navigation state first.
    LaunchedEffect(controller, activeTabId, tabs) {
        val c = controller ?: return@LaunchedEffect
        // The matching web view isn't there yet.
        if (c.incognito != activeTab.isIncognito) return@LaunchedEffect
        if (loadedTabId == activeTabId && loadedIn === c) return@LaunchedEffect
        val previousId = loadedTabId
        // A view being swapped out saves its own tab as it goes.
        if (previousId != null && loadedIn === c) {
            val previousTab = tabs.firstOrNull { it.id == previousId }
            if (previousTab != null && !previousTab.isHome) {
                val state = c.saveState()
                val preview = c.capturePreview()
                val previewPath = preview?.let { viewModel.savePreview(previousId, it) }
                viewModel.updateTab(previousId) {
                    it.copy(webViewState = state, previewPath = previewPath ?: it.previewPath)
                }
            }
        }
        c.navigateToTab(activeTabId, activeTab)
        loadedTabId = activeTabId
        loadedIn = c
    }

    /**
     * The web view is going away: the screen was left, or we are crossing between normal and incognito tabs. Keeps the
     * tab's navigation state so coming back doesn't reload from scratch.
     */
    fun releaseWebView(c: WebViewController, view: android.webkit.WebView) {
        val tab = viewModel.tabs.value.firstOrNull { it.id == c.activeTabId }
        if (tab != null && tab.isIncognito == c.incognito && !tab.isHome) {
            val state = c.saveState()
            viewModel.updateTab(tab.id) { it.copy(webViewState = state) }
        }
        val crossing = viewModel.tabs.value.firstOrNull { it.id == viewModel.activeTabId.value }?.isIncognito != c.incognito
        // Destroyed when swapped out (so it stops playing), and always for incognito (so nothing of it lingers).
        if (crossing || c.incognito) {
            com.ceexplorer.browser.web.MediaHub.clear()
            view.post { view.stopLoading(); view.destroy() }
        }
    }

    LaunchedEffect(controller) {
        controller?.setFindListener { active, total ->
            findActiveIndex = active
            findTotal = total
        }
    }

    LaunchedEffect(pendingNavigation) {
        val url = pendingNavigation ?: return@LaunchedEffect
        controller?.loadUrl(url)
        viewModel.updateTab(activeTab.id) { it.copy(url = url) }
        viewModel.consumePendingNavigation()
    }

    LaunchedEffect(findActive) {
        if (findActive) findFocusRequester.requestFocus()
    }

    // Keeps the download banner up while a transfer is in progress, but
    // auto-dismisses it a few seconds after it finishes or fails so it
    // doesn't linger once the user has seen the outcome.
    LaunchedEffect(downloadBannerEntry?.downloadManagerId, downloadBannerEntry?.status) {
        val entry = downloadBannerEntry ?: return@LaunchedEffect
        if (entry.status != com.ceexplorer.browser.data.DownloadStatus.RUNNING &&
            entry.status != com.ceexplorer.browser.data.DownloadStatus.PAUSED) {
            delay(3500)
            viewModel.dismissDownloadBanner()
        }
    }

    val qrLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val contents = result.contents
        if (!contents.isNullOrBlank()) {
            navigateImpl(controller, viewModel, activeTab.id, resolveInput(contents, settings.searchEngine))
        }
    }

    var zoomDialogVisible by remember { mutableStateOf(false) }
    var addTabToGroupDialogVisible by remember { mutableStateOf(false) }
    var deleteBrowsingDataDialogVisible by remember { mutableStateOf(false) }
    var siteControlsDialogVisible by remember { mutableStateOf(false) }
    var siteInfoVisible by remember { mutableStateOf(false) }
    var customizeVisible by remember { mutableStateOf(false) }
    var mediaDialogVisible by remember { mutableStateOf(false) }
    var popupOpen by remember { mutableStateOf(false) }
    var userScriptOffer by remember { mutableStateOf<Pair<String, String>?>(null) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    fun clearCurrentSiteData() {
        val url = activeTab.url
        val cm = com.ceexplorer.browser.web.IncognitoSession.cookies(activeTab.isIncognito)
        cm.getCookie(url)?.split(";")?.forEach { cm.setCookie(url, "${it.substringBefore("=").trim()}=; Max-Age=0") }
        cm.flush()
        runCatching {
            val uri = Uri.parse(url)
            com.ceexplorer.browser.web.IncognitoSession.storage(activeTab.isIncognito).deleteOrigin("${uri.scheme}://${uri.host}")
        }
        controller?.reload()
    }

    val tts = remember {
        TextToSpeech(context.applicationContext) { }
    }
    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    fun listenToPage() {
        if (tts.isSpeaking) {
            tts.stop()
            return
        }
        controller?.extractReaderContent { title, content ->
            val spoken = content.ifBlank { title }.ifBlank { activeTab.displayTitle }
            tts.language = Locale.getDefault()
            tts.speak(spoken, TextToSpeech.QUEUE_FLUSH, null, "read_aloud")
        }
    }

    fun installShortcut() {
        if (activeTab.isHome || !ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
            Toast.makeText(context, "Shortcuts aren't supported on this device", Toast.LENGTH_SHORT).show()
            return
        }
        val icon = activeTab.favicon?.let { IconCompat.createWithBitmap(it) }
            ?: IconCompat.createWithResource(context, context.applicationInfo.icon)
        val shortcut = ShortcutInfoCompat.Builder(context, "url_${activeTab.url.hashCode()}")
            .setShortLabel(activeTab.displayTitle.ifBlank { displayHost(activeTab.url) }.take(30))
            .setIcon(icon)
            .setIntent(
                Intent(Intent.ACTION_VIEW, Uri.parse(activeTab.url)).setPackage(context.packageName)
            )
            .build()
        ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
    }

    val toolbarVoiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val spoken = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            navigateImpl(controller, viewModel, activeTab.id, resolveInput(spoken, settings.searchEngine))
        }
    }

    BackHandler(enabled = popupOpen || findActive || activeTab.canGoBack || tabs.size > 1) {
        when {
            popupOpen -> controller?.closePopup?.invoke()
            findActive -> {
                findActive = false
                findQuery = ""
                controller?.clearMatches()
            }
            activeTab.canGoBack -> controller?.goBack()
            tabs.size > 1 -> viewModel.closeTab(activeTab.id)
        }
    }

    fun navigate(input: String) {
        val resolved = resolveInput(input, settings.searchEngine)
        controller?.loadUrl(resolved)
        viewModel.updateTab(activeTab.id) { it.copy(url = resolved) }
    }

    // Searches typed into the address bar open in a new tab, unless the
    // current tab is an empty New Tab Page (then it is reused, like Chrome).
    fun navigateFromOmnibox(input: String) {
        if (activeTab.isHome) {
            navigate(input)
        } else {
            viewModel.addTab(url = resolveInput(input, settings.searchEngine), isIncognito = activeTab.isIncognito)
        }
    }

    fun shareCurrentUrl() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, activeTab.url)
        }
        context.startActivity(Intent.createChooser(intent, "Share link"))
    }

    var translateDialog by remember { mutableStateOf(false) }
    var translateBannerDismissed by remember(activeTab.id, activeTab.url) { mutableStateOf(false) }
    // Which language this page is translated into, if it is.
    val translatedTo = WebTranslate.targetOf(activeTab.url)
    LaunchedEffect(activeTab.id) { translateDialog = false }

    fun translateCurrentPage() {
        if (activeTab.isHome) return
        if (com.ceexplorer.browser.web.TranslateGuard.isDisabled(context)) {
            Toast.makeText(context, "Translation is paused and will return in an app update", Toast.LENGTH_LONG).show()
            return
        }
        val original = WebTranslate.originalUrl(activeTab.url) ?: activeTab.url
        if (!WebTranslate.canTranslate(original)) {
            Toast.makeText(context, "This page can't be translated", Toast.LENGTH_SHORT).show()
            return
        }
        translateDialog = true
    }

    fun runTranslate(lang: com.ceexplorer.browser.web.TranslateLanguage) {
        translateDialog = false
        viewModel.updateSettings { it.copy(translateTarget = lang.code) }
        val original = WebTranslate.originalUrl(activeTab.url) ?: activeTab.url
        WebTranslate.translatedUrl(original, lang.code)?.let { navigate(it) }
    }

    fun saveForOffline() {
        val wv = controller?.webView
        if (activeTab.isHome || wv == null) return
        if (activeTab.isIncognito) {
            Toast.makeText(context, "Saving pages isn't available in incognito tabs", Toast.LENGTH_SHORT).show()
            return
        }
        Toast.makeText(context, "Saving page…", Toast.LENGTH_SHORT).show()
        com.ceexplorer.browser.web.OfflinePages.save(context, wv, activeTab.displayTitle, activeTab.url) { page ->
            Toast.makeText(context, if (page != null) "Saved for offline" else "Couldn't save this page", Toast.LENGTH_SHORT).show()
        }
    }

    fun openReaderMode() {
        controller?.extractReaderContent { title, content ->
            viewModel.openReader(title, content)
            onShowReader()
        }
    }

    fun launchToolbarVoiceSearch() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to search")
        }
        try {
            toolbarVoiceLauncher.launch(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, "Voice search isn't available on this device", Toast.LENGTH_SHORT).show()
        }
    }

    val toolbarShortcutIcon = if (settings.toolbarShortcutEnabled) {
        when (settings.toolbarShortcutAction) {
            ToolbarShortcutAction.BASED_ON_USAGE -> Lucide.Sparkles
            ToolbarShortcutAction.NEW_TAB -> Lucide.Plus
            ToolbarShortcutAction.SHARE -> Lucide.Share2
            ToolbarShortcutAction.VOICE_SEARCH -> Lucide.Mic
            ToolbarShortcutAction.TRANSLATE -> Lucide.Languages
            ToolbarShortcutAction.ADD_BOOKMARK -> Lucide.Bookmark
            ToolbarShortcutAction.READER_MODE -> Lucide.BookOpen
        }
    } else null

    val onToolbarShortcutClick: (() -> Unit)? = if (settings.toolbarShortcutEnabled) {
        {
            when (settings.toolbarShortcutAction) {
                ToolbarShortcutAction.BASED_ON_USAGE, ToolbarShortcutAction.NEW_TAB -> viewModel.addTab()
                ToolbarShortcutAction.SHARE -> shareCurrentUrl()
                ToolbarShortcutAction.VOICE_SEARCH -> launchToolbarVoiceSearch()
                ToolbarShortcutAction.TRANSLATE -> translateCurrentPage()
                ToolbarShortcutAction.ADD_BOOKMARK -> viewModel.toggleBookmark(WebTranslate.originalUrl(activeTab.url) ?: activeTab.url, activeTab.displayTitle)
                ToolbarShortcutAction.READER_MODE -> openReaderMode()
            }
        }
    } else null

    // The outgoing tab only gets a fresh preview when switching to a different
    // tab (see the LaunchedEffect above) — the currently active tab never
    // triggers that path, so it would show stale/no preview in the switcher
    // unless snapshotted here right before navigating to it.
    fun showTabs() {
        if (!activeTab.isHome) {
            controller?.capturePreview()?.let { bitmap ->
                val path = viewModel.savePreview(activeTab.id, bitmap)
                viewModel.updateTab(activeTab.id) { it.copy(previewPath = path) }
            }
        }
        onShowTabs()
    }

    fun startNewIncognitoTab() {
        viewModel.addTab(isIncognito = true)
    }

    // What the page says has the cursor, for offering saved details. Forgotten on any change of tab or page.
    var fillTarget by remember(activeTab.id, activeTab.url) { mutableStateOf<Pair<String, String>?>(null) }
    val savedPasswords by viewModel.passwords.collectAsStateWithLifecycle()
    val savedCards by viewModel.paymentCards.collectAsStateWithLifecycle()
    val savedAddresses by viewModel.addresses.collectAsStateWithLifecycle()
    val savedDocuments by viewModel.identityDocuments.collectAsStateWithLifecycle()

    fun fill(url: String, kind: String, what: String, values: () -> org.json.JSONObject) {
        val activity = context as? FragmentActivity ?: return
        val origin = com.ceexplorer.browser.web.Autofill.origin(url) ?: return
        requestBiometricAuth(
            activity = activity,
            title = "Fill saved $what",
            onSuccess = {
                controller?.webView?.evaluateJavascript(com.ceexplorer.browser.web.Autofill.fillScript(origin, kind, values()), null)
                fillTarget = null
            }
        )
    }

    val fillUrl = if (fillTarget != null) controller?.webView?.url.orEmpty() else ""
    val fillChoices: List<FillChoice> = fillTarget?.let { (kind, field) ->
        val autofill = com.ceexplorer.browser.web.Autofill
        if (!settings.autofillEnabled || !autofill.isSafePage(fillUrl) && kind != "password") return@let emptyList()
        fun passwords() = autofill.passwordsFor(fillUrl, savedPasswords).map { entry ->
            FillChoice(entry.username.ifBlank { "Saved password" }) { fill(fillUrl, "password", "password") { autofill.passwordValues(entry) } }
        }
        when (kind) {
            "password" -> passwords()
            "card" -> savedCards.map { card ->
                FillChoice("${card.nickname.ifBlank { "Card" }} •••• ${card.lastFour}") { fill(fillUrl, "card", "card") { autofill.cardValues(card) } }
            }
            "identity" -> savedDocuments.map { doc ->
                FillChoice(doc.type.label) { fill(fillUrl, "identity", "ID document") { autofill.identityValues(doc) } }
            }
            // A lone email box is often the first step of a sign-in.
            "address" -> (if (field == "email") passwords() else emptyList()) + savedAddresses.map { address ->
                FillChoice(address.label.ifBlank { address.fullName }) { fill(fillUrl, "address", "address") { autofill.addressValues(address) } }
            }
            else -> emptyList()
        }
    }.orEmpty()

    Scaffold(
        contentWindowInsets = WindowInsets.statusBars.only(WindowInsetsSides.Top)
    ) { innerPadding ->
        // Snaps instead of animating: an animated inset resizes the WebView every frame, which makes
        // video surfaces flash black.
        // Both home screens (normal and incognito) have their own in-place search, so it shows no toolbar at all (just floating tabs/menu buttons).
        val homeWithoutToolbar = activeTab.isHome
        val contentTopPad = if (settings.addressBarPosition == AddressBarPosition.TOP && bottomBarVisible && !homeWithoutToolbar) 64.dp else 0.dp
        val appIsDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
        var pullRefreshing by remember { mutableStateOf(false) }
        LaunchedEffect(activeTab.isLoading) { if (!activeTab.isLoading) pullRefreshing = false }
        val pullState = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
        PullToRefreshBox(
            isRefreshing = pullRefreshing,
            onRefresh = { pullRefreshing = true; controller?.reload() },
            state = pullState,
            indicator = {
                androidx.compose.material3.pulltorefresh.PullToRefreshDefaults.Indicator(
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = contentTopPad),
                    isRefreshing = pullRefreshing,
                    state = pullState
                )
            },
            modifier = Modifier.fillMaxSize().padding(innerPadding)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
              Box(modifier = Modifier.fillMaxSize()) {
                androidx.compose.runtime.key(activeTab.isIncognito) {
                WebViewContainer(
                    javaScriptEnabled = settings.javaScriptEnabled,
                    adBlockEnabled = settings.adBlockEnabled,
                    popupBlockerEnabled = settings.popupBlockerEnabled,
                    redirectBlockerEnabled = settings.redirectBlockerEnabled,
                    darkenPagesEnabled = settings.darkenPagesEnabled || appIsDark,
                    forceZoomEnabled = settings.forceZoomEnabled,
                    defaultZoomPercent = settings.defaultZoomPercent,
                    dataSaverEnabled = settings.dataSaverEnabled,
                    autofillEnabled = settings.autofillEnabled,
                    activeTabIsIncognito = activeTab.isIncognito,
                    sitePermissions = sitePermissions,
                    onTabEvent = viewModel::updateTab,
                    onVisited = viewModel::addHistoryEntry,
                    onOpenLinkInNewTab = { url -> viewModel.addTab(url = url, switchToIt = false, isIncognito = activeTab.isIncognito) },
                    onControllerReady = { controller = it },
                    onDownloadQueued = { /* DownloadEngine already tracks it and raises the banner */ },
                    onSitePermissionDecision = viewModel::setSitePermission,
                    getZoomLevel = viewModel::getZoomLevel,
                    onZoomChanged = viewModel::setZoomLevel,
                    onVideoFullscreenChanged = viewModel::setVideoFullscreen,
                    httpsOnlyEnabled = settings.httpsOnlyEnabled,
                    renderingMode = settings.renderingMode,
                    textReflowEnabled = settings.textReflowEnabled,
                    doNotTrackEnabled = settings.doNotTrackEnabled,
                    customUserAgent = settings.customUserAgent,
                    siteSettings = siteSettings,
                    userScripts = userScripts,
                    userScriptsEnabled = settings.userScriptsEnabled,
                    backgroundPlaybackEnabled = settings.backgroundPlaybackEnabled,
                    webNotificationsEnabled = settings.webNotificationsEnabled,
                    onTranslateBroken = {
                        // The service changed and its toolbar can't be hidden any more: back to the real page, and off until an update.
                        com.ceexplorer.browser.web.TranslateGuard.disable(context)
                        WebTranslate.originalUrl(activeTab.url)?.let { navigate(it) }
                        Toast.makeText(context, "Translation is paused and will return in an app update", Toast.LENGTH_LONG).show()
                    },
                    onUserScriptLink = { url ->
                        scope.launch {
                            runCatching { fetchUserScriptSource(url) }
                                .onSuccess { userScriptOffer = it to url }
                                .onFailure { Toast.makeText(context, "Couldn't download the script: ${it.message}", Toast.LENGTH_LONG).show() }
                        }
                    },
                    onPopupOpenChanged = { popupOpen = it },
                    popupBottomInset = if (settings.addressBarPosition == AddressBarPosition.BOTTOM && bottomBarVisible) 84.dp else 0.dp,
                    onScrollChanged = { dy ->
                        // Hiding the bar resizes the page, which itself fires scroll events. Without a
                        // cool-down and hysteresis that feeds back into show/hide/show and the page
                        // (and any playing video) visibly shakes.
                        val now = android.os.SystemClock.uptimeMillis()
                        if (now - lastBarToggle >= 800) {
                            if (dy > 0) {
                                scrollUpAccumulator = 0f
                                scrollAccumulator += dy
                                if (scrollAccumulator > hideThresholdPx && bottomBarVisible) {
                                    bottomBarVisible = false; lastBarToggle = now; scrollAccumulator = 0f
                                }
                            } else if (dy < 0) {
                                scrollAccumulator = 0f
                                scrollUpAccumulator += -dy
                                if (scrollUpAccumulator > showThresholdPx && !bottomBarVisible) {
                                    bottomBarVisible = true; lastBarToggle = now; scrollUpAccumulator = 0f
                                }
                            }
                        }
                    },
                    onFillFocus = { kind, field -> fillTarget = if (kind.isEmpty()) null else kind to field },
                    onRelease = ::releaseWebView,
                    modifier = Modifier.fillMaxSize().padding(top = contentTopPad).then(if (omniboxEditing) Modifier else Modifier.imePadding())
                )
                }
                if (activeTab.isHome && activeTab.isIncognito) {
                    IncognitoHome(onSearch = ::navigate, bookmarks = bookmarks, modifier = Modifier.fillMaxSize().padding(top = contentTopPad))
                } else if (activeTab.isHome) {
                    NewTabHome(
                        shortcuts = shortcuts,
                        onShortcutClick = ::navigate,
                        onAddShortcut = viewModel::addShortcut,
                        onRemoveShortcut = viewModel::removeShortcut,
                        onSearch = ::navigate,
                        history = history,
                        bookmarks = bookmarks,
                        newsEnabled = settings.newsFeedEnabled,
                        newsArticles = newsArticles,
                        newsLoading = newsLoading,
                        onNewsRefresh = { force -> viewModel.refreshNews(force) },
                        onArticleClick = ::navigate,
                        modifier = Modifier.fillMaxSize().padding(top = contentTopPad)
                    )
                }
                if (activeTab.hasError) {
                    ErrorContent(
                        url = activeTab.url,
                        onRetry = { controller?.reload() },
                        insecureFallbackUrl = activeTab.insecureFallbackUrl,
                        onContinueInsecure = {
                            activeTab.insecureFallbackUrl?.let { fallback ->
                                controller?.allowHttpFor(displayHost(fallback))
                                controller?.loadUrl(fallback)
                            }
                        },
                        onOpenSavedCopy = com.ceexplorer.browser.web.OfflinePages.findByUrl(activeTab.url)?.let { copy ->
                            { controller?.loadUrl(copy.fileUrl(context)) }
                        },
                        modifier = Modifier.fillMaxSize().padding(top = contentTopPad)
                    )
                }

                if (!activeTab.isHome && fillChoices.isNotEmpty()) {
                    AutofillBar(
                        site = displayHost(fillUrl),
                        choices = fillChoices,
                        onDismiss = { fillTarget = null },
                        modifier = Modifier.align(Alignment.BottomCenter).imePadding()
                            .padding(bottom = if (settings.addressBarPosition == AddressBarPosition.BOTTOM && bottomBarVisible) 84.dp else 0.dp)
                    )
                }

                if (!activeTab.isHome) {
                    EdgeSwipeZone(
                        alignment = Alignment.CenterStart,
                        icon = Lucide.ChevronLeft,
                        enabled = activeTab.canGoBack,
                        onTriggered = { controller?.goBack() },
                        modifier = Modifier.align(Alignment.CenterStart)
                    )
                    EdgeSwipeZone(
                        alignment = Alignment.CenterEnd,
                        icon = Lucide.ChevronRight,
                        enabled = activeTab.canGoForward,
                        onTriggered = { controller?.goForward() },
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )
                    if (settings.bottomSwipeAction != BottomSwipeAction.NONE) {
                        BottomSwipeZone(
                            onTriggered = {
                                when (settings.bottomSwipeAction) {
                                    BottomSwipeAction.NEW_TAB -> viewModel.addTab()
                                    BottomSwipeAction.SHOW_TABS -> showTabs()
                                    BottomSwipeAction.RELOAD -> controller?.reload()
                                    BottomSwipeAction.NONE -> Unit
                                }
                            }
                        )
                    }
                }

              }

                val toolbarAtTop = settings.addressBarPosition == AddressBarPosition.TOP
                val topOverlayPadding = if (toolbarAtTop && !homeWithoutToolbar) 64.dp else 0.dp

                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(top = topOverlayPadding)
                ) {
                    if (findActive) {
                        FindInPageBar(
                            query = findQuery,
                            activeIndex = findActiveIndex,
                            totalMatches = findTotal,
                            onQueryChange = {
                                findQuery = it
                                controller?.findAll(it)
                            },
                            onNext = { controller?.findNext(true) },
                            onPrevious = { controller?.findNext(false) },
                            onClose = {
                                findActive = false
                                findQuery = ""
                                controller?.clearMatches()
                            },
                            focusRequester = findFocusRequester
                        )
                    }
                }

                downloadBannerEntry?.let { entry ->
                    DownloadNotificationBanner(
                        entry = entry,
                        onDetails = { viewModel.dismissDownloadBanner(); onShowDownloads() },
                        onOpen = { viewModel.dismissDownloadBanner(); com.ceexplorer.browser.web.DownloadOpener.open(context, entry) },
                        onDismiss = { viewModel.dismissDownloadBanner() },
                        onRetry = { viewModel.retryDownload(entry) },
                        onPauseResume = { if (entry.status == com.ceexplorer.browser.data.DownloadStatus.RUNNING) viewModel.pauseDownload(entry.downloadManagerId) else viewModel.resumeDownload(entry.downloadManagerId) },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = if (toolbarAtTop) 68.dp else 64.dp, start = 12.dp, end = 12.dp)
                    )
                }

                if (translatedTo != null && !translateBannerDismissed) {
                    com.ceexplorer.browser.ui.components.TranslateBanner(
                        language = WebTranslate.nameOf(translatedTo),
                        onShowOriginal = { WebTranslate.originalUrl(activeTab.url)?.let { navigate(it) } },
                        onChangeLanguage = { translateDialog = true },
                        onDismiss = { translateBannerDismissed = true },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = (if (toolbarAtTop) 68.dp else 64.dp) + (if (downloadBannerEntry != null) 76.dp else 0.dp), start = 12.dp, end = 12.dp)
                    )
                }
                if (translateDialog) {
                    com.ceexplorer.browser.ui.components.TranslateLanguageDialog(
                        lastUsed = settings.translateTarget,
                        onPick = { lang -> runTranslate(lang) },
                        onDismiss = { translateDialog = false }
                    )
                }

                val goHome: () -> Unit = {
                            val homepage = settings.homepageUrl.trim()
                            if (homepage.isBlank()) {
                                controller?.loadUrl("about:blank")
                                viewModel.updateTab(activeTab.id) { it.copy(url = HOME_URL, title = "", hasError = false) }
                            } else {
                                navigate(homepage)
                            }
                        }
                @Composable
                fun MenuButton(modifier: Modifier, inBar: Boolean) {
                    BrowserMenuButton(
                        canGoForward = activeTab.canGoForward,
                        isDesktopSite = activeTab.isDesktopMode,
                        isIncognito = activeTab.isIncognito,
                        onForward = { controller?.goForward() },
                        onNewTab = { viewModel.addTab() },
                        onShowHistory = onShowHistory,
                        onShowBookmarks = onShowBookmarks,
                        isBookmarked = isBookmarked,
                        onToggleBookmark = { if (!activeTab.isHome) viewModel.toggleBookmark(WebTranslate.originalUrl(activeTab.url) ?: activeTab.url, activeTab.displayTitle) },
                        canGoBack = activeTab.canGoBack,
                        onBack = { controller?.goBack() },
                        isHome = activeTab.isHome,
                        isLoading = activeTab.isLoading,
                        onReloadOrStop = { if (activeTab.isLoading) controller?.stopLoading() else controller?.reload() },
                        onAddToReadingList = {
                            val added = viewModel.addToReadingList(activeTab.url, activeTab.displayTitle)
                            Toast.makeText(context, if (added) "Added to reading list" else "Already in reading list", Toast.LENGTH_SHORT).show()
                        },
                        onShowDownloads = onShowDownloads,
                        onSaveOffline = ::saveForOffline,
                        onShowSavedPages = onShowSavedPages,
                        onNewIncognitoTab = ::startNewIncognitoTab,
                        onFindInPage = { findActive = true },
                        onReaderMode = ::openReaderMode,
                        onScanQr = {
                            qrLauncher.launch(ScanOptions().setBeepEnabled(false).setOrientationLocked(false))
                        },
                        onTranslate = ::translateCurrentPage,
                        onToggleDesktopSite = {
                            val enabled = !activeTab.isDesktopMode
                            val host = displayHost(activeTab.url)
                            // Remembered per site, so the choice sticks next time and doesn't leak onto other sites.
                            if (host.isNotBlank() && !activeTab.isHome) viewModel.updateSiteSettings(host) { it.copy(desktopSite = enabled) }
                            controller?.setDesktopMode(enabled)
                            viewModel.updateTab(activeTab.id) { it.copy(isDesktopMode = enabled) }
                        },
                        onShare = ::shareCurrentUrl,
                        onShowSettings = onShowSettings,
                        onAddTabToGroup = { addTabToGroupDialogVisible = true },
                        onDeleteBrowsingData = { deleteBrowsingDataDialogVisible = true },
                        onSiteControls = { siteInfoVisible = true },
                        onShowRecentTabs = onShowRecentTabs,
                        onListenToPage = ::listenToPage,
                        onInstallShortcut = ::installShortcut,
                        onShowHelpFeedback = onShowHelpFeedback,
                        onCast = {
                            try {
                                context.startActivity(Intent(android.provider.Settings.ACTION_CAST_SETTINGS))
                            } catch (e: ActivityNotFoundException) {
                                Toast.makeText(context, "Casting isn't available on this device", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onZoom = if (settings.showZoomInMenu) {
                            { zoomDialogVisible = true }
                        } else null,
                        plain = inBar,
                        modifier = modifier
                    )
                }

                if (omniboxEditing) {
                    // Dims the untouched page behind the address suggestions; tapping it ends editing (clears the field's focus).
                    val scrimFocus = androidx.compose.ui.platform.LocalFocusManager.current
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.28f))
                            .clickable(
                                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                indication = null
                            ) { scrimFocus.clearFocus() }
                    )
                }

                if (homeWithoutToolbar) {
                    MenuButton(Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 12.dp), inBar = false)
                }
                if (homeWithoutToolbar) {
                    HomeTabsButton(
                        count = tabs.count { it.isIncognito == activeTab.isIncognito },
                        onClick = ::showTabs,
                        modifier = Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 64.dp)
                    )
                }

                AnimatedVisibility(
                    visible = bottomBarVisible && !homeWithoutToolbar,
                    modifier = Modifier.align(if (toolbarAtTop) Alignment.TopCenter else Alignment.BottomCenter),
                    enter = if (toolbarAtTop) {
                        slideInVertically(initialOffsetY = { -it }) + fadeIn()
                    } else {
                        slideInVertically(initialOffsetY = { it }) + fadeIn()
                    },
                    exit = if (toolbarAtTop) {
                        slideOutVertically(targetOffsetY = { -it }) + fadeOut()
                    } else {
                        slideOutVertically(targetOffsetY = { it }) + fadeOut()
                    }
                ) {
                    BrowserBottomBar(
                        tab = activeTab,
                        history = history,
                        bookmarks = bookmarks,
                        tabCount = tabs.count { it.isIncognito == activeTab.isIncognito },
                        isLoading = activeTab.isLoading,
                        isIncognito = activeTab.isIncognito,
                        onSubmit = ::navigateFromOmnibox,
                        onShowTabs = ::showTabs,
                        onNewTab = { viewModel.addTab(isIncognito = activeTab.isIncognito) },
                        onHome = goHome,
                        menuSlot = { MenuButton(Modifier, inBar = true) },
                        addressBarPosition = settings.addressBarPosition,
                        toolbarShortcutIcon = toolbarShortcutIcon,
                        onToolbarShortcutClick = onToolbarShortcutClick,
                        onSiteInfo = { if (!activeTab.isHome) siteInfoVisible = true },
                        omniboxFocusTrigger = omniboxFocusTrigger,
                        onEditingChange = { omniboxEditing = it }
                    )
                }

                if (zoomDialogVisible) {
                    ZoomAdjustDialog(
                        host = displayHost(activeTab.url),
                        currentPercent = viewModel.getZoomLevel(runCatching { android.net.Uri.parse(activeTab.url).host }.getOrNull() ?: "") ?: settings.defaultZoomPercent,
                        onChange = { percent ->
                            val host = runCatching { android.net.Uri.parse(activeTab.url).host }.getOrNull()
                            if (host != null) {
                                if (!activeTab.isIncognito) viewModel.setZoomLevel(host, percent)
                                controller?.setZoomPercent(percent)
                            }
                        },
                        onDismiss = { zoomDialogVisible = false }
                    )
                }

                if (addTabToGroupDialogVisible) {
                    NewTabGroupDialog(
                        defaultTitle = "1 tab",
                        onDone = { name, colorIndex ->
                            viewModel.createTabGroup(name, colorIndex, activeTab.id)
                            addTabToGroupDialogVisible = false
                        },
                        onDismiss = { addTabToGroupDialogVisible = false }
                    )
                }

                if (deleteBrowsingDataDialogVisible) {
                    DeleteBrowsingDataDialog(
                        viewModel = viewModel,
                        history = history,
                        tabs = tabs,
                        onDismiss = { deleteBrowsingDataDialogVisible = false }
                    )
                }

                if (siteInfoVisible) {
                    val infoHost = runCatching { Uri.parse(activeTab.url).host }.getOrNull()
                    SiteInfoPanel(
                        tab = activeTab,
                        history = history,
                        permissions = sitePermissions.filter { p ->
                            runCatching { Uri.parse(p.origin).host }.getOrNull() == infoHost
                        },
                        onClearSiteData = ::clearCurrentSiteData,
                        onShowPermissions = { siteInfoVisible = false; siteControlsDialogVisible = true },
                        onShowHistory = { siteInfoVisible = false; onShowHistory() },
                        onAboutPage = {
                            siteInfoVisible = false
                            viewModel.addTab(url = settings.searchEngine.buildSearchUrl("about ${displayHost(activeTab.url)}"))
                        },
                        onDismiss = { siteInfoVisible = false },
                        blockingEnabled = siteSettings[infoHost?.removePrefix("www.").orEmpty()]?.blockingEnabled != false,
                        onToggleBlocking = {
                            val h = infoHost?.removePrefix("www.").orEmpty()
                            val now = siteSettings[h]?.blockingEnabled != false
                            viewModel.updateSiteSettings(h) { it.copy(blockingEnabled = !now) }
                            scope.launch { delay(300); controller?.reload() }
                            siteInfoVisible = false
                        },
                        onCustomize = { siteInfoVisible = false; customizeVisible = true },
                        onShowPrivacyDashboard = { siteInfoVisible = false; onShowPrivacyDashboard() }
                    )
                }

                if (customizeVisible) {
                    val host = displayHost(activeTab.url)
                    SiteCustomizeDialog(
                        host = host,
                        initial = siteSettings[host] ?: com.ceexplorer.browser.data.SiteSettings(host),
                        onSave = { saved ->
                            val desktopChanged = saved.desktopSite != (siteSettings[host]?.desktopSite == true)
                            viewModel.updateSiteSettings(host) { saved }
                            // Give Compose a moment to register the new page scripts before the page reloads.
                            scope.launch {
                                delay(300)
                                if (desktopChanged) controller?.setDesktopMode(saved.desktopSite) else controller?.reload()
                            }
                        },
                        onDismiss = { customizeVisible = false }
                    )
                }

                if (activeTab.sniffedMedia.isNotEmpty() && !activeTab.isHome) {
                    androidx.compose.material3.ExtendedFloatingActionButton(
                        onClick = { mediaDialogVisible = true },
                        icon = { Icon(Lucide.Download, contentDescription = null) },
                        text = { Text(if (activeTab.sniffedMedia.size == 1) "Save media" else "${activeTab.sniffedMedia.size} media files") },
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .align(if (toolbarAtTop) Alignment.BottomStart else Alignment.BottomStart)
                            .padding(start = 16.dp, bottom = if (!toolbarAtTop && bottomBarVisible) 120.dp else 20.dp)
                    )
                }

                if (mediaDialogVisible) {
                    if (activeTab.sniffedMedia.isEmpty()) mediaDialogVisible = false
                    MediaSniffDialog(
                        items = activeTab.sniffedMedia,
                        onDownload = { item ->
                            viewModel.startDownload(item.url, "", "", if (item.isVideo) "video/*" else "audio/*")
                            Toast.makeText(context, "Downloading ${item.label}", Toast.LENGTH_SHORT).show()
                            mediaDialogVisible = false
                        },
                        onOpenExternal = { item ->
                            val intent = Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(item.url), if (item.isVideo) "video/*" else "audio/*")
                            try { context.startActivity(Intent.createChooser(intent, "Play with")) }
                            catch (e: ActivityNotFoundException) { Toast.makeText(context, "No app can play this", Toast.LENGTH_SHORT).show() }
                        },
                        onCopy = { item ->
                            val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            cm.setPrimaryClip(android.content.ClipData.newPlainText("Media link", item.url))
                            Toast.makeText(context, "Link copied", Toast.LENGTH_SHORT).show()
                        },
                        onDismiss = { mediaDialogVisible = false }
                    )
                }

                userScriptOffer?.let { (code, url) ->
                    UserScriptInstallDialog(
                        code = code, sourceUrl = url,
                        onInstall = {
                            viewModel.installUserScript(code, url)
                            Toast.makeText(context, "Userscript installed", Toast.LENGTH_SHORT).show()
                            userScriptOffer = null
                        },
                        onDismiss = { userScriptOffer = null }
                    )
                }

                if (siteControlsDialogVisible) {
                    val currentHost = runCatching { Uri.parse(activeTab.url).host }.getOrNull()
                    SiteControlsDialog(
                        host = displayHost(activeTab.url),
                        permissions = sitePermissions.filter { permission ->
                            runCatching { Uri.parse(permission.origin).host }.getOrNull() == currentHost
                        },
                        onReset = { permission ->
                            viewModel.removeSitePermission(permission.origin, permission.resource)
                        },
                        onDismiss = { siteControlsDialogVisible = false }
                    )
                }
            }
        }
    }

    // Covers everything while incognito is in front and still locked, however it got there.
    if (settings.biometricLockIncognito && activeTab.isIncognito && !PrivacyLock.incognitoUnlocked) {
        val activity = context as? FragmentActivity
        fun leave() {
            val normal = tabs.filterNot { it.isIncognito }.maxByOrNull { it.lastAccessedAt }
            if (normal != null) viewModel.switchToTab(normal.id) else viewModel.addTab()
        }
        BackHandler { leave() }
        LockScreen(
            title = "Incognito tabs are locked",
            onUnlock = {
                if (activity != null) requestBiometricAuth(activity, "Unlock incognito", onSuccess = { PrivacyLock.incognitoUnlocked = true })
            },
            modifier = Modifier.statusBarsPadding(),
            otherLabel = "Show normal tabs",
            onOther = ::leave
        )
    }
}

@Composable
private fun ZoomAdjustDialog(
    host: String,
    currentPercent: Int,
    onChange: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var percent by remember(currentPercent) { mutableStateOf(currentPercent) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (host.isBlank()) "Zoom" else "Zoom · $host") },
        text = {
            Column {
                Text(
                    "Make text larger or smaller on this site",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "$percent%",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                androidx.compose.material3.Slider(
                    value = percent.toFloat(),
                    onValueChange = {
                        percent = it.toInt()
                        onChange(percent)
                    },
                    valueRange = 50f..300f,
                    steps = 24
                )
                Text(
                    "The quick brown fox jumps over the lazy dog.",
                    fontSize = (14 * percent / 100f).coerceIn(8f, 42f).sp
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        },
        dismissButton = {
            TextButton(onClick = { percent = 100; onChange(100) }) { Text("Reset") }
        }
    )
}

@Composable
private fun SiteControlsDialog(
    host: String,
    permissions: List<SitePermission>,
    onReset: (SitePermission) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Site controls · $host") },
        text = {
            if (permissions.isEmpty()) {
                Text(
                    "No permission decisions for this site yet. Camera, microphone and location requests will ask each time, and pop-ups and redirects stay blocked.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column {
                    permissions.forEach { permission ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    when (permission.resource) {
                                        SitePermissionResource.CAMERA -> Lucide.Video
                                        SitePermissionResource.MICROPHONE -> Lucide.Mic
                                        SitePermissionResource.LOCATION -> Lucide.MapPin
                                        SitePermissionResource.NOTIFICATIONS -> Lucide.Bell
                                        SitePermissionResource.POPUPS -> Lucide.ExternalLink
                                    },
                                    contentDescription = null,
                                    tint = if (permission.granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "${permission.resource.label}: ${if (permission.granted) "Allowed" else "Blocked"}",
                                    modifier = Modifier.padding(start = 10.dp)
                                )
                            }
                            TextButton(onClick = { onReset(permission) }) { Text("Reset") }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

private fun navigateImpl(controller: WebViewController?, viewModel: BrowserViewModel, tabId: Long, resolved: String) {
    controller?.loadUrl(resolved)
    viewModel.updateTab(tabId) { it.copy(url = resolved) }
}

/**
 * A thin edge strip that turns a horizontal drag starting at the screen edge
 * into back/forward navigation, mirroring Chrome/Safari edge-swipe. An arrow
 * bubble follows the finger and fills in as the drag nears the trigger point.
 * The strip also opts out of Android's system back gesture so this one wins.
 */
@Composable
private fun EdgeSwipeZone(
    alignment: Alignment,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    onTriggered: () -> Unit,
    modifier: Modifier = Modifier
) {
    var dragProgress by remember { mutableFloatStateOf(0f) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val triggerDistancePx = with(density) { 80.dp.toPx() }
    val fromStart = alignment == Alignment.CenterStart
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    var armed by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(28.dp)
            .then(
                if (enabled) {
                    Modifier
                        .systemGestureExclusion { coords ->
                            // Android caps exclusion at ~200dp tall per edge, so reserve the middle of the screen.
                            val h = with(density) { 200.dp.toPx() }
                            val top = (coords.size.height - h) / 2f
                            androidx.compose.ui.geometry.Rect(0f, top.coerceAtLeast(0f), coords.size.width.toFloat(), (top + h).coerceAtMost(coords.size.height.toFloat()))
                        }
                        .pointerInput(enabled) {
                            detectHorizontalDragGestures(
                                onDragStart = { dragProgress = 0f; armed = false },
                                onDragEnd = {
                                    if (armed) onTriggered()
                                    dragProgress = 0f; armed = false
                                },
                                onDragCancel = { dragProgress = 0f; armed = false },
                                onHorizontalDrag = { _, dragAmount ->
                                    // Only the inward direction counts: right for back, left for forward.
                                    dragProgress = (dragProgress + if (fromStart) dragAmount else -dragAmount).coerceAtLeast(0f)
                                    val nowArmed = dragProgress >= triggerDistancePx
                                    if (nowArmed && !armed) haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                    armed = nowArmed
                                }
                            )
                        }
                } else {
                    Modifier
                }
            ),
        contentAlignment = alignment
    ) {
        val fraction = (dragProgress / triggerDistancePx).coerceIn(0f, 1f)
        if (dragProgress > 12f) {
            val travel = dragProgress.coerceAtMost(triggerDistancePx * 1.15f)
            Surface(
                shape = androidx.compose.foundation.shape.CircleShape,
                color = if (armed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                contentColor = if (armed) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .requiredSize(40.dp)
                    // Slides in from the edge with the finger, and swells slightly as it approaches the trigger point.
                    .offset { androidx.compose.ui.unit.IntOffset((if (fromStart) travel - 20.dp.toPx() else -(travel - 20.dp.toPx())).toInt(), 0) }
                    .graphicsLayer { val sc = 0.7f + 0.3f * fraction; scaleX = sc; scaleY = sc; alpha = (0.3f + 0.7f * fraction) }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

/** A thin strip at the bottom edge that turns a vertical swipe-up into a configurable action. */
@Composable
private fun BottomSwipeZone(onTriggered: () -> Unit) {
    var dragProgress by remember { mutableFloatStateOf(0f) }
    val triggerDistancePx = with(androidx.compose.ui.platform.LocalDensity.current) { 72.dp.toPx() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(24.dp)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { dragProgress = 0f },
                    onDragEnd = {
                        if (dragProgress <= -triggerDistancePx) onTriggered()
                        dragProgress = 0f
                    },
                    onDragCancel = { dragProgress = 0f },
                    onVerticalDrag = { _, dragAmount -> dragProgress += dragAmount }
                )
            },
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visible = dragProgress < -24f,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Surface(
                shape = androidx.compose.foundation.shape.CircleShape,
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 4.dp,
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Lucide.ChevronUp, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
