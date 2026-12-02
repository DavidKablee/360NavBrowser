package com.ceexplorer.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalFocusManager
import com.ceexplorer.browser.data.Bookmark
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.VenetianMask

/** What a new incognito tab shows: the privacy explainer, in a fixed dark look regardless of app theme. */
@Composable
fun IncognitoHome(
    onSearch: (String) -> Unit,
    modifier: Modifier = Modifier,
    bookmarks: List<Bookmark> = emptyList()
) {
    var query by remember { mutableStateOf("") }
    var focused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    // Incognito never surfaces regular browsing history, only the typed text and bookmarks.
    val suggestions = rememberOmniboxSuggestions(query, emptyList(), bookmarks)
    fun submit(input: String = query) {
        val value = input.trim()
        if (value.isNotEmpty()) {
            focusManager.clearFocus()
            onSearch(value)
        }
    }
    val text = IncognitoText
    val muted = IncognitoText.copy(alpha = 0.72f)
    Box(
        modifier = modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF211B33), Color(0xFF14101F))))
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(top = 72.dp, bottom = 28.dp)
        ) {
            HomeSearchField(
                query = query,
                onQueryChange = { query = it },
                onSubmit = { submit() },
                onFocusChange = { focused = it },
                colors = HomeSearchColors(
                    container = Color.White.copy(alpha = 0.08f),
                    border = IncognitoAccent.copy(alpha = 0.40f),
                    text = IncognitoText,
                    hint = IncognitoText.copy(alpha = 0.60f),
                    accent = IncognitoAccent
                )
            )
            Spacer(Modifier.height(24.dp))
            if (focused && query.isNotBlank()) {
                Box(
                    Modifier.fillMaxWidth()
                        .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(24.dp))
                        .border(1.dp, IncognitoAccent.copy(alpha = 0.40f), RoundedCornerShape(24.dp))
                ) {
                    OmniboxSuggestionList(
                        suggestions = suggestions,
                        onPick = { submit(it) },
                        titleColor = IncognitoText,
                        subtitleColor = IncognitoText.copy(alpha = 0.65f)
                    )
                }
            } else {
            Box(
                modifier = Modifier.size(84.dp).background(IncognitoText, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Lucide.VenetianMask, contentDescription = null, tint = IncognitoBottom, modifier = Modifier.size(48.dp))
            }
            Spacer(Modifier.height(20.dp))
            Text("You've gone incognito", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold, color = text)
            Spacer(Modifier.height(14.dp))
            Text(
                "Now you can browse privately, and other people who use this device won't see your activity. However, downloads and bookmarks will be saved.",
                style = MaterialTheme.typography.bodyLarge, color = text
            )
            Spacer(Modifier.height(20.dp))
            Text("360Nav Browser won't save the following information:", style = MaterialTheme.typography.bodyLarge, color = text)
            if (com.ceexplorer.browser.web.IncognitoSession.isIsolated) {
                Bullets(listOf("Your browsing history", "Cookies and site data", "Information entered in forms"), muted)
            } else {
                Bullets(listOf("Your browsing history", "Cookies"), muted)
                Spacer(Modifier.height(8.dp))
                Text(
                    "This device's WebView is too old to keep other site data apart. Updating Android System WebView fixes that.",
                    style = MaterialTheme.typography.bodyMedium, color = text
                )
            }
            Spacer(Modifier.height(16.dp))
            Text("Your activity might still be visible to:", style = MaterialTheme.typography.bodyLarge, color = text)
            Bullets(listOf("Websites you visit", "Your employer or school", "Your internet service provider"), muted)
            Spacer(Modifier.height(24.dp))
            val shape = RoundedCornerShape(18.dp)
            Row(
                modifier = Modifier.fillMaxWidth()
                    .border(1.dp, IncognitoAccent.copy(alpha = 0.45f), shape)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Third-party cookies blocked", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = text)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Sites can't use cookies that track you across the web in incognito tabs. Features on some sites may break.",
                        style = MaterialTheme.typography.bodySmall, color = muted
                    )
                }
                Switch(
                    checked = true,
                    onCheckedChange = null,
                    enabled = false,
                    colors = SwitchDefaults.colors(
                        disabledCheckedTrackColor = IncognitoAccent,
                        disabledCheckedThumbColor = IncognitoBottom
                    )
                )
            }
            }
        }
    }
}

@Composable
private fun Bullets(items: List<String>, color: Color) {
    Column(Modifier.padding(top = 6.dp, start = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items.forEach { Text("•  $it", style = MaterialTheme.typography.bodyMedium, color = color) }
    }
}
