package com.ceexplorer.browser.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Text
import com.ceexplorer.browser.ui.components.ChromeTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ceexplorer.browser.data.AddressBarPosition
import com.ceexplorer.browser.ui.components.SettingsRowColor
import com.ceexplorer.browser.ui.components.SettingsSection
import com.ceexplorer.browser.viewmodel.BrowserViewModel
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Lucide

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddressBarScreen(viewModel: BrowserViewModel, onBack: () -> Unit, onShowToolbarShortcut: () -> Unit) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            ChromeTopAppBar(
                title = { Text("Address bar") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Lucide.ArrowLeft, contentDescription = "Back") }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            SettingsSection(title = "Address bar position") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AddressBarPosition.entries.forEach { position ->
                        val selected = settings.addressBarPosition == position
                        val atTop = position == AddressBarPosition.entries.first()
                        Column(
                            modifier = Modifier.weight(1f).clickable {
                                viewModel.updateSettings { it.copy(addressBarPosition = position) }
                            },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            PositionPreview(atTop = atTop, selected = selected)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(top = 8.dp)
                            ) {
                                RadioButton(selected = selected, onClick = {
                                    viewModel.updateSettings { it.copy(addressBarPosition = position) }
                                })
                                Text(position.label, style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                }
            }
            SettingsSection(title = "Toolbar") {
                ListItem(
                    headlineContent = { Text("Toolbar shortcut") },
                    supportingContent = { Text(if (settings.toolbarShortcutEnabled) settings.toolbarShortcutAction.label else "Off") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    modifier = Modifier.clickable(onClick = onShowToolbarShortcut)
                )
            }
        }
    }
}

/** Tiny phone mock showing where the address bar sits. */
@Composable
private fun PositionPreview(atTop: Boolean, selected: Boolean) {
    val outline = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.background)
            .border(if (selected) 3.dp else 1.dp, outline, RoundedCornerShape(20.dp))
            .padding(10.dp)
    ) {
        Box(
            Modifier.align(if (atTop) Alignment.TopCenter else Alignment.BottomCenter)
                .fillMaxWidth().height(22.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )
        Column(
            Modifier.align(if (atTop) Alignment.BottomCenter else Alignment.TopCenter)
                .fillMaxWidth().padding(vertical = 30.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            repeat(3) {
                Box(Modifier.fillMaxWidth(if (it == 2) 0.6f else 1f).height(6.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceVariant))
            }
        }
    }
}
