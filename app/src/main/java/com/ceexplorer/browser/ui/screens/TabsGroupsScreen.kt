package com.ceexplorer.browser.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.ceexplorer.browser.ui.components.SettingsSection
import com.ceexplorer.browser.ui.components.SettingsRowColor
import com.ceexplorer.browser.ui.components.ChromeTopAppBar
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ceexplorer.browser.data.TabGroupColors
import com.ceexplorer.browser.viewmodel.BrowserViewModel
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Pencil
import com.composables.icons.lucide.Trash2

@Composable
fun TabsGroupsScreen(viewModel: BrowserViewModel, onBack: () -> Unit, onShowRecentTabs: () -> Unit) {
    val groups by viewModel.tabGroups.collectAsStateWithLifecycle()
    val tabs by viewModel.tabs.collectAsStateWithLifecycle()
    var renaming by remember { mutableStateOf<Long?>(null) }

    Scaffold(
        topBar = {
            ChromeTopAppBar(
                title = { Text("Tabs and tab groups") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Lucide.ArrowLeft, contentDescription = "Back") } }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            SettingsSection(title = "Tab groups") {
                val groupList = groups.entries.toList()
                if (groupList.isEmpty()) {
                    Text(
                        "No tab groups yet. Use “Add tab to new group” in the menu to create one.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                    )
                }
                groupList.forEach { (id, group) ->
                    val count = tabs.count { it.groupId == id }
                    ListItem(
                        leadingContent = {
                            Box(Modifier.size(14.dp).background(Color(TabGroupColors[group.colorIndex.coerceIn(0, TabGroupColors.lastIndex)]), CircleShape))
                        },
                        headlineContent = { Text(group.name) },
                        supportingContent = { Text(if (count == 1) "1 tab" else "$count tabs") },
                        trailingContent = {
                            Row {
                                IconButton(onClick = { renaming = id }) { Icon(Lucide.Pencil, contentDescription = "Rename group") }
                                IconButton(onClick = { viewModel.deleteTabGroup(id) }) { Icon(Lucide.Trash2, contentDescription = "Ungroup and delete group") }
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = SettingsRowColor)
                    )
                }
            }
            SettingsSection(title = "Tabs") {
                ListItem(
                    headlineContent = { Text("Recently closed tabs") },
                    supportingContent = { Text("Reopen tabs you closed") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    modifier = Modifier.clickable(onClick = onShowRecentTabs)
                )
            }
        }
    }

    renaming?.let { id ->
        var name by remember(id) { mutableStateOf(groups[id]?.name.orEmpty()) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            shape = RoundedCornerShape(28.dp),
            title = { Text("Rename group") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true, label = { Text("Title") }) },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("Cancel") } },
            confirmButton = {
                Button(enabled = name.isNotBlank(), onClick = { viewModel.renameTabGroup(id, name.trim()); renaming = null }) { Text("Done") }
            }
        )
    }
}
