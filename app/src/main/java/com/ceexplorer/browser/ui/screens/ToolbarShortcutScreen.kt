package com.ceexplorer.browser.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import com.ceexplorer.browser.ui.components.ChromeTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ceexplorer.browser.data.ToolbarShortcutAction
import com.ceexplorer.browser.ui.components.SettingsRowColor
import com.ceexplorer.browser.ui.components.SettingsSection
import com.ceexplorer.browser.viewmodel.BrowserViewModel
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Lucide

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolbarShortcutScreen(viewModel: BrowserViewModel, onBack: () -> Unit) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            ChromeTopAppBar(
                title = { Text("Toolbar shortcut") },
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
            SettingsSection(title = "Toolbar shortcut") {
                ListItem(
                    headlineContent = { Text("Show a shortcut icon in the toolbar") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    trailingContent = {
                        Switch(
                            checked = settings.toolbarShortcutEnabled,
                            onCheckedChange = { viewModel.updateSettings { s -> s.copy(toolbarShortcutEnabled = it) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary)
                        )
                    }
                )
            }

            if (settings.toolbarShortcutEnabled) {
                SettingsSection(title = "Action") {
                    ToolbarShortcutAction.entries.forEach { action ->
                        ListItem(
                            headlineContent = { Text(action.label) },
                            supportingContent = { Text(action.description) },
                            leadingContent = {
                                RadioButton(
                                    selected = settings.toolbarShortcutAction == action,
                                    onClick = { viewModel.updateSettings { it.copy(toolbarShortcutAction = action) } },
                                    colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.primary)
                                )
                            },
                            colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                            modifier = Modifier.clickable {
                                viewModel.updateSettings { it.copy(toolbarShortcutAction = action) }
                            }
                        )
                    }
                }
            }
        }
    }
}
