package com.ceexplorer.browser.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.ceexplorer.browser.ui.components.SettingsSection

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.ceexplorer.browser.ui.components.ChromeTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ceexplorer.browser.data.SitePermission
import com.ceexplorer.browser.data.SitePermissionResource
import com.ceexplorer.browser.viewmodel.BrowserViewModel
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Bell
import com.composables.icons.lucide.ExternalLink
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.MapPin
import com.composables.icons.lucide.Mic
import com.composables.icons.lucide.Shield
import com.composables.icons.lucide.Video
import com.composables.icons.lucide.X

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SitePermissionsScreen(viewModel: BrowserViewModel, onBack: () -> Unit) {
    val permissions by viewModel.sitePermissions.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            ChromeTopAppBar(
                title = { Text("Site permissions") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Lucide.ArrowLeft, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        val settings by viewModel.settings.collectAsStateWithLifecycle()
        Column(
            modifier = Modifier.fillMaxSize().padding(padding)
                .verticalScroll(androidx.compose.foundation.rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(20.dp)
        ) {
            SettingsSection(title = "Permissions") {
                ListItem(
                    headlineContent = { Text("Pop-ups") },
                    supportingContent = { Text(if (settings.popupBlockerEnabled) "Blocked (recommended)" else "Sites can open pop-ups") },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    trailingContent = {
                        Switch(
                            checked = settings.popupBlockerEnabled,
                            onCheckedChange = { viewModel.updateSettings { s -> s.copy(popupBlockerEnabled = it) } }
                        )
                    }
                )
                ListItem(
                    headlineContent = { Text("Redirects") },
                    supportingContent = { Text(if (settings.redirectBlockerEnabled) "Blocked (recommended)" else "Sites can redirect you") },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    trailingContent = {
                        Switch(
                            checked = settings.redirectBlockerEnabled,
                            onCheckedChange = { viewModel.updateSettings { s -> s.copy(redirectBlockerEnabled = it) } }
                        )
                    }
                )
                ListItem(
                    headlineContent = { Text("Notifications") },
                    supportingContent = { Text(if (settings.webNotificationsEnabled) "Sites ask first. They only show while their page is open" else "Sites can't send notifications") },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    trailingContent = {
                        Switch(
                            checked = settings.webNotificationsEnabled,
                            onCheckedChange = { viewModel.updateSettings { s -> s.copy(webNotificationsEnabled = it) } }
                        )
                    }
                )
                listOf("Camera", "Microphone", "Location").forEach { name ->
                    ListItem(
                        headlineContent = { Text(name) },
                        supportingContent = { Text("Sites ask first") },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                    )
                }
            }

            val customised by viewModel.siteSettings.collectAsStateWithLifecycle()
            if (customised.isNotEmpty()) {
                SettingsSection(title = "Customised sites") {
                    customised.values.sortedBy { it.host }.forEach { site ->
                        ListItem(
                            headlineContent = { Text(site.host) },
                            supportingContent = { Text(site.summary) },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            trailingContent = {
                                IconButton(onClick = { viewModel.resetSiteSettings(site.host) }) {
                                    Icon(Lucide.X, contentDescription = "Reset ${site.host}")
                                }
                            }
                        )
                    }
                }
            }

            val grouped = permissions.groupBy { it.origin }
            SettingsSection(title = "Sites you've decided on") {
                if (grouped.isEmpty()) {
                    Text(
                        "Nothing yet. When a site asks for the camera, microphone or location, or you allow its pop-ups, it shows up here.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                    )
                }
                grouped.forEach { (origin, entries) ->
                    Text(
                        text = origin,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 20.dp, top = 8.dp)
                    )
                    entries.forEach { permission ->
                        PermissionRow(
                            permission = permission,
                            onRemove = { viewModel.removeSitePermission(permission.origin, permission.resource) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(permission: SitePermission, onRemove: () -> Unit) {
    ListItem(
        headlineContent = { Text(permission.resource.label) },
        supportingContent = { Text(if (permission.granted) "Allowed" else "Blocked") },
        leadingContent = {
            Icon(
                permission.resource.icon(),
                contentDescription = null,
                tint = if (permission.granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
        trailingContent = {
            IconButton(onClick = onRemove) {
                Icon(Lucide.X, contentDescription = "Forget decision")
            }
        }
    )
}

private fun SitePermissionResource.icon() = when (this) {
    SitePermissionResource.CAMERA -> Lucide.Video
    SitePermissionResource.MICROPHONE -> Lucide.Mic
    SitePermissionResource.LOCATION -> Lucide.MapPin
    SitePermissionResource.NOTIFICATIONS -> Lucide.Bell
    SitePermissionResource.POPUPS -> Lucide.ExternalLink
}
