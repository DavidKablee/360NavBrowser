package com.ceexplorer.browser.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ceexplorer.browser.data.AddressBarPosition
import com.ceexplorer.browser.data.Bookmark as BookmarkEntry
import com.ceexplorer.browser.data.HistoryEntry
import com.ceexplorer.browser.data.Tab
import com.composables.icons.lucide.ArrowRight
import com.composables.icons.lucide.X
import com.composables.icons.lucide.RefreshCw
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Bookmark
import com.composables.icons.lucide.List
import com.composables.icons.lucide.BookOpen
import com.composables.icons.lucide.Cast
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Clock
import com.composables.icons.lucide.Download
import com.composables.icons.lucide.EllipsisVertical
import com.composables.icons.lucide.FolderPlus
import com.composables.icons.lucide.History
import com.composables.icons.lucide.House
import com.composables.icons.lucide.Languages
import com.composables.icons.lucide.LifeBuoy
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Archive
import com.composables.icons.lucide.Save
import com.composables.icons.lucide.Monitor
import com.composables.icons.lucide.PackagePlus
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.ScanQrCode
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.Settings
import com.composables.icons.lucide.Share2
import com.composables.icons.lucide.Star
import com.composables.icons.lucide.SlidersHorizontal
import com.composables.icons.lucide.Trash2
import com.composables.icons.lucide.VenetianMask
import com.composables.icons.lucide.Volume2
import com.composables.icons.lucide.ZoomIn

/**
 * The round overflow-menu button pinned to the top-right. Holds every action
 * that no longer fits the bottom bar's 3-section Safari-style layout.
 */
@Composable
fun BrowserMenuButton(
    canGoForward: Boolean,
    isDesktopSite: Boolean,
    isIncognito: Boolean,
    onForward: () -> Unit,
    onNewTab: () -> Unit,
    onShowHistory: () -> Unit,
    onShowBookmarks: () -> Unit,
    isBookmarked: Boolean,
    onToggleBookmark: () -> Unit,
    canGoBack: Boolean,
    onBack: () -> Unit,
    isHome: Boolean,
    isLoading: Boolean,
    onReloadOrStop: () -> Unit,
    onShowDownloads: () -> Unit,
    onNewIncognitoTab: () -> Unit,
    onFindInPage: () -> Unit,
    onReaderMode: () -> Unit,
    onScanQr: () -> Unit,
    onTranslate: () -> Unit,
    onToggleDesktopSite: () -> Unit,
    onShare: () -> Unit,
    onShowSettings: () -> Unit,
    onAddTabToGroup: () -> Unit,
    onDeleteBrowsingData: () -> Unit,
    onSiteControls: () -> Unit,
    onShowRecentTabs: () -> Unit,
    onListenToPage: () -> Unit,
    onInstallShortcut: () -> Unit,
    onShowHelpFeedback: () -> Unit,
    onAddToReadingList: () -> Unit = {},
    onCast: () -> Unit = {},
    onZoom: (() -> Unit)? = null,
    onSaveOffline: () -> Unit = {},
    onShowSavedPages: () -> Unit = {},
    plain: Boolean = false,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }

    val buttonColor = if (isIncognito) {
        MaterialTheme.colorScheme.surfaceVariant
    } else {
        MaterialTheme.colorScheme.surface
    }

    Box(modifier = modifier) {
        IconButton(
            onClick = { menuExpanded = true },
            modifier = if (plain) Modifier.size(40.dp) else Modifier
                .size(44.dp)
                .liquidGlass(CircleShape, tint = buttonColor.copy(alpha = 0.88f))
        ) {
            Icon(Lucide.EllipsisVertical, contentDescription = "Menu")
        }
        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
            shadowElevation = 12.dp,
            tonalElevation = 0.dp,
            border = glassBorder(),
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.width(240.dp).heightIn(max = 600.dp)
        ) {
            // Chrome-style quick actions: the page-level controls that no longer have a button on the toolbar.
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { menuExpanded = false; onBack() }, enabled = canGoBack) {
                    Icon(Lucide.ArrowLeft, contentDescription = "Back")
                }
                IconButton(onClick = { menuExpanded = false; onForward() }, enabled = canGoForward) {
                    Icon(Lucide.ArrowRight, contentDescription = "Forward")
                }
                IconButton(onClick = { menuExpanded = false; onToggleBookmark() }, enabled = !isHome) {
                    Icon(
                        Lucide.Star,
                        contentDescription = if (isBookmarked) "Remove bookmark" else "Add bookmark",
                        tint = if (isBookmarked) MaterialTheme.colorScheme.primary else LocalContentColor.current
                    )
                }
                IconButton(onClick = { menuExpanded = false; onReloadOrStop() }, enabled = !isHome) {
                    Icon(
                        if (isLoading) Lucide.X else Lucide.RefreshCw,
                        contentDescription = if (isLoading) "Stop" else "Reload"
                    )
                }
            }
            HorizontalDivider()
            DropdownMenuItem(
                leadingIcon = { Icon(Lucide.Plus, contentDescription = null) },
                text = { Text("New tab") },
                onClick = { menuExpanded = false; onNewTab() }
            )
            DropdownMenuItem(
                leadingIcon = { Icon(Lucide.VenetianMask, contentDescription = null) },
                text = { Text("New incognito tab") },
                onClick = { menuExpanded = false; onNewIncognitoTab() }
            )
            DropdownMenuItem(
                leadingIcon = { Icon(Lucide.FolderPlus, contentDescription = null) },
                text = { Text("Add tab to new group") },
                onClick = { menuExpanded = false; onAddTabToGroup() }
            )
            HorizontalDivider()
            DropdownMenuItem(
                leadingIcon = { Icon(Lucide.History, contentDescription = null) },
                text = { Text("History") },
                onClick = { menuExpanded = false; onShowHistory() }
            )
            DropdownMenuItem(
                leadingIcon = { Icon(Lucide.Trash2, contentDescription = null) },
                text = { Text("Delete browsing data") },
                onClick = { menuExpanded = false; onDeleteBrowsingData() }
            )
            DropdownMenuItem(
                leadingIcon = { Icon(Lucide.SlidersHorizontal, contentDescription = null) },
                text = { Text("Site controls") },
                onClick = { menuExpanded = false; onSiteControls() }
            )
            HorizontalDivider()
            DropdownMenuItem(
                leadingIcon = { Icon(Lucide.Download, contentDescription = null) },
                text = { Text("Downloads") },
                onClick = { menuExpanded = false; onShowDownloads() }
            )
            DropdownMenuItem(
                leadingIcon = { Icon(Lucide.Save, contentDescription = null) },
                text = { Text("Save for offline") },
                enabled = !isHome,
                onClick = { menuExpanded = false; onSaveOffline() }
            )
            DropdownMenuItem(
                leadingIcon = { Icon(Lucide.Archive, contentDescription = null) },
                text = { Text("Saved pages") },
                onClick = { menuExpanded = false; onShowSavedPages() }
            )
            DropdownMenuItem(
                leadingIcon = { Icon(Lucide.Bookmark, contentDescription = null) },
                text = { Text("Bookmarks") },
                onClick = { menuExpanded = false; onShowBookmarks() }
            )
            DropdownMenuItem(
                leadingIcon = { Icon(Lucide.List, contentDescription = null) },
                text = { Text("Add to reading list") },
                onClick = { menuExpanded = false; onAddToReadingList() }
            )
            DropdownMenuItem(
                leadingIcon = { Icon(Lucide.Clock, contentDescription = null) },
                text = { Text("Recent tabs") },
                onClick = { menuExpanded = false; onShowRecentTabs() }
            )
            HorizontalDivider()
            if (onZoom != null) {
                DropdownMenuItem(
                    leadingIcon = { Icon(Lucide.ZoomIn, contentDescription = null) },
                    text = { Text("Zoom") },
                    onClick = { menuExpanded = false; onZoom() }
                )
            }
            DropdownMenuItem(
                leadingIcon = { Icon(Lucide.Share2, contentDescription = null) },
                text = { Text("Share...") },
                onClick = { menuExpanded = false; onShare() }
            )
            DropdownMenuItem(
                leadingIcon = { Icon(Lucide.Cast, contentDescription = null) },
                text = { Text("Cast screen") },
                onClick = { menuExpanded = false; onCast() }
            )
            DropdownMenuItem(
                leadingIcon = { Icon(Lucide.Search, contentDescription = null) },
                text = { Text("Find in page") },
                onClick = { menuExpanded = false; onFindInPage() }
            )
            DropdownMenuItem(
                leadingIcon = { Icon(Lucide.ScanQrCode, contentDescription = null) },
                text = { Text("Scan QR code") },
                onClick = { menuExpanded = false; onScanQr() }
            )
            DropdownMenuItem(
                leadingIcon = { Icon(Lucide.Languages, contentDescription = null) },
                text = { Text("Translate...") },
                onClick = { menuExpanded = false; onTranslate() }
            )
            DropdownMenuItem(
                leadingIcon = { Icon(Lucide.Volume2, contentDescription = null) },
                text = { Text("Listen to this page") },
                onClick = { menuExpanded = false; onListenToPage() }
            )
            DropdownMenuItem(
                leadingIcon = { Icon(Lucide.BookOpen, contentDescription = null) },
                text = { Text("Show reading mode") },
                onClick = { menuExpanded = false; onReaderMode() }
            )
            HorizontalDivider()
            DropdownMenuItem(
                leadingIcon = { Icon(Lucide.PackagePlus, contentDescription = null) },
                text = { Text("Install and create shortcut") },
                onClick = { menuExpanded = false; onInstallShortcut() }
            )
            DropdownMenuItem(
                leadingIcon = { Icon(Lucide.Monitor, contentDescription = null) },
                trailingIcon = { if (isDesktopSite) Icon(Lucide.Check, contentDescription = null) },
                text = { Text("Desktop site") },
                onClick = { menuExpanded = false; onToggleDesktopSite() }
            )
            HorizontalDivider()
            DropdownMenuItem(
                leadingIcon = { Icon(Lucide.Settings, contentDescription = null) },
                text = { Text("Settings") },
                onClick = { menuExpanded = false; onShowSettings() }
            )
            DropdownMenuItem(
                leadingIcon = { Icon(Lucide.LifeBuoy, contentDescription = null) },
                text = { Text("Help & feedback") },
                onClick = { menuExpanded = false; onShowHelpFeedback() }
            )
        }
    }
}

/**
 * The main toolbar: Home, the address pill, then one capsule holding New tab,
 * the tab counter and the overflow menu. Each group is its own floating
 * liquid-glass surface with gaps between them, not one continuous bar.
 */
@Composable
fun BrowserBottomBar(
    tab: Tab,
    history: List<HistoryEntry> = emptyList(),
    bookmarks: List<BookmarkEntry> = emptyList(),
    tabCount: Int,
    isLoading: Boolean,
    onSubmit: (String) -> Unit,
    onShowTabs: () -> Unit,
    onNewTab: () -> Unit,
    onHome: () -> Unit,
    isIncognito: Boolean = false,
    addressBarPosition: AddressBarPosition = AddressBarPosition.TOP,
    toolbarShortcutIcon: ImageVector? = null,
    onToolbarShortcutClick: (() -> Unit)? = null,
    onSiteInfo: (() -> Unit)? = null,
    menuSlot: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    omniboxFocusTrigger: Int = 0,
    onEditingChange: (Boolean) -> Unit = {}
) {
    val lightTheme = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val pillTint = (if (isIncognito) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface)
        .copy(alpha = if (lightTheme) 0.90f else 0.62f)

    val atTop = addressBarPosition == AddressBarPosition.TOP
    Column(modifier = modifier.fillMaxWidth()) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (atTop) {
                    // Solid backdrop behind the pills. No status-bar inset here: the Scaffold already pads its content below the status bar.
                    Modifier.background(MaterialTheme.colorScheme.background)
                } else {
                    Modifier.navigationBarsPadding()
                }
            )
            // Only a bottom toolbar rides up above the keyboard. A top toolbar must stay its own height, or its solid
            // background grows to fill the whole area above the keyboard.
            .then(if (atTop) Modifier else Modifier.imePadding())
            .padding(horizontal = 16.dp, vertical = if (atTop) 6.dp else 12.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = androidx.compose.ui.graphics.Color.Transparent,
            tonalElevation = 0.dp,
            modifier = Modifier.size(52.dp).liquidGlass(CircleShape, tint = pillTint)
        ) {
            IconButton(onClick = onHome, modifier = Modifier.fillMaxSize()) {
                Icon(Lucide.House, contentDescription = "Home")
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            if (isLoading && !atTop) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp)
                )
            }
            Surface(
                shape = RoundedCornerShape(percent = 50),
                color = androidx.compose.ui.graphics.Color.Transparent,
                tonalElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .liquidGlass(RoundedCornerShape(percent = 50), tint = pillTint)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AddressBar(
                        tab = tab,
                        history = history,
                        bookmarks = bookmarks,
                        onSubmit = onSubmit,
                        focusTrigger = omniboxFocusTrigger,
                        onEditingChange = onEditingChange,
                        drawOwnBackground = false,
                        onSiteInfo = onSiteInfo,
                        sheetAtTop = atTop,
                        modifier = Modifier.weight(1f)
                    )
                    if (toolbarShortcutIcon != null && onToolbarShortcutClick != null) {
                        IconButton(onClick = onToolbarShortcutClick) {
                            Icon(toolbarShortcutIcon, contentDescription = "Toolbar shortcut")
                        }
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(percent = 50),
            color = androidx.compose.ui.graphics.Color.Transparent,
            tonalElevation = 0.dp,
            modifier = Modifier.height(52.dp).liquidGlass(RoundedCornerShape(percent = 50), tint = pillTint)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onNewTab, modifier = Modifier.size(40.dp)) {
                    Icon(Lucide.Plus, contentDescription = "New tab")
                }
                IconButton(onClick = onShowTabs, modifier = Modifier.size(40.dp)) {
                    TabCounterIcon(count = tabCount)
                }
                menuSlot()
            }
        }
    }
    if (isLoading && atTop) {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    }
    }
}

/** Floating tab-count button shown on the home screen, where the toolbar is hidden. Pairs with the floating menu button. */
@Composable
fun HomeTabsButton(count: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(
        onClick = onClick,
        modifier = modifier
            .size(44.dp)
            .liquidGlass(CircleShape, tint = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f))
    ) {
        TabCounterIcon(count = count)
    }
}

/** Chrome's signature tab-count glyph: a bordered square with the count inside. */
@Composable
private fun TabCounterIcon(count: Int) {
    Box(
        modifier = Modifier
            .size(22.dp)
            .border(1.5.dp, MaterialTheme.colorScheme.onSurfaceVariant, RoundedCornerShape(5.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
