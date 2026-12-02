package com.ceexplorer.browser.data

import org.json.JSONObject

enum class UserScriptRunAt(val label: String, val key: String) {
    START("Document start", "document-start"),
    END("Document end", "document-end"),
    IDLE("After page load", "document-idle");

    companion object {
        fun fromKey(key: String?): UserScriptRunAt = entries.firstOrNull { it.key == key } ?: END
    }
}

/** A Tampermonkey-style user script. [matches] / [excludes] are the raw @match/@include and @exclude lines. */
data class UserScript(
    val id: Long,
    val name: String,
    val description: String,
    val version: String,
    val code: String,
    val matches: List<String>,
    val excludes: List<String>,
    val runAt: UserScriptRunAt,
    val enabled: Boolean,
    val sourceUrl: String?,
    val installedAt: Long
) {
    val matchSummary: String
        get() = if (matches.isEmpty()) "Every page" else matches.joinToString(", ") { it.removePrefix("*://") }
}

private val META_LINE = Regex("""^\s*//\s*@([\w:-]+)\s*(.*?)\s*$""")

/**
 * Reads the `// ==UserScript==` header. A script with no header (or no @match/@include) runs everywhere, so
 * pasted snippets work; one with explicit patterns only runs where they match.
 */
fun parseUserScript(code: String, sourceUrl: String?, id: Long, now: Long): UserScript? {
    if (code.isBlank()) return null
    var inHeader = false
    var name: String? = null
    var description = ""
    var version = ""
    var runAt = UserScriptRunAt.END
    val matches = ArrayList<String>()
    val excludes = ArrayList<String>()
    for (line in code.lineSequence()) {
        val t = line.trim()
        if (t.startsWith("// ==UserScript==")) { inHeader = true; continue }
        if (t.startsWith("// ==/UserScript==")) break
        if (!inHeader) continue
        val m = META_LINE.matchEntire(line) ?: continue
        val (key, value) = m.destructured
        when (key) {
            "name" -> if (name == null) name = value
            "description" -> if (description.isEmpty()) description = value
            "version" -> version = value
            "match", "include" -> if (value.isNotEmpty()) matches.add(value)
            "exclude", "exclude-match" -> if (value.isNotEmpty()) excludes.add(value)
            "run-at" -> runAt = UserScriptRunAt.fromKey(value)
        }
    }
    val fallbackName = sourceUrl?.substringAfterLast('/')?.substringBefore('?')?.removeSuffix(".user.js")?.ifBlank { null }
    return UserScript(
        id = id,
        name = name?.takeIf { it.isNotBlank() } ?: fallbackName ?: "Untitled script",
        description = description,
        version = version,
        code = code,
        matches = matches,
        excludes = excludes,
        runAt = runAt,
        enabled = true,
        sourceUrl = sourceUrl,
        installedAt = now
    )
}

private fun escapeRegex(s: String): String = buildString {
    for (c in s) {
        if (c.isLetterOrDigit() || c == '_') append(c) else append('\\').append(c)
    }
}

/** Converts an @match / @include / @exclude pattern into a JavaScript regular-expression source string. */
fun userScriptPatternToRegex(pattern: String): String {
    val p = pattern.trim()
    if (p == "<all_urls>" || p == "*") return "^https?://.*"
    if (p.length > 2 && p.startsWith("/") && p.endsWith("/")) return p.substring(1, p.length - 1)
    val schemeEnd = p.indexOf("://")
    val chromeStyle = schemeEnd > 0 && p.indexOf('/', schemeEnd + 3) > 0 &&
        (p.substring(0, schemeEnd) == "*" || p.substring(0, schemeEnd).all { it.isLetter() })
    if (chromeStyle) {
        val scheme = p.substring(0, schemeEnd)
        val rest = p.substring(schemeEnd + 3)
        val slash = rest.indexOf('/')
        val host = rest.substring(0, slash)
        val path = rest.substring(slash)
        val schemeRx = if (scheme == "*") "https?" else escapeRegex(scheme)
        val hostRx = when {
            host == "*" -> "[^/]+"
            host.startsWith("*.") -> "(?:[^/]+\\.)?" + escapeRegex(host.substring(2))
            else -> escapeRegex(host).replace("\\*", "[^/]*")
        }
        val pathRx = path.split('*').joinToString(".*") { escapeRegex(it) }
        return "^$schemeRx://$hostRx$pathRx$"
    }
    // Glob: '*' matches anything, '?' one character.
    val glob = p.map { c ->
        when (c) {
            '*' -> ".*"
            '?' -> "."
            else -> escapeRegex(c.toString())
        }
    }.joinToString("")
    return "^$glob$"
}

fun userScriptsToJson(list: List<UserScript>): String {
    val array = org.json.JSONArray()
    list.forEach { s ->
        array.put(
            JSONObject()
                .put("id", s.id).put("name", s.name).put("description", s.description).put("version", s.version)
                .put("code", s.code).put("matches", org.json.JSONArray(s.matches)).put("excludes", org.json.JSONArray(s.excludes))
                .put("runAt", s.runAt.key).put("enabled", s.enabled).put("sourceUrl", s.sourceUrl ?: "")
                .put("installedAt", s.installedAt)
        )
    }
    return array.toString()
}

fun userScriptsFromJson(raw: String?): List<UserScript> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
        val array = org.json.JSONArray(raw)
        List(array.length()) { i ->
            val o = array.getJSONObject(i)
            UserScript(
                id = o.getLong("id"),
                name = o.optString("name", "Untitled script"),
                description = o.optString("description", ""),
                version = o.optString("version", ""),
                code = o.optString("code", ""),
                matches = o.optJSONArray("matches")?.let { a -> List(a.length()) { a.getString(it) } } ?: emptyList(),
                excludes = o.optJSONArray("excludes")?.let { a -> List(a.length()) { a.getString(it) } } ?: emptyList(),
                runAt = UserScriptRunAt.fromKey(o.optString("runAt")),
                enabled = o.optBoolean("enabled", true),
                sourceUrl = o.optString("sourceUrl", "").ifBlank { null },
                installedAt = o.optLong("installedAt", 0L)
            )
        }
    }.getOrDefault(emptyList())
}
