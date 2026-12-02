package com.ceexplorer.browser.data

private val TOKEN = Regex(
    """<h3[^>]*>(.*?)</h3>|<a\s[^>]*?href\s*=\s*["']([^"']*)["'][^>]*>(.*?)</a>|<dl[^>]*>|</dl>""",
    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
)
private val TAGS = Regex("<[^>]+>")

private fun decode(s: String): String = s
    .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
    .replace("&#39;", "'").replace("&apos;", "'").replace("&nbsp;", " ")

/**
 * Reads the "Netscape bookmark file" that Chrome, Firefox, Edge, Brave, Opera and Safari all export. Folders are kept by
 * their own name; each browser's top-level roots map to this app's default folders.
 */
fun parseBookmarksHtml(html: String, now: Long): List<Bookmark> {
    val out = ArrayList<Bookmark>()
    val stack = ArrayList<String>()
    var pending: String? = null
    var nextId = now
    for (m in TOKEN.findAll(html)) {
        val text = m.value
        when {
            m.groups[1] != null -> pending = decode(TAGS.replace(m.groupValues[1], "")).trim()
            text.startsWith("<dl", ignoreCase = true) -> { stack.add(pending ?: stack.lastOrNull().orEmpty()); pending = null }
            text.startsWith("</dl", ignoreCase = true) -> if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex)
            else -> {
                val url = decode(m.groupValues[2]).trim()
                if (!url.startsWith("http://") && !url.startsWith("https://")) continue
                val title = decode(TAGS.replace(m.groupValues[3], "")).trim().ifBlank { url }
                out.add(Bookmark(id = nextId++, url = url, title = title, createdAt = now, folder = mapFolder(stack.lastOrNull().orEmpty())))
            }
        }
    }
    return out
}

private fun mapFolder(name: String): String = when (name.lowercase()) {
    "", "bookmarks", "bookmarks menu", "other bookmarks", "other favorites", "mobile bookmarks", "bookmarks toolbar", "favorites" -> DefaultBookmarkFolder
    "bookmarks bar", "favorites bar" -> BookmarksBarFolder
    else -> name
}
