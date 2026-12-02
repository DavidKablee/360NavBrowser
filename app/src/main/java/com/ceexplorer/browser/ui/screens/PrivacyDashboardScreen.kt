package com.ceexplorer.browser.ui.screens

import com.ceexplorer.browser.ui.components.glass
import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ceexplorer.browser.data.filter.BlockStats
import com.ceexplorer.browser.data.filter.ContentBlocker
import com.ceexplorer.browser.ui.components.ChromeTopAppBar
import com.ceexplorer.browser.ui.components.SettingsRowColor
import com.ceexplorer.browser.ui.components.SettingsSection
import com.ceexplorer.browser.viewmodel.BrowserViewModel
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Lucide
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyDashboardScreen(viewModel: BrowserViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val stats by BlockStats.snapshot.collectAsStateWithLifecycle()
    val blocker by ContentBlocker.state.collectAsStateWithLifecycle()
    var editingFilters by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            ChromeTopAppBar(
                title = { Text("Privacy dashboard") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Lucide.ArrowLeft, contentDescription = "Back") } }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // --- Totals and the last seven days ---
            Surface(shape = RoundedCornerShape(28.dp), color = androidx.compose.ui.graphics.Color.Transparent, modifier = Modifier.fillMaxWidth().glass(RoundedCornerShape(28.dp))) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        "%,d".format(stats.total),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text("ads and trackers blocked", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "${"%,d".format(stats.today)} today",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    WeekChart(stats.lastSevenDays, modifier = Modifier.padding(top = 20.dp))
                }
            }

            if (stats.topHosts.isNotEmpty()) {
                SettingsSection(title = "Most blocked") {
                    val max = stats.topHosts.first().second.coerceAtLeast(1)
                    stats.topHosts.forEach { (host, count) ->
                        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text(host, style = MaterialTheme.typography.bodyMedium, maxLines = 1, modifier = Modifier.weight(1f))
                                Text("%,d".format(count), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Box(
                                modifier = Modifier.padding(top = 4.dp).fillMaxWidth().height(4.dp)
                                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.25f), RoundedCornerShape(2.dp))
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxWidth(count.toFloat() / max).height(4.dp)
                                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp))
                                )
                            }
                        }
                    }
                }
            }

            // --- Blocking switches and filter lists ---
            SettingsSection(title = "Content blocking") {
                ToggleRow(
                    "Block ads and trackers",
                    if (blocker.loading) "Loading filters…" else "${"%,d".format(blocker.networkRules)} network rules · ${"%,d".format(blocker.cosmeticRules)} hiding rules",
                    settings.adBlockEnabled
                ) { v -> viewModel.updateSettings { it.copy(adBlockEnabled = v) } }
                blocker.lists.forEach { status ->
                    ListItem(
                        headlineContent = { Text(status.list.title) },
                        supportingContent = {
                            Column {
                                Text(status.list.description, style = MaterialTheme.typography.bodySmall)
                                val line = when {
                                    status.error != null -> "Update failed: ${status.error}"
                                    status.updating -> "Updating…"
                                    status.updatedAt != null -> "Updated ${DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(status.updatedAt))}"
                                    status.enabled -> "Not downloaded yet"
                                    else -> null
                                }
                                if (line != null) Text(
                                    line, style = MaterialTheme.typography.labelSmall,
                                    color = if (status.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                        trailingContent = {
                            if (status.updating) CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            else Switch(checked = status.enabled, enabled = settings.adBlockEnabled, onCheckedChange = { ContentBlocker.setListEnabled(status.list, it) })
                        }
                    )
                }
                ListItem(
                    headlineContent = { Text("Update filter lists now") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    modifier = Modifier.clickable {
                        ContentBlocker.updateNow()
                        Toast.makeText(context, "Updating filter lists…", Toast.LENGTH_SHORT).show()
                    }
                )
                ListItem(
                    headlineContent = { Text("My filters") },
                    supportingContent = {
                        Text(
                            if (blocker.customRules.isBlank()) "Add your own rules, one per line (||example.com^ or example.com##.banner)"
                            else "${blocker.customRules.lines().count { it.isNotBlank() && !it.startsWith("!") }} custom rules"
                        )
                    },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    modifier = Modifier.clickable { editingFilters = true }
                )
            }

            // --- Connection ---
            SettingsSection(title = "Connection") {
                ToggleRow(
                    "HTTPS-only mode",
                    "Upgrades sites to a secure connection, and asks before opening one that can't",
                    settings.httpsOnlyEnabled
                ) { v -> viewModel.updateSettings { it.copy(httpsOnlyEnabled = v) } }
                ListItem(
                    headlineContent = { Text("Secure DNS") },
                    supportingContent = { Text("Android's Private DNS encrypts the lookups every app makes. Open the system setting to turn it on") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    modifier = Modifier.clickable {
                        try {
                            context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
                        } catch (e: ActivityNotFoundException) {
                            Toast.makeText(context, "Open Settings › Network › Private DNS", Toast.LENGTH_LONG).show()
                        }
                    }
                )
            }

            TextButton(onClick = { confirmReset = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Reset statistics")
            }
        }
    }

    if (editingFilters) {
        var text by remember { mutableStateOf(blocker.customRules) }
        AlertDialog(
            onDismissRequest = { editingFilters = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text("My filters") },
            text = {
                Column {
                    Text(
                        "One rule per line, in EasyList syntax. Lines starting with ! are comments.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(220.dp),
                        placeholder = { Text("||ads.example.com^\nexample.com##.promo-banner") }
                    )
                }
            },
            confirmButton = { TextButton(onClick = { ContentBlocker.setCustomRules(text); editingFilters = false }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { editingFilters = false }) { Text("Cancel") } }
        )
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text("Reset statistics?") },
            text = { Text("The blocked counters on this screen go back to zero. Your blocking settings stay as they are.") },
            confirmButton = { TextButton(onClick = { BlockStats.reset(); confirmReset = false }) { Text("Reset") } },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
        trailingContent = { Switch(checked = checked, onCheckedChange = onChange) }
    )
}

@Composable
private fun WeekChart(days: List<Pair<String, Int>>, modifier: Modifier = Modifier) {
    val max = (days.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
    Row(
        modifier = modifier.fillMaxWidth().height(96.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        days.forEachIndexed { index, (label, count) ->
            Column(modifier = Modifier.weight(1f).fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                Box(
                    modifier = Modifier.width(22.dp).height((60f * count / max).coerceAtLeast(3f).dp)
                        .background(
                            if (index == days.lastIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                            RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)
                        )
                )
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}
