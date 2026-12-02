package com.ceexplorer.browser.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ceexplorer.browser.data.displayHost
import com.ceexplorer.browser.data.formatBytes
import com.ceexplorer.browser.ui.components.AccentIcon
import com.ceexplorer.browser.ui.theme.Accent
import com.ceexplorer.browser.web.OfflinePage
import com.ceexplorer.browser.web.OfflinePages
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Save
import com.composables.icons.lucide.Trash
import java.text.DateFormat
import java.util.Date

/** Pages the user saved for reading without a connection. */
@Composable
fun SavedPagesScreen(onBack: () -> Unit, onOpen: (OfflinePage) -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { OfflinePages.init(context) }
    val pages by OfflinePages.pages.collectAsStateWithLifecycle()
    val dateFormat = DateFormat.getDateInstance(DateFormat.MEDIUM)

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 12.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Lucide.ArrowLeft, contentDescription = "Back") }
                Text(
                    "Saved pages",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f).padding(start = 8.dp)
                )
            }
            if (pages.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(40.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AccentIcon(Lucide.Save, Accent.Green, size = 56.dp)
                        Text("No saved pages yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Open a page, then choose \"Save for offline\" in the menu. It will open here without an internet connection.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(pages, key = { it.id }) { page ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onOpen(page) }.padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AccentIcon(Lucide.Save, Accent.Green, size = 40.dp)
                            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                                Text(page.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${displayHost(page.url)} • ${dateFormat.format(Date(page.savedAt))} • ${formatBytes(page.sizeBytes)}",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { OfflinePages.delete(context, page.id) }) {
                                Icon(Lucide.Trash, contentDescription = "Delete saved page", modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
