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
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ceexplorer.browser.data.IdentityDocumentType
import com.ceexplorer.browser.ui.components.SettingsRowColor
import com.ceexplorer.browser.ui.components.VaultGate
import com.ceexplorer.browser.viewmodel.BrowserViewModel
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.Trash2

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IdentityDocsScreen(viewModel: BrowserViewModel, onBack: () -> Unit) {
    val docs by viewModel.identityDocuments.collectAsStateWithLifecycle()
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            ChromeTopAppBar(
                title = { Text("Identity docs") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Lucide.ArrowLeft, contentDescription = "Back") }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Lucide.Plus, contentDescription = "Add document")
            }
        }
    ) { padding ->
        VaultGate(title = "Unlock identity docs") {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
            ) {
                if (docs.isEmpty()) {
                    Text("No saved documents", modifier = Modifier.padding(32.dp))
                }
                docs.forEach { doc ->
                    ListItem(
                        headlineContent = { Text(doc.type.label) },
                        supportingContent = { Text("${doc.fullName} · ${doc.documentNumber}") },
                        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                        trailingContent = {
                            IconButton(onClick = { viewModel.removeIdentityDocument(doc.id) }) {
                                Icon(Lucide.Trash2, contentDescription = "Delete")
                            }
                        },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp)).glass(androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        IdentityDocEditDialog(
            onDismiss = { showAddDialog = false },
            onSave = { type, number, name, country, expiry ->
                viewModel.addIdentityDocument(type, number, name, country, expiry)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun IdentityDocEditDialog(
    onDismiss: () -> Unit,
    onSave: (IdentityDocumentType, String, String, String, String) -> Unit
) {
    var type by remember { mutableStateOf(IdentityDocumentType.DRIVERS_LICENSE) }
    var documentNumber by remember { mutableStateOf("") }
    var fullName by remember { mutableStateOf("") }
    var issuingCountry by remember { mutableStateOf("") }
    var expiryDate by remember { mutableStateOf("") }

    AlertDialog(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
        onDismissRequest = onDismiss,
        title = { Text("Add identity document") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                IdentityDocumentType.entries.forEach { option ->
                    Row {
                        RadioButton(selected = type == option, onClick = { type = option })
                        Text(option.label, modifier = Modifier.padding(top = 14.dp))
                    }
                }
                TextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                TextField(value = documentNumber, onValueChange = { documentNumber = it }, label = { Text("Document number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                TextField(value = issuingCountry, onValueChange = { issuingCountry = it }, label = { Text("Issuing country") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                TextField(value = expiryDate, onValueChange = { expiryDate = it }, label = { Text("Expiry date") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(type, documentNumber.trim(), fullName.trim(), issuingCountry.trim(), expiryDate.trim()) },
                enabled = documentNumber.isNotBlank() && fullName.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
