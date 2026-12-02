package com.ceexplorer.browser.web

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import com.ceexplorer.browser.data.DownloadEntry
import com.ceexplorer.browser.data.DownloadStatus

/** Live status/progress for an in-flight or finished [DownloadManager] entry; null if the record is gone. */
data class DownloadProgress(val status: DownloadStatus, val downloadedBytes: Long, val totalBytes: Long)

fun queryDownloadProgress(context: Context, downloadManagerId: Long): DownloadProgress? {
    val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    val cursor = manager.query(DownloadManager.Query().setFilterById(downloadManagerId)) ?: return null
    cursor.use {
        if (!it.moveToFirst()) return null
        val statusCol = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
        val downloaded = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
        val total = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
        val status = when (statusCol) {
            DownloadManager.STATUS_SUCCESSFUL -> DownloadStatus.SUCCESSFUL
            DownloadManager.STATUS_FAILED -> DownloadStatus.FAILED
            else -> DownloadStatus.RUNNING
        }
        return DownloadProgress(status, downloaded, total)
    }
}
