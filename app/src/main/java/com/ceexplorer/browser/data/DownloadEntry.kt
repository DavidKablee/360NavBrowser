package com.ceexplorer.browser.data

/** Mirrors [android.app.DownloadManager]'s status constants for a tracked download. */
enum class DownloadStatus { RUNNING, PAUSED, SUCCESSFUL, FAILED }

/** A tracked download, keyed by the Android [android.app.DownloadManager] enqueue id. */
data class DownloadEntry(
    val downloadManagerId: Long,
    val fileName: String,
    val url: String,
    val mimeType: String,
    val startedAt: Long,
    val status: DownloadStatus = DownloadStatus.RUNNING,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    /** Final location once finished: a MediaStore content:// uri, or file:// on Android 9 and below. Blank for legacy entries. */
    val contentUri: String = "",
    /** Validator sent as If-Range so a resume never stitches together two different versions of a file. */
    val etag: String = "",
    val userAgent: String = "",
    /** True when downloaded by [com.ceexplorer.browser.web.DownloadEngine]; false for old DownloadManager entries. */
    val own: Boolean = false,
    val error: String = ""
)

/** Formats a byte count like "2.4 MB"; returns "" when the size isn't known yet. */
fun formatBytes(bytes: Long): String {
    if (bytes < 0) return ""
    if (bytes < 1024) return "$bytes B"
    val units = listOf("KB", "MB", "GB")
    var value = bytes / 1024.0
    var unitIndex = 0
    while (value >= 1024 && unitIndex < units.lastIndex) {
        value /= 1024.0
        unitIndex++
    }
    return "%.1f %s".format(value, units[unitIndex])
}
