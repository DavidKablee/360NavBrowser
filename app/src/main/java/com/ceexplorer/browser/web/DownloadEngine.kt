package com.ceexplorer.browser.web

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.CookieManager
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.ceexplorer.browser.MainActivity
import com.ceexplorer.browser.data.BrowserRepository
import com.ceexplorer.browser.data.DownloadEntry
import com.ceexplorer.browser.data.DownloadStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * The app's own download engine. Unlike [android.app.DownloadManager] it can pause and resume:
 * bytes are streamed into a `.part` file in app storage, and a resume asks the server for
 * `Range: bytes=<size>-` (guarded by `If-Range` so a changed file restarts cleanly). Finished
 * files are copied into the public Downloads folder. It is the single owner of the download list,
 * so transfers keep running (inside [DownloadService]) after the UI is gone.
 */
object DownloadEngine {
    private lateinit var app: Context
    private lateinit var repository: BrowserRepository
    private var initialised = false

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = ConcurrentHashMap<Long, Job>()
    private val connections = ConcurrentHashMap<Long, HttpURLConnection>()
    private val idCounter = AtomicLong(System.currentTimeMillis())

    private val _entries = MutableStateFlow<List<DownloadEntry>>(emptyList())
    val entries: StateFlow<List<DownloadEntry>> = _entries.asStateFlow()

    /** Emits an entry id when it starts or reaches a final state, so the UI can show its banner. */
    private val _events = MutableSharedFlow<Long>(extraBufferCapacity = 16)
    val events: SharedFlow<Long> = _events.asSharedFlow()

    @Synchronized
    fun init(context: Context) {
        if (initialised) return
        initialised = true
        app = context.applicationContext
        repository = BrowserRepository(app)
        // Anything still "running" from a previous process has no live transfer: own downloads can
        // be resumed from their .part file; legacy DownloadManager ones are resolved once.
        _entries.value = repository.loadDownloads().map { e ->
            if (e.status != DownloadStatus.RUNNING) e
            else if (e.own) e.copy(status = DownloadStatus.PAUSED)
            else {
                val p = queryDownloadProgress(app, e.downloadManagerId)
                e.copy(
                    status = if (p == null || p.status == DownloadStatus.RUNNING) DownloadStatus.FAILED else p.status,
                    downloadedBytes = p?.downloadedBytes ?: e.downloadedBytes,
                    totalBytes = p?.totalBytes ?: e.totalBytes
                )
            }
        }
        save()
    }

    /** Cookie jars of downloads started somewhere other than a normal tab (incognito). */
    private val cookieJars = java.util.concurrent.ConcurrentHashMap<Long, CookieManager>()

    fun enqueue(url: String, userAgent: String, contentDisposition: String, mimeType: String, cookies: CookieManager? = null): DownloadEntry {
        val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
        // Servers often label everything application/octet-stream; the extension is the better hint.
        val extMime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(fileName.substringAfterLast('.', "").lowercase()) ?: ""
        val resolvedMime = if (mimeType.isBlank() || mimeType.startsWith("application/octet-stream") || mimeType == "binary/octet-stream") extMime.ifBlank { mimeType } else mimeType
        val entry = DownloadEntry(
            downloadManagerId = idCounter.incrementAndGet(),
            fileName = fileName,
            url = url,
            mimeType = resolvedMime,
            startedAt = System.currentTimeMillis(),
            status = DownloadStatus.RUNNING,
            userAgent = userAgent,
            own = true
        )
        cookies?.let { cookieJars[entry.downloadManagerId] = it }
        _entries.update { listOf(entry) + it }
        save()
        _events.tryEmit(entry.downloadManagerId)
        launchTransfer(entry.downloadManagerId)
        return entry
    }

    fun pause(id: Long) {
        val entry = find(id) ?: return
        if (entry.status != DownloadStatus.RUNNING || !entry.own) return
        update(id) { it.copy(status = DownloadStatus.PAUSED) }
        save()
        stopTransfer(id)
    }

    fun pauseAll() = _entries.value.filter { it.status == DownloadStatus.RUNNING && it.own }.forEach { pause(it.downloadManagerId) }

    /** Continues a paused or failed download from the bytes already on disk. Legacy entries restart fresh. */
    fun resume(id: Long) {
        val entry = find(id) ?: return
        if (entry.status != DownloadStatus.PAUSED && entry.status != DownloadStatus.FAILED) return
        if (!entry.own) {
            removeEntry(id)
            enqueue(entry.url, entry.userAgent, "", entry.mimeType)
            return
        }
        update(id) { it.copy(status = DownloadStatus.RUNNING, error = "") }
        save()
        launchTransfer(id)
    }

    /** Removes the entry and deletes its file (finished or partial). */
    fun delete(id: Long) {
        val entry = find(id) ?: return
        stopTransfer(id)
        partFile(id).delete()
        runCatching {
            when {
                entry.contentUri.startsWith("file:") -> File(Uri.parse(entry.contentUri).path.orEmpty()).delete()
                entry.contentUri.isNotBlank() -> app.contentResolver.delete(Uri.parse(entry.contentUri), null, null)
                !entry.own -> (app.getSystemService(Context.DOWNLOAD_SERVICE) as android.app.DownloadManager).remove(id)
            }
        }
        removeEntry(id)
    }

    /** Drops finished/failed rows from the list but leaves downloaded files alone. */
    fun clearFinished() {
        val keep = setOf(DownloadStatus.RUNNING, DownloadStatus.PAUSED)
        _entries.value.filter { it.status !in keep }.forEach { partFile(it.downloadManagerId).delete() }
        _entries.update { l -> l.filter { it.status in keep } }
        save()
    }

    /** A uri another app can open: the MediaStore uri, or a FileProvider uri for pre-Android 10 files. */
    fun openableUri(context: Context, entry: DownloadEntry): Uri? {
        if (entry.contentUri.isBlank()) {
            return runCatching {
                (context.getSystemService(Context.DOWNLOAD_SERVICE) as android.app.DownloadManager)
                    .getUriForDownloadedFile(entry.downloadManagerId)
            }.getOrNull()
        }
        val uri = Uri.parse(entry.contentUri)
        if (uri.scheme != "file") return uri
        return runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(uri.path.orEmpty()))
        }.getOrNull()
    }

    // ---- transfer ----

    private fun launchTransfer(id: Long) {
        DownloadService.start(app)
        jobs[id]?.cancel()
        jobs[id] = scope.launch {
            try {
                transfer(id, allowRestart = true)
            } catch (e: Exception) {
                // A pause/delete closes the socket, which surfaces here; only a still-running entry is a real failure.
                if (find(id)?.status == DownloadStatus.RUNNING && isActive) fail(id, e.message ?: "Download failed")
            } finally {
                connections.remove(id)
            }
        }
    }

    private fun stopTransfer(id: Long) {
        connections.remove(id)?.let { runCatching { it.disconnect() } }
        jobs.remove(id)?.cancel()
    }

    private suspend fun transfer(id: Long, allowRestart: Boolean) {
        val entry = find(id) ?: return
        val part = partFile(id)
        part.parentFile?.mkdirs()
        var offset = if (part.exists()) part.length() else 0L

        val conn = ProxyManager.open(URL(entry.url))
        connections[id] = conn
        conn.connectTimeout = 20_000
        conn.readTimeout = 20_000
        conn.instanceFollowRedirects = true
        conn.setRequestProperty("Accept-Encoding", "identity")
        if (entry.userAgent.isNotBlank()) conn.setRequestProperty("User-Agent", entry.userAgent)
        (cookieJars[id] ?: CookieManager.getInstance()).getCookie(entry.url)?.takeIf { it.isNotBlank() }?.let { conn.setRequestProperty("Cookie", it) }
        if (offset > 0) {
            conn.setRequestProperty("Range", "bytes=$offset-")
            if (entry.etag.isNotBlank()) conn.setRequestProperty("If-Range", entry.etag)
        }

        try {
            val code = conn.responseCode
            if (code == 416 && allowRestart) {
                // Our offset no longer fits the file on the server: start over once.
                part.delete()
                conn.disconnect()
                transfer(id, allowRestart = false)
                return
            }
            if (code != 200 && code != 206) throw IOException("Server responded $code")

            val append = code == 206 && offset > 0
            if (!append) offset = 0L
            val total = when {
                code == 206 -> conn.getHeaderField("Content-Range")?.substringAfter('/')?.toLongOrNull()
                    ?: conn.contentLengthLong.takeIf { it >= 0 }?.plus(offset) ?: -1L
                else -> conn.contentLengthLong
            }
            val validator = conn.getHeaderField("ETag")?.takeIf { !it.startsWith("W/") }
                ?: conn.getHeaderField("Last-Modified") ?: ""
            update(id) { it.copy(totalBytes = total, etag = validator) }

            var written = offset
            var lastReport = 0L
            FileOutputStream(part, append).use { out ->
                conn.inputStream.use { input ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        if (find(id)?.status != DownloadStatus.RUNNING) return
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        written += n
                        val now = System.currentTimeMillis()
                        if (now - lastReport > 400) {
                            lastReport = now
                            update(id) { if (it.status == DownloadStatus.RUNNING) it.copy(downloadedBytes = written) else it }
                        }
                    }
                }
            }
            if (total > 0 && written != total) throw IOException("Connection closed early")
            update(id) { if (it.status == DownloadStatus.RUNNING) it.copy(downloadedBytes = written, totalBytes = written) else it }
            if (find(id)?.status == DownloadStatus.RUNNING) finish(id, part)
        } finally {
            runCatching { conn.disconnect() }
        }
    }

    /** Moves the finished .part into the public Downloads folder and marks the entry successful. */
    private fun finish(id: Long, part: File) {
        val entry = find(id) ?: return
        val mime = entry.mimeType.ifBlank { "application/octet-stream" }
        var name = entry.fileName
        val location: String
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = app.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: throw IOException("Can't create file in Downloads")
            resolver.openOutputStream(uri)?.use { out -> part.inputStream().use { it.copyTo(out) } } ?: throw IOException("Can't write to Downloads")
            resolver.update(uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
            // MediaStore renames duplicates ("name (1).ext"); show the real name.
            resolver.query(uri, arrayOf(MediaStore.Downloads.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) name = it.getString(0) ?: name
            }
            location = uri.toString()
        } else {
            val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).apply { mkdirs() }
            var target = File(dir, name)
            var n = 1
            while (target.exists()) {
                val dot = name.lastIndexOf('.')
                target = File(dir, if (dot > 0) "${name.substring(0, dot)} ($n)${name.substring(dot)}" else "$name ($n)")
                n++
            }
            part.copyTo(target, overwrite = false)
            name = target.name
            MediaScannerConnection.scanFile(app, arrayOf(target.path), arrayOf(mime), null)
            location = Uri.fromFile(target).toString()
        }
        part.delete()
        update(id) { it.copy(status = DownloadStatus.SUCCESSFUL, fileName = name, contentUri = location, error = "") }
        save()
        _events.tryEmit(id)
        notifyFinished(find(id) ?: return)
    }

    private fun fail(id: Long, message: String) {
        update(id) { it.copy(status = DownloadStatus.FAILED, error = message) }
        save()
        _events.tryEmit(id)
    }

    // ---- state helpers ----

    private fun find(id: Long) = _entries.value.firstOrNull { it.downloadManagerId == id }

    private fun update(id: Long, f: (DownloadEntry) -> DownloadEntry) {
        _entries.update { l -> l.map { if (it.downloadManagerId == id) f(it) else it } }
    }

    private fun removeEntry(id: Long) {
        _entries.update { l -> l.filterNot { it.downloadManagerId == id } }
        save()
    }

    private fun save() = repository.saveDownloads(_entries.value)

    private fun partFile(id: Long) = File(app.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: app.filesDir, "$id.part")

    private fun notifyFinished(entry: DownloadEntry) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel(app)
        val open = PendingIntent.getActivity(
            app, entry.downloadManagerId.toInt(),
            Intent(app, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(EXTRA_OPEN_DOWNLOAD, entry.downloadManagerId),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        nm.notify(
            entry.downloadManagerId.toInt(),
            NotificationCompat.Builder(app, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle(entry.fileName)
                .setContentText("Download complete")
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
        )
    }

    /** Intent extra on the "Download complete" notification: the id of the file to open when tapped. */
    const val EXTRA_OPEN_DOWNLOAD = "open_download_id"

    internal const val CHANNEL_ID = "downloads"

    internal fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Downloads", NotificationManager.IMPORTANCE_LOW))
        }
    }
}
