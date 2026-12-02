package com.ceexplorer.browser.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ceexplorer.browser.data.displayHost
import com.composables.icons.lucide.CloudOff
import com.composables.icons.lucide.Lucide

@Composable
fun ErrorContent(
    url: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    insecureFallbackUrl: String? = null,
    onContinueInsecure: () -> Unit = {},
    onOpenSavedCopy: (() -> Unit)? = null
) {
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
        ) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.size(72.dp)
            ) {
                Icon(
                    Lucide.CloudOff,
                    contentDescription = null,
                    modifier = Modifier.padding(20.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = if (insecureFallbackUrl != null) "Can't connect securely" else "This page can't be reached",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 16.dp),
                textAlign = TextAlign.Center
            )
            Text(
                text = displayHost(url),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
                textAlign = TextAlign.Center
            )
            if (insecureFallbackUrl != null) {
                Text(
                    text = "This site doesn't support a secure (HTTPS) connection. Continuing sends everything you type or read over an unencrypted connection.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp),
                    textAlign = TextAlign.Center
                )
            }
            Button(
                onClick = onRetry,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.padding(top = 24.dp)
            ) {
                Text("Retry")
            }
            if (onOpenSavedCopy != null) {
                androidx.compose.material3.OutlinedButton(onClick = onOpenSavedCopy, shape = MaterialTheme.shapes.small, modifier = Modifier.padding(top = 8.dp)) {
                    Text("Open saved copy")
                }
            }
            if (insecureFallbackUrl != null) {
                androidx.compose.material3.TextButton(onClick = onContinueInsecure, modifier = Modifier.padding(top = 4.dp)) {
                    Text("Continue to site (not secure)")
                }
            }
        }
    }
}
