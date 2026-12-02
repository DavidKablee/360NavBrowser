package com.ceexplorer.browser.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.ceexplorer.browser.data.RenderingMode
import com.ceexplorer.browser.ui.components.ChromeTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ceexplorer.browser.ui.components.SettingsIcon
import com.ceexplorer.browser.ui.components.SettingsRowColor
import com.ceexplorer.browser.ui.components.SettingsSection
import com.ceexplorer.browser.viewmodel.BrowserViewModel
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Database
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Moon

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PageDisplayScreen(viewModel: BrowserViewModel, onBack: () -> Unit) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var editingUa by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            ChromeTopAppBar(
                title = { Text("Page display") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Lucide.ArrowLeft, contentDescription = "Back") }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            SettingsSection(title = "Page display") {
                ListItem(
                    headlineContent = { Text("Darken web pages") },
                    supportingContent = { Text("Applies dark styling to sites that don't support it natively") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    trailingContent = {
                        Switch(
                            checked = settings.darkenPagesEnabled,
                            onCheckedChange = { viewModel.updateSettings { s -> s.copy(darkenPagesEnabled = it) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary)
                        )
                    }
                )
                ListItem(
                    headlineContent = { Text("Data saver") },
                    supportingContent = { Text("Blocks images from loading to save data") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    trailingContent = {
                        Switch(
                            checked = settings.dataSaverEnabled,
                            onCheckedChange = { viewModel.updateSettings { s -> s.copy(dataSaverEnabled = it) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary)
                        )
                    }
                )
            }
            SettingsSection(title = "Rendering") {
                RenderingMode.entries.forEach { mode ->
                    ListItem(
                        headlineContent = { Text(mode.label) },
                        supportingContent = {
                            if (mode == RenderingMode.NORMAL) Text("Colours as the site draws them")
                            else if (mode == RenderingMode.INVERTED) Text("Swaps light and dark on every page")
                            else if (mode == RenderingMode.GRAYSCALE) Text("Removes colour")
                            else Text("Removes colour, then swaps light and dark")
                        },
                        leadingContent = { RadioButton(selected = settings.renderingMode == mode, onClick = null) },
                        colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                        modifier = Modifier.clickable { viewModel.updateSettings { it.copy(renderingMode = mode) } }
                    )
                }
                ListItem(
                    headlineContent = { Text("Text reflow") },
                    supportingContent = { Text("After you pinch-zoom, re-wraps text to fit the screen so you don't scroll sideways") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    trailingContent = {
                        Switch(
                            checked = settings.textReflowEnabled,
                            onCheckedChange = { viewModel.updateSettings { s -> s.copy(textReflowEnabled = it) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary)
                        )
                    }
                )
            }
            SettingsSection(title = "Browser identity") {
                ListItem(
                    headlineContent = { Text("User agent") },
                    supportingContent = { Text(settings.customUserAgent.ifBlank { "Default" }, maxLines = 2) },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    modifier = Modifier.clickable { editingUa = true }
                )
                ListItem(
                    headlineContent = { Text("Hide the status bar while browsing") },
                    supportingContent = { Text("Gives pages the whole screen. Swipe from the top edge to see the clock and battery") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    trailingContent = {
                        Switch(
                            checked = settings.hideStatusBar,
                            onCheckedChange = { viewModel.updateSettings { s -> s.copy(hideStatusBar = it) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary)
                        )
                    }
                )
            }
            SettingsSection(title = "Media") {
                ListItem(
                    headlineContent = { Text("Keep audio playing in the background") },
                    supportingContent = { Text("Shows playback controls in the notification shade and on the lock screen") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    trailingContent = {
                        Switch(
                            checked = settings.backgroundPlaybackEnabled,
                            onCheckedChange = { viewModel.updateSettings { s -> s.copy(backgroundPlaybackEnabled = it) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary)
                        )
                    }
                )
            }
        }
    }

    if (editingUa) {
        var text by remember { mutableStateOf(settings.customUserAgent) }
        AlertDialog(
            onDismissRequest = { editingUa = false },
            shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
            title = { Text("User agent") },
            text = {
                androidx.compose.foundation.layout.Column {
                    Text(
                        "What your browser tells sites it is. Leave empty for the default. Desktop sites still use the desktop agent.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = text, onValueChange = { text = it },
                        placeholder = { Text("Mozilla/5.0 (…)") },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.updateSettings { it.copy(customUserAgent = text.trim()) }; editingUa = false }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingUa = false }) { Text("Cancel") } }
        )
    }
}
