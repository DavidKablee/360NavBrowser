package com.ceexplorer.browser.ui.screens

import com.ceexplorer.browser.ui.components.glass
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ceexplorer.browser.ui.components.SettingsRowColor
import com.ceexplorer.browser.ui.components.VaultGate
import com.ceexplorer.browser.viewmodel.BrowserViewModel
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.Trash2

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentMethodsScreen(viewModel: BrowserViewModel, onBack: () -> Unit) {
    val cards by viewModel.paymentCards.collectAsStateWithLifecycle()
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            ChromeTopAppBar(
                title = { Text("Payment methods") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Lucide.ArrowLeft, contentDescription = "Back") }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Lucide.Plus, contentDescription = "Add card")
            }
        }
    ) { padding ->
        VaultGate(title = "Unlock payment methods") {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
            ) {
                if (cards.isEmpty()) {
                    Text("No saved payment methods", modifier = Modifier.padding(32.dp))
                }
                cards.forEach { card ->
                    ListItem(
                        headlineContent = { Text(card.nickname.ifBlank { "Card ending in ${card.lastFour}" }) },
                        supportingContent = {
                            Text("•••• ${card.lastFour} · expires ${card.expiryMonth.toString().padStart(2, '0')}/${card.expiryYear}")
                        },
                        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                        trailingContent = {
                            IconButton(onClick = { viewModel.removePaymentCard(card.id) }) {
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
        PaymentCardEditDialog(
            onDismiss = { showAddDialog = false },
            onSave = { nickname, name, number, month, year ->
                viewModel.addPaymentCard(nickname, name, number, month, year)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun PaymentCardEditDialog(
    onDismiss: () -> Unit,
    onSave: (nickname: String, cardholderName: String, cardNumber: String, month: Int, year: Int) -> Unit
) {
    var nickname by remember { mutableStateOf("") }
    var cardholderName by remember { mutableStateOf("") }
    var cardNumber by remember { mutableStateOf("") }
    var expiry by remember { mutableStateOf("") }

    val expiryParts = remember(expiry) {
        val parts = expiry.split("/")
        val month = parts.getOrNull(0)?.trim()?.toIntOrNull()
        val year = parts.getOrNull(1)?.trim()?.toIntOrNull()
        month to year
    }

    AlertDialog(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
        onDismissRequest = onDismiss,
        title = { Text("Add payment method") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextField(value = nickname, onValueChange = { nickname = it }, label = { Text("Nickname (optional)") }, singleLine = true)
                TextField(value = cardholderName, onValueChange = { cardholderName = it }, label = { Text("Cardholder name") }, singleLine = true)
                TextField(value = cardNumber, onValueChange = { cardNumber = it.filter(Char::isDigit) }, label = { Text("Card number") }, singleLine = true)
                TextField(value = expiry, onValueChange = { expiry = it }, label = { Text("Expiry (MM/YYYY)") }, singleLine = true)
            }
        },
        confirmButton = {
            val (month, year) = expiryParts
            TextButton(
                onClick = { if (month != null && year != null) onSave(nickname.trim(), cardholderName.trim(), cardNumber, month, year) },
                enabled = cardNumber.length >= 12 && cardholderName.isNotBlank() && month != null && year != null
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
