package com.ceexplorer.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade

/**
 * A palette of distinct, brand-app-icon-like colors. The color for a given
 * host is picked deterministically so the same site always gets the same
 * color, giving the UI visual variety even before/without a real favicon.
 */
private val AvatarPalette = listOf(
    Color(0xFFEA4335), // red
    Color(0xFFFBBC04), // amber
    Color(0xFF34A853), // green
    Color(0xFF4285F4), // blue
    Color(0xFF9C27B0), // purple
    Color(0xFF00ACC1), // cyan
    Color(0xFFFF7043), // deep orange
    Color(0xFF5C6BC0), // indigo
    Color(0xFFEC407A), // pink
    Color(0xFF26A69A)  // teal
)

private fun colorForHost(host: String): Color {
    val index = (host.sumOf { it.code } % AvatarPalette.size + AvatarPalette.size) % AvatarPalette.size
    return AvatarPalette[index]
}

private val GoogleHost = Regex("""(.*\.)?(google\.[a-z]{2,3}(\.[a-z]{2})?|goo\.gl|gmail\.com)""")

/**
 * Circular site icon: tries to load the real favicon for [host] and falls
 * back to a colored initial avatar (never a flat gray circle) while loading
 * or if the favicon fails to load.
 */
@Composable
fun FaviconChip(host: String, label: String, size: Dp, modifier: Modifier = Modifier) {
    var showFallback by remember(host) { mutableStateOf(false) }
    val avatarColor = remember(host) { colorForHost(host) }

    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        modifier = modifier.size(size)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            // The icon comes from the site itself, never from an icon service. Google sites get a letter, not their logo.
            if (showFallback || host.isBlank() || com.ceexplorer.browser.web.isLocalOrPrivateHost(host) || GoogleHost.matches(host)) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(avatarColor),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label.take(1).uppercase(),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            } else {
                val context = androidx.compose.ui.platform.LocalContext.current
                val saved = remember(host) { com.ceexplorer.browser.web.SiteIcons.file(context, host) }
                AsyncImage(
                    model = ImageRequest.Builder(coil3.compose.LocalPlatformContext.current)
                        .data(saved ?: "https://$host/favicon.ico")
                        .crossfade(true)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    onError = { showFallback = true },
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            }
        }
    }
}
