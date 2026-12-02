package com.ceexplorer.browser

import android.app.PictureInPictureParams
import android.os.Build
import android.os.Bundle
import com.ceexplorer.browser.data.BrowserRepository
import com.ceexplorer.browser.security.LockActivity
import com.ceexplorer.browser.security.PrivacyLock
import com.ceexplorer.browser.ui.components.LockScreen
import com.ceexplorer.browser.web.BrowsingData
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.ceexplorer.browser.data.ThemeMode
import com.ceexplorer.browser.security.requestBiometricAuth
import com.ceexplorer.browser.ui.screens.AboutScreen
import com.ceexplorer.browser.ui.screens.SavedPagesScreen
import com.ceexplorer.browser.ui.screens.SafeBrowsingScreen
import com.ceexplorer.browser.ui.screens.AccessibilityScreen
import com.ceexplorer.browser.ui.screens.AddressBarScreen
import com.ceexplorer.browser.ui.screens.AppearanceScreen
import com.ceexplorer.browser.ui.screens.AutofillPasswordsScreen
import com.ceexplorer.browser.ui.screens.BookmarksScreen
import com.ceexplorer.browser.ui.screens.BrowserScreen
import com.ceexplorer.browser.ui.screens.ContactInfoScreen
import com.ceexplorer.browser.ui.screens.DataScreen
import com.ceexplorer.browser.ui.screens.DownloadsScreen
import com.ceexplorer.browser.ui.screens.GesturesScreen
import com.ceexplorer.browser.ui.screens.HelpFeedbackScreen
import com.ceexplorer.browser.ui.screens.HistoryScreen
import com.ceexplorer.browser.ui.screens.IdentityDocsScreen
import com.ceexplorer.browser.ui.screens.InactiveTabsScreen
import com.ceexplorer.browser.ui.screens.PageDisplayScreen
import com.ceexplorer.browser.ui.screens.PasswordManagerScreen
import com.ceexplorer.browser.ui.screens.PaymentMethodsScreen
import com.ceexplorer.browser.ui.screens.PrivacySecurityScreen
import com.ceexplorer.browser.ui.screens.PrivacyDashboardScreen
import com.ceexplorer.browser.ui.screens.UserScriptsScreen
import com.ceexplorer.browser.ui.screens.ProxyScreen
import com.ceexplorer.browser.ui.screens.ReaderScreen
import com.ceexplorer.browser.ui.screens.RecentTabsScreen
import com.ceexplorer.browser.ui.screens.HomepageScreen
import com.ceexplorer.browser.ui.screens.SafetyCheckScreen
import com.ceexplorer.browser.ui.screens.SearchEngineScreen
import com.ceexplorer.browser.ui.screens.TabsGroupsScreen
import com.ceexplorer.browser.ui.screens.OnboardingScreen
import com.ceexplorer.browser.ui.screens.SettingsScreen
import com.ceexplorer.browser.ui.screens.SitePermissionsScreen
import com.ceexplorer.browser.ui.screens.TabSwitcherScreen
import com.ceexplorer.browser.ui.screens.ToolbarShortcutScreen
import com.ceexplorer.browser.ui.theme._360NavBrowserTheme
import com.ceexplorer.browser.viewmodel.BrowserViewModel
import com.composables.icons.lucide.Lock
import com.composables.icons.lucide.Lucide

private object Routes {
    const val BROWSER = "browser"
    const val ONBOARDING = "onboarding"
    const val TABS = "tabs"
    const val HISTORY = "history"
    const val BOOKMARKS = "bookmarks"
    const val SETTINGS = "settings"
    const val DOWNLOADS = "downloads"
    const val READER = "reader"
    const val SITE_PERMISSIONS = "site_permissions"
    const val INACTIVE_TABS = "inactive_tabs"
    const val RECENT_TABS = "recent_tabs"
    const val SAFETY_CHECK = "settings/safety_check"
    const val TABS_GROUPS = "settings/tabs_groups"
    const val HOMEPAGE = "settings/homepage"
    const val HELP_FEEDBACK = "help_feedback"
    const val SEARCH_ENGINE = "settings/search_engine"
    const val ADDRESS_BAR = "settings/address_bar"
    const val TOOLBAR_SHORTCUT = "settings/toolbar_shortcut"
    const val PRIVACY_SECURITY = "settings/privacy_security"
    const val AUTOFILL_PASSWORDS = "settings/autofill_passwords"
    const val APPEARANCE = "settings/appearance"
    const val ACCESSIBILITY = "settings/accessibility"
    const val PAGE_DISPLAY = "settings/page_display"
    const val GESTURES = "settings/gestures"
    const val DATA = "settings/data"
    const val ABOUT = "settings/about"
    const val PASSWORD_MANAGER = "settings/passwords"
    const val PAYMENT_METHODS = "settings/payment_methods"
    const val CONTACT_INFO = "settings/contact_info"
    const val IDENTITY_DOCS = "settings/identity_docs"
    const val PRIVACY_DASHBOARD = "settings/privacy_dashboard"
    const val USER_SCRIPTS = "settings/user_scripts"
    const val PROXY = "settings/proxy"
    const val SAVED_PAGES = "saved_pages"
    const val SAFE_BROWSING = "settings/safe_browsing"
}

class MainActivity : FragmentActivity() {

    private var clearDataOnExit = false
    private var clearDataAction: (() -> Unit)? = null
    private var isVideoFullscreen = false
    private var settingsForLock: com.ceexplorer.browser.data.BrowserSettings? = null
    /** We opened a picker, scanner or similar ourselves and expect to come straight back. */
    private var expectingResult = false
    private var leftForResultAt = 0L
    private var graceMillis = 0L
    private val incomingInput = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    /** Origin of a website notification the user tapped; the tab showing it is brought to the front. */
    private val closeIncognito = kotlinx.coroutines.flow.MutableStateFlow(false)
    private val focusOrigin = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

    /** URL or text handed to us by another app: VIEW links, shared text, web searches, selected-text actions. */
    private fun extractIncomingInput(intent: android.content.Intent?): String? {
        intent ?: return null
        val text = when (intent.action) {
            android.content.Intent.ACTION_VIEW -> intent.dataString
            android.content.Intent.ACTION_SEND -> intent.getStringExtra(android.content.Intent.EXTRA_TEXT)
            android.content.Intent.ACTION_WEB_SEARCH -> intent.getStringExtra(android.app.SearchManager.QUERY)
            android.content.Intent.ACTION_PROCESS_TEXT ->
                intent.getCharSequenceExtra(android.content.Intent.EXTRA_PROCESS_TEXT)?.toString()
            // Tapping an announcement: it may carry a link to open.
            else -> com.ceexplorer.browser.push.Announcements.consumeTap(intent)
        }
        return text?.trim()?.takeIf { it.isNotEmpty() }
    }

    /** Tapping a "Download complete" notification opens that file directly. */
    private fun openDownloadFromIntent(intent: android.content.Intent?) {
        val id = intent?.getLongExtra(com.ceexplorer.browser.web.DownloadEngine.EXTRA_OPEN_DOWNLOAD, -1L) ?: -1L
        if (id < 0) return
        intent?.removeExtra(com.ceexplorer.browser.web.DownloadEngine.EXTRA_OPEN_DOWNLOAD)
        com.ceexplorer.browser.web.DownloadEngine.init(this)
        com.ceexplorer.browser.web.DownloadEngine.entries.value.firstOrNull { it.downloadManagerId == id }?.let {
            com.ceexplorer.browser.web.DownloadOpener.open(this, it)
        }
    }

    @Deprecated("Needed to see every launch that expects a result, including those from the activity result APIs")
    override fun startActivityForResult(intent: android.content.Intent, requestCode: Int, options: Bundle?) {
        expectingResult = true
        @Suppress("DEPRECATION")
        super.startActivityForResult(intent, requestCode, options)
    }

    private fun lockNow() {
        if (settingsForLock?.biometricLockApp == true) PrivacyLock.appLocked = true
        PrivacyLock.incognitoUnlocked = false
    }

    override fun onStop() {
        super.onStop()
        when {
            isChangingConfigurations -> Unit
            // Our own picker or the system's screen-lock page: allow a while to come back, then lock after all.
            expectingResult || PrivacyLock.authInProgress -> {
                leftForResultAt = android.os.SystemClock.elapsedRealtime()
                graceMillis = if (expectingResult) 120_000 else 30_000
            }
            else -> lockNow()
        }
    }

    override fun onResume() {
        super.onResume()
        // A picker left open for a long while is the same as having left the app.
        if (leftForResultAt != 0L && android.os.SystemClock.elapsedRealtime() - leftForResultAt > graceMillis) lockNow()
        leftForResultAt = 0L
        expectingResult = false
        if (PrivacyLock.appLocked) startActivity(android.content.Intent(this, LockActivity::class.java))
    }

    /** Keeps locked content out of the recent-apps picture. */
    private fun hideFromRecents(hide: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) setRecentsScreenshotEnabled(!hide)
        else if (hide) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openDownloadFromIntent(intent)
        extractIncomingInput(intent)?.let { incomingInput.value = it }
        intent.getStringExtra(com.ceexplorer.browser.web.WebNotifications.EXTRA_FOCUS_ORIGIN)?.let { focusOrigin.value = it }
        if (intent.getBooleanExtra(com.ceexplorer.browser.web.IncognitoNotification.EXTRA_CLOSE_INCOGNITO, false)) closeIncognito.value = true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            openDownloadFromIntent(intent)
            incomingInput.value = extractIncomingInput(intent)
            intent.getStringExtra(com.ceexplorer.browser.web.WebNotifications.EXTRA_FOCUS_ORIGIN)?.let { focusOrigin.value = it }
            if (intent.getBooleanExtra(com.ceexplorer.browser.web.IncognitoNotification.EXTRA_CLOSE_INCOGNITO, false)) closeIncognito.value = true
        }

        setContent {
            val viewModel: BrowserViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val videoFullscreen by viewModel.isVideoFullscreen.collectAsStateWithLifecycle()
            clearDataOnExit = settings.clearDataOnExit
            clearDataAction = { viewModel.clearForExit() }
            settingsForLock = settings
            isVideoFullscreen = videoFullscreen

            val allTabs by viewModel.tabs.collectAsStateWithLifecycle()
            val incognitoCount = allTabs.count { it.isIncognito }
            val frontTabId by viewModel.activeTabId.collectAsStateWithLifecycle()
            val hidden = settings.biometricLockApp ||
                (settings.biometricLockIncognito && allTabs.any { it.id == frontTabId && it.isIncognito })
            LaunchedEffect(hidden) { hideFromRecents(hidden) }
            val notifPermission = androidx.activity.compose.rememberLauncherForActivityResult(
                androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
            ) { granted ->
                if (granted) {
                    com.ceexplorer.browser.web.IncognitoNotification.update(this@MainActivity, incognitoCount)
                    com.ceexplorer.browser.push.Announcements.register(this@MainActivity)
                }
            }
            // Announcements need the notification permission; ask once, and not on top of the incognito prompt.
            LaunchedEffect(Unit) {
                if (incognitoCount == 0 && com.ceexplorer.browser.push.Announcements.shouldAskPermission(this@MainActivity)) {
                    notifPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            LaunchedEffect(incognitoCount) {
                if (incognitoCount > 0 && !com.ceexplorer.browser.web.WebNotifications.hasOsPermission(this@MainActivity)) {
                    notifPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    com.ceexplorer.browser.web.IncognitoNotification.update(this@MainActivity, incognitoCount)
                }
            }
            val closeIncognitoRequested by closeIncognito.collectAsStateWithLifecycle()
            LaunchedEffect(closeIncognitoRequested) {
                if (!closeIncognitoRequested) return@LaunchedEffect
                closeIncognito.value = false
                viewModel.closeAllIncognitoTabs()
            }

            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            LaunchedEffect(settings.safeBrowsingEnabled) {
                com.ceexplorer.browser.web.SafeBrowsing.setEnabled(this@MainActivity, settings.safeBrowsingEnabled)
            }

            LaunchedEffect(settings.hideStatusBar) {
                val controller = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
                if (settings.hideStatusBar) {
                    controller.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    controller.hide(androidx.core.view.WindowInsetsCompat.Type.statusBars())
                } else {
                    controller.show(androidx.core.view.WindowInsetsCompat.Type.statusBars())
                }
            }

            _360NavBrowserTheme(darkTheme = darkTheme, colorTheme = settings.colorTheme) {
                var unlocked by remember { mutableStateOf(!settings.biometricLockApp) }

                if (!unlocked) {
                    LockScreen(
                        title = "360Nav Browser is locked",
                        onUnlock = {
                            requestBiometricAuth(
                                activity = this@MainActivity,
                                title = "Unlock 360Nav Browser",
                                onSuccess = { unlocked = true; PrivacyLock.appLocked = false }
                            )
                        }
                    )
                } else {
                    val navController = rememberNavController()
                    val pending by incomingInput.collectAsStateWithLifecycle()
                    LaunchedEffect(pending) {
                        val input = pending ?: return@LaunchedEffect
                        incomingInput.value = null
                        val url = com.ceexplorer.browser.data.resolveInput(input, settings.searchEngine)
                        viewModel.addTab(url = url)
                        navController.popBackStack(Routes.BROWSER, inclusive = false)
                    }
                    val focus by focusOrigin.collectAsStateWithLifecycle()
                    LaunchedEffect(focus) {
                        val origin = focus ?: return@LaunchedEffect
                        focusOrigin.value = null
                        val existing = viewModel.tabs.value.firstOrNull { it.url.startsWith(origin) }
                        if (existing != null) viewModel.switchToTab(existing.id) else viewModel.addTab(url = origin)
                        navController.popBackStack(Routes.BROWSER, inclusive = false)
                    }
                    // The welcome tour opens on the very first launch only; Settings → App tour replays it.
                    val startDestination = remember { if (viewModel.hasSeenOnboarding()) Routes.BROWSER else Routes.ONBOARDING }
                    NavHost(navController = navController, startDestination = startDestination) {
                        composable(Routes.ONBOARDING) {
                            OnboardingScreen(
                                themeMode = settings.themeMode,
                                addressBarPosition = settings.addressBarPosition,
                                onThemeModeChange = { mode -> viewModel.updateSettings { it.copy(themeMode = mode) } },
                                onAddressBarPositionChange = { pos -> viewModel.updateSettings { it.copy(addressBarPosition = pos) } },
                                onFinish = {
                                    viewModel.markOnboardingSeen()
                                    if (navController.previousBackStackEntry != null) {
                                        navController.popBackStack()
                                    } else {
                                        navController.navigate(Routes.BROWSER) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
                                    }
                                }
                            )
                        }
                        composable(Routes.BROWSER) {
                            BrowserScreen(
                                viewModel = viewModel,
                                onShowTabs = { navController.navigate(Routes.TABS) },
                                onShowHistory = { navController.navigate(Routes.HISTORY) },
                                onShowBookmarks = { navController.navigate(Routes.BOOKMARKS) },
                                onShowSettings = { navController.navigate(Routes.SETTINGS) },
                                onShowDownloads = { navController.navigate(Routes.DOWNLOADS) },
                                onShowReader = { navController.navigate(Routes.READER) },
                                onShowRecentTabs = { navController.navigate(Routes.RECENT_TABS) },
                                onShowHelpFeedback = { navController.navigate(Routes.HELP_FEEDBACK) },
                                onShowPrivacyDashboard = { navController.navigate(Routes.PRIVACY_DASHBOARD) },
                                onShowSavedPages = { navController.navigate(Routes.SAVED_PAGES) }
                            )
                        }
                        composable(Routes.SAFE_BROWSING) {
                            SafeBrowsingScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.SAVED_PAGES) {
                            val ctx = androidx.compose.ui.platform.LocalContext.current
                            SavedPagesScreen(
                                onBack = { navController.popBackStack() },
                                onOpen = { page ->
                                    viewModel.addTab(url = page.fileUrl(ctx))
                                    navController.popBackStack(Routes.BROWSER, inclusive = false)
                                }
                            )
                        }
                        composable(Routes.TABS) {
                            TabSwitcherScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onShowInactiveTabs = { navController.navigate(Routes.INACTIVE_TABS) }
                            )
                        }
                        composable(Routes.INACTIVE_TABS) {
                            InactiveTabsScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onTabSelected = { navController.popBackStack(Routes.BROWSER, inclusive = false) }
                            )
                        }
                        composable(Routes.HISTORY) {
                            HistoryScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.BOOKMARKS) {
                            BookmarksScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.SETTINGS) {
                            SettingsScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onShowSearchEngine = { navController.navigate(Routes.SEARCH_ENGINE) },
                                onShowAddressBar = { navController.navigate(Routes.ADDRESS_BAR) },
                                onShowPrivacySecurity = { navController.navigate(Routes.PRIVACY_SECURITY) },
                                onShowSafetyCheck = { navController.navigate(Routes.SAFETY_CHECK) },
                                onShowAutofillPasswords = { navController.navigate(Routes.AUTOFILL_PASSWORDS) },
                                onShowTabsAndGroups = { navController.navigate(Routes.TABS_GROUPS) },
                                onShowHomepage = { navController.navigate(Routes.HOMEPAGE) },
                                onShowAppearance = { navController.navigate(Routes.APPEARANCE) },
                                onShowAccessibility = { navController.navigate(Routes.ACCESSIBILITY) },
                                onShowPageDisplay = { navController.navigate(Routes.PAGE_DISPLAY) },
                                onShowGestures = { navController.navigate(Routes.GESTURES) },
                                onShowSiteSettings = { navController.navigate(Routes.SITE_PERMISSIONS) },
                                onShowDownloads = { navController.navigate(Routes.DOWNLOADS) },
                                onShowData = { navController.navigate(Routes.DATA) },
                                onShowAbout = { navController.navigate(Routes.ABOUT) },
                                onShowHelp = { navController.navigate(Routes.HELP_FEEDBACK) },
                                onShowTour = { navController.navigate(Routes.ONBOARDING) },
                                onShowSafeBrowsing = { navController.navigate(Routes.SAFE_BROWSING) },
                                onShowSavedPages = { navController.navigate(Routes.SAVED_PAGES) }
                            )
                        }
                        composable(Routes.SAFETY_CHECK) {
                            SafetyCheckScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.TABS_GROUPS) {
                            TabsGroupsScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onShowRecentTabs = { navController.navigate(Routes.RECENT_TABS) }
                            )
                        }
                        composable(Routes.HOMEPAGE) {
                            HomepageScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.SEARCH_ENGINE) {
                            SearchEngineScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.ADDRESS_BAR) {
                            AddressBarScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onShowToolbarShortcut = { navController.navigate(Routes.TOOLBAR_SHORTCUT) }
                            )
                        }
                        composable(Routes.TOOLBAR_SHORTCUT) {
                            ToolbarShortcutScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.PRIVACY_SECURITY) {
                            PrivacySecurityScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onShowSitePermissions = { navController.navigate(Routes.SITE_PERMISSIONS) },
                                onShowPrivacyDashboard = { navController.navigate(Routes.PRIVACY_DASHBOARD) },
                                onShowUserScripts = { navController.navigate(Routes.USER_SCRIPTS) },
                                onShowProxy = { navController.navigate(Routes.PROXY) }
                            )
                        }
                        composable(Routes.AUTOFILL_PASSWORDS) {
                            AutofillPasswordsScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onShowPasswords = { navController.navigate(Routes.PASSWORD_MANAGER) },
                                onShowPaymentMethods = { navController.navigate(Routes.PAYMENT_METHODS) },
                                onShowAddresses = { navController.navigate(Routes.CONTACT_INFO) },
                                onShowIdentityDocs = { navController.navigate(Routes.IDENTITY_DOCS) }
                            )
                        }
                        composable(Routes.PASSWORD_MANAGER) {
                            PasswordManagerScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.PAYMENT_METHODS) {
                            PaymentMethodsScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.CONTACT_INFO) {
                            ContactInfoScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.IDENTITY_DOCS) {
                            IdentityDocsScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.PRIVACY_DASHBOARD) {
                            PrivacyDashboardScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.PROXY) {
                            ProxyScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.USER_SCRIPTS) {
                            UserScriptsScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.APPEARANCE) {
                            AppearanceScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.ACCESSIBILITY) {
                            AccessibilityScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.PAGE_DISPLAY) {
                            PageDisplayScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.GESTURES) {
                            GesturesScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.DATA) {
                            DataScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.ABOUT) {
                            AboutScreen(onBack = { navController.popBackStack() })
                        }
                        composable(Routes.DOWNLOADS) {
                            DownloadsScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.SITE_PERMISSIONS) {
                            SitePermissionsScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.RECENT_TABS) {
                            RecentTabsScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onTabReopened = { navController.popBackStack(Routes.BROWSER, inclusive = false) }
                            )
                        }
                        composable(Routes.HELP_FEEDBACK) {
                            HelpFeedbackScreen(onBack = { navController.popBackStack() })
                        }
                        composable(Routes.READER) {
                            val reader by viewModel.readerContent.collectAsStateWithLifecycle()
                            ReaderScreen(
                                title = reader?.title.orEmpty(),
                                content = reader?.content.orEmpty(),
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (isVideoFullscreen && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                enterPictureInPictureMode(PictureInPictureParams.Builder().build())
            }
        }
    }

    override fun onDestroy() {
        // Only when the app is really closing, not when the screen is rebuilt (a theme change, for example).
        if (clearDataOnExit && isFinishing && !isChangingConfigurations) {
            clearDataAction?.invoke()
            BrowsingData.clearForExit(this, BrowserRepository(this))
        }
        super.onDestroy()
    }
}
