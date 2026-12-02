package com.ceexplorer.browser.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ceexplorer.browser.data.UserScript
import com.ceexplorer.browser.data.parseUserScript
import com.ceexplorer.browser.ui.components.ChromeTopAppBar
import com.ceexplorer.browser.ui.components.SettingsRowColor
import com.ceexplorer.browser.ui.components.SettingsSection
import com.ceexplorer.browser.viewmodel.BrowserViewModel
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.Trash2
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/** Downloads a script's source. Limited to 1 MB and http(s) so a bad link can't hang or fill the device. */
suspend fun fetchUserScriptSource(url: String): String = withContext(Dispatchers.IO) {
    require(url.startsWith("http://") || url.startsWith("https://")) { "Enter an http or https address" }
    val conn = com.ceexplorer.browser.web.ProxyManager.open(URL(url))
    conn.connectTimeout = 15_000
    conn.readTimeout = 20_000
    conn.setRequestProperty("Accept", "text/javascript, text/plain, */*")
    if (conn.responseCode != 200) error("The server answered ${conn.responseCode}")
    conn.inputStream.use { input ->
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
            if (out.size() > 1024 * 1024) error("That file is too large to be a userscript")
        }
        out.toString("UTF-8")
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserScriptsScreen(viewModel: BrowserViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scripts by viewModel.userScripts.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var addMenu by remember { mutableStateOf(false) }
    var pasteDialog by remember { mutableStateOf(false) }
    var urlDialog by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<UserScript?>(null) }
    var pendingInstall by remember { mutableStateOf<Pair<String, String?>?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }
                .getOrNull()?.takeIf { it.isNotBlank() }
                ?.let { pendingInstall = it to null }
                ?: Toast.makeText(context, "Couldn't read that file", Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        topBar = {
            ChromeTopAppBar(
                title = { Text("Userscripts") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Lucide.ArrowLeft, contentDescription = "Back") } }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { addMenu = true }, shape = MaterialTheme.shapes.medium) {
                Icon(Lucide.Plus, contentDescription = "Add userscript")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            SettingsSection(title = "Userscripts") {
                ListItem(
                    headlineContent = { Text("Run userscripts") },
                    supportingContent = { Text("Small scripts that change how pages look or behave. Only install scripts you trust: they can read and change every page they run on") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    trailingContent = {
                        Switch(checked = settings.userScriptsEnabled, onCheckedChange = { v -> viewModel.updateSettings { it.copy(userScriptsEnabled = v) } })
                    }
                )
            }
            SettingsSection(title = "Installed") {
                if (scripts.isEmpty()) {
                    Text(
                        "Nothing installed. Tap + to paste a script, import a file, or add one from a link. Opening a link that ends in .user.js offers to install it too.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                    )
                }
                scripts.forEach { script ->
                    ListItem(
                        headlineContent = { Text(script.name + if (script.version.isNotBlank()) "  v${script.version}" else "") },
                        supportingContent = {
                            Column {
                                if (script.description.isNotBlank()) Text(script.description, maxLines = 2)
                                Text(
                                    "Runs on: ${script.matchSummary}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                        trailingContent = {
                            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                IconButton(onClick = { deleting = script }) { Icon(Lucide.Trash2, contentDescription = "Remove ${script.name}") }
                                Switch(checked = script.enabled, onCheckedChange = { viewModel.setUserScriptEnabled(script.id, it) })
                            }
                        }
                    )
                }
            }
        }
    }

    if (addMenu) {
        AlertDialog(
            onDismissRequest = { addMenu = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text("Add a userscript") },
            text = {
                Column {
                    ListItem(headlineContent = { Text("From a link") }, supportingContent = { Text("A .user.js address") },
                        colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                        modifier = Modifier.clickable { addMenu = false; urlDialog = true })
                    ListItem(headlineContent = { Text("Paste code") }, supportingContent = { Text("Type or paste a script") },
                        colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                        modifier = Modifier.clickable { addMenu = false; pasteDialog = true })
                    ListItem(headlineContent = { Text("From a file") }, supportingContent = { Text("Pick a .js file from your device") },
                        colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                        modifier = Modifier.clickable { addMenu = false; filePicker.launch(arrayOf("*/*")) })
                }
            },
            confirmButton = { TextButton(onClick = { addMenu = false }) { Text("Cancel") } }
        )
    }

    if (urlDialog) {
        var url by remember { mutableStateOf("") }
        var busy by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!busy) urlDialog = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text("Install from a link") },
            text = {
                OutlinedTextField(
                    value = url, onValueChange = { url = it }, singleLine = true, enabled = !busy,
                    placeholder = { Text("https://example.com/script.user.js") }, modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(enabled = url.isNotBlank() && !busy, onClick = {
                    busy = true
                    scope.launch {
                        runCatching { fetchUserScriptSource(url.trim()) }
                            .onSuccess { urlDialog = false; pendingInstall = it to url.trim() }
                            .onFailure { Toast.makeText(context, it.message ?: "Couldn't download that", Toast.LENGTH_LONG).show() }
                        busy = false
                    }
                }) { Text(if (busy) "Downloading…" else "Next") }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = { urlDialog = false }) { Text("Cancel") } }
        )
    }

    if (pasteDialog) {
        var code by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pasteDialog = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text("Paste a userscript") },
            text = {
                OutlinedTextField(
                    value = code, onValueChange = { code = it }, modifier = Modifier.fillMaxWidth().height(260.dp),
                    placeholder = { Text("// ==UserScript==\n// @name  My script\n// @match *://*.example.com/*\n// ==/UserScript==\n\ndocument.body.style.background = '#fff8e1';") }
                )
            },
            confirmButton = {
                TextButton(enabled = code.isNotBlank(), onClick = { pasteDialog = false; pendingInstall = code to null }) { Text("Next") }
            },
            dismissButton = { TextButton(onClick = { pasteDialog = false }) { Text("Cancel") } }
        )
    }

    pendingInstall?.let { (code, url) ->
        UserScriptInstallDialog(
            code = code, sourceUrl = url,
            onInstall = { viewModel.installUserScript(code, url); pendingInstall = null; Toast.makeText(context, "Userscript installed", Toast.LENGTH_SHORT).show() },
            onDismiss = { pendingInstall = null }
        )
    }

    deleting?.let { script ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            shape = RoundedCornerShape(28.dp),
            title = { Text("Remove ${script.name}?") },
            text = { Text("The script is deleted from this device.") },
            confirmButton = { TextButton(onClick = { viewModel.removeUserScript(script.id); deleting = null }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } }
        )
    }
}

/** Shows what a script is and where it will run before it is installed. */
@Composable
fun UserScriptInstallDialog(code: String, sourceUrl: String?, onInstall: () -> Unit, onDismiss: () -> Unit) {
    val preview = remember(code) { parseUserScript(code, sourceUrl, 0, 0) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text(if (preview != null) "Install ${preview.name}?" else "Install userscript?") },
        text = {
            Column {
                if (preview != null) {
                    if (preview.description.isNotBlank()) Text(preview.description, modifier = Modifier.padding(bottom = 8.dp))
                    Text("Runs on: ${preview.matchSummary}", style = MaterialTheme.typography.bodyMedium)
                    Text("Runs at: ${preview.runAt.label.lowercase()}", style = MaterialTheme.typography.bodyMedium)
                    if (sourceUrl != null) Text("From: $sourceUrl", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                }
                Text(
                    "Scripts can read and change every page they run on, including what you type. Only install ones you trust.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
        },
        confirmButton = { TextButton(enabled = preview != null, onClick = onInstall) { Text("Install") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
