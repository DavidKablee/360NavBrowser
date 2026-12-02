package com.ceexplorer.browser.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ceexplorer.browser.data.Bookmark
import com.ceexplorer.browser.data.HistoryEntry
import com.ceexplorer.browser.data.displayHost
import com.ceexplorer.browser.ui.theme.Accent
import com.composables.icons.lucide.Globe
import com.composables.icons.lucide.History
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.Star

enum class SuggestionKind { Search, Site, Bookmark, History }

/** One row under the address field. [input] is what gets submitted when the row is picked. */
data class OmniboxSuggestion(val title: String, val subtitle: String, val input: String, val kind: SuggestionKind)

private fun looksLikeAddress(q: String): Boolean =
    !q.contains(' ') && (q.contains('.') || q.startsWith("http://") || q.startsWith("https://") || q.startsWith("localhost"))

/**
 * Suggestions for what is being typed: the typed text itself first (as a search or a site), then bookmark and history
 * matches. With nothing typed it offers recent history.
 */
@Composable
fun rememberOmniboxSuggestions(query: String, history: List<HistoryEntry>, bookmarks: List<Bookmark>): List<OmniboxSuggestion> =
    remember(query, history, bookmarks) {
        val q = query.trim()
        if (q.isBlank()) {
            history.take(6).map { OmniboxSuggestion(it.title.ifBlank { displayHost(it.url) }, displayHost(it.url), it.url, SuggestionKind.History) }
        } else {
            val typed = OmniboxSuggestion(
                title = q,
                subtitle = if (looksLikeAddress(q)) "Go to site" else "Search",
                input = q,
                kind = if (looksLikeAddress(q)) SuggestionKind.Site else SuggestionKind.Search
            )
            val bookmarkMatches = bookmarks
                .filter { it.url.contains(q, ignoreCase = true) || it.title.contains(q, ignoreCase = true) }
                .map { OmniboxSuggestion(it.title.ifBlank { displayHost(it.url) }, displayHost(it.url), it.url, SuggestionKind.Bookmark) }
            val historyMatches = history
                .filter { it.url.contains(q, ignoreCase = true) || it.title.contains(q, ignoreCase = true) }
                .map { OmniboxSuggestion(it.title.ifBlank { displayHost(it.url) }, displayHost(it.url), it.url, SuggestionKind.History) }
            listOf(typed) + (bookmarkMatches + historyMatches).distinctBy { it.input }.take(6)
        }
    }

/** The suggestion rows, each with a coloured icon chip by kind. */
@Composable
fun OmniboxSuggestionList(
    suggestions: List<OmniboxSuggestion>,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
    titleColor: Color = Color.Unspecified,
    subtitleColor: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Column(modifier = modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        suggestions.forEach { s ->
            val (icon, accent) = when (s.kind) {
                SuggestionKind.Search -> Lucide.Search to Accent.Blue
                SuggestionKind.Site -> Lucide.Globe to Accent.Cyan
                SuggestionKind.Bookmark -> Lucide.Star to Accent.Amber
                SuggestionKind.History -> Lucide.History to Accent.Slate
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    // The field keeps focus while you type; rows must never grab it (that also drew a stuck grey focus highlight).
                    .focusProperties { canFocus = false }
                    .clickable { onPick(s.input) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AccentIcon(icon, accent, size = 34.dp)
                Column(modifier = Modifier.padding(start = 12.dp)) {
                    Text(
                        s.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyLarge,
                        color = titleColor,
                        fontWeight = if (s.kind == SuggestionKind.Search || s.kind == SuggestionKind.Site) FontWeight.Medium else FontWeight.Normal
                    )
                    Text(
                        s.subtitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        color = subtitleColor
                    )
                }
            }
        }
    }
}
