package com.ceexplorer.browser.ui.screens

import com.ceexplorer.browser.ui.components.glass
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import com.ceexplorer.browser.ui.components.ChromeTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ceexplorer.browser.data.PasswordEntry
import com.ceexplorer.browser.ui.components.SettingsRowColor
import com.ceexplorer.browser.ui.components.VaultGate
import com.ceexplorer.browser.viewmodel.BrowserViewModel
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Copy
import com.composables.icons.lucide.Eye
import com.composables.icons.lucide.EyeOff
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.Trash2

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PasswordManagerScreen(viewModel: BrowserViewModel, onBack: () -> Unit) {
    val passwords by viewModel.passwords.collectAsStateWithLifecycle()
    var showAddDialog by remember { mutableStateOf(false) }
    var revealedId by remember { mutableStateOf<Long?>(null) }
    val clipboard = LocalClipboardManager.current

    Scaffold(
        topBar = {
            ChromeTopAppBar(
                title = { Text("Password manager") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Lucide.ArrowLeft, contentDescription = "Back") }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Lucide.Plus, contentDescription = "Add password")
            }
        }
    ) { padding ->
        VaultGate(title = "Unlock passwords") {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
            ) {
                if (passwords.isEmpty()) {
                    Text(
                        "No saved passwords",
                        modifier = Modifier.padding(32.dp)
                    )
                }
                passwords.forEach { entry ->
                    ListItem(
                        headlineContent = { Text(entry.origin) },
                        supportingContent = {
                            Column {
                                Text(entry.username)
                                Text(if (revealedId == entry.id) entry.password else "••••••••")
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                        trailingContent = {
                            Row {
                                IconButton(onClick = { revealedId = if (revealedId == entry.id) null else entry.id }) {
                                    Icon(
                                        if (revealedId == entry.id) Lucide.EyeOff else Lucide.Eye,
                                        contentDescription = "Reveal password"
                                    )
                                }
                                IconButton(onClick = { clipboard.setText(AnnotatedString(entry.password)) }) {
                                    Icon(Lucide.Copy, contentDescription = "Copy password")
                                }
                                IconButton(onClick = { viewModel.removePassword(entry.id) }) {
                                    Icon(Lucide.Trash2, contentDescription = "Delete")
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp)).glass(androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        PasswordEditDialog(
            initial = null,
            onDismiss = { showAddDialog = false },
            onSave = { origin, username, password ->
                viewModel.addPassword(origin, username, password)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun PasswordEditDialog(
    initial: PasswordEntry?,
    onDismiss: () -> Unit,
    onSave: (origin: String, username: String, password: String) -> Unit
) {
    var origin by remember { mutableStateOf(initial?.origin ?: "") }
    var username by remember { mutableStateOf(initial?.username ?: "") }
    var password by remember { mutableStateOf(initial?.password ?: "") }
    var passwordVisible by remember { mutableStateOf(false) }

    AlertDialog(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add password" else "Edit password") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextField(value = origin, onValueChange = { origin = it }, label = { Text("Site") }, singleLine = true)
                TextField(value = username, onValueChange = { username = it }, label = { Text("Username") }, singleLine = true)
                TextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(if (passwordVisible) Lucide.EyeOff else Lucide.Eye, contentDescription = "Toggle visibility")
                        }
                    }
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(origin.trim(), username.trim(), password) },
                enabled = origin.isNotBlank() && password.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
