package com.ceexplorer.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.Icon
import com.ceexplorer.browser.data.Bookmark
import com.ceexplorer.browser.data.HistoryEntry
import com.ceexplorer.browser.data.NewsArticle
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ceexplorer.browser.data.NtpShortcut
import com.ceexplorer.browser.data.displayHost
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.X
import java.util.Calendar


private fun greeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> "Good morning"
    in 12..17 -> "Good afternoon"
    in 18..22 -> "Good evening"
    else -> "Up late?"
}

private const val ShortcutColumns = 4

@Composable
fun NewTabHome(
    shortcuts: List<NtpShortcut>,
    onShortcutClick: (String) -> Unit,
    onAddShortcut: (label: String, url: String) -> Unit,
    onRemoveShortcut: (url: String) -> Unit,
    onSearch: (String) -> Unit,
    history: List<HistoryEntry> = emptyList(),
    bookmarks: List<Bookmark> = emptyList(),
    newsEnabled: Boolean = false,
    newsArticles: List<NewsArticle> = emptyList(),
    newsLoading: Boolean = false,
    onNewsRefresh: (force: Boolean) -> Unit = {},
    onArticleClick: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var editMode by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    val suggestions = rememberOmniboxSuggestions(query, history, bookmarks)
    fun submit(input: String = query) {
        val text = input.trim()
        if (text.isNotEmpty()) {
            focusManager.clearFocus()
            onSearch(text)
        }
    }

    // The feed asks for fresh stories whenever a new tab page appears; the view model
    // ignores the request while the stored batch is still current.
    LaunchedEffect(newsEnabled) { if (newsEnabled) onNewsRefresh(false) }

    val header: @Composable () -> Unit = {
        HomeHeader(
            query = query,
            onQueryChange = { query = it },
            onSubmit = { submit() },
            onFocusChange = { focused = it },
            focused = focused,
            showBranding = !focused
        )
    }
    val shortcutsCard: @Composable () -> Unit = {
        ShortcutsCard(
            shortcuts = shortcuts,
            editMode = editMode,
            onEditModeChange = { editMode = it },
            onShortcutClick = onShortcutClick,
            onAddClick = { showAddDialog = true },
            onRemoveShortcut = onRemoveShortcut
        )
    }

    // One list for every state, so typing in the search box never rebuilds the field
    // underneath the cursor. With the feed off and the box idle, the first row fills the
    // screen and centres itself, which keeps the original home screen look.
    val feedVisible = newsEnabled && !focused
    val centred = !newsEnabled && !focused

    LazyColumn(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = if (centred) 0.dp else if (focused) 72.dp else 24.dp,
            bottom = if (centred) 0.dp else 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "top") {
            Box(
                modifier = if (centred) Modifier.fillParentMaxHeight() else Modifier,
                contentAlignment = Alignment.Center
            ) {
                HomeColumn {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        header()
                        if (focused && suggestions.isNotEmpty()) {
                            FlatCard(
                                shape = RoundedCornerShape(28.dp),
                                modifier = Modifier.fillMaxWidth().padding(top = 14.dp)
                            ) {
                                OmniboxSuggestionList(suggestions = suggestions, onPick = { submit(it) })
                            }
                        } else if (centred) {
                            Box(modifier = Modifier.padding(top = 20.dp)) { shortcutsCard() }
                        }
                    }
                }
            }
        }

        if (feedVisible) {
            item(key = "shortcuts") { HomeColumn { shortcutsCard() } }
            item(key = "news-header") {
                HomeColumn {
                    NewsSectionHeader(
                        loading = newsLoading,
                        onRefresh = { onNewsRefresh(true) },
                        modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
                    )
                }
            }
            if (newsArticles.isEmpty()) {
                item(key = "news-empty") { HomeColumn { NewsEmptyCard(loading = newsLoading) } }
            } else {
                item(key = newsArticles.first().id) {
                    HomeColumn { NewsLeadCard(article = newsArticles.first(), onClick = onArticleClick) }
                }
                items(newsArticles.drop(1), key = { it.id }) { article ->
                    HomeColumn { NewsRowCard(article = article, onClick = onArticleClick) }
                }
            }
        }
    }

    if (showAddDialog) {
        AddShortcutDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { label, url ->
                onAddShortcut(label, normalizeShortcutUrl(url))
                showAddDialog = false
            }
        )
    }
}

/** Keeps the scrolling layout's rows to the same readable width as the centred one. */
@Composable
private fun HomeColumn(content: @Composable () -> Unit) {
    Box(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) { content() }
}

@Composable
private fun HomeHeader(
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onFocusChange: (Boolean) -> Unit,
    focused: Boolean,
    showBranding: Boolean
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        if (showBranding) {
            FlatCard(shape = CircleShape, strength = 0.8f, modifier = Modifier.padding(bottom = 14.dp).size(92.dp)) {
                androidx.compose.ui.viewinterop.AndroidView(
                    factory = { ctx ->
                        android.widget.ImageView(ctx).apply {
                            setImageResource(com.ceexplorer.browser.R.mipmap.ic_launcher_round)
                            scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                        }
                    },
                    modifier = Modifier.fillMaxSize().padding(8.dp)
                )
            }
            Text(
                text = "360Nav Browser",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = greeting(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp, bottom = 22.dp)
            )
        }
        HomeSearchField(
            query = query,
            onQueryChange = onQueryChange,
            onSubmit = onSubmit,
            onFocusChange = onFocusChange
        )
    }
}

@Composable
private fun ShortcutsCard(
    shortcuts: List<NtpShortcut>,
    editMode: Boolean,
    onEditModeChange: (Boolean) -> Unit,
    onShortcutClick: (String) -> Unit,
    onAddClick: () -> Unit,
    onRemoveShortcut: (String) -> Unit
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    FlatCard(shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editMode) "Tap × to remove" else "Shortcuts",
                    style = MaterialTheme.typography.labelLarge,
                    color = muted,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                if (shortcuts.isNotEmpty()) {
                    Text(
                        text = if (editMode) "Done" else "Edit",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.clickable { onEditModeChange(!editMode) }
                    )
                }
            }
            // Laid out as plain rows rather than a lazy grid so the whole home page can scroll.
            val cells: List<NtpShortcut?> = shortcuts + listOf(null)
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                cells.chunked(ShortcutColumns).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        row.forEach { shortcut ->
                            Box(modifier = Modifier.weight(1f)) {
                                if (shortcut == null) {
                                    AddShortcutCell(onClick = onAddClick, muted = muted)
                                } else {
                                    ShortcutCell(
                                        shortcut = shortcut,
                                        editMode = editMode,
                                        onClick = { onShortcutClick(shortcut.url) },
                                        onLongClick = { onEditModeChange(true) },
                                        onRemove = { onRemoveShortcut(shortcut.url) }
                                    )
                                }
                            }
                        }
                        repeat(ShortcutColumns - row.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShortcutCell(
    shortcut: NtpShortcut,
    editMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onRemove: () -> Unit
) {
    val host = remember(shortcut.url) { displayHost(shortcut.url) }
    Box(contentAlignment = Alignment.TopEnd, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { if (!editMode) onClick() },
                    onLongClick = onLongClick
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            FlatCard(shape = RoundedCornerShape(18.dp), strength = 0.9f, modifier = Modifier.size(56.dp)) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    FaviconChip(host = host, label = shortcut.label, size = 34.dp)
                }
            }
            Text(
                text = shortcut.label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        if (editMode) {
            Box(
                modifier = Modifier
                    .padding(end = 8.dp)
                    .size(20.dp)
                    .background(MaterialTheme.colorScheme.error, CircleShape)
                    .clickable(onClick = onRemove),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Lucide.X,
                    contentDescription = "Remove ${shortcut.label}",
                    tint = MaterialTheme.colorScheme.onError,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

@Composable
private fun AddShortcutCell(onClick: () -> Unit, muted: androidx.compose.ui.graphics.Color) {
    Column(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        FlatCard(shape = RoundedCornerShape(18.dp), strength = 0.6f, modifier = Modifier.size(56.dp)) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(Lucide.Plus, contentDescription = "Add shortcut", tint = muted)
            }
        }
        Text(
            text = "Add",
            style = MaterialTheme.typography.labelSmall,
            color = muted,
            maxLines = 1,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}

private fun normalizeShortcutUrl(input: String): String {
    val trimmed = input.trim()
    return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed else "https://$trimmed"
}

@Composable
private fun AddShortcutDialog(onDismiss: () -> Unit, onAdd: (label: String, url: String) -> Unit) {
    var label by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add shortcut") },
        text = {
            Column {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Website address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (label.isNotBlank() && url.isNotBlank()) onAdd(label, url) },
                enabled = label.isNotBlank() && url.isNotBlank()
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

/** Flat home-screen surface: solid fill plus a hairline border, with no shadow, blur or glass haze. */
@Composable
private fun FlatCard(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape,
    strength: Float = 1f,
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit
) {
    val colors = HomeSearchColors.themed()
    androidx.compose.material3.Surface(
        modifier = modifier,
        shape = shape,
        color = colors.container,
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp
    ) {
        Box(content = content)
    }
}
