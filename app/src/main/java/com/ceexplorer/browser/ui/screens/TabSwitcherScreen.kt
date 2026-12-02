package com.ceexplorer.browser.ui.screens

import com.ceexplorer.browser.ui.components.LockScreen
import com.ceexplorer.browser.security.requestBiometricAuth
import com.ceexplorer.browser.security.PrivacyLock
import androidx.fragment.app.FragmentActivity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import com.ceexplorer.browser.ui.components.IncognitoAccent
import com.ceexplorer.browser.ui.components.IncognitoBottom
import com.ceexplorer.browser.ui.components.IncognitoText
import com.ceexplorer.browser.ui.components.IncognitoTop
import com.composables.icons.lucide.VenetianMask
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import com.ceexplorer.browser.data.TabGroupColors
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import com.ceexplorer.browser.ui.components.glass
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ceexplorer.browser.data.displayHost
import com.ceexplorer.browser.ui.components.TabCard
import com.ceexplorer.browser.viewmodel.BrowserViewModel
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.X

private data class GroupKey(val label: String, val color: Long?)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun TabSwitcherScreen(viewModel: BrowserViewModel, onBack: () -> Unit, onShowInactiveTabs: () -> Unit) {
    val tabs by viewModel.tabs.collectAsStateWithLifecycle()
    val activeTabId by viewModel.activeTabId.collectAsStateWithLifecycle()
    val tabGroups by viewModel.tabGroups.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var showIncognito by remember { mutableStateOf(tabs.firstOrNull { it.id == activeTabId }?.isIncognito == true) }
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    // The incognito list itself shows addresses, so it sits behind the same lock as the pages.
    val incognitoLocked = showIncognito && settings.biometricLockIncognito && !PrivacyLock.incognitoUnlocked

    val now = remember { System.currentTimeMillis() }
    val (activeTabs, inactiveTabs) = remember(tabs, now) {
        tabs.partition { !it.isInactive(now) }
    }

    val matchingTabs = remember(activeTabs, query) {
        if (query.isBlank()) activeTabs else activeTabs.filter {
            it.displayTitle.contains(query, ignoreCase = true) || it.url.contains(query, ignoreCase = true)
        }
    }
    val (incognitoTabs, filteredTabs) = remember(matchingTabs) { matchingTabs.partition { it.isIncognito } }
    // Tabs placed in a named group (via the overflow menu's "Add tab to new
    // group") are bucketed by that name; everything else falls back to
    // grouping by host so a growing tab count (8-10+) stays scannable.
    val grouped = remember(filteredTabs, tabGroups) {
        filteredTabs.groupBy { tab ->
            val group = tab.groupId?.let { tabGroups[it] }
            when {
                group != null -> GroupKey(group.name, TabGroupColors[group.colorIndex.coerceIn(0, TabGroupColors.lastIndex)])
                tab.isHome -> GroupKey("New tabs", null)
                else -> GroupKey(displayHost(tab.url), null)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val n = tabs.count { it.isIncognito == showIncognito }
                    Text(if (showIncognito) "$n incognito ${if (n == 1) "tab" else "tabs"}" else if (n == 1) "1 tab" else "$n tabs")
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Lucide.ArrowLeft, contentDescription = "Back")
                    }
                },
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            if (!incognitoLocked) FloatingActionButton(
                onClick = { viewModel.addTab(isIncognito = showIncognito); onBack() },
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(Lucide.Plus, contentDescription = "New tab")
            }
        }
    ) { padding ->
        if (incognitoLocked) {
            val activity = LocalContext.current as? FragmentActivity
            LockScreen(
                title = "Incognito tabs are locked",
                onUnlock = {
                    if (activity != null) requestBiometricAuth(activity, "Unlock incognito", onSuccess = { PrivacyLock.incognitoUnlocked = true })
                },
                modifier = Modifier.padding(padding),
                otherLabel = "Show normal tabs",
                onOther = { showIncognito = false }
            )
        } else LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 12.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "mode_tabs") {
                ModeTabs(
                    incognito = showIncognito,
                    normalCount = tabs.count { !it.isIncognito },
                    incognitoCount = tabs.count { it.isIncognito },
                    onSelect = { showIncognito = it; query = "" }
                )
            }
            if (!showIncognito && tabs.count { !it.isIncognito } > 3) {
                item(key = "search") {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search tabs") },
                        singleLine = true,
                        leadingIcon = { Icon(Lucide.Search, contentDescription = null) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Lucide.X, contentDescription = "Clear")
                                }
                            }
                        },
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth().glass(androidx.compose.foundation.shape.RoundedCornerShape(50)),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                            unfocusedBorderColor = androidx.compose.ui.graphics.Color.Transparent
                        )
                    )
                }
            }
            if (!showIncognito && query.isNotBlank() && matchingTabs.isEmpty()) {
                item(key = "no_match") {
                    Text(
                        "No open tabs match \"$query\"",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
            (if (showIncognito) emptyMap() else grouped).entries.forEachIndexed { groupIndex, (key, groupTabs) ->
                if (grouped.size > 1 || key.color != null) {
                    stickyHeader(key = "header_$groupIndex") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.background)
                                .padding(top = 12.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (key.color != null) {
                                Box(
                                    Modifier
                                        .padding(end = 8.dp)
                                        .size(12.dp)
                                        .background(Color(key.color), CircleShape)
                                )
                            }
                            Text(
                                text = "${key.label} (${groupTabs.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                items(groupTabs.chunked(2), key = { "row_${groupIndex}_${it.first().id}" }) { pair ->
                    TabRow(pair, activeTabId, viewModel, onBack)
                }
            }
            if (showIncognito) {
                item(key = "incognito_header") { IncognitoBanner(incognitoTabs.size) }
                if (incognitoTabs.isEmpty()) {
                    item(key = "incognito_empty") {
                        Text(
                            "No incognito tabs open",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
                items(incognitoTabs.chunked(2), key = { "inc_${it.first().id}" }) { pair ->
                    TabRow(pair, activeTabId, viewModel, onBack)
                }
            }
            if (!showIncognito && inactiveTabs.isNotEmpty()) {
                item(key = "inactive") {
                    Surface(
                        onClick = onShowInactiveTabs,
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
                        color = androidx.compose.ui.graphics.Color.Transparent,
                        modifier = Modifier.fillMaxWidth().glass(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (inactiveTabs.size == 1) "1 inactive tab" else "${inactiveTabs.size} inactive tabs",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Icon(Lucide.ChevronRight, contentDescription = null)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabRow(pair: List<com.ceexplorer.browser.data.Tab>, activeTabId: Long, viewModel: BrowserViewModel, onBack: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        pair.forEach { tab ->
            TabCard(
                tab = tab,
                isActive = tab.id == activeTabId,
                onSelect = { viewModel.switchToTab(tab.id); onBack() },
                onClose = { viewModel.closeTab(tab.id) },
                modifier = Modifier.weight(1f)
            )
        }
        if (pair.size == 1) Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun IncognitoBanner(count: Int, modifier: Modifier = Modifier) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(IncognitoTop, IncognitoBottom)), shape)
            .border(1.dp, IncognitoAccent.copy(alpha = 0.5f), shape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Lucide.VenetianMask, contentDescription = null, tint = IncognitoAccent, modifier = Modifier.size(26.dp))
        androidx.compose.foundation.layout.Column(Modifier.padding(start = 12.dp)) {
            Text(
                "Incognito · $count",
                style = MaterialTheme.typography.titleMedium,
                color = IncognitoText
            )
            Text(
                "Private tabs. History, cookies and form data aren't saved.",
                style = MaterialTheme.typography.bodySmall,
                color = IncognitoText.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
private fun ModeTabs(incognito: Boolean, normalCount: Int, incognitoCount: Int, onSelect: (Boolean) -> Unit) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(50)
    Row(Modifier.fillMaxWidth().glass(shape).padding(4.dp)) {
        @Composable
        fun Segment(label: String, selected: Boolean, isIncog: Boolean, modifier: Modifier) {
            val bg = when {
                !selected -> Color.Transparent
                isIncog -> IncognitoTop
                else -> MaterialTheme.colorScheme.primary
            }
            val fg = when {
                selected && isIncog -> IncognitoText
                selected -> MaterialTheme.colorScheme.onPrimary
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Row(
                modifier.clip(shape).background(bg, shape)
                    .then(if (selected && isIncog) Modifier.border(1.dp, IncognitoAccent.copy(alpha = 0.6f), shape) else Modifier)
                    .clickable { onSelect(isIncog) }.padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isIncog) Icon(Lucide.VenetianMask, null, tint = if (selected) IncognitoAccent else fg, modifier = Modifier.size(18.dp).padding(end = 0.dp))
                Text(label, color = fg, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = if (isIncog) 6.dp else 0.dp))
            }
        }
        Segment("Tabs · $normalCount", !incognito, false, Modifier.weight(1f))
        Segment("Incognito · $incognitoCount", incognito, true, Modifier.weight(1f))
    }
}
