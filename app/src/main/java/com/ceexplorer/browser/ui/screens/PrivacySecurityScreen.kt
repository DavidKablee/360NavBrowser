package com.ceexplorer.browser.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.ceexplorer.browser.ui.components.ChromeTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ceexplorer.browser.ui.components.SettingsIcon
import com.ceexplorer.browser.ui.components.SettingsRowColor
import com.ceexplorer.browser.ui.components.SettingsSection
import com.ceexplorer.browser.viewmodel.BrowserViewModel
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Code
import com.composables.icons.lucide.Database
import com.composables.icons.lucide.FingerprintPattern
import com.composables.icons.lucide.Lock
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Shield
import com.composables.icons.lucide.ShieldBan
import com.composables.icons.lucide.TextCursorInput
import com.composables.icons.lucide.Trash2

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacySecurityScreen(
    viewModel: BrowserViewModel,
    onBack: () -> Unit,
    onShowSitePermissions: () -> Unit,
    onShowPrivacyDashboard: () -> Unit = {},
    onShowUserScripts: () -> Unit = {},
    onShowProxy: () -> Unit = {}
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    var showClearDataDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            ChromeTopAppBar(
                title = { Text("Privacy and security") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Lucide.ArrowLeft, contentDescription = "Back") }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            SettingsSection(title = "Privacy") {
                ListItem(
                    headlineContent = { Text("Privacy dashboard") },
                    supportingContent = { Text("What's been blocked, filter lists and HTTPS-only mode") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    modifier = Modifier.clickable(onClick = onShowPrivacyDashboard)
                )
                ListItem(
                    headlineContent = { Text("Userscripts") },
                    supportingContent = { Text("Install small scripts that customise the sites you visit") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    modifier = Modifier.clickable(onClick = onShowUserScripts)
                )
                ListItem(
                    headlineContent = { Text("Proxy") },
                    supportingContent = { Text(settings.proxyMode.label) },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    modifier = Modifier.clickable(onClick = onShowProxy)
                )
                ListItem(
                    headlineContent = { Text("Send a \"Do Not Track\" request") },
                    supportingContent = { Text("Adds DNT and Global Privacy Control signals to the pages you open. Sites may ignore it") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    trailingContent = {
                        Switch(
                            checked = settings.doNotTrackEnabled,
                            onCheckedChange = { viewModel.updateSettings { s -> s.copy(doNotTrackEnabled = it) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary)
                        )
                    }
                )
                ListItem(
                    headlineContent = { Text("Clear browsing data") },
                    supportingContent = { Text("Delete history, recently closed tabs, cookies, cache and site data") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    modifier = Modifier.clickable { showClearDataDialog = true }
                )
                ListItem(
                    headlineContent = { Text("Enable JavaScript") },
                    supportingContent = { Text("Most sites require this to work correctly") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    trailingContent = {
                        Switch(
                            checked = settings.javaScriptEnabled,
                            onCheckedChange = { viewModel.updateSettings { s -> s.copy(javaScriptEnabled = it) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary)
                        )
                    }
                )
                ListItem(
                    headlineContent = { Text("Block ads & trackers") },
                    supportingContent = { Text("Filter lists, pop-under networks and tracker hiding. Details in the privacy dashboard") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    trailingContent = {
                        Switch(
                            checked = settings.adBlockEnabled,
                            onCheckedChange = { viewModel.updateSettings { s -> s.copy(adBlockEnabled = it) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary)
                        )
                    }
                )
                ListItem(
                    headlineContent = { Text("Block pop-ups") },
                    supportingContent = { Text("Stops sites opening new windows on their own. You'll be asked before one opens") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    trailingContent = {
                        Switch(
                            checked = settings.popupBlockerEnabled,
                            onCheckedChange = { viewModel.updateSettings { s -> s.copy(popupBlockerEnabled = it) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary)
                        )
                    }
                )
                ListItem(
                    headlineContent = { Text("Block redirects") },
                    supportingContent = { Text("Stops pages sending you to another site you didn't tap. You'll be asked before it happens") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    trailingContent = {
                        Switch(
                            checked = settings.redirectBlockerEnabled,
                            onCheckedChange = { viewModel.updateSettings { s -> s.copy(redirectBlockerEnabled = it) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary)
                        )
                    }
                )
                ListItem(
                    headlineContent = { Text("Autofill forms") },
                    supportingContent = { Text("Offers your saved passwords, cards, addresses and IDs on web pages, and lets Android's autofill service work there") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    trailingContent = {
                        Switch(
                            checked = settings.autofillEnabled,
                            onCheckedChange = { viewModel.updateSettings { s -> s.copy(autofillEnabled = it) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary)
                        )
                    }
                )
                ListItem(
                    headlineContent = { Text("Site settings") },
                    supportingContent = { Text("Camera, microphone, location and other per-site permissions") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    modifier = Modifier.clickable(onClick = onShowSitePermissions)
                )
                ListItem(
                    headlineContent = { Text("Clear data on exit") },
                    supportingContent = { Text("Clears history, open tabs, cookies, cache and site data when the app closes, or the next time it opens if Android closed it") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    trailingContent = {
                        Switch(
                            checked = settings.clearDataOnExit,
                            onCheckedChange = { viewModel.updateSettings { s -> s.copy(clearDataOnExit = it) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary)
                        )
                    }
                )
            }

            SettingsSection(title = "Security") {
                ListItem(
                    headlineContent = { Text("Lock app with biometrics") },
                    supportingContent = { Text("Require fingerprint, face, or device PIN to open the app, and again when you come back to it") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    trailingContent = {
                        Switch(
                            checked = settings.biometricLockApp,
                            onCheckedChange = { viewModel.updateSettings { s -> s.copy(biometricLockApp = it) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary)
                        )
                    }
                )
                ListItem(
                    headlineContent = { Text("Lock incognito tabs") },
                    supportingContent = { Text("Require your fingerprint, face or screen lock to see incognito tabs") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    trailingContent = {
                        Switch(
                            checked = settings.biometricLockIncognito,
                            onCheckedChange = { viewModel.updateSettings { s -> s.copy(biometricLockIncognito = it) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary)
                        )
                    }
                )
            }
        }
    }

    if (showClearDataDialog) {
        AlertDialog(
            onDismissRequest = { showClearDataDialog = false },
            shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
            title = { Text("Clear browsing data?") },
            text = { Text("This will clear your history, recently closed tabs, cookies, cache and site data. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearHistory()
                    viewModel.clearRecentlyClosedTabs()
                    com.ceexplorer.browser.web.BrowsingData.clearSiteData(context)
                    showClearDataDialog = false
                }) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDataDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
