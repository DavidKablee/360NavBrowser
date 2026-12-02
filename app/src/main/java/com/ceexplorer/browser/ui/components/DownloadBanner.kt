package com.ceexplorer.browser.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ceexplorer.browser.data.DownloadEntry
import com.ceexplorer.browser.data.DownloadStatus
import com.ceexplorer.browser.data.formatBytes
import com.composables.icons.lucide.Archive
import com.composables.icons.lucide.CircleAlert
import com.composables.icons.lucide.CircleCheck
import com.composables.icons.lucide.Download
import com.composables.icons.lucide.FileText
import com.composables.icons.lucide.Image
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Music
import com.composables.icons.lucide.Pause
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.Video
import com.composables.icons.lucide.X

/** A sensible Lucide glyph for a file's mime type, shared by the download banner and the Downloads screen. */
fun downloadIconFor(mimeType: String): ImageVector = when {
    mimeType.startsWith("image/") -> Lucide.Image
    mimeType.startsWith("video/") -> Lucide.Video
    mimeType.startsWith("audio/") -> Lucide.Music
    mimeType.startsWith("text/") || mimeType == "application/pdf" -> Lucide.FileText
    mimeType.contains("zip") || mimeType.contains("compressed") || mimeType.contains("archive") -> Lucide.Archive
    else -> Lucide.Download
}

/**
 * Transient floating card shown over the page when a download starts,
 * finishes, or fails. Mirrors the app's floating-pill chrome rather than a
 * full-width system-style bar.
 */
@Composable
fun DownloadNotificationBanner(
    entry: DownloadEntry,
    onDetails: () -> Unit,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onPauseResume: () -> Unit = {},
    onOpen: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 8.dp,
        tonalElevation = 2.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                when (entry.status) {
                    DownloadStatus.RUNNING -> {
                        val progress = if (entry.totalBytes > 0) entry.downloadedBytes / entry.totalBytes.toFloat() else null
                        if (progress != null) {
                            CircularProgressIndicator(progress = { progress }, modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                        } else {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                        }
                    }
                    DownloadStatus.PAUSED -> Icon(
                        Lucide.Pause,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    DownloadStatus.SUCCESSFUL -> Icon(
                        Lucide.CircleCheck,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    DownloadStatus.FAILED -> Icon(
                        Lucide.CircleAlert,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 10.dp)
            ) {
                Text(
                    text = entry.fileName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge
                )
                Text(
                    text = downloadStatusLabel(entry),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (entry.status == DownloadStatus.FAILED) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                if ((entry.status == DownloadStatus.RUNNING || entry.status == DownloadStatus.PAUSED) && entry.totalBytes > 0) {
                    LinearProgressIndicator(
                        progress = { entry.downloadedBytes / entry.totalBytes.toFloat() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    )
                }
            }

            if (entry.status == DownloadStatus.FAILED) {
                TextButton(onClick = onRetry) { Text("Resume") }
            }
            if (entry.own && (entry.status == DownloadStatus.RUNNING || entry.status == DownloadStatus.PAUSED)) {
                IconButton(onClick = onPauseResume, modifier = Modifier.size(36.dp)) {
                    Icon(
                        if (entry.status == DownloadStatus.RUNNING) Lucide.Pause else Lucide.Play,
                        contentDescription = if (entry.status == DownloadStatus.RUNNING) "Pause" else "Resume"
                    )
                }
            }
            if (entry.status == DownloadStatus.SUCCESSFUL) {
                TextButton(onClick = onOpen) { Text("Open") }
            } else {
                TextButton(onClick = onDetails) { Text("Details") }
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                Icon(Lucide.X, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
            }
        }
    }
}

private fun downloadStatusLabel(entry: DownloadEntry): String = when (entry.status) {
    DownloadStatus.RUNNING -> {
        val total = formatBytes(entry.totalBytes)
        if (total.isNotEmpty()) "${formatBytes(entry.downloadedBytes)} of $total" else "Downloading…"
    }
    DownloadStatus.PAUSED -> "Paused • ${formatBytes(entry.downloadedBytes)}" + formatBytes(entry.totalBytes).let { if (it.isEmpty()) "" else " of $it" }
    DownloadStatus.SUCCESSFUL -> "Download complete"
    DownloadStatus.FAILED -> "Download failed"
}
