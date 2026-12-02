package com.ceexplorer.browser.ui.screens

import com.ceexplorer.browser.ui.components.glass
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ceexplorer.browser.data.ContactAddress
import com.ceexplorer.browser.ui.components.SettingsRowColor
import com.ceexplorer.browser.ui.components.VaultGate
import com.ceexplorer.browser.viewmodel.BrowserViewModel
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.Trash2

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactInfoScreen(viewModel: BrowserViewModel, onBack: () -> Unit) {
    val addresses by viewModel.addresses.collectAsStateWithLifecycle()
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            ChromeTopAppBar(
                title = { Text("Contact info") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Lucide.ArrowLeft, contentDescription = "Back") }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Lucide.Plus, contentDescription = "Add address")
            }
        }
    ) { padding ->
        VaultGate(title = "Unlock contact info") {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
            ) {
                if (addresses.isEmpty()) {
                    Text("No saved addresses", modifier = Modifier.padding(32.dp))
                }
                addresses.forEach { address ->
                    ListItem(
                        headlineContent = { Text(address.label.ifBlank { address.fullName }) },
                        supportingContent = {
                            Text(listOf(address.line1, address.city, address.country).filter { it.isNotBlank() }.joinToString(", "))
                        },
                        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                        trailingContent = {
                            IconButton(onClick = { viewModel.removeAddress(address.id) }) {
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
        AddressEditDialog(
            onDismiss = { showAddDialog = false },
            onSave = { address ->
                viewModel.addAddress(address)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun AddressEditDialog(
    onDismiss: () -> Unit,
    onSave: (ContactAddress) -> Unit
) {
    var label by remember { mutableStateOf("") }
    var fullName by remember { mutableStateOf("") }
    var line1 by remember { mutableStateOf("") }
    var line2 by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var state by remember { mutableStateOf("") }
    var postalCode by remember { mutableStateOf("") }
    var country by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }

    AlertDialog(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
        onDismissRequest = onDismiss,
        title = { Text("Add address") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextField(value = label, onValueChange = { label = it }, label = { Text("Label (e.g. Home)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                TextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                TextField(value = line1, onValueChange = { line1 = it }, label = { Text("Address line 1") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                TextField(value = line2, onValueChange = { line2 = it }, label = { Text("Address line 2") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                TextField(value = city, onValueChange = { city = it }, label = { Text("City") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                TextField(value = state, onValueChange = { state = it }, label = { Text("State/Province") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                TextField(value = postalCode, onValueChange = { postalCode = it }, label = { Text("Postal code") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                TextField(value = country, onValueChange = { country = it }, label = { Text("Country") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                TextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                TextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        ContactAddress(
                            id = 0L,
                            label = label.trim(),
                            fullName = fullName.trim(),
                            line1 = line1.trim(),
                            line2 = line2.trim(),
                            city = city.trim(),
                            state = state.trim(),
                            postalCode = postalCode.trim(),
                            country = country.trim(),
                            phone = phone.trim(),
                            email = email.trim()
                        )
                    )
                },
                enabled = fullName.isNotBlank() && line1.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
