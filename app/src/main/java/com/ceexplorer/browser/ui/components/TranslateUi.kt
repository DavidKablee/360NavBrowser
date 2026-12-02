package com.ceexplorer.browser.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ceexplorer.browser.web.TranslateLanguage
import com.ceexplorer.browser.web.WebTranslate
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Languages
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.X

/** Searchable list of every language pages can be translated into; the language used last floats to the top. */
@Composable
fun TranslateLanguageDialog(
    lastUsed: String,
    onPick: (TranslateLanguage) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val list = WebTranslate.languages
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Translate this page to") },
        text = {
            Column {
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    placeholder = { Text("Search ${list.size} languages") },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                val filtered = remember(query, lastUsed) {
                    val q = query.trim()
                    val matches = if (q.isEmpty()) list else list.filter { it.name.contains(q, true) || it.nativeName.contains(q, true) || it.code.equals(q, true) }
                    if (q.isEmpty() && lastUsed.isNotEmpty()) matches.sortedByDescending { it.code == lastUsed } else matches
                }
                LazyColumn(Modifier.heightIn(max = 380.dp).padding(top = 8.dp)) {
                    items(filtered, key = { it.code }) { lang ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onPick(lang) }.padding(vertical = 12.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(lang.name, style = MaterialTheme.typography.bodyLarge)
                                if (lang.nativeName.isNotBlank() && lang.nativeName != lang.name) {
                                    Text(lang.nativeName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (lang.code == lastUsed) Icon(Lucide.Check, contentDescription = "Last used", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** Floating card over a translated page: which language it's in, with Original and Change. */
@Composable
fun TranslateBanner(
    language: String,
    onShowOriginal: () -> Unit,
    onChangeLanguage: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 8.dp,
        tonalElevation = 2.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Lucide.Languages, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            Text(
                "Translated to $language",
                style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f).padding(start = 10.dp)
            )
            TextButton(onClick = onShowOriginal) { Text("Original") }
            TextButton(onClick = onChangeLanguage) { Text("Change") }
            IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                Icon(Lucide.X, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
            }
        }
    }
}
