package com.ceexplorer.browser.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ceexplorer.browser.data.Tab
import com.ceexplorer.browser.data.displayHost
import com.composables.icons.lucide.Globe
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.VenetianMask
import com.composables.icons.lucide.X

val IncognitoAccent = androidx.compose.ui.graphics.Color(0xFFA78BFA)
val IncognitoTop = androidx.compose.ui.graphics.Color(0xFF33205C)
val IncognitoBottom = androidx.compose.ui.graphics.Color(0xFF150E29)
val IncognitoText = androidx.compose.ui.graphics.Color(0xFFEDE9FE)

@Composable
fun TabCard(
    tab: Tab,
    isActive: Boolean,
    onSelect: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val previewBitmap = remember(tab.previewPath) {
        tab.previewPath?.let { path -> runCatching { BitmapFactory.decodeFile(path) }.getOrNull() }
    }

    val cardShape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp)
    val incognito = tab.isIncognito
    Card(
        shape = cardShape,
        modifier = modifier
            .aspectRatio(0.8f)
            .then(
                if (incognito) Modifier.background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(listOf(IncognitoTop, IncognitoBottom)), cardShape
                ) else Modifier.glass(cardShape)
            )
            .clickable(onClick = onSelect),
        border = when {
            isActive -> BorderStroke(2.dp, if (incognito) IncognitoAccent else MaterialTheme.colorScheme.primary)
            incognito -> BorderStroke(1.dp, IncognitoAccent.copy(alpha = 0.55f))
            else -> null
        },
        colors = CardDefaults.cardColors(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            contentColor = if (incognito) IncognitoText else MaterialTheme.colorScheme.onSurface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (tab.isIncognito) {
                    Icon(Lucide.VenetianMask, contentDescription = "Incognito", tint = IncognitoAccent, modifier = Modifier.size(16.dp))
                } else {
                    val favicon = tab.favicon
                    if (favicon != null) {
                        Image(
                            bitmap = favicon.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(Lucide.Globe, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
                Text(
                    text = if (tab.isHome) "New tab" else displayHost(tab.url),
                    modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelMedium
                )
                IconButton(onClick = onClose, modifier = Modifier.size(20.dp)) {
                    Icon(Lucide.X, contentDescription = "Close tab", modifier = Modifier.size(14.dp))
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = true),
                contentAlignment = Alignment.Center
            ) {
                if (previewBitmap != null) {
                    Image(
                        bitmap = previewBitmap.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = tab.displayTitle,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
        }
    }
}
