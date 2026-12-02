package com.ceexplorer.browser.ui.screens

import com.ceexplorer.browser.ui.components.glass
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ceexplorer.browser.viewmodel.BrowserViewModel
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Lucide

@Composable
fun HomepageScreen(viewModel: BrowserViewModel, onBack: () -> Unit) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var enabled by remember { mutableStateOf(settings.homepageUrl.isNotBlank()) }
    var url by remember { mutableStateOf(settings.homepageUrl) }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            Row(modifier = Modifier.padding(start = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Lucide.ArrowLeft, contentDescription = "Back") }
                Text("Homepage", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = 8.dp))
            }
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = androidx.compose.ui.graphics.Color.Transparent,
                modifier = Modifier.fillMaxWidth().padding(12.dp).glass(RoundedCornerShape(28.dp))
            ) {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Show home button", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "The home button opens this page. When off, it opens the new tab page.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = enabled, onCheckedChange = {
                            enabled = it
                            if (!it) viewModel.updateSettings { s -> s.copy(homepageUrl = "") }
                            else if (url.isNotBlank()) viewModel.updateSettings { s -> s.copy(homepageUrl = url.trim()) }
                        })
                    }
                    if (enabled) {
                        OutlinedTextField(
                            value = url,
                            onValueChange = {
                                url = it
                                viewModel.updateSettings { s -> s.copy(homepageUrl = it.trim()) }
                            },
                            label = { Text("Enter custom web address") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
                        )
                    }
                }
            }
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = androidx.compose.ui.graphics.Color.Transparent,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).glass(RoundedCornerShape(28.dp))
            ) {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("News on the new tab page", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Shows the latest stories below your shortcuts. Off means no news is loaded at all.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.newsFeedEnabled,
                            onCheckedChange = { on ->
                                viewModel.updateSettings { s -> s.copy(newsFeedEnabled = on) }
                            }
                        )
                    }
                }
            }
        }
    }
}
