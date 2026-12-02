package com.ceexplorer.browser.web

import com.ceexplorer.browser.data.filter.registrableDomain
import android.webkit.SslErrorHandler
import android.webkit.HttpAuthHandler
import android.webkit.ClientCertRequest
import android.net.http.SslError
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.ceexplorer.browser.data.displayHost
import com.ceexplorer.browser.data.isAdBlockedUrl
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.ceexplorer.browser.data.DownloadEntry
import com.ceexplorer.browser.data.SitePermission
import com.ceexplorer.browser.data.SitePermissionResource
import com.ceexplorer.browser.data.Tab
import com.ceexplorer.browser.data.isAdBlockedHost
import com.ceexplorer.browser.data.SiteSettings
import com.ceexplorer.browser.data.RenderingMode
import com.ceexplorer.browser.data.DarkOverride
import com.ceexplorer.browser.data.SniffedMedia
import com.ceexplorer.browser.data.UserScript
import com.ceexplorer.browser.data.filter.ContentBlocker
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.webkit.ScriptHandler
import androidx.webkit.WebViewCompat
import com.composables.icons.lucide.Lock
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.X
import android.webkit.CookieManager
import java.io.ByteArrayInputStream

private const val FORCE_ZOOM_JS = """
javascript:(function(){
  var meta = document.querySelector('meta[name=viewport]');
  var content = 'width=device-width, initial-scale=1, maximum-scale=10, user-scalable=yes';
  if (meta) { meta.setAttribute('content', content); }
  else {
    meta = document.createElement('meta');
    meta.name = 'viewport';
    meta.content = content;
    document.head.appendChild(meta);
  }
})()
"""

private sealed interface LongPressTarget {
    val isImage: Boolean
    data class Link(val url: String) : LongPressTarget { override val isImage get() = false }
    data class ImageLink(val linkUrl: String, val imageUrl: String) : LongPressTarget { override val isImage get() = true }
    data class Image(val imageUrl: String) : LongPressTarget { override val isImage get() = true }
}

/** A permission decision awaiting either our own site-level dialog or an OS runtime-permission round trip. */
private sealed interface PendingPermission {
    val origin: String
    val resources: List<SitePermissionResource>

    /** One or more requests from the same page, asked about together: a call wants the camera and the microphone at once. */
    data class Web(
        val requests: List<PermissionRequest>,
        override val origin: String,
        override val resources: List<SitePermissionResource>
    ) : PendingPermission

    /** A page asking to show notifications through the Notification API shim; [reply] gets "granted" or "denied". */
    data class Notify(
        override val origin: String,
        val reply: (String) -> Unit
    ) : PendingPermission {
        override val resources get() = listOf(SitePermissionResource.NOTIFICATIONS)
    }

    data class Geo(
        override val origin: String,
        val callback: GeolocationPermissions.Callback
    ) : PendingPermission {
        override val resources get() = listOf(SitePermissionResource.LOCATION)
    }
}

private fun PendingPermission.resolve(granted: Boolean) {
    when (this) {
        is PendingPermission.Web -> requests.forEach { if (granted) it.grant(it.resources) else it.deny() }
        is PendingPermission.Geo -> callback.invoke(origin, granted, false)
        is PendingPermission.Notify -> reply(if (granted) "granted" else "denied")
    }
}

/** A pop-up or redirect we stopped, waiting for the user to open it or allow the site. */
private class AppliedWebSettings {
    var scriptKey: Int? = null
    var rendering: RenderingMode? = null
    var customUa: String? = null
    var globalDark: Boolean? = null
    var js: Boolean? = null
    var dataSaver: Boolean? = null
    var autofill: Boolean? = null
    var dark: Boolean? = null
}

private data class BlockedNotice(val isPopup: Boolean, val host: String, val url: String)

private fun hostOf(url: String?): String = runCatching { Uri.parse(url).host }.getOrNull()?.removePrefix("www.").orEmpty()

/** Rough "same site" check: the same registered domain. */
private fun sameSite(a: String, b: String?): Boolean {
    val other = b?.removePrefix("www.").orEmpty()
    if (a.isEmpty() || other.isEmpty()) return false
    // Sibling addresses (login.example.com and app.example.com) are the same organisation too.
    return a == other || registrableDomain(a) == registrableDomain(other)
}

private fun SitePermissionResource.toOsPermission(): String? = when (this) {
    SitePermissionResource.CAMERA -> android.Manifest.permission.CAMERA
    SitePermissionResource.MICROPHONE -> android.Manifest.permission.RECORD_AUDIO
    SitePermissionResource.LOCATION -> android.Manifest.permission.ACCESS_FINE_LOCATION
    SitePermissionResource.NOTIFICATIONS ->
        if (Build.VERSION.SDK_INT >= 33) android.Manifest.permission.POST_NOTIFICATIONS else null
    SitePermissionResource.POPUPS -> null
}

/** The window opened by window.open(): a real WebView so window.opener, postMessage and window.close() keep working. */
private class PopupState {
    var view: WebView? = null
    var url by mutableStateOf("")
    var title by mutableStateOf("")
}

/** Sign-in and payment pop-ups are expected to open another site; this is what they look like. */
private val AUTH_HOSTS = listOf(
    "accounts.google.com", "appleid.apple.com", "login.microsoftonline.com", "login.live.com", "facebook.com",
    "github.com", "twitter.com", "x.com", "api.twitter.com", "linkedin.com", "discord.com", "paypal.com",
    "checkout.stripe.com", "auth0.com", "okta.com", "login.yahoo.com", "id.twitch.tv", "slack.com", "amazon.com",
    "firebaseapp.com", "id.apple.com", "oauth.vk.com", "api.instagram.com", "telegram.org", "paystack.com", "flutterwave.com"
)
private val AUTH_PATH_HINTS = listOf("/oauth", "/authorize", "/signin", "/sign-in", "/login", "/auth/", "/sso", "/__/auth/", "/dialog/", "/checkout", "/pay")

private fun looksLikeAuthPopup(url: String): Boolean {
    val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
    val host = uri.host.orEmpty().lowercase()
    if (AUTH_HOSTS.any { host == it || host.endsWith(".$it") }) return true
    val path = (uri.path.orEmpty() + "?" + uri.query.orEmpty()).lowercase()
    return AUTH_PATH_HINTS.any { path.contains(it) } && (uri.query.orEmpty().contains("redirect") || uri.query.orEmpty().contains("client_id") || path.contains("/oauth"))
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebViewContainer(
    javaScriptEnabled: Boolean,
    adBlockEnabled: Boolean,
    popupBlockerEnabled: Boolean = true,
    redirectBlockerEnabled: Boolean = true,
    darkenPagesEnabled: Boolean,
    forceZoomEnabled: Boolean,
    defaultZoomPercent: Int,
    dataSaverEnabled: Boolean,
    autofillEnabled: Boolean,
    activeTabIsIncognito: Boolean,
    sitePermissions: List<SitePermission>,
    onTabEvent: (tabId: Long, (Tab) -> Tab) -> Unit,
    onVisited: (url: String, title: String) -> Unit,
    onOpenLinkInNewTab: (url: String) -> Unit,
    onControllerReady: (WebViewController) -> Unit,
    onDownloadQueued: (DownloadEntry) -> Unit,
    onSitePermissionDecision: (origin: String, resource: SitePermissionResource, granted: Boolean) -> Unit,
    getZoomLevel: (host: String) -> Int?,
    onZoomChanged: (host: String, scalePercent: Int) -> Unit,
    onVideoFullscreenChanged: (Boolean) -> Unit,
    onScrollChanged: (dy: Int) -> Unit = {},
    httpsOnlyEnabled: Boolean = false,
    siteSettings: Map<String, SiteSettings> = emptyMap(),
    userScripts: List<UserScript> = emptyList(),
    userScriptsEnabled: Boolean = true,
    backgroundPlaybackEnabled: Boolean = true,
    webNotificationsEnabled: Boolean = true,
    onUserScriptLink: (url: String) -> Unit = {},
    onTranslateBroken: () -> Unit = {},
    onPopupOpenChanged: (Boolean) -> Unit = {},
    popupBottomInset: Dp = 0.dp,
    renderingMode: RenderingMode = RenderingMode.NORMAL,
    textReflowEnabled: Boolean = false,
    doNotTrackEnabled: Boolean = false,
    customUserAgent: String = "",
    onFillFocus: (kind: String, field: String) -> Unit = { _, _ -> },
    onRelease: (WebViewController, WebView) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    // One container serves either normal or incognito tabs for its whole life; the caller rebuilds it to switch.
    val incognito = remember { activeTabIsIncognito }
    val signIn = remember { SignInPrompts() }
    val currentOnFillFocus by rememberUpdatedState(onFillFocus)
    val currentOnRelease by rememberUpdatedState(onRelease)
    val currentOnTabEvent by rememberUpdatedState(onTabEvent)
    val currentOnVisited by rememberUpdatedState(onVisited)
    val currentOnScrollChanged by rememberUpdatedState(onScrollChanged)
    val currentOnOpenLinkInNewTab by rememberUpdatedState(onOpenLinkInNewTab)
    val currentOnDownloadQueued by rememberUpdatedState(onDownloadQueued)
    val currentAdBlockEnabled by rememberUpdatedState(adBlockEnabled)
    val currentPopupBlocker by rememberUpdatedState(popupBlockerEnabled)
    val currentRedirectBlocker by rememberUpdatedState(redirectBlockerEnabled)
    val currentForceZoomEnabled by rememberUpdatedState(forceZoomEnabled)
    val currentDefaultZoomPercent by rememberUpdatedState(defaultZoomPercent)
    val currentDataSaverEnabled by rememberUpdatedState(dataSaverEnabled)
    val currentAutofillEnabled by rememberUpdatedState(autofillEnabled)
    val currentSitePermissions by rememberUpdatedState(sitePermissions)
    val currentOnSitePermissionDecision by rememberUpdatedState(onSitePermissionDecision)
    val currentGetZoomLevel by rememberUpdatedState(getZoomLevel)
    val currentOnZoomChanged by rememberUpdatedState(onZoomChanged)
    val currentOnVideoFullscreenChanged by rememberUpdatedState(onVideoFullscreenChanged)
    val currentHttpsOnly by rememberUpdatedState(httpsOnlyEnabled)
    val currentSiteSettings by rememberUpdatedState(siteSettings)
    val currentUserScripts by rememberUpdatedState(userScripts)
    val currentUserScriptsEnabled by rememberUpdatedState(userScriptsEnabled)
    val currentBackgroundPlayback by rememberUpdatedState(backgroundPlaybackEnabled)
    val currentWebNotifications by rememberUpdatedState(webNotificationsEnabled)
    val currentOnUserScriptLink by rememberUpdatedState(onUserScriptLink)
    val currentOnTranslateBroken by rememberUpdatedState(onTranslateBroken)
    val currentOnPopupOpenChanged by rememberUpdatedState(onPopupOpenChanged)
    val currentDarkenPages by rememberUpdatedState(darkenPagesEnabled)
    val currentReflow by rememberUpdatedState(textReflowEnabled)
    val currentDnt by rememberUpdatedState(doNotTrackEnabled)
    val currentCustomUa by rememberUpdatedState(customUserAgent)
    // Re-registers the page scripts whenever the filter lists finish (re)loading.
    val engineVersion by ContentBlocker.version.collectAsStateWithLifecycle()

    var pendingFilePathCallback by remember {
        mutableStateOf<android.webkit.ValueCallback<Array<Uri>>?>(null)
    }
    val fileChooserLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val results = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
        pendingFilePathCallback?.onReceiveValue(results)
        pendingFilePathCallback = null
    }

    val applied = remember { AppliedWebSettings() }
    var blockedNotice by remember { mutableStateOf<BlockedNotice?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    // Used to tell "the user tapped something" from "a script navigated on its own".
    val lastTouchAt = remember { longArrayOf(0L) }
    val pageStartedAt = remember { longArrayOf(0L) }
    val lastPopupAt = remember { longArrayOf(0L) }

    /** Per-site override: true = always allowed, false = always blocked, null = follow the setting. */
    fun sitePopupDecision(host: String): Boolean? = currentSitePermissions.firstOrNull {
        it.resource == SitePermissionResource.POPUPS && hostOf(it.origin) == host
    }?.granted

    var longPressTarget by remember { mutableStateOf<LongPressTarget?>(null) }

    val mainHandler = remember { android.os.Handler(android.os.Looper.getMainLooper()) }
    val translateGuardStamp = remember { LongArray(1) }

    /** Two checks, a few seconds apart, must both find the service's toolbar before translation is switched off. */
    fun watchTranslatedPage(view: WebView, url: String) {
        val stamp = System.nanoTime()
        translateGuardStamp[0] = stamp
        var strikes = 0
        listOf(3_000L, 8_000L).forEach { delay ->
            mainHandler.postDelayed({
                if (translateGuardStamp[0] != stamp || view.url != url) return@postDelayed
                view.evaluateJavascript(WebTranslate.DETECT_JS) { result ->
                    if (translateGuardStamp[0] == stamp && result?.contains("broken") == true) {
                        strikes++
                        if (strikes >= 2) currentOnTranslateBroken()
                    }
                }
            }, delay)
        }
    }
    val controllerHolder = remember { arrayOfNulls<WebViewController>(1) }
    val installerHolder = remember { arrayOfNulls<ScriptInstaller>(1) }
    val hostScriptHolder = remember { arrayOfNulls<ScriptHandler>(1) }
    val askedNotificationPermission = remember { booleanArrayOf(false) }
    var popup by remember { mutableStateOf<PopupState?>(null) }

    // Blocked-request and sniffed-media tallies for the current page, pushed to the tab in small batches.
    val blockedCount = remember { java.util.concurrent.atomic.AtomicInteger(0) }
    val sniffed = remember { java.util.concurrent.CopyOnWriteArrayList<SniffedMedia>() }
    val countersPending = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
    fun scheduleCounterPush() {
        if (!countersPending.compareAndSet(false, true)) return
        mainHandler.postDelayed({
            countersPending.set(false)
            val id = controllerHolder[0]?.activeTabId ?: return@postDelayed
            currentOnTabEvent(id) { it.copy(blockedCount = blockedCount.get(), sniffedMedia = sniffed.toList()) }
        }, 400)
    }

    fun siteOf(host: String): SiteSettings? = currentSiteSettings[host.removePrefix("www.")]

    fun notifState(origin: String): String {
        if (!currentWebNotifications || incognito) return "denied"
        val p = currentSitePermissions.firstOrNull {
            it.resource == SitePermissionResource.NOTIFICATIONS && WebNotifications.normaliseOrigin(it.origin) == origin
        }
        return when (p?.granted) { true -> "granted"; false -> "denied"; null -> "default" }
    }

    fun effectiveDark(host: String): Boolean = when (siteOf(host)?.dark) {
        DarkOverride.ON -> true
        DarkOverride.OFF -> false
        else -> currentDarkenPages
    }

    fun newBlocker() = PageBlocker(
        blockingEnabled = { currentAdBlockEnabled },
        siteBlockingOff = { h -> siteOf(h)?.blockingEnabled == false },
        onBlocked = { blockedCount.incrementAndGet(); scheduleCounterPush() },
        onMedia = { url, video ->
            if (sniffed.size < 12 && sniffed.none { it.url == url }) {
                sniffed.add(SniffedMedia(url, video, url.substringBefore('?').substringAfterLast('/').ifBlank { if (video) "Video" else "Audio" }))
                scheduleCounterPush()
            }
        },
        countInStatistics = !incognito
    )

    // https:// upgrades we performed (https url -> the http url the user asked for) and sites the user chose to open insecurely.
    val upgraded = remember { HashMap<String, String>() }
    val httpAllowed = remember { HashSet<String>() }

    fun upgradeUrl(url: String): String {
        if (!currentHttpsOnly || !url.startsWith("http://")) return url
        val host = hostOf(url)
        if (isLocalOrPrivateHost(host) || httpAllowed.any { host == it || host.endsWith(".$it") }) return url
        val secure = "https://" + url.removePrefix("http://")
        upgraded[secure] = url
        return secure
    }

    /** Document-start script for the page we are about to open: site-specific hiding rules and the saved notification state. */
    fun installHostScript(view: WebView, url: String) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return
        val host = uri.host ?: return
        val origin = "${uri.scheme}://${uri.authority}"
        val engine = ContentBlocker.engine
        val hide = currentAdBlockEnabled && siteOf(host)?.blockingEnabled != false && engine.cosmeticEnabled(host)
        val js = (notifState(origin).takeIf { it != "default" }?.let { "window.__navSetPerm&&window.__navSetPerm('$it');" } ?: "") +
            PageScripts.hostCosmetic(if (hide) engine.selectorsFor(host) else emptyList(), if (hide) engine.genericExemptions(host) else emptyList())
        runCatching { hostScriptHolder[0]?.remove() }
        hostScriptHolder[0] = null
        if (js.isBlank()) return
        hostScriptHolder[0] = runCatching { WebViewCompat.addDocumentStartJavaScript(view, js, setOf(origin)) }.getOrNull()
    }

    /** Runs just before a top-level load: HTTPS upgrade, then the user agent this site should get. Returns the URL to load. */
    fun prepareLoad(view: WebView, controller: WebViewController, url: String): String {
        val loadUrl = SafeBrowsing.safeSearchUrl(upgradeUrl(url))
        // A direct load of a userscript offers to install it (the source still shows behind the prompt).
        if (loadUrl.startsWith("http") && runCatching { Uri.parse(loadUrl).path }.getOrNull()?.endsWith(".user.js") == true) {
            mainHandler.post { currentOnUserScriptLink(loadUrl) }
        }
        if (loadUrl.startsWith("http")) {
            val want = siteOf(hostOf(loadUrl))?.desktopSite == true
            val ua = if (want) DESKTOP_USER_AGENT else currentCustomUa.trim().ifBlank { null }
            if (want != controller.desktopActive || ua != controller.uaApplied) {
                controller.desktopActive = want
                controller.uaApplied = ua
                view.settings.userAgentString = ua
                currentOnTabEvent(controller.activeTabId) { it.copy(isDesktopMode = want) }
            }
            installHostScript(view, loadUrl)
        }
        return loadUrl
    }

    val reflowView = remember { arrayOfNulls<WebView>(1) }
    val reflowRunnable = remember {
        Runnable { reflowView[0]?.evaluateJavascript("(function(){var b=document.body;if(b){b.style.width=window.innerWidth+'px';}})()", null) }
    }

    fun closePopup() {
        val p = popup ?: return
        popup = null
        currentOnPopupOpenChanged(false)
        val v = p.view
        p.view = null
        // Let Compose detach the view first, then release it.
        mainHandler.postDelayed({ v?.run { stopLoading(); destroy() } }, 400)
    }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Either way, the user has made a choice; nothing further to do here. */ }

    // Pages can ask for several things at once, and every request has to be answered or the page waits forever.
    val permissionQueue = remember { mutableStateListOf<PendingPermission>() }
    val pendingPermission: PendingPermission? = permissionQueue.firstOrNull()
    fun offerPermission(target: PendingPermission) {
        val first = permissionQueue.firstOrNull()
        if (target is PendingPermission.Web && first is PendingPermission.Web && first.origin == target.origin) {
            permissionQueue[0] = PendingPermission.Web(first.requests + target.requests, first.origin, (first.resources + target.resources).distinct())
        } else {
            permissionQueue.add(target)
        }
    }
    fun dropPermission(target: PendingPermission) { permissionQueue.removeAll { it === target } }
    var awaitingOsPermission by remember { mutableStateOf<PendingPermission?>(null) }
    val osBacklog = remember { ArrayDeque<PendingPermission>() }
    val askOsAgain = remember { arrayOf<(PendingPermission) -> Unit>({}) }
    val osPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        val target = awaitingOsPermission
        awaitingOsPermission = null
        if (target != null) {
            // Asked afresh rather than read from the result: a request that overlapped another comes back empty.
            val allowed = target.resources.mapNotNull { it.toOsPermission() }
                .all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
            target.resolve(granted = allowed)
        }
        osBacklog.removeFirstOrNull()?.let { askOsAgain[0](it) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    fun askForNotificationPermissionOnce() {
        if (Build.VERSION.SDK_INT >= 33 && !askedNotificationPermission[0] && !WebNotifications.hasOsPermission(context)) {
            askedNotificationPermission[0] = true
            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun grantPendingPermission(target: PendingPermission, remember: Boolean = true) {
        if (remember && !incognito) target.resources.forEach { resource -> currentOnSitePermissionDecision(target.origin, resource, true) }
        val needed = target.resources.mapNotNull { it.toOsPermission() }
            .filter { ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED }
        if (needed.isEmpty()) {
            target.resolve(granted = true)
        } else if (awaitingOsPermission != null) {
            osBacklog.add(target)
        } else {
            awaitingOsPermission = target
            osPermissionLauncher.launch(needed.toTypedArray())
        }
    }
    askOsAgain[0] = { grantPendingPermission(it, remember = false) }

    fun denyPendingPermission(target: PendingPermission) {
        if (!incognito) target.resources.forEach { resource -> currentOnSitePermissionDecision(target.origin, resource, false) }
        target.resolve(granted = false)
    }

    var fullscreenVideoView by remember { mutableStateOf<View?>(null) }
    var fullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    Box(modifier = modifier) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PullableWebView(ctx).apply {
                    // Has to come before anything else is done with the view.
                    if (incognito) IncognitoSession.attach(this)
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    settings.javaScriptEnabled = javaScriptEnabled
                    settings.domStorageEnabled = true
                    // Lets saved offline pages (file:// web archives in app storage) open; web content still can't reach files.
                    settings.allowFileAccess = true
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    settings.builtInZoomControls = true
                    settings.displayZoomControls = false
                    settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    settings.blockNetworkImage = dataSaverEnabled
                    settings.setGeolocationEnabled(true)
                    settings.setSupportMultipleWindows(true)
                    settings.javaScriptCanOpenWindowsAutomatically = true
                    // Embedded sign-in widgets, video players and consent frames rely on third-party cookies.
                    IncognitoSession.cookies(incognito).setAcceptThirdPartyCookies(this, !incognito)
                    // Passkeys are deliberately left off: WebView's browser-mode WebAuthn needs the privileged
                    // CREDENTIAL_MANAGER_SET_ORIGIN permission that only allowlisted browsers hold, and without it
                    // the platform kills the app the moment a page asks for a passkey.
                    webViewRef = this
                    reflowView[0] = this
                    setOnTouchListener { _, _ -> lastTouchAt[0] = System.currentTimeMillis(); false }
                    applyAutofillImportance(this, autofillEnabled)
                    // An old WebView can't keep incognito's cookies apart, so there it takes none at all.
                    if (incognito && !IncognitoSession.isIsolated) CookieManager.getInstance().setAcceptCookie(false)
                    else IncognitoSession.cookies(incognito).setAcceptCookie(true)
                    applyDarkening(this, darkenPagesEnabled)
                    applied.js = javaScriptEnabled; applied.dataSaver = dataSaverEnabled; applied.autofill = autofillEnabled; applied.dark = darkenPagesEnabled; applied.globalDark = darkenPagesEnabled

                    val controller = WebViewController(this, incognito)
                    controllerHolder[0] = controller
                    controller.prepareLoad = { url -> prepareLoad(this, controller, url) }
                    controller.closePopup = { closePopup() }
                    controller.customUserAgent = { currentCustomUa.trim().ifBlank { null } }
                    controller.requestHeaders = { if (currentDnt) mapOf("DNT" to "1", "Sec-GPC" to "1") else emptyMap() }
                    applyRendering(this, renderingMode)
                    applied.rendering = renderingMode
                    currentCustomUa.trim().ifBlank { null }?.let { settings.userAgentString = it; controller.uaApplied = it }
                    applied.customUa = customUserAgent
                    controller.allowHttpFor = { host -> httpAllowed.add(host.removePrefix("www.")) }
                    val mainBlocker = newBlocker()

                    val installer = ScriptInstaller(this)
                    installerHolder[0] = installer
                    installer.install(listOf(PageScripts.core(), PageScripts.userScriptBridgeOpen(), PageScripts.userScriptBridgeClose()))
                    // Before the translated page draws anything, so the service's toolbar never flashes up.
                    if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                        runCatching { WebViewCompat.addDocumentStartJavaScript(this, WebTranslate.HIDE_JS, setOf("https://*.translate.goog")) }
                    }
                    NavBridge.install(
                        this,
                        NavBridge(
                            context = ctx.applicationContext,
                            onMedia = { info ->
                                MediaHub.report(ctx.applicationContext, info, currentBackgroundPlayback)
                                if (info.playing && currentBackgroundPlayback) askForNotificationPermissionOnce()
                            },
                            onSource = { url, video ->
                                if (url.startsWith("http") && sniffed.size < 12 && sniffed.none { it.url == url }) {
                                    sniffed.add(SniffedMedia(url, video, url.substringBefore('?').substringAfterLast('/').ifBlank { if (video) "Video" else "Audio" }))
                                    scheduleCounterPush()
                                }
                            },
                            notifState = { origin -> notifState(origin) },
                            onNotifRequest = { origin, reply ->
                                when (notifState(origin)) {
                                    "granted" -> reply("granted")
                                    "denied" -> reply("denied")
                                    else -> offerPermission(PendingPermission.Notify(origin, reply))
                                }
                            },
                            onOpenTab = { url -> currentOnOpenLinkInNewTab(url) },
                            onFillFocus = { kind, field -> currentOnFillFocus(kind, field) },
                            incognito = incognito
                        )
                    )
                    MediaHub.commandSink = { cmd, arg ->
                        mainHandler.post {
                            evaluateJavascript("window.__navMediaCmd&&window.__navMediaCmd(${org.json.JSONObject.quote(cmd)},$arg)", null)
                        }
                    }

                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                            // "about:blank" is our own internal signal for clearing a home
                            // tab's view; it must never surface as the tab's real URL.
                            if (url == "about:blank") return
                            pageStartedAt[0] = System.currentTimeMillis()
                            blockedCount.set(0)
                            sniffed.clear()
                            MediaHub.clear()
                            val id = controller.activeTabId
                            currentOnTabEvent(id) {
                                it.copy(
                                    url = url,
                                    isLoading = true,
                                    progress = 0,
                                    hasError = false,
                                    insecureFallbackUrl = null,
                                    blockedCount = 0,
                                    sniffedMedia = emptyList(),
                                    isSecure = url.startsWith("https://") && SignInPrompts.isTrusted(url)
                                )
                            }
                            val host = runCatching { Uri.parse(url).host }.getOrNull()
                            val storedZoom = host?.let { currentGetZoomLevel(it) }
                            view.settings.textZoom = storedZoom ?: currentDefaultZoomPercent
                            // Per-site dark override, applied only when it differs from what the view already has.
                            if (host != null) {
                                val wantDark = effectiveDark(host.removePrefix("www."))
                                if (applied.dark != wantDark) { applied.dark = wantDark; applyDarkening(view, wantDark) }
                            }
                            // Old WebViews can't register document-start scripts, so run them as early as we can.
                            installerHolder[0]?.takeIf { !it.supported }?.fallback?.forEach { view.evaluateJavascript(it, null) }
                        }

                        override fun onPageFinished(view: WebView, url: String) {
                            if (url == "about:blank") return
                            val id = controller.activeTabId
                            val title = view.title?.takeIf { it.isNotBlank() } ?: url
                            currentOnTabEvent(id) {
                                it.copy(
                                    url = url,
                                    title = title,
                                    isLoading = false,
                                    progress = 100,
                                    canGoBack = view.canGoBack(),
                                    canGoForward = view.canGoForward(),
                                    isSecure = url.startsWith("https://") && !it.hasError && SignInPrompts.isTrusted(url)
                                )
                            }
                            if (WebTranslate.isTranslated(url)) {
                                view.evaluateJavascript(WebTranslate.HIDE_JS, null)
                                watchTranslatedPage(view, url)
                            }
                            currentOnVisited(WebTranslate.originalUrl(url) ?: url, title)
                            if (currentForceZoomEnabled) {
                                view.evaluateJavascript(FORCE_ZOOM_JS, null)
                            }
                        }

                        override fun onReceivedError(
                            view: WebView,
                            request: WebResourceRequest,
                            error: android.webkit.WebResourceError
                        ) {
                            if (request.isForMainFrame) {
                                val id = controller.activeTabId
                                val original = upgraded[request.url.toString()]
                                currentOnTabEvent(id) { it.copy(isLoading = false, hasError = true, insecureFallbackUrl = original, isSecure = if (original != null) false else it.isSecure) }
                            }
                        }

                        override fun onScaleChanged(view: WebView, oldScale: Float, newScale: Float) {
                            if (!currentReflow || oldScale == newScale) return
                            // Re-wrap text to the zoomed width, so pinch-zooming doesn't force sideways scrolling.
                            mainHandler.removeCallbacks(reflowRunnable)
                            mainHandler.postDelayed(reflowRunnable, 250)
                        }

                        override fun onPageCommitVisible(view: WebView, url: String) {
                            if (WebTranslate.isTranslated(url)) view.evaluateJavascript(WebTranslate.HIDE_JS, null)
                            // Backup for navigations (back/forward) that never passed through our load hooks.
                            val host = runCatching { Uri.parse(url).host }.getOrNull() ?: return
                            if (!currentAdBlockEnabled || siteOf(host)?.blockingEnabled == false) return
                            val engine = ContentBlocker.engine
                            if (!engine.cosmeticEnabled(host)) return
                            val js = PageScripts.hostCosmetic(engine.selectorsFor(host), engine.genericExemptions(host))
                            if (js.isNotEmpty()) view.evaluateJavascript(js, null)
                        }

                        override fun shouldInterceptRequest(
                            view: WebView,
                            request: WebResourceRequest
                        ): WebResourceResponse? {
                            if (SafeBrowsing.enabled && SafeBrowsing.isBlockedHost(request.url.host)) {
                                return if (request.isForMainFrame) SafeBrowsing.blockedPage(request.url.host.orEmpty()) else SafeBrowsing.emptyResponse()
                            }
                            return Search360.intercept(request) ?: mainBlocker.intercept(request) ?: super.shouldInterceptRequest(view, request)
                        }

                        override fun onReceivedHttpAuthRequest(view: WebView, handler: HttpAuthHandler, host: String, realm: String) {
                            signIn.httpAuth(handler, host, mainBlocker.topHost, mainBlocker.topIsEncrypted)
                        }

                        override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
                            val host = runCatching { Uri.parse(error.url).host }.getOrNull().orEmpty()
                            val id = controller.activeTabId
                            val original = upgraded[error.url]
                            when {
                                // Something embedded in the page, not the page itself: refused without asking.
                                !host.equals(mainBlocker.topHost, ignoreCase = true) -> handler.cancel()
                                // We upgraded this to https ourselves; offer the address that was asked for instead.
                                original != null -> {
                                    handler.cancel()
                                    currentOnTabEvent(id) { it.copy(isLoading = false, hasError = true, insecureFallbackUrl = original, isSecure = false) }
                                }
                                else -> signIn.certificateError(handler, error, host) {
                                    currentOnTabEvent(id) { it.copy(isLoading = false, hasError = true, isSecure = false) }
                                }
                            }
                        }

                        override fun onReceivedClientCertRequest(view: WebView, request: ClientCertRequest) {
                            val activity = ctx as? Activity
                            if (activity != null) signIn.clientCertificate(activity, request) else request.cancel()
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView,
                            request: WebResourceRequest
                        ): Boolean {
                            val uri = request.url
                            val isWeb = uri.scheme == "http" || uri.scheme == "https"
                            val pageUrl = view.url.orEmpty()
                            val pageHost = hostOf(pageUrl)
                            val now = System.currentTimeMillis()
                            // A script navigating on its own: top-level, no tap, not a server redirect of
                            // something the user opened, not just the page finishing its own load.
                            val serverRedirect = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && request.isRedirect
                            val unprompted = request.isForMainFrame && !request.hasGesture() && !serverRedirect &&
                                now - lastTouchAt[0] > 2_000 && now - pageStartedAt[0] > 1_500 &&
                                pageHost.isNotEmpty()
                            val leavesSite = !isWeb || !sameSite(pageHost, uri.host)
                            // Landing on an ad network's domain is never something the user asked for unless they
                            // tapped a real link there; this also stops redirect chains at their first hop.
                            val tappedLink = request.hasGesture() &&
                                view.hitTestResult.type.let { it == WebView.HitTestResult.SRC_ANCHOR_TYPE || it == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE }
                            val adHop = request.isForMainFrame && isWeb && leavesSite && !tappedLink &&
                                (isAdBlockedHost(uri.host) || isAdBlockedUrl(uri.toString()))
                            if (currentRedirectBlocker && (unprompted && leavesSite || adHop) && sitePopupDecision(pageHost) != true) {
                                blockedNotice = BlockedNotice(isPopup = false, host = pageHost, url = uri.toString())
                                return true
                            }
                            if (isWeb && request.isForMainFrame) {
                                val target = uri.toString()
                                if (uri.path?.endsWith(".user.js") == true) {
                                    currentOnUserScriptLink(target)
                                    return true
                                }
                                val uaBefore = controller.uaApplied
                                val prepared = prepareLoad(view, controller, target)
                                if (prepared != target || controller.uaApplied != uaBefore) {
                                    view.loadUrl(prepared, controller.requestHeaders())
                                    return true
                                }
                                // WebView adds no headers to a tapped link, so with Do Not Track on it is loaded by us.
                                val here = view.url.orEmpty()
                                if (currentDnt && request.hasGesture() && !serverRedirect && request.method == "GET" &&
                                    target.substringBefore('#') != here.substringBefore('#')
                                ) {
                                    val headers = controller.requestHeaders().toMutableMap()
                                    // Only ever told to the same site it came from.
                                    if (Autofill.origin(here) == Autofill.origin(target)) headers["Referer"] = here.substringBefore('#')
                                    view.loadUrl(target, headers)
                                    return true
                                }
                            }
                            return if (isWeb) {
                                false
                            } else {
                                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                                true
                            }
                        }
                    }

                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView, newProgress: Int) {
                            if (view.url == "about:blank") return
                            val id = controller.activeTabId
                            currentOnTabEvent(id) { it.copy(progress = newProgress, isLoading = newProgress < 100) }
                        }

                        override fun onReceivedTitle(view: WebView, title: String?) {
                            if (title.isNullOrBlank()) return
                            val id = controller.activeTabId
                            currentOnTabEvent(id) { it.copy(title = title) }
                        }

                        override fun onReceivedIcon(view: WebView, icon: Bitmap?) {
                            if (icon == null) return
                            if (!incognito) SiteIcons.save(ctx, hostOf(view.url), icon)
                            val id = controller.activeTabId
                            currentOnTabEvent(id) { it.copy(favicon = icon) }
                        }

                        override fun onCreateWindow(
                            view: WebView,
                            isDialog: Boolean,
                            isUserGesture: Boolean,
                            resultMsg: android.os.Message
                        ): Boolean {
                            val pageHost = hostOf(view.url)
                            val decision = sitePopupDecision(pageHost)
                            val hit = view.hitTestResult.type
                            val onLink = hit == WebView.HitTestResult.SRC_ANCHOR_TYPE || hit == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE
                            val engine = ContentBlocker.engine

                            /** True when a pop-up to [url] should open; also records it for rate limiting. */
                            fun mayOpen(url: String, requireLinkOrSameSite: Boolean): Boolean {
                                val targetHost = hostOf(url)
                                val now = System.currentTimeMillis()
                                val adTarget = isAdBlockedHost(targetHost) || isAdBlockedUrl(url) ||
                                    (currentAdBlockEnabled && engine.shouldBlockPopup(url, pageHost))
                                val expected = if (requireLinkOrSameSite) (onLink || sameSite(pageHost, targetHost))
                                else (sameSite(pageHost, targetHost) || looksLikeAuthPopup(url))
                                // A real tap on a real link, or a script window the user asked for (sign-in, payment), is fine.
                                // Taps on bare page areas that open other sites, ad-network targets, and a second window
                                // straight after the first are not.
                                val trusted = isUserGesture && decision != false && !adTarget && expected && now - lastPopupAt[0] > 2_000
                                val allowed = (decision == true && !adTarget) || trusted || (!currentPopupBlocker && !adTarget)
                                if (allowed) lastPopupAt[0] = now
                                return allowed
                            }

                            if (onLink && !isDialog) {
                                // A link with target=_blank: it has no use for window.opener, so it becomes a normal tab.
                                val probe = WebView(ctx)
                                if (incognito) IncognitoSession.attach(probe)
                                var handled = false
                                fun capture(url: String) {
                                    if (handled || url == "about:blank") return
                                    handled = true
                                    val allowed = mayOpen(url, requireLinkOrSameSite = true)
                                    mainHandler.post {
                                        probe.stopLoading()
                                        probe.destroy()
                                        if (allowed) currentOnOpenLinkInNewTab(url)
                                        else blockedNotice = BlockedNotice(isPopup = true, host = pageHost, url = url)
                                    }
                                }
                                probe.webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(v: WebView, request: WebResourceRequest): Boolean {
                                        capture(request.url.toString()); return true
                                    }
                                    override fun onPageStarted(v: WebView, url: String, favicon: Bitmap?) { capture(url) }
                                }
                                (resultMsg.obj as WebView.WebViewTransport).webView = probe
                                resultMsg.sendToTarget()
                                return true
                            }

                            // window.open(): give the page a real window so window.opener, postMessage and
                            // window.close() work, and show it over the page until it closes itself.
                            val state = PopupState()
                            var decided = false
                            var shown = false
                            fun reveal() {
                                if (shown) return
                                shown = true
                                closePopup()
                                popup = state
                                currentOnPopupOpenChanged(true)
                            }
                            fun discard(url: String) {
                                val v = state.view
                                state.view = null
                                if (popup === state) { popup = null; currentOnPopupOpenChanged(false) }
                                mainHandler.postDelayed({ v?.run { stopLoading(); destroy() } }, 400)
                                blockedNotice = BlockedNotice(isPopup = true, host = pageHost, url = url)
                            }
                            fun decide(url: String) {
                                if (decided || url == "about:blank") return
                                decided = true
                                state.url = url
                                if (mayOpen(url, requireLinkOrSameSite = false)) mainHandler.post { reveal() } else mainHandler.post { discard(url) }
                            }
                            val child = buildPopupWebView(ctx, view, state, ::decide, { mainHandler.post { closePopup() } }, ::effectiveDark, ::newBlocker, incognito, signIn)
                            state.view = child
                            (resultMsg.obj as WebView.WebViewTransport).webView = child
                            resultMsg.sendToTarget()
                            // window.open('') followed by a later navigation, or document.write() into a blank window:
                            // if the user tapped for it, show it rather than wait forever.
                            mainHandler.postDelayed({
                                if (!decided && !shown && isUserGesture && decision != false && (!currentPopupBlocker || decision == true || isUserGesture)) reveal()
                            }, 1_500)
                            mainHandler.postDelayed({
                                if (!decided && !shown && state.view != null) { val v = state.view; state.view = null; v?.run { stopLoading(); destroy() } }
                            }, 12_000)
                            return true
                        }

                        override fun onCloseWindow(window: WebView) {
                            // The page itself called window.close(); nothing to do for the main view.
                        }

                        override fun onShowFileChooser(
                            webView: WebView,
                            filePathCallback: android.webkit.ValueCallback<Array<Uri>>,
                            fileChooserParams: FileChooserParams
                        ): Boolean {
                            pendingFilePathCallback?.onReceiveValue(null)
                            pendingFilePathCallback = filePathCallback
                            return try {
                                fileChooserLauncher.launch(fileChooserParams.createIntent())
                                true
                            } catch (e: ActivityNotFoundException) {
                                pendingFilePathCallback = null
                                false
                            }
                        }

                        override fun onPermissionRequest(request: PermissionRequest) {
                            val origin = request.origin.toString()
                            val resources = request.resources.mapNotNull {
                                when (it) {
                                    PermissionRequest.RESOURCE_VIDEO_CAPTURE -> SitePermissionResource.CAMERA
                                    PermissionRequest.RESOURCE_AUDIO_CAPTURE -> SitePermissionResource.MICROPHONE
                                    else -> null
                                }
                            }
                            val drm = PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID
                            if (resources.isEmpty()) {
                                // Protected (DRM) media is needed by streaming sites and isn't a privacy prompt.
                                if (drm in request.resources) request.grant(arrayOf(drm)) else request.deny()
                                return
                            }
                            val target = PendingPermission.Web(listOf(request), origin, resources)
                            val stored = resources.map { currentSitePermissions.firstOrNull { p -> p.origin == origin && p.resource == it }?.granted }
                            when {
                                stored.all { it == true } -> grantPendingPermission(target)
                                stored.any { it == false } -> target.resolve(false)
                                else -> offerPermission(target)
                            }
                        }

                        override fun onPermissionRequestCanceled(request: PermissionRequest) {
                            permissionQueue.toList().forEach { waiting ->
                                if (waiting is PendingPermission.Web && waiting.requests.any { it === request }) {
                                    val rest = waiting.requests.filter { it !== request }
                                    val at = permissionQueue.indexOfFirst { it === waiting }
                                    if (rest.isEmpty()) permissionQueue.removeAt(at)
                                    else permissionQueue[at] = waiting.copy(requests = rest)
                                }
                            }
                        }

                        override fun onGeolocationPermissionsShowPrompt(
                            origin: String,
                            callback: GeolocationPermissions.Callback
                        ) {
                            val target = PendingPermission.Geo(origin, callback)
                            val stored = currentSitePermissions.firstOrNull {
                                it.origin == origin && it.resource == SitePermissionResource.LOCATION
                            }?.granted
                            when (stored) {
                                true -> grantPendingPermission(target)
                                false -> target.resolve(false)
                                null -> offerPermission(target)
                            }
                        }

                        override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                            val activity = ctx as? Activity ?: return
                            val decor = activity.window.decorView as? ViewGroup ?: return
                            fullscreenVideoView = view
                            fullscreenCallback = callback
                            decor.addView(
                                view,
                                ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                            )
                            currentOnVideoFullscreenChanged(true)
                        }

                        override fun onHideCustomView() {
                            val activity = ctx as? Activity ?: return
                            val decor = activity.window.decorView as? ViewGroup ?: return
                            fullscreenVideoView?.let { decor.removeView(it) }
                            fullscreenVideoView = null
                            fullscreenCallback?.onCustomViewHidden()
                            fullscreenCallback = null
                            currentOnVideoFullscreenChanged(false)
                        }
                    }

                    setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
                        startDownload(ctx, storagePermissionLauncher, url, userAgent, contentDisposition, mimeType, incognito, currentOnDownloadQueued)
                    }

                    isNestedScrollingEnabled = true
                    setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
                        currentOnScrollChanged(scrollY - oldScrollY)
                    }

                    setOnLongClickListener {
                        val result = hitTestResult
                        val url = result.extra
                        longPressTarget = when {
                            url == null -> null
                            result.type == WebView.HitTestResult.SRC_ANCHOR_TYPE -> LongPressTarget.Link(url)
                            result.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> {
                                // extra is the image src for this type; the wrapping link href isn't
                                // directly exposed, so we fall back to treating it as an image target.
                                LongPressTarget.ImageLink(linkUrl = url, imageUrl = url)
                            }
                            result.type == WebView.HitTestResult.IMAGE_TYPE -> LongPressTarget.Image(url)
                            else -> null
                        }
                        longPressTarget != null
                    }

                    onControllerReady(controller)
                }
            },
            onRelease = { webView ->
                signIn.cancelAll()
                closePopup()
                controllerHolder[0]?.let { currentOnRelease(it, webView) }
            },
            update = { webView ->
                // Re-applying unchanged settings (dark mode especially) makes WebView re-style the page,
                // which shows up as flicker during video playback. Only touch what actually changed.
                if (applied.js != javaScriptEnabled) { applied.js = javaScriptEnabled; webView.settings.javaScriptEnabled = javaScriptEnabled }
                if (applied.dataSaver != currentDataSaverEnabled) { applied.dataSaver = currentDataSaverEnabled; webView.settings.blockNetworkImage = currentDataSaverEnabled }
                if (applied.autofill != currentAutofillEnabled) { applied.autofill = currentAutofillEnabled; applyAutofillImportance(webView, currentAutofillEnabled) }
                if (applied.rendering != renderingMode) { applied.rendering = renderingMode; applyRendering(webView, renderingMode) }
                if (applied.customUa != customUserAgent) {
                    applied.customUa = customUserAgent
                    controllerHolder[0]?.let { c ->
                        if (!c.desktopActive) {
                            c.uaApplied = customUserAgent.trim().ifBlank { null }
                            webView.settings.userAgentString = c.uaApplied
                        }
                    }
                }
                if (applied.globalDark != darkenPagesEnabled) {
                    applied.globalDark = darkenPagesEnabled
                    val wantDark = effectiveDark(hostOf(webView.url))
                    if (applied.dark != wantDark) { applied.dark = wantDark; applyDarkening(webView, wantDark) }
                }
                // Page scripts (cosmetic filters, site CSS, userscripts) are rebuilt only when their inputs change.
                val scriptKey = listOf(engineVersion, currentAdBlockEnabled, currentUserScripts, currentUserScriptsEnabled, currentSiteSettings, currentDnt).hashCode()
                if (applied.scriptKey != scriptKey) {
                    applied.scriptKey = scriptKey
                    val offBlocking = currentSiteSettings.values.filter { !it.blockingEnabled }.map { it.host }.toSet()
                    val offScripts = currentSiteSettings.values.filter { !it.userScriptsEnabled }.map { it.host }.toSet()
                    val scripts = buildList {
                        add(PageScripts.core())
                        if (currentAdBlockEnabled) {
                            add(PageScripts.cosmetic(ContentBlocker.engine.genericSelectors(), offBlocking))
                            add(PageScripts.directBanners(offBlocking))
                        }
                        add(PageScripts.siteCss(currentSiteSettings.mapValues { it.value.customCss }))
                        if (currentDnt) add(PageScripts.privacySignals())
                        add(PageScripts.userScriptBridgeOpen())
                        if (currentUserScriptsEnabled) currentUserScripts.filter { it.enabled }.forEach { add(PageScripts.userScript(it, offScripts)) }
                        add(PageScripts.userScriptBridgeClose())
                    }
                    installerHolder[0]?.install(scripts)
                }
            }
        )

        val target = longPressTarget
        if (target != null) {
            DropdownMenu(expanded = true, onDismissRequest = { longPressTarget = null }) {
                if (target is LongPressTarget.Link || target is LongPressTarget.ImageLink) {
                    val linkUrl = when (target) {
                        is LongPressTarget.Link -> target.url
                        is LongPressTarget.ImageLink -> target.linkUrl
                        else -> null
                    }
                    if (linkUrl != null) {
                        DropdownMenuItem(
                            text = { Text("Open in new tab") },
                            onClick = { currentOnOpenLinkInNewTab(linkUrl); longPressTarget = null }
                        )
                        DropdownMenuItem(
                            text = { Text("Copy link") },
                            onClick = { copyToClipboard(context, linkUrl); longPressTarget = null }
                        )
                        DropdownMenuItem(
                            text = { Text("Share link") },
                            onClick = { shareUrl(context, linkUrl); longPressTarget = null }
                        )
                    }
                }
                if (target.isImage) {
                    val imageUrl = when (target) {
                        is LongPressTarget.ImageLink -> target.imageUrl
                        is LongPressTarget.Image -> target.imageUrl
                        else -> null
                    }
                    if (imageUrl != null) {
                        DropdownMenuItem(
                            text = { Text("Save image") },
                            onClick = {
                                startDownload(
                                    context, storagePermissionLauncher, imageUrl,
                                    userAgent = "", contentDisposition = "", mimeType = "image/*", incognito = incognito,
                                    onDownloadQueued = currentOnDownloadQueued
                                )
                                longPressTarget = null
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Copy image address") },
                            onClick = { copyToClipboard(context, imageUrl); longPressTarget = null }
                        )
                    }
                }
            }
        }

        val notice = blockedNotice
        if (notice != null) {
            LaunchedEffect(notice) {
                kotlinx.coroutines.delay(10_000)
                if (blockedNotice == notice) blockedNotice = null
            }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 8.dp,
                tonalElevation = 2.dp,
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(start = 12.dp, end = 64.dp, top = 8.dp, bottom = 8.dp)
            ) {
                Column(modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp)) {
                    Text(
                        if (notice.isPopup) "Pop-up blocked" else "Redirect blocked",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        "${notice.host.ifEmpty { "This page" }} tried to ${if (notice.isPopup) "open a new window" else "send you to"}: ${displayHost(notice.url).ifEmpty { notice.url.take(40) }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { blockedNotice = null }) { Text("Dismiss") }
                        TextButton(onClick = {
                            blockedNotice = null
                            openBlocked(notice, ctx = context, view = webViewRef, openTab = currentOnOpenLinkInNewTab)
                        }) { Text("Open once") }
                        if (!incognito) TextButton(onClick = {
                            blockedNotice = null
                            currentOnSitePermissionDecision("https://${notice.host}", SitePermissionResource.POPUPS, true)
                            openBlocked(notice, ctx = context, view = webViewRef, openTab = currentOnOpenLinkInNewTab)
                        }) { Text("Always allow") }
                    }
                }
            }
        }

        val popupState = popup
        if (popupState != null) {
            val shownView = popupState.view
            if (shownView != null) {
                Surface(
                    modifier = Modifier.fillMaxSize().padding(bottom = popupBottomInset),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(end = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { closePopup() }) { Icon(Lucide.X, contentDescription = "Close window") }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    hostOf(popupState.url).ifEmpty { "New window" },
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                                if (popupState.title.isNotBlank()) {
                                    Text(
                                        popupState.title,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (popupState.url.startsWith("https://")) {
                                Icon(Lucide.Lock, contentDescription = "Secure", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        HorizontalDivider()
                        AndroidView(factory = { shownView }, modifier = Modifier.weight(1f).fillMaxWidth())
                    }
                }
            }
        }

        signIn.Dialogs()

        val permission = pendingPermission
        if (permission != null) {
            val label = permission.resources.joinToString(" and ") { it.label.lowercase() }
            val notifyOnly = permission.resources == listOf(SitePermissionResource.NOTIFICATIONS)
            AlertDialog(
                // Tapping outside just says "not now": it must not be saved as a permanent block.
                onDismissRequest = {
                    permission.resolve(granted = false)
                    dropPermission(permission)
                },
                title = {
                    val site = permission.origin.removePrefix("https://").removePrefix("http://").trimEnd('/')
                    Text(if (notifyOnly) "$site wants to send you notifications" else "$site wants to use your $label")
                },
                text = {
                    Text(
                        if (notifyOnly) "Notifications appear while this page is open in a tab. Allow it?"
                        else "Allow it while you use this site?"
                    )
                },
                confirmButton = {
                    Row {
                        TextButton(onClick = {
                            grantPendingPermission(permission, remember = false)
                            dropPermission(permission)
                        }) { Text("This time") }
                        if (!incognito) TextButton(onClick = {
                            grantPendingPermission(permission)
                            dropPermission(permission)
                        }) { Text("Always") }
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        denyPendingPermission(permission)
                        dropPermission(permission)
                    }) { Text("Don't allow") }
                }
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun buildPopupWebView(
    ctx: Context,
    main: WebView,
    state: PopupState,
    decide: (String) -> Unit,
    onClose: () -> Unit,
    effectiveDark: (String) -> Boolean,
    newBlocker: () -> PageBlocker,
    incognito: Boolean,
    signIn: SignInPrompts
): WebView = WebView(ctx).apply {
    if (incognito) IncognitoSession.attach(this)
    settings.javaScriptEnabled = true
    settings.domStorageEnabled = true
    settings.useWideViewPort = true
    settings.loadWithOverviewMode = true
    settings.builtInZoomControls = true
    settings.displayZoomControls = false
    settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
    settings.javaScriptCanOpenWindowsAutomatically = true
    // Nested windows load in this same view, which is what sign-in flows expect.
    settings.setSupportMultipleWindows(false)
    settings.userAgentString = main.settings.userAgentString
    IncognitoSession.cookies(incognito).setAcceptThirdPartyCookies(this, true)
    applyDarkening(this, effectiveDark(hostOf(main.url)))
    val blocker = newBlocker()
    webViewClient = object : WebViewClient() {
        override fun onReceivedHttpAuthRequest(view: WebView, handler: HttpAuthHandler, host: String, realm: String) {
            signIn.httpAuth(handler, host, blocker.topHost, blocker.topIsEncrypted)
        }

        override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
            val host = runCatching { Uri.parse(error.url).host }.getOrNull().orEmpty()
            if (host.equals(blocker.topHost, ignoreCase = true)) signIn.certificateError(handler, error, host) {} else handler.cancel()
        }

        override fun onReceivedClientCertRequest(view: WebView, request: ClientCertRequest) {
            val activity = ctx as? Activity
            if (activity != null) signIn.clientCertificate(activity, request) else request.cancel()
        }

        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
            if (SafeBrowsing.enabled && SafeBrowsing.isBlockedHost(request.url.host)) {
                return if (request.isForMainFrame) SafeBrowsing.blockedPage(request.url.host.orEmpty()) else SafeBrowsing.emptyResponse()
            }
            return Search360.intercept(request) ?: blocker.intercept(request) ?: super.shouldInterceptRequest(view, request)
        }

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val uri = request.url
            if (uri.scheme != "http" && uri.scheme != "https") {
                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                return true
            }
            if (request.isForMainFrame) decide(uri.toString())
            return false
        }

        override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
            decide(url)
            if (url != "about:blank") state.url = url
        }

        override fun onPageFinished(view: WebView, url: String) {
            view.title?.takeIf { it.isNotBlank() }?.let { state.title = it }
        }
    }
    webChromeClient = object : WebChromeClient() {
        override fun onCloseWindow(window: WebView) = onClose()
        override fun onReceivedTitle(view: WebView, title: String?) { if (!title.isNullOrBlank()) state.title = title }
        override fun onPermissionRequest(request: PermissionRequest) = request.deny()
        override fun onGeolocationPermissionsShowPrompt(origin: String, callback: GeolocationPermissions.Callback) {
            callback.invoke(origin, false, false)
        }
    }
}

private fun openBlocked(notice: BlockedNotice, ctx: Context, view: WebView?, openTab: (String) -> Unit) {
    if (notice.isPopup) {
        openTab(notice.url)
    } else if (notice.url.startsWith("http://") || notice.url.startsWith("https://")) {
        view?.loadUrl(notice.url)
    } else {
        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(notice.url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}

/** Draws the whole page through a colour filter (inverted / grayscale), like a high-contrast reading mode. */
private fun applyRendering(webView: WebView, mode: RenderingMode) {
    if (mode == RenderingMode.NORMAL) {
        webView.setLayerType(View.LAYER_TYPE_NONE, null)
        return
    }
    val matrix = android.graphics.ColorMatrix()
    if (mode == RenderingMode.GRAYSCALE || mode == RenderingMode.INVERTED_GRAYSCALE) matrix.setSaturation(0f)
    if (mode == RenderingMode.INVERTED || mode == RenderingMode.INVERTED_GRAYSCALE) {
        matrix.postConcat(
            android.graphics.ColorMatrix(
                floatArrayOf(
                    -1f, 0f, 0f, 0f, 255f,
                    0f, -1f, 0f, 0f, 255f,
                    0f, 0f, -1f, 0f, 255f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }
    val paint = android.graphics.Paint().apply { colorFilter = android.graphics.ColorMatrixColorFilter(matrix) }
    webView.setLayerType(View.LAYER_TYPE_HARDWARE, paint)
}

private fun applyDarkening(webView: WebView, enabled: Boolean) {
    if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
        WebSettingsCompat.setAlgorithmicDarkeningAllowed(webView.settings, enabled)
    }
    if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK)) {
        @Suppress("DEPRECATION")
        WebSettingsCompat.setForceDark(
            webView.settings,
            if (enabled) WebSettingsCompat.FORCE_DARK_ON else WebSettingsCompat.FORCE_DARK_OFF
        )
        if (enabled && WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK_STRATEGY)) {
            @Suppress("DEPRECATION")
            WebSettingsCompat.setForceDarkStrategy(
                webView.settings,
                WebSettingsCompat.DARK_STRATEGY_PREFER_WEB_THEME_OVER_USER_AGENT_DARKENING
            )
        }
    }
}

private fun applyAutofillImportance(webView: WebView, enabled: Boolean) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        webView.importantForAutofill = if (enabled) {
            View.IMPORTANT_FOR_AUTOFILL_YES
        } else {
            View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        }
    }
}

private fun startDownload(
    context: Context,
    permissionLauncher: androidx.activity.compose.ManagedActivityResultLauncher<String, Boolean>,
    url: String,
    userAgent: String,
    contentDisposition: String,
    mimeType: String,
    incognito: Boolean,
    onDownloadQueued: (DownloadEntry) -> Unit
) {
    if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
        ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) != PackageManager.PERMISSION_GRANTED
    ) {
        permissionLauncher.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
        return
    }
    val cookies = if (incognito) IncognitoSession.cookies(true) else null
    onDownloadQueued(DownloadEngine.enqueue(url, userAgent, contentDisposition, mimeType, cookies))
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Link", text))
}

private fun shareUrl(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, url)
    }
    context.startActivity(Intent.createChooser(intent, "Share link"))
}
