package com.ceexplorer.browser.web

import android.content.Context
import android.webkit.WebView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** One page saved for offline reading: a single-file web archive (.mht) in app storage. */
data class OfflinePage(
    val id: Long,
    val title: String,
    val url: String,
    val savedAt: Long,
    val sizeBytes: Long
) {
    /** The address that reopens this page without a network connection. */
    fun fileUrl(context: Context): String = "file://" + OfflinePages.fileFor(context, id).absolutePath
}

/** Saves pages as web archives and keeps the list of them. Pages live in app-private storage. */
object OfflinePages {
    private const val PREFS = "offline_pages"
    private const val KEY_LIST = "list"

    private val _pages = MutableStateFlow<List<OfflinePage>>(emptyList())
    val pages: StateFlow<List<OfflinePage>> = _pages.asStateFlow()
    private var loaded = false

    fun fileFor(context: Context, id: Long): File = File(File(context.filesDir, "offline").apply { mkdirs() }, "$id.mht")

    @Synchronized
    fun init(context: Context) {
        if (loaded) return
        loaded = true
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LIST, null) ?: return
        _pages.value = runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                OfflinePage(o.getLong("id"), o.optString("title"), o.getString("url"), o.optLong("savedAt"), o.optLong("size"))
            }.filter { fileFor(context, it.id).exists() }
        }.getOrDefault(emptyList())
    }

    private fun persist(context: Context) {
        val arr = JSONArray()
        _pages.value.forEach {
            arr.put(JSONObject().put("id", it.id).put("title", it.title).put("url", it.url).put("savedAt", it.savedAt).put("size", it.sizeBytes))
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_LIST, arr.toString()).apply()
    }

    /** The saved copy of [url], if any (compared without a fragment). */
    fun findByUrl(url: String): OfflinePage? {
        val key = url.substringBefore('#')
        return _pages.value.firstOrNull { it.url.substringBefore('#') == key }
    }

    /** Archives what [webView] is showing. [onDone] gets the saved entry, or null when the archive failed. Call on the main thread. */
    fun save(context: Context, webView: WebView, title: String, url: String, onDone: (OfflinePage?) -> Unit) {
        init(context)
        val app = context.applicationContext
        val id = System.currentTimeMillis()
        val file = fileFor(app, id)
        webView.saveWebArchive(file.absolutePath, false) { path ->
            if (path == null || !file.exists() || file.length() == 0L) {
                file.delete()
                onDone(null)
                return@saveWebArchive
            }
            // Saving the same page again replaces the older copy instead of piling up duplicates.
            findByUrl(url)?.let { delete(app, it.id) }
            val page = OfflinePage(id, title.ifBlank { url }, url, id, file.length())
            _pages.value = listOf(page) + _pages.value
            persist(app)
            onDone(page)
        }
    }

    fun delete(context: Context, id: Long) {
        fileFor(context, id).delete()
        _pages.value = _pages.value.filterNot { it.id == id }
        persist(context)
    }

    fun clear(context: Context) {
        _pages.value.forEach { fileFor(context, it.id).delete() }
        _pages.value = emptyList()
        persist(context)
    }
}
