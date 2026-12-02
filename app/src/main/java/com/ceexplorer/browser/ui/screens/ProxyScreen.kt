package com.ceexplorer.browser.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ceexplorer.browser.data.ProxyMode
import com.ceexplorer.browser.ui.components.ChromeTopAppBar
import com.ceexplorer.browser.ui.components.SettingsRowColor
import com.ceexplorer.browser.ui.components.SettingsSection
import com.ceexplorer.browser.viewmodel.BrowserViewModel
import com.ceexplorer.browser.web.ProxyManager
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Lucide

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProxyScreen(viewModel: BrowserViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val error by ProxyManager.error.collectAsStateWithLifecycle()
    var host by remember(settings.proxyHost) { mutableStateOf(settings.proxyHost) }
    var port by remember(settings.proxyPort) { mutableStateOf(settings.proxyPort.toString()) }
    // A custom proxy picked here but not saved yet.
    var pending by remember(settings.proxyMode) { mutableStateOf<ProxyMode?>(null) }
    var incomplete by remember { mutableStateOf(false) }
    val shown = pending ?: settings.proxyMode

    fun install(pkg: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    Scaffold(
        topBar = {
            ChromeTopAppBar(
                title = { Text("Proxy") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Lucide.ArrowLeft, contentDescription = "Back") } }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            SettingsSection(title = "Route web traffic through") {
                ProxyMode.entries.forEach { mode ->
                    ListItem(
                        headlineContent = { Text(mode.label) },
                        supportingContent = {
                            Text(
                                when (mode) {
                                    ProxyMode.NONE -> "Connect directly"
                                    ProxyMode.TOR -> "Hides your address from sites. Needs the Orbot app running"
                                    ProxyMode.I2P -> "Reaches .i2p sites. Needs the I2P app running"
                                    ProxyMode.HTTP -> "A proxy server you type in below"
                                    ProxyMode.SOCKS -> "A SOCKS5 server you type in below"
                                }
                            )
                        },
                        leadingContent = { RadioButton(selected = shown == mode, onClick = null) },
                        colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                        modifier = Modifier.clickable {
                            incomplete = false
                            val custom = mode == ProxyMode.HTTP || mode == ProxyMode.SOCKS
                            if (custom && ProxyManager.hostPort(settings.proxyHost, settings.proxyPort) == null) {
                                pending = mode
                            } else {
                                pending = null
                                viewModel.updateSettings { it.copy(proxyMode = mode) }
                            }
                        }
                    )
                }
            }

            if (settings.proxyMode == ProxyMode.TOR && !ProxyManager.isInstalled(context, ProxyManager.ORBOT_PACKAGE)) {
                Column {
                    Text("Orbot isn't installed. Pages won't load until it is installed and connected.", color = MaterialTheme.colorScheme.error)
                    Button(onClick = { install(ProxyManager.ORBOT_PACKAGE) }, modifier = Modifier.padding(top = 8.dp)) { Text("Get Orbot") }
                }
            }
            if (settings.proxyMode == ProxyMode.I2P && !ProxyManager.isInstalled(context, ProxyManager.I2P_PACKAGE)) {
                Column {
                    Text("I2P isn't installed. Pages won't load until it is installed and its tunnels are ready.", color = MaterialTheme.colorScheme.error)
                    Button(onClick = { install(ProxyManager.I2P_PACKAGE) }, modifier = Modifier.padding(top = 8.dp)) { Text("Get I2P") }
                }
            }

            if (shown == ProxyMode.HTTP || shown == ProxyMode.SOCKS) {
                SettingsSection(title = "Server") {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = host, onValueChange = { host = it }, singleLine = true, label = { Text("Host") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(
                            value = port, onValueChange = { port = it.filter(Char::isDigit).take(5) }, singleLine = true, label = { Text("Port") },
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            Button(onClick = {
                                val number = port.toIntOrNull() ?: 0
                                incomplete = ProxyManager.hostPort(host, number) == null
                                if (!incomplete) viewModel.updateSettings { it.copy(proxyMode = shown, proxyHost = host.trim(), proxyPort = number) }
                            }) { Text("Save") }
                        }
                    }
                }
            }

            if (pending != null) Text("Not in use yet. Enter the server and press Save.", color = MaterialTheme.colorScheme.error)
            if (incomplete) Text("Enter a host and a port from 1 to 65535", color = MaterialTheme.colorScheme.error)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Text(
                "The proxy covers pages, downloads, site icons, news, list updates and userscripts. If it stops working, nothing connects directly instead. Voice and video calls inside web pages may not use it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }
    }
}
