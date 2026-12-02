package com.ceexplorer.browser.web

import android.content.Context
import android.graphics.Bitmap
import java.io.File
import java.util.concurrent.Executors

/**
 * Icons the visited sites themselves provided, so no outside icon service has to be told which sites you keep.
 * Kept in the cache folder and removed along with browsing data. Incognito tabs never write here.
 */
object SiteIcons {
    private val io = Executors.newSingleThreadExecutor()

    private fun folder(context: Context) = File(context.applicationContext.cacheDir, "site_icons")

    private fun name(host: String) = host.lowercase().removePrefix("www.").replace(Regex("[^a-z0-9.-]"), "_") + ".png"

    fun file(context: Context, host: String): File? = File(folder(context), name(host)).takeIf { it.length() > 0 }

    fun save(context: Context, host: String, icon: Bitmap) {
        if (host.isBlank()) return
        val copy = runCatching { icon.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull() ?: return
        val target = File(folder(context).apply { mkdirs() }, name(host))
        io.execute { runCatching { target.outputStream().use { copy.compress(Bitmap.CompressFormat.PNG, 100, it) } } }
    }

    fun clear(context: Context) {
        runCatching { folder(context).deleteRecursively() }
    }
}
