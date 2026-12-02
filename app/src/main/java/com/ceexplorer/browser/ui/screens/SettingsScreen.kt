package com.ceexplorer.browser.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.ceexplorer.browser.ui.components.glass
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ceexplorer.browser.viewmodel.BrowserViewModel
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import com.ceexplorer.browser.ui.components.AccentIcon
import com.ceexplorer.browser.ui.components.SettingsHeader
import com.ceexplorer.browser.ui.theme.Accent
import com.composables.icons.lucide.Accessibility
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Bell
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.CircleCheck
import com.composables.icons.lucide.Compass
import com.composables.icons.lucide.Database
import com.composables.icons.lucide.Download
import com.composables.icons.lucide.Globe
import com.composables.icons.lucide.Hand
import com.composables.icons.lucide.House
import com.composables.icons.lucide.Info
import com.composables.icons.lucide.KeyRound
import com.composables.icons.lucide.Languages
import com.composables.icons.lucide.Save
import com.composables.icons.lucide.Baby
import com.composables.icons.lucide.Layers
import com.composables.icons.lucide.LifeBuoy
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Monitor
import com.composables.icons.lucide.Palette
import com.composables.icons.lucide.PanelTop
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.Sparkles
import com.composables.icons.lucide.Shield

private class SettingsItem(
    val title: String,
    val icon: ImageVector,
    val accent: Accent,
    val summary: String? = null,
    val value: String? = null,
    val keywords: String = "",
    val onClick: () -> Unit
)

private class SettingsGroupSpec(val title: String, val items: List<SettingsItem>)

/** Settings: large title, search pill, then five themed groups of rows — each with a coloured icon chip. */
@Composable
fun SettingsScreen(
    viewModel: BrowserViewModel,
    onBack: () -> Unit,
    onShowSearchEngine: () -> Unit,
    onShowAddressBar: () -> Unit,
    onShowPrivacySecurity: () -> Unit,
    onShowSafetyCheck: () -> Unit,
    onShowAutofillPasswords: () -> Unit,
    onShowTabsAndGroups: () -> Unit,
    onShowHomepage: () -> Unit,
    onShowAppearance: () -> Unit,
    onShowAccessibility: () -> Unit,
    onShowPageDisplay: () -> Unit,
    onShowGestures: () -> Unit,
    onShowSiteSettings: () -> Unit,
    onShowDownloads: () -> Unit,
    onShowData: () -> Unit,
    onShowAbout: () -> Unit,
    onShowHelp: () -> Unit,
    onShowTour: () -> Unit,
    onShowSafeBrowsing: () -> Unit,
    onShowSavedPages: () -> Unit
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    val versionName = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() }

    fun openSystem(intent: Intent) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, "Couldn't open that system screen", Toast.LENGTH_SHORT).show()
        }
    }

    val groups = listOf(
        SettingsGroupSpec("Browsing", listOf(
            SettingsItem("Search engine", Lucide.Search, Accent.Blue, "Used by the address bar", settings.searchEngine.label, "google bing duckduckgo 360search", onShowSearchEngine),
            SettingsItem("Homepage", Lucide.House, Accent.Indigo, "What new tabs and the home button open", if (settings.homepageUrl.isNotBlank()) "On" else "Off", "home page url", onShowHomepage),
            SettingsItem("Tabs and tab groups", Lucide.Layers, Accent.Violet, "Groups, recent and closed tabs", null, "groups recent closed", onShowTabsAndGroups),
            SettingsItem("Downloads", Lucide.Download, Accent.Green, "Files you've saved", null, "files", onShowDownloads),
            SettingsItem("Saved pages", Lucide.Save, Accent.Teal, "Pages you can read offline", null, "offline saved pages mht archive", onShowSavedPages)
        )),
        SettingsGroupSpec("Privacy and safety", listOf(
            SettingsItem("Privacy and security", Lucide.Shield, Accent.Teal, "Cookies, tracking, ad blocking, locks", null, "cookies javascript biometric lock incognito ad block tracker https dashboard userscript script blocker proxy", onShowPrivacySecurity),
            SettingsItem("Safe Browsing", Lucide.Baby, Accent.Orange, "Block adult sites and force SafeSearch", if (settings.safeBrowsingEnabled) "On" else "Off", "adult family parental kids child porn safesearch pin", onShowSafeBrowsing),
            SettingsItem("Safety check", Lucide.CircleCheck, Accent.Green, "Weak passwords and risky permissions", null, "passwords weak reused permissions", onShowSafetyCheck),
            SettingsItem("Site settings", Lucide.Globe, Accent.Cyan, "Camera, microphone, location and more", null, "permissions camera microphone location", onShowSiteSettings),
            SettingsItem("Autofill and passwords", Lucide.KeyRound, Accent.Amber, "Passwords, cards, addresses, IDs", null, "payment cards addresses identity", onShowAutofillPasswords)
        )),
        SettingsGroupSpec("Look and feel", listOf(
            SettingsItem("Appearance", Lucide.Palette, Accent.Pink, "Light or dark, plus colour themes", settings.colorTheme.label, "theme dark light colour color accent", onShowAppearance),
            SettingsItem("Address bar", Lucide.PanelTop, Accent.Indigo, "Position and toolbar shortcut", settings.addressBarPosition.label, "top bottom toolbar shortcut", onShowAddressBar),
            SettingsItem("Page display", Lucide.Monitor, Accent.Cyan, "Desktop site, dark pages, zoom, data saver", null, "desktop darken force zoom data saver", onShowPageDisplay),
            SettingsItem("Accessibility", Lucide.Accessibility, Accent.Blue, "Text size and zoom", null, "zoom text size", onShowAccessibility),
            SettingsItem("Gestures", Lucide.Hand, Accent.Orange, "Swipe actions", null, "swipe bottom", onShowGestures)
        )),
        SettingsGroupSpec("System", listOf(
            SettingsItem("Default browser", Lucide.Compass, Accent.Blue, "Open links with 360Nav Browser", null, "set default") { openDefaultBrowserSettings(context) },
            SettingsItem("Notifications", Lucide.Bell, Accent.Red, "Alerts from websites, downloads and announcements", null, "alerts") {
                openSystem(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
            },
            SettingsItem("Data", Lucide.Database, Accent.Slate, "Back up, export and import", null, "backup export import", onShowData)
        )),
        SettingsGroupSpec("About", listOf(
            SettingsItem("App tour", Lucide.Sparkles, Accent.Pink, "Replay the welcome walkthrough", null, "onboarding intro tutorial welcome tour guide", onShowTour),
            SettingsItem("Help and feedback", Lucide.LifeBuoy, Accent.Orange, "Guides and contact", null, "support contact help", onShowHelp),
            SettingsItem("About 360Nav Browser", Lucide.Info, Accent.Slate, null, versionName, "version", onShowAbout)
        ))
    )

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 12.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) { Icon(Lucide.ArrowLeft, contentDescription = "Back") }
                Text(
                    "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f).padding(start = 8.dp)
                )
            }
            TextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search settings") },
                leadingIcon = { Icon(Lucide.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(50),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).glass(RoundedCornerShape(50))
            )

            Column(modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                if (query.isBlank()) {
                    groups.forEach { SettingsGroup(it.title, it.items) }
                } else {
                    val matches = groups.flatMap { it.items }.filter {
                        it.title.contains(query, ignoreCase = true) || it.keywords.contains(query, ignoreCase = true)
                    }
                    if (matches.isEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                            Text("No settings found", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        SettingsGroup(null, matches)
                    }
                }
                Box(Modifier.navigationBarsPadding().padding(bottom = 32.dp))
            }
        }
    }
}

@Composable
private fun SettingsGroup(title: String?, items: List<SettingsItem>) {
    Column(modifier = Modifier.padding(top = 12.dp, bottom = 8.dp)) {
        if (title != null) SettingsHeader(title)
        val shape = RoundedCornerShape(24.dp)
        Column(modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().glass(shape).clip(shape)) {
            items.forEachIndexed { index, item ->
                SettingsRow(item)
                if (index != items.lastIndex) {
                    Box(
                        Modifier
                            .padding(start = 70.dp)
                            .fillMaxWidth()
                            .height(0.8.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsRow(item: SettingsItem) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = item.onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AccentIcon(item.icon, item.accent, size = 40.dp)
        Column(modifier = Modifier.weight(1f).padding(start = 14.dp, end = 8.dp)) {
            Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
            if (item.summary != null) {
                Text(
                    item.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (item.value != null) {
            Text(
                item.value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.padding(end = 4.dp)
            )
        }
        Icon(
            Lucide.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.size(18.dp)
        )
    }
}

internal fun openDefaultBrowserSettings(context: android.content.Context) {
    try {
        context.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
    } catch (e: ActivityNotFoundException) {
        try {
            context.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null)
                )
            )
        } catch (e2: ActivityNotFoundException) {
            Toast.makeText(context, "Couldn't open default app settings", Toast.LENGTH_SHORT).show()
        }
    }
}
