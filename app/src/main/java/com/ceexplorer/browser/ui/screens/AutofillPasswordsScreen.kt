package com.ceexplorer.browser.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ceexplorer.browser.ui.components.SettingsIcon
import com.ceexplorer.browser.ui.components.SettingsRowColor
import com.ceexplorer.browser.ui.components.SettingsSection
import com.ceexplorer.browser.viewmodel.BrowserViewModel
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Contact
import com.composables.icons.lucide.CreditCard
import com.composables.icons.lucide.IdCard
import com.composables.icons.lucide.KeyRound
import com.composables.icons.lucide.Lucide

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutofillPasswordsScreen(
    viewModel: BrowserViewModel,
    onBack: () -> Unit,
    onShowPasswords: () -> Unit,
    onShowPaymentMethods: () -> Unit,
    onShowAddresses: () -> Unit,
    onShowIdentityDocs: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val passwords by viewModel.passwords.collectAsStateWithLifecycle()
    val cards by viewModel.paymentCards.collectAsStateWithLifecycle()
    val addresses by viewModel.addresses.collectAsStateWithLifecycle()
    val docs by viewModel.identityDocuments.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            ChromeTopAppBar(
                title = { Text("Autofill and passwords") },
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
            SettingsSection(title = "Autofill") {
                ListItem(
                    headlineContent = { Text("Password manager") },
                    supportingContent = { Text("${passwords.size} saved") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    modifier = Modifier.clickable(onClick = onShowPasswords)
                )
                ListItem(
                    headlineContent = { Text("Payment methods") },
                    supportingContent = { Text(if (cards.isEmpty()) "No cards saved" else "${cards.size} saved") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    modifier = Modifier.clickable(onClick = onShowPaymentMethods)
                )
                ListItem(
                    headlineContent = { Text("Addresses and more") },
                    supportingContent = { Text("${addresses.size} saved") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    modifier = Modifier.clickable(onClick = onShowAddresses)
                )
                ListItem(
                    headlineContent = { Text("Autofill services") },
                    supportingContent = { Text("Choose the system autofill service") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    modifier = Modifier.clickable {
                        runCatching {
                            context.startActivity(
                                android.content.Intent(android.provider.Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE)
                                    .setData(android.net.Uri.parse("package:"))
                                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                )
                ListItem(
                    headlineContent = { Text("Identity documents") },
                    supportingContent = { Text("${docs.size} saved") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    modifier = Modifier.clickable(onClick = onShowIdentityDocs)
                )
            }
        }
    }
}
