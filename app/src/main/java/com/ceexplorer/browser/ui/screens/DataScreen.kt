package com.ceexplorer.browser.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import com.ceexplorer.browser.ui.components.ChromeTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ceexplorer.browser.ui.components.SettingsIcon
import com.ceexplorer.browser.ui.components.SettingsRowColor
import com.ceexplorer.browser.ui.components.SettingsSection
import com.ceexplorer.browser.viewmodel.BrowserViewModel
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Download
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Upload

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataScreen(viewModel: BrowserViewModel, onBack: () -> Unit) {
    val context = LocalContext.current

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(viewModel.exportBackup().toByteArray()) }
            }
            Toast.makeText(context, "Backup exported", Toast.LENGTH_SHORT).show()
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
            }.getOrNull()
            val counts = text?.let { runCatching { viewModel.importBackup(it) }.getOrNull() }
            if (counts != null) {
                Toast.makeText(context, "Imported ${counts.first} bookmarks, ${counts.second} history items", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Couldn't read that backup file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val htmlLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
            }.getOrNull()
            val added = text?.let { runCatching { viewModel.importBookmarksHtml(it) }.getOrNull() }
            Toast.makeText(
                context,
                when {
                    added == null -> "Couldn't read that file"
                    added == 0 -> "No new bookmarks found in that file"
                    else -> "Imported $added bookmarks"
                },
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    Scaffold(
        topBar = {
            ChromeTopAppBar(
                title = { Text("Data") },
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
            SettingsSection(title = "Backup") {
                ListItem(
                    headlineContent = { Text("Export bookmarks & history") },
                    supportingContent = { Text("Save a backup file you can restore later or on another device") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    modifier = Modifier.clickable { exportLauncher.launch("360nav-backup.json") }
                )
                ListItem(
                    headlineContent = { Text("Import bookmarks & history") },
                    supportingContent = { Text("Restore from a previously exported backup file") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    modifier = Modifier.clickable { importLauncher.launch(arrayOf("application/json")) }
                )
                ListItem(
                    headlineContent = { Text("Import bookmarks from another browser") },
                    supportingContent = { Text("Choose the bookmarks HTML file exported from Chrome, Firefox, Edge, Brave or Opera") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    modifier = Modifier.clickable { htmlLauncher.launch(arrayOf("text/html", "text/plain", "*/*")) }
                )
            }
        }
    }
}
