package com.ceexplorer.browser.ui.screens

import com.ceexplorer.browser.ui.components.glass
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ceexplorer.browser.data.Bookmark
import com.ceexplorer.browser.data.BookmarkSort
import com.ceexplorer.browser.data.BookmarksBarFolder
import com.ceexplorer.browser.data.DefaultBookmarkFolder
import com.ceexplorer.browser.data.ReadingListFolder
import com.ceexplorer.browser.data.bookmarkFolderLabel
import com.ceexplorer.browser.data.displayHost
import com.ceexplorer.browser.ui.components.FaviconChip
import com.ceexplorer.browser.viewmodel.BrowserViewModel
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.EllipsisVertical
import com.composables.icons.lucide.Folder
import com.composables.icons.lucide.FolderPlus
import com.composables.icons.lucide.List
import com.composables.icons.lucide.ListFilter
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.X

private fun folderIcon(folder: String): ImageVector =
    if (folder == ReadingListFolder) Lucide.List else Lucide.Folder

@Composable
fun BookmarksScreen(viewModel: BrowserViewModel, onBack: () -> Unit) {
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val userFolders by viewModel.bookmarkFolders.collectAsStateWithLifecycle()

    var openFolder by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var sortMenu by remember { mutableStateOf(false) }
    var newFolderDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Bookmark?>(null) }
    var moving by remember { mutableStateOf<Bookmark?>(null) }

    BackHandler(enabled = openFolder != null) { openFolder = null }

    val folders = remember(bookmarks, userFolders) {
        (listOf(DefaultBookmarkFolder, BookmarksBarFolder, ReadingListFolder) + userFolders + bookmarks.map { it.folder }).distinct()
    }

    fun sorted(list: List<Bookmark>): List<Bookmark> = when (settings.bookmarkSort) {
        BookmarkSort.MANUAL -> list
        BookmarkSort.NEWEST -> list.sortedByDescending { it.createdAt }
        BookmarkSort.OLDEST -> list.sortedBy { it.createdAt }
        BookmarkSort.LAST_OPENED -> list.sortedWith(compareByDescending<Bookmark> { it.lastOpenedAt }.thenByDescending { it.createdAt })
        BookmarkSort.A_TO_Z -> list.sortedBy { it.title.ifBlank { displayHost(it.url) }.lowercase() }
        BookmarkSort.Z_TO_A -> list.sortedByDescending { it.title.ifBlank { displayHost(it.url) }.lowercase() }
    }

    val searching = query.isNotBlank()
    val shown = remember(bookmarks, openFolder, query, settings.bookmarkSort) {
        val base = when {
            searching -> bookmarks.filter { it.title.contains(query, true) || it.url.contains(query, true) }
            openFolder != null -> bookmarks.filter { it.folder == openFolder }
            else -> emptyList()
        }
        sorted(base)
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = if (openFolder != null) 8.dp else 20.dp, end = 8.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (openFolder != null) {
                    IconButton(onClick = { openFolder = null }) { Icon(Lucide.ArrowLeft, contentDescription = "Back") }
                }
                Text(
                    openFolder?.let { bookmarkFolderLabel(it) } ?: "Bookmarks",
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box {
                    IconButton(onClick = { sortMenu = true }) { Icon(Lucide.ListFilter, contentDescription = "Sort and view") }
                    DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                        BookmarkSort.entries.forEach { sort ->
                            DropdownMenuItem(
                                text = { Text(sort.label) },
                                trailingIcon = { if (settings.bookmarkSort == sort) Icon(Lucide.Check, contentDescription = null) },
                                onClick = { viewModel.updateSettings { it.copy(bookmarkSort = sort) }; sortMenu = false }
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Visual view") },
                            trailingIcon = { if (!settings.bookmarkCompactView) Icon(Lucide.Check, contentDescription = null) },
                            onClick = { viewModel.updateSettings { it.copy(bookmarkCompactView = false) }; sortMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Compact view") },
                            trailingIcon = { if (settings.bookmarkCompactView) Icon(Lucide.Check, contentDescription = null) },
                            onClick = { viewModel.updateSettings { it.copy(bookmarkCompactView = true) }; sortMenu = false }
                        )
                    }
                }
                IconButton(onClick = { newFolderDialog = true }) { Icon(Lucide.FolderPlus, contentDescription = "New folder") }
                IconButton(onClick = onBack) { Icon(Lucide.X, contentDescription = "Close") }
            }

            TextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search your bookmarks") },
                singleLine = true,
                shape = RoundedCornerShape(50),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp)
            )

            if (openFolder == null && !searching) {
                LazyColumn(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(folders, key = { it }) { folder ->
                        FolderRow(
                            label = bookmarkFolderLabel(folder),
                            icon = folderIcon(folder),
                            count = bookmarks.count { it.folder == folder },
                            compact = settings.bookmarkCompactView,
                            onClick = { openFolder = folder }
                        )
                    }
                }
            } else if (shown.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        if (searching) "No matching bookmarks" else "No bookmarks here",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (settings.bookmarkCompactView) {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(shown, key = { it.id }) { bm ->
                        BookmarkRow(bm, viewModel, onBack, { editing = bm }, { moving = bm })
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    gridItems(shown, key = { it.id }) { bm ->
                        BookmarkCard(bm, viewModel, onBack, { editing = bm }, { moving = bm })
                    }
                }
            }
        }
    }

    if (newFolderDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { newFolderDialog = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text("New folder") },
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true, label = { Text("Folder name") })
            },
            dismissButton = { TextButton(onClick = { newFolderDialog = false }) { Text("Cancel") } },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = { viewModel.addBookmarkFolder(name); newFolderDialog = false }) { Text("Save") }
            }
        )
    }

    editing?.let { bm ->
        var title by remember(bm.id) { mutableStateOf(bm.title) }
        var url by remember(bm.id) { mutableStateOf(bm.url) }
        AlertDialog(
            onDismissRequest = { editing = null },
            shape = RoundedCornerShape(28.dp),
            title = { Text("Edit bookmark") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, singleLine = true, label = { Text("Name") })
                    OutlinedTextField(value = url, onValueChange = { url = it }, singleLine = true, label = { Text("URL") })
                }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } },
            confirmButton = {
                TextButton(enabled = url.isNotBlank(), onClick = { viewModel.updateBookmark(bm.id, title.trim(), url.trim()); editing = null }) { Text("Save") }
            }
        )
    }

    moving?.let { bm ->
        AlertDialog(
            onDismissRequest = { moving = null },
            shape = RoundedCornerShape(28.dp),
            title = { Text("Move to folder") },
            text = {
                Column {
                    folders.forEach { folder ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { viewModel.moveBookmarkToFolder(bm.id, folder); moving = null }.padding(vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(folderIcon(folder), contentDescription = null)
                            Text(bookmarkFolderLabel(folder), modifier = Modifier.padding(start = 16.dp).weight(1f))
                            if (bm.folder == folder) Icon(Lucide.Check, contentDescription = "Current folder")
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { moving = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun FolderRow(label: String, icon: ImageVector, count: Int, compact: Boolean, onClick: () -> Unit) {
    if (compact) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null)
            Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 20.dp).weight(1f))
            Text("$count", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    Row(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(70.dp)
                .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(20.dp))
                .padding(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.align(Alignment.TopStart))
            Text(
                "$count",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.align(Alignment.BottomEnd)
            )
        }
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 20.dp))
    }
}

@Composable
private fun BookmarkMenu(
    bm: Bookmark,
    viewModel: BrowserViewModel,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onMove: () -> Unit
) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Lucide.EllipsisVertical, contentDescription = "More options") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("Open in new tab") }, onClick = { open = false; viewModel.markBookmarkOpened(bm.id); viewModel.addTab(url = bm.url); onBack() })
            DropdownMenuItem(text = { Text("Edit") }, onClick = { open = false; onEdit() })
            DropdownMenuItem(text = { Text("Move to folder") }, onClick = { open = false; onMove() })
            DropdownMenuItem(text = { Text("Delete") }, onClick = { open = false; viewModel.removeBookmark(bm.id) })
        }
    }
}

@Composable
private fun BookmarkRow(bm: Bookmark, viewModel: BrowserViewModel, onBack: () -> Unit, onEdit: () -> Unit, onMove: () -> Unit) {
    val host = displayHost(bm.url)
    val title = bm.title.ifBlank { host }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { viewModel.markBookmarkOpened(bm.id); viewModel.requestNavigation(bm.url); onBack() }
            .padding(start = 16.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(48.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape), contentAlignment = Alignment.Center) {
            FaviconChip(host = host, label = title, size = 28.dp)
        }
        Column(modifier = Modifier.weight(1f).padding(horizontal = 18.dp)) {
            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
            Text(bm.url, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        BookmarkMenu(bm, viewModel, onBack, onEdit, onMove)
    }
}

@Composable
private fun BookmarkCard(bm: Bookmark, viewModel: BrowserViewModel, onBack: () -> Unit, onEdit: () -> Unit, onMove: () -> Unit) {
    val host = displayHost(bm.url)
    val title = bm.title.ifBlank { host }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = androidx.compose.ui.graphics.Color.Transparent,
        modifier = Modifier.fillMaxWidth().glass(RoundedCornerShape(20.dp)).clickable { viewModel.markBookmarkOpened(bm.id); viewModel.requestNavigation(bm.url); onBack() }
    ) {
        Column {
            Box(
                modifier = Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                FaviconChip(host = host, label = title, size = 56.dp)
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 14.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                    Text(host, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                BookmarkMenu(bm, viewModel, onBack, onEdit, onMove)
            }
        }
    }
}
