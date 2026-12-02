package com.ceexplorer.browser.ui.screens

import com.ceexplorer.browser.ui.components.glass
import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.ceexplorer.browser.data.DownloadEntry
import com.ceexplorer.browser.data.DownloadStatus
import com.ceexplorer.browser.web.DownloadEngine
import com.composables.icons.lucide.Pause
import com.composables.icons.lucide.Play
import com.ceexplorer.browser.data.displayHost
import com.ceexplorer.browser.ui.components.downloadIconFor
import com.ceexplorer.browser.viewmodel.BrowserViewModel
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.EllipsisVertical
import com.composables.icons.lucide.File
import com.composables.icons.lucide.FileText
import com.composables.icons.lucide.Globe
import com.composables.icons.lucide.Image
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Music
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.Settings
import com.composables.icons.lucide.Video
import com.composables.icons.lucide.X
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class DownloadCategory(val label: String, val icon: ImageVector) {
    ALL("All", Lucide.File),
    VIDEOS("Videos", Lucide.Video),
    AUDIO("Audio", Lucide.Music),
    IMAGES("Images", Lucide.Image),
    PAGES("Pages", Lucide.Globe),
    DOCUMENTS("Documents", Lucide.FileText),
    OTHER("Other", Lucide.File)
}

private fun categoryOf(entry: DownloadEntry): DownloadCategory {
    val mime = entry.mimeType.lowercase()
    return when {
        mime.startsWith("image/") -> DownloadCategory.IMAGES
        mime.startsWith("video/") -> DownloadCategory.VIDEOS
        mime.startsWith("audio/") -> DownloadCategory.AUDIO
        mime == "text/html" || mime == "application/xhtml+xml" -> DownloadCategory.PAGES
        mime.startsWith("text/") || mime == "application/pdf" || mime.contains("word") ||
            mime.contains("officedocument") || mime.contains("excel") || mime.contains("powerpoint") -> DownloadCategory.DOCUMENTS
        else -> DownloadCategory.OTHER
    }
}

/** Decimal units to match Chrome's readouts ("9.31 MB", "24.17 kB"). */
private fun formatSize(bytes: Long): String = when {
    bytes < 1_000 -> "$bytes B"
    bytes < 1_000_000 -> "%.2f kB".format(bytes / 1_000.0)
    bytes < 1_000_000_000 -> "%.2f MB".format(bytes / 1_000_000.0)
    else -> "%.2f GB".format(bytes / 1_000_000_000.0)
}

private fun entrySize(e: DownloadEntry) = e.totalBytes.takeIf { it > 0 } ?: e.downloadedBytes

/** Keeps the extension visible when a long file name is shortened, like Chrome does. */
private fun middleEllipsis(name: String): String =
    if (name.length <= 34) name else name.take(29) + "…" + name.takeLast(4)

private fun entryUri(context: Context, entry: DownloadEntry): Uri? = DownloadEngine.openableUri(context, entry)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun DownloadsScreen(viewModel: BrowserViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val dayFormat = remember { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()) }
    var category by remember { mutableStateOf(DownloadCategory.ALL) }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var gearMenu by remember { mutableStateOf(false) }

    val usedBytes = remember(downloads) {
        downloads.filter { it.status == DownloadStatus.SUCCESSFUL }.sumOf { entrySize(it) }
    }
    val totalBytes = remember {
        runCatching { StatFs(Environment.getExternalStorageDirectory().path).totalBytes }.getOrDefault(0L)
    }

    val visible = remember(downloads, category, query) {
        downloads.filter {
            (category == DownloadCategory.ALL || categoryOf(it) == category) &&
                (query.isBlank() || it.fileName.contains(query, true) || displayHost(it.url).contains(query, true))
        }
    }

    fun delete(entry: DownloadEntry) {
        viewModel.deleteDownload(entry.downloadManagerId)
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (searching) {
                    TextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search downloads") },
                        singleLine = true,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent
                        ),
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Text("Downloads", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                    Box {
                        IconButton(onClick = { gearMenu = true }) { Icon(Lucide.Settings, contentDescription = "Download settings") }
                        DropdownMenu(expanded = gearMenu, onDismissRequest = { gearMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Clear finished downloads") },
                                onClick = { gearMenu = false; viewModel.clearFinishedDownloads() }
                            )
                            DropdownMenuItem(
                                text = { Text("Open system downloads") },
                                onClick = {
                                    gearMenu = false
                                    try {
                                        context.startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                    } catch (e: ActivityNotFoundException) { }
                                }
                            )
                        }
                    }
                    IconButton(onClick = { searching = true }) { Icon(Lucide.Search, contentDescription = "Search downloads") }
                }
                IconButton(onClick = { if (searching) { searching = false; query = "" } else onBack() }) {
                    Icon(Lucide.X, contentDescription = "Close")
                }
            }

            Text(
                if (totalBytes > 0) "Using ${formatSize(usedBytes)} of ${formatSize(totalBytes)}" else "Using ${formatSize(usedBytes)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 16.dp)
            )
            HorizontalDivider()

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DownloadCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.label) },
                        leadingIcon = {
                            Icon(
                                if (category == cat && cat == DownloadCategory.ALL) Lucide.Check else cat.icon,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            if (visible.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        if (downloads.isEmpty()) "No downloads yet" else "No matching downloads",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                val grouped = visible.groupBy { dayFormat.format(Date(it.startedAt)) }
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    grouped.forEach { (day, entries) ->
                        stickyHeader {
                            Text(
                                day,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.background)
                                    .padding(start = 20.dp, top = 20.dp, bottom = 12.dp)
                            )
                        }
                        val images = entries.filter { it.status == DownloadStatus.SUCCESSFUL && categoryOf(it) == DownloadCategory.IMAGES }
                        val others = entries - images.toSet()
                        if (images.size == 1) {
                            item(key = "card_${images[0].downloadManagerId}") {
                                ImageCard(images[0], onOpen = { openDownload(context, images[0]) }, onDelete = { delete(images[0]) })
                            }
                        } else if (images.size > 1) {
                            item(key = "thumbs_$day") {
                                FlowRow(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    images.forEach { img -> Thumbnail(img, onOpen = { openDownload(context, img) }, onDelete = { delete(img) }) }
                                }
                            }
                        }
                        others.forEach { entry ->
                            item(key = entry.downloadManagerId) {
                                FileRow(
                                    entry = entry,
                                    onOpen = { openDownload(context, entry) },
                                    onDelete = { delete(entry) },
                                    onRetry = { viewModel.retryDownload(entry) },
                                    onPauseResume = { if (entry.status == DownloadStatus.RUNNING) viewModel.pauseDownload(entry.downloadManagerId) else viewModel.resumeDownload(entry.downloadManagerId) }
                                )
                            }
                        }
                    }
                    item { Box(Modifier.height(24.dp)) }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Thumbnail(entry: DownloadEntry, onOpen: () -> Unit, onDelete: () -> Unit) {
    val context = LocalContext.current
    val uri = remember(entry.downloadManagerId) { entryUri(context, entry) }
    var menu by remember { mutableStateOf(false) }
    Box {
        AsyncImage(
            model = uri,
            contentDescription = entry.fileName,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(135.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .combinedClickable(onClick = onOpen, onLongClick = { menu = true })
        )
        FileMenu(expanded = menu, onDismiss = { menu = false }, entry = entry, onOpen = onOpen, onDelete = onDelete, onRetry = null)
    }
}

@Composable
private fun ImageCard(entry: DownloadEntry, onOpen: () -> Unit, onDelete: () -> Unit) {
    val context = LocalContext.current
    val uri = remember(entry.downloadManagerId) { entryUri(context, entry) }
    var menu by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = androidx.compose.ui.graphics.Color.Transparent,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).glass(RoundedCornerShape(24.dp)).clickable(onClick = onOpen)
    ) {
        Column {
            AsyncImage(
                model = uri,
                contentDescription = entry.fileName,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().height(240.dp).padding(top = 0.dp)
            )
            Row(modifier = Modifier.padding(start = 20.dp, bottom = 14.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(middleEllipsis(entry.fileName), maxLines = 1, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${formatSize(entrySize(entry))} • ${displayHost(entry.url)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Lucide.EllipsisVertical, contentDescription = "More options") }
                    FileMenu(expanded = menu, onDismiss = { menu = false }, entry = entry, onOpen = onOpen, onDelete = onDelete, onRetry = null)
                }
            }
        }
    }
}

@Composable
private fun FileRow(entry: DownloadEntry, onOpen: () -> Unit, onDelete: () -> Unit, onRetry: () -> Unit, onPauseResume: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val failed = entry.status == DownloadStatus.FAILED
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = entry.status == DownloadStatus.SUCCESSFUL, onClick = onOpen)
            .padding(start = 16.dp, top = 8.dp, bottom = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape), contentAlignment = Alignment.Center) {
                Icon(
                    downloadIconFor(entry.mimeType),
                    contentDescription = null,
                    tint = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
            }
            Column(modifier = Modifier.weight(1f).padding(horizontal = 18.dp)) {
                Text(middleEllipsis(entry.fileName), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                Text(
                    when (entry.status) {
                        DownloadStatus.RUNNING -> if (entry.totalBytes > 0) "${formatSize(entry.downloadedBytes)} of ${formatSize(entry.totalBytes)}" else "Downloading…"
                        DownloadStatus.PAUSED -> if (entry.totalBytes > 0) "Paused • ${formatSize(entry.downloadedBytes)} of ${formatSize(entry.totalBytes)}" else "Paused"
                        DownloadStatus.FAILED -> (if (entry.downloadedBytes > 0 && entry.own) "Interrupted • ${formatSize(entry.downloadedBytes)} saved" else "Failed") + " • ${displayHost(entry.url)}"
                        DownloadStatus.SUCCESSFUL -> "${formatSize(entrySize(entry))} • ${displayHost(entry.url)}"
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (entry.own && (entry.status == DownloadStatus.RUNNING || entry.status == DownloadStatus.PAUSED)) {
                IconButton(onClick = onPauseResume) {
                    Icon(
                        if (entry.status == DownloadStatus.RUNNING) Lucide.Pause else Lucide.Play,
                        contentDescription = if (entry.status == DownloadStatus.RUNNING) "Pause" else "Resume"
                    )
                }
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Lucide.EllipsisVertical, contentDescription = "More options") }
                FileMenu(expanded = menu, onDismiss = { menu = false }, entry = entry, onOpen = onOpen, onDelete = onDelete, onRetry = if (failed) onRetry else null)
            }
        }
        if (entry.status == DownloadStatus.RUNNING || entry.status == DownloadStatus.PAUSED) {
            if (entry.totalBytes > 0) {
                LinearProgressIndicator(progress = { entry.downloadedBytes / entry.totalBytes.toFloat() }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp, end = 16.dp))
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 8.dp, end = 16.dp))
            }
        }
    }
}

@Composable
private fun FileMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    entry: DownloadEntry,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    onRetry: (() -> Unit)?
) {
    val context = LocalContext.current
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (entry.status == DownloadStatus.SUCCESSFUL) {
            DropdownMenuItem(text = { Text("Open") }, onClick = { onDismiss(); onOpen() })
            DropdownMenuItem(text = { Text("Share") }, onClick = { onDismiss(); shareDownload(context, entry) })
        }
        if (onRetry != null) DropdownMenuItem(text = { Text(if (entry.own && entry.downloadedBytes > 0) "Resume" else "Retry") }, onClick = { onDismiss(); onRetry() })
        DropdownMenuItem(text = { Text("Delete") }, onClick = { onDismiss(); onDelete() })
    }
}

private fun shareDownload(context: Context, entry: DownloadEntry) {
    val uri = entryUri(context, entry) ?: return
    val send = Intent(Intent.ACTION_SEND).apply {
        type = entry.mimeType.ifBlank { "*/*" }
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, "Share file").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

private fun openDownload(context: Context, entry: DownloadEntry) = com.ceexplorer.browser.web.DownloadOpener.open(context, entry)
