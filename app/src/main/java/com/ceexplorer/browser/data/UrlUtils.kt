package com.ceexplorer.browser.data

/**
 * Turns whatever the user typed in the address bar into a loadable URL,
 * routing anything that doesn't look like a web address to [searchEngine] instead.
 */
fun resolveInput(input: String, searchEngine: SearchEngine): String {
    val trimmed = input.trim()
    val looksLikeUrl = trimmed.startsWith("http://") ||
        trimmed.startsWith("https://") ||
        (!trimmed.contains(" ") && trimmed.contains(".") && !trimmed.contains("..") )

    return when {
        trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
        looksLikeUrl -> "https://$trimmed"
        else -> searchEngine.buildSearchUrl(trimmed)
    }
}

/** Short host label for the omnibox's collapsed (unfocused) display, e.g. "wikipedia.org". */
fun displayHost(url: String): String =
    if (url.startsWith("file://")) "Saved page"
    else if (com.ceexplorer.browser.web.Search360.matches(url)) "360search"
    else com.ceexplorer.browser.web.WebTranslate.originalHost(url) ?: runCatching {
        val uri = android.net.Uri.parse(url)
        uri.host?.removePrefix("www.") ?: url
    }.getOrDefault(url)
