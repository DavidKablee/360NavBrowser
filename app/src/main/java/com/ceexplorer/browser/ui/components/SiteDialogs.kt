package com.ceexplorer.browser.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ceexplorer.browser.data.DarkOverride
import com.ceexplorer.browser.data.SiteSettings
import com.ceexplorer.browser.data.SniffedMedia
import com.composables.icons.lucide.Copy
import com.composables.icons.lucide.Download
import com.composables.icons.lucide.ExternalLink
import com.composables.icons.lucide.Film
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Music

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
        trailingContent = { Switch(checked = checked, onCheckedChange = onChange) }
    )
}

/** Per-site overrides: blocking, desktop layout, dark pages, userscripts and your own CSS. */
@Composable
fun SiteCustomizeDialog(host: String, initial: SiteSettings, onSave: (SiteSettings) -> Unit, onDismiss: () -> Unit) {
    var draft by remember(initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Customise $host") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                SwitchRow("Block ads and trackers", "Turn off if this site breaks", draft.blockingEnabled) { draft = draft.copy(blockingEnabled = it) }
                SwitchRow("Desktop site", "Always request the desktop version here", draft.desktopSite) { draft = draft.copy(desktopSite = it) }
                SwitchRow("Run userscripts", "Allow your installed scripts on this site", draft.userScriptsEnabled) { draft = draft.copy(userScriptsEnabled = it) }
                Text("Dark pages", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 16.dp)) {
                    DarkOverride.entries.forEach { option ->
                        FilterChip(
                            selected = draft.dark == option,
                            onClick = { draft = draft.copy(dark = option) },
                            label = { Text(option.label) }
                        )
                    }
                }
                Text("Custom CSS", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp))
                OutlinedTextField(
                    value = draft.customCss,
                    onValueChange = { draft = draft.copy(customCss = it) },
                    placeholder = { Text(".sidebar { display: none !important; }") },
                    modifier = Modifier.fillMaxWidth().height(130.dp).padding(horizontal = 8.dp)
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(draft); onDismiss() }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** Media files this page loaded, with ways to keep or play them elsewhere. */
@Composable
fun MediaSniffDialog(
    items: List<SniffedMedia>,
    onDownload: (SniffedMedia) -> Unit,
    onOpenExternal: (SniffedMedia) -> Unit,
    onCopy: (SniffedMedia) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Media on this page") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                items.forEach { item ->
                    ListItem(
                        leadingContent = { Icon(if (item.isVideo) Lucide.Film else Lucide.Music, contentDescription = null) },
                        headlineContent = { Text(item.label, maxLines = 1) },
                        supportingContent = {
                            Text(
                                (if (item.isVideo) "Video" else "Audio") + " · " + item.url.substringAfter("://").substringBefore('/'),
                                maxLines = 1
                            )
                        },
                        trailingContent = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { onCopy(item) }) { Icon(Lucide.Copy, contentDescription = "Copy link") }
                                IconButton(onClick = { onOpenExternal(item) }) { Icon(Lucide.ExternalLink, contentDescription = "Play in another app") }
                                IconButton(onClick = { onDownload(item) }) { Icon(Lucide.Download, contentDescription = "Download") }
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = SettingsRowColor)
                    )
                }
                Text(
                    "Streams that are split into pieces or protected by DRM can't be saved here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
