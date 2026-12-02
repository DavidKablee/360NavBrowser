package com.ceexplorer.browser.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ceexplorer.browser.ui.components.ChromeTopAppBar
import com.ceexplorer.browser.ui.components.SettingsRowColor
import com.ceexplorer.browser.ui.components.SettingsSection
import com.ceexplorer.browser.viewmodel.BrowserViewModel
import com.ceexplorer.browser.web.SafeBrowsing
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Lucide

/** What the PIN dialog is for: it asks for the current PIN, a new one, or both. */
private enum class PinAction { TURN_OFF, CHANGE, REMOVE, SET, SET_AND_ENABLE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafeBrowsingScreen(viewModel: BrowserViewModel, onBack: () -> Unit) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val hasPin = settings.safeBrowsingPinHash.isNotBlank()
    var pending by remember { mutableStateOf<PinAction?>(null) }

    Scaffold(
        topBar = {
            ChromeTopAppBar(
                title = { Text("Safe Browsing") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Lucide.ArrowLeft, contentDescription = "Back") } }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            SettingsSection(title = "Protection") {
                ListItem(
                    headlineContent = { Text("Safe Browsing") },
                    supportingContent = { Text(if (settings.safeBrowsingEnabled) "On — adult sites are blocked" else "Off") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    trailingContent = {
                        Switch(
                            checked = settings.safeBrowsingEnabled,
                            onCheckedChange = { on ->
                                when {
                                    on && !hasPin -> pending = PinAction.SET_AND_ENABLE
                                    on -> viewModel.updateSettings { it.copy(safeBrowsingEnabled = true) }
                                    hasPin -> pending = PinAction.TURN_OFF
                                    else -> viewModel.updateSettings { it.copy(safeBrowsingEnabled = false) }
                                }
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary)
                        )
                    }
                )
            }

            SettingsSection(title = "What it does") {
                InfoRow("Blocks adult websites", "Checks every page and image against a list of adult sites that downloads automatically (about 1.5 MB) and refreshes monthly, and blocks sites whose name is plainly adult.")
                InfoRow("Forces SafeSearch", "Results on the major search engines are filtered with their strictest setting.")
                InfoRow("Works everywhere", "Applies to every tab, including incognito, and runs entirely on this device.")
            }

            SettingsSection(title = "PIN") {
                if (!hasPin) {
                    ActionRow("Set a PIN", "Stops others switching Safe Browsing off") { pending = PinAction.SET }
                } else {
                    ActionRow("Change PIN", null) { pending = PinAction.CHANGE }
                    ActionRow("Remove PIN", "Anyone will be able to turn Safe Browsing off") { pending = PinAction.REMOVE }
                }
            }
            Text(
                "Tip: set a PIN and give it only to the adult in charge. Without one, anyone using this browser can turn Safe Browsing off.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }
    }

    pending?.let { action ->
        PinDialog(
            action = action,
            storedHash = settings.safeBrowsingPinHash,
            onDismiss = { pending = null },
            onDone = { newPin ->
                when (action) {
                    PinAction.TURN_OFF -> viewModel.updateSettings { it.copy(safeBrowsingEnabled = false) }
                    PinAction.REMOVE -> viewModel.updateSettings { it.copy(safeBrowsingPinHash = "") }
                    PinAction.CHANGE, PinAction.SET -> viewModel.updateSettings { it.copy(safeBrowsingPinHash = SafeBrowsing.hashPin(newPin!!)) }
                    PinAction.SET_AND_ENABLE -> viewModel.updateSettings {
                        it.copy(safeBrowsingEnabled = true, safeBrowsingPinHash = newPin?.let { p -> SafeBrowsing.hashPin(p) } ?: it.safeBrowsingPinHash)
                    }
                }
                pending = null
            }
        )
    }
}

@Composable
private fun InfoRow(title: String, body: String) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(body) },
        colors = ListItemDefaults.colors(containerColor = SettingsRowColor)
    )
}

@Composable
private fun ActionRow(title: String, summary: String?, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = summary?.let { { Text(it) } },
        colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
        modifier = Modifier.clickable(onClick = onClick)
    )
}

/** Asks for the current PIN where one exists, then a new PIN where one is being set. [onDone] gets the new PIN (null if none). */
@Composable
private fun PinDialog(action: PinAction, storedHash: String, onDismiss: () -> Unit, onDone: (String?) -> Unit) {
    val needsCurrent = storedHash.isNotBlank() && action != PinAction.SET && action != PinAction.SET_AND_ENABLE
    val needsNew = action == PinAction.CHANGE || action == PinAction.SET || action == PinAction.SET_AND_ENABLE
    var current by remember { mutableStateOf("") }
    var new1 by remember { mutableStateOf("") }
    var new2 by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    fun submit() {
        if (needsCurrent && !SafeBrowsing.verifyPin(current, storedHash)) { error = "That PIN isn't right"; return }
        if (needsNew) {
            if (new1.length < 4) { error = "Use at least 4 digits"; return }
            if (new1 != new2) { error = "The PINs don't match"; return }
        }
        onDone(if (needsNew) new1 else null)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when (action) {
                    PinAction.TURN_OFF -> "Turn off Safe Browsing"
                    PinAction.REMOVE -> "Remove PIN"
                    PinAction.CHANGE -> "Change PIN"
                    PinAction.SET -> "Set a PIN"
                    PinAction.SET_AND_ENABLE -> "Protect it with a PIN"
                }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (action == PinAction.SET_AND_ENABLE) {
                    Text("Choose a PIN so only you can turn Safe Browsing off again, or skip to turn it on without one.", style = MaterialTheme.typography.bodyMedium)
                }
                if (needsCurrent) PinField("Current PIN", current) { current = it; error = null }
                if (needsNew) {
                    PinField(if (needsCurrent) "New PIN" else "PIN (4–8 digits)", new1) { new1 = it; error = null }
                    PinField("Repeat PIN", new2) { new2 = it; error = null }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(onClick = ::submit) {
                Text(if (action == PinAction.SET_AND_ENABLE) "Set PIN and turn on" else "Confirm")
            }
        },
        dismissButton = {
            Row {
                if (action == PinAction.SET_AND_ENABLE) TextButton(onClick = { onDone(null) }) { Text("Skip") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
private fun PinField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> onChange(v.filter { it.isDigit() }.take(8)) },
        label = { Text(label) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        modifier = Modifier.fillMaxWidth()
    )
}
