package com.ceexplorer.browser.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import com.ceexplorer.browser.ui.components.ChromeTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ceexplorer.browser.ui.components.SettingsIcon
import com.ceexplorer.browser.ui.components.SettingsRowColor
import com.ceexplorer.browser.ui.components.SettingsSection
import com.ceexplorer.browser.viewmodel.BrowserViewModel
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Menu
import com.composables.icons.lucide.Trash2
import com.composables.icons.lucide.ZoomIn

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccessibilityScreen(viewModel: BrowserViewModel, onBack: () -> Unit) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val zoomLevels by viewModel.zoomLevels.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            ChromeTopAppBar(
                title = { Text("Accessibility") },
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
            SettingsSection(title = "Text scaling") {
                var draftPercent by remember(settings.defaultZoomPercent) { mutableStateOf(settings.defaultZoomPercent) }
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(
                        "Make text and images larger or smaller for all sites you visit",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "$draftPercent%",
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                    )
                    Slider(
                        value = draftPercent.toFloat(),
                        onValueChange = { draftPercent = it.toInt() },
                        onValueChangeFinished = {
                            viewModel.updateSettings { s -> s.copy(defaultZoomPercent = draftPercent) }
                        },
                        valueRange = 50f..300f,
                        steps = 24,
                        colors = androidx.compose.material3.SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                    Text(
                        "Preview",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    Text(
                        "The quick brown fox jumps over the lazy dog.",
                        fontSize = (14 * draftPercent / 100f).coerceIn(8f, 42f).sp
                    )
                }
            }

            if (zoomLevels.isNotEmpty()) {
                SettingsSection(title = "Saved zoom for sites") {
                    zoomLevels.entries.sortedBy { it.key }.forEach { (host, percent) ->
                        ListItem(
                            headlineContent = { Text(host) },
                            supportingContent = { Text("$percent%") },
                            colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                            trailingContent = {
                                IconButton(onClick = { viewModel.removeZoomLevel(host) }) {
                                    Icon(Lucide.Trash2, contentDescription = "Remove saved zoom for $host")
                                }
                            }
                        )
                    }
                }
            }

            SettingsSection(title = "Zoom") {
                ListItem(
                    headlineContent = { Text("Force enable zoom") },
                    supportingContent = { Text("Override a website's request to prevent zooming in") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    trailingContent = {
                        Switch(
                            checked = settings.forceZoomEnabled,
                            onCheckedChange = { viewModel.updateSettings { s -> s.copy(forceZoomEnabled = it) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary)
                        )
                    }
                )
                ListItem(
                    headlineContent = { Text("Show zoom option in main menu") },
                    supportingContent = { Text("Adds a Zoom entry to the overflow menu for the current site") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    trailingContent = {
                        Switch(
                            checked = settings.showZoomInMenu,
                            onCheckedChange = { viewModel.updateSettings { s -> s.copy(showZoomInMenu = it) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary)
                        )
                    }
                )
            }
        }
    }
}
