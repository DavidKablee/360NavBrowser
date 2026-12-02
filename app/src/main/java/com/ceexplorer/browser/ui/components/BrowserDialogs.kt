package com.ceexplorer.browser.ui.components

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ceexplorer.browser.data.HistoryEntry
import com.ceexplorer.browser.data.SitePermission
import com.ceexplorer.browser.data.Tab
import com.ceexplorer.browser.data.TabGroupColors
import com.ceexplorer.browser.data.displayHost
import com.ceexplorer.browser.viewmodel.BrowserViewModel
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Activity
import com.composables.icons.lucide.Cookie
import com.composables.icons.lucide.Shield
import com.composables.icons.lucide.History
import com.composables.icons.lucide.Info
import com.composables.icons.lucide.Lock
import com.composables.icons.lucide.LockOpen
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.PanelTop
import com.composables.icons.lucide.SlidersHorizontal

@Composable
fun NewTabGroupDialog(
    defaultTitle: String,
    onDone: (name: String, colorIndex: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(TextFieldValue(defaultTitle, TextRange(0, defaultTitle.length))) }
    var colorIndex by remember { mutableStateOf(0) }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("New tab group") },
        text = {
            Column {
                Text(
                    "Group tabs together to keep them organized.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 20.dp)
                        .focusRequester(focusRequester)
                )
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TabGroupColors.indices.chunked(5).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { index ->
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .then(
                                            if (index == colorIndex) {
                                                Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                            } else Modifier
                                        )
                                        .clickable { colorIndex = index },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        Modifier
                                            .size(30.dp)
                                            .background(Color(TabGroupColors[index]), CircleShape)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onDone(title.text.trim().ifBlank { defaultTitle }, colorIndex) }) { Text("Done") }
        }
    )
}

private val DeleteRanges = listOf(
    "Last 15 minutes" to 15L * 60_000,
    "Last hour" to 60L * 60_000,
    "Last 24 hours" to 24L * 60 * 60_000,
    "Last 7 days" to 7L * 24 * 60 * 60_000,
    "Last 4 weeks" to 28L * 24 * 60 * 60_000,
    "All time" to -1L
)

@Composable
fun DeleteBrowsingDataDialog(
    viewModel: BrowserViewModel,
    history: List<HistoryEntry>,
    tabs: List<Tab>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var rangeIndex by remember { mutableStateOf(0) }
    var rangeMenu by remember { mutableStateOf(false) }
    var clearHistory by remember { mutableStateOf(true) }
    var clearTabs by remember { mutableStateOf(true) }
    // Cookies can't be cleared by age, so with a limited range they are only removed if asked for.
    var cookiesChoice by remember { mutableStateOf<Boolean?>(null) }
    var clearPermissions by remember { mutableStateOf(false) }
    var clearDownloads by remember { mutableStateOf(false) }
    var moreOptions by remember { mutableStateOf(false) }

    val span = DeleteRanges[rangeIndex].second
    val clearCookies = cookiesChoice ?: (span < 0)
    val cutoff = if (span < 0) 0L else System.currentTimeMillis() - span
    val inRange = history.filter { it.visitedAt >= cutoff }
    val hosts = inRange.map { displayHost(it.url) }.distinct()
    val historySummary = when {
        hosts.isEmpty() -> "No browsing history"
        hosts.size == 1 -> hosts[0]
        else -> "${hosts[0]} + ${hosts.size - 1} ${if (hosts.size == 2) "site" else "sites"}"
    }
    val tabCount = tabs.count { it.lastAccessedAt >= cutoff }
    val tabSummary = when (tabCount) {
        0 -> "No tabs on this device"
        1 -> "1 tab on this device"
        else -> "$tabCount tabs on this device"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Delete browsing data") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Time range", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Box {
                        Row(
                            modifier = Modifier.clickable { rangeMenu = true }.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(DeleteRanges[rangeIndex].first, style = MaterialTheme.typography.bodyLarge)
                            Icon(Lucide.ChevronDown, contentDescription = null, modifier = Modifier.padding(start = 12.dp).size(18.dp))
                        }
                        DropdownMenu(expanded = rangeMenu, onDismissRequest = { rangeMenu = false }) {
                            DeleteRanges.forEachIndexed { i, (label, _) ->
                                DropdownMenuItem(text = { Text(label) }, onClick = { rangeIndex = i; cookiesChoice = null; rangeMenu = false })
                            }
                        }
                    }
                }
                DataRow(Lucide.History, historySummary, null, clearHistory) { clearHistory = !clearHistory }
                DataRow(Lucide.PanelTop, tabSummary, null, clearTabs) { clearTabs = !clearTabs }
                DataRow(Lucide.Cookie, "Cookies, cache, and other site data", if (span < 0) null else "Removes all of it, not just this time range", clearCookies) { cookiesChoice = !clearCookies }
                if (moreOptions) {
                    DataRow(Lucide.SlidersHorizontal, "Site permissions", null, clearPermissions) { clearPermissions = !clearPermissions }
                    DataRow(Lucide.History, "Download history", null, clearDownloads) { clearDownloads = !clearDownloads }
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth().clickable { moreOptions = !moreOptions }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("More options", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        Icon(if (moreOptions) Lucide.ChevronDown else Lucide.ChevronRight, contentDescription = null)
                    }
                }
                Text(
                    "Your bookmarks and saved passwords won't be deleted.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        confirmButton = {
            Button(onClick = {
                if (clearHistory) viewModel.clearHistorySince(cutoff)
                if (clearTabs) viewModel.closeTabsSince(cutoff)
                if (clearHistory) com.ceexplorer.browser.web.SiteIcons.clear(context)
                if (clearCookies) com.ceexplorer.browser.web.BrowsingData.clearSiteData(context)
                if (clearPermissions) viewModel.clearAllSitePermissions()
                if (clearDownloads) viewModel.clearFinishedDownloads()
                Toast.makeText(context, "Browsing data deleted", Toast.LENGTH_SHORT).show()
                onDismiss()
            }) { Text("Delete data") }
        }
    )
}

@Composable
private fun DataRow(icon: ImageVector, title: String, subtitle: String?, checked: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .then(
                    if (checked) Modifier.background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                    else Modifier.border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = if (checked) "Selected" else "Not selected",
                tint = if (checked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Column(modifier = Modifier.padding(start = 20.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun relativeTime(thenMs: Long): String {
    val minutes = (System.currentTimeMillis() - thenMs) / 60_000
    return when {
        minutes < 1 -> "just now"
        minutes < 60 -> "$minutes ${if (minutes == 1L) "minute" else "minutes"} ago"
        minutes < 24 * 60 -> "${minutes / 60} ${if (minutes / 60 == 1L) "hour" else "hours"} ago"
        else -> "${minutes / (24 * 60)} ${if (minutes / (24 * 60) == 1L) "day" else "days"} ago"
    }
}

/** Chrome's site info sheet: slides from the top with connection, cookies, permissions, last visit and about rows. */
@Composable
fun SiteInfoPanel(
    tab: Tab,
    history: List<HistoryEntry>,
    permissions: List<SitePermission>,
    onClearSiteData: () -> Unit,
    onShowPermissions: () -> Unit,
    onShowHistory: () -> Unit,
    onAboutPage: () -> Unit,
    onDismiss: () -> Unit,
    blockingEnabled: Boolean = true,
    onToggleBlocking: () -> Unit = {},
    onCustomize: () -> Unit = {},
    onShowPrivacyDashboard: () -> Unit = {}
) {
    val host = displayHost(tab.url)
    var confirmClear by remember { mutableStateOf(false) }
    val lastVisit = history
        .filter { displayHost(it.url) == host }
        .sortedByDescending { it.visitedAt }
        .getOrNull(1)
    val permissionSummary = if (permissions.isEmpty()) {
        "No site-specific permissions"
    } else {
        permissions.joinToString { "${it.resource.label} ${if (it.granted) "allowed" else "blocked"}" }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
            contentAlignment = Alignment.TopCenter
        ) {
            Surface(
                shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            ) {
                Column(modifier = Modifier.statusBarsPadding().padding(bottom = 16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FaviconChip(host = host, label = host, size = 32.dp)
                        Text(host, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 12.dp))
                    }
                    InfoRow(
                        icon = if (tab.isSecure) Lucide.Lock else Lucide.LockOpen,
                        title = if (tab.isSecure) "Connection is secure" else "Connection is not secure",
                        subtitle = null,
                        onClick = null,
                        showDivider = false
                    )
                    InfoRow(
                        Lucide.Shield,
                        if (!blockingEnabled) "Ad and tracker blocking is off here"
                        else if (tab.blockedCount == 0) "No ads or trackers blocked yet"
                        else "${tab.blockedCount} ads and trackers blocked on this page",
                        if (blockingEnabled) "Tap to turn blocking off for this site" else "Tap to turn blocking back on",
                        onClick = onToggleBlocking
                    )
                    InfoRow(Lucide.Activity, "Privacy dashboard", "Totals, filter lists and HTTPS-only mode", onShowPrivacyDashboard)
                    InfoRow(Lucide.SlidersHorizontal, "Customise this site", "Desktop site, dark pages, scripts and custom CSS", onCustomize)
                    InfoRow(Lucide.Cookie, "Cookies and site data", null, onClick = { confirmClear = true })
                    InfoRow(Lucide.SlidersHorizontal, "Permissions", permissionSummary, onShowPermissions)
                    if (lastVisit != null) {
                        InfoRow(Lucide.History, "Last visited ${relativeTime(lastVisit.visitedAt)}", null, onShowHistory)
                    }
                    InfoRow(Lucide.Info, "About this page", "Learn about its source and topic", onAboutPage)
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Delete cookies and site data?") },
            text = { Text("This signs you out of $host and removes its stored data.") },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
            confirmButton = {
                Button(onClick = { confirmClear = false; onClearSiteData(); onDismiss() }) { Text("Delete") }
            }
        )
    }
}

@Composable
private fun InfoRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    onClick: (() -> Unit)?,
    showDivider: Boolean = true
) {
    Column {
        if (showDivider) HorizontalDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(horizontal = 22.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(30.dp))
            Column {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
