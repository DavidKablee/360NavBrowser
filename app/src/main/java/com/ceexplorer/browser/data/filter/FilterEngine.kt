package com.ceexplorer.browser.data.filter

import java.util.regex.Pattern

/** Bit flags for the kind of resource a request is for, matching the `$script,image,...` filter options. */
object ResourceType {
    const val SCRIPT = 1
    const val IMAGE = 2
    const val STYLESHEET = 4
    const val XHR = 8
    const val SUBDOCUMENT = 16
    const val MEDIA = 32
    const val FONT = 64
    const val OTHER = 128
    const val DOCUMENT = 256
    const val POPUP = 512
    const val ALL_SUBRESOURCES = SCRIPT or IMAGE or STYLESHEET or XHR or SUBDOCUMENT or MEDIA or FONT or OTHER

    /** Best guess from the URL path and Accept header, since WebView doesn't tell us. */
    fun guess(path: String, accept: String?, isMainFrame: Boolean, requestedWith: String?): Int {
        if (isMainFrame) return DOCUMENT
        val ext = path.substringAfterLast('/', path).substringBefore('?').substringAfterLast('.', "").lowercase()
        when (ext) {
            "js", "mjs" -> return SCRIPT
            "css" -> return STYLESHEET
            "png", "jpg", "jpeg", "gif", "webp", "svg", "ico", "bmp", "avif", "jfif" -> return IMAGE
            "woff", "woff2", "ttf", "otf", "eot" -> return FONT
            "mp4", "webm", "mp3", "m4a", "m4v", "ogg", "ogv", "oga", "wav", "mov", "m3u8", "mpd", "ts", "m4s", "aac", "flac" -> return MEDIA
        }
        val a = accept?.lowercase().orEmpty()
        return when {
            requestedWith.equals("XMLHttpRequest", ignoreCase = true) -> XHR
            a.startsWith("image/") || a.contains("image/avif") || a.contains("image/webp") -> IMAGE
            a.startsWith("text/css") -> STYLESHEET
            a.startsWith("text/html") -> SUBDOCUMENT
            a.startsWith("video/") || a.startsWith("audio/") -> MEDIA
            a.contains("application/json") -> XHR
            else -> OTHER
        }
    }
}

private val SECOND_LEVEL = setOf("co", "com", "org", "net", "gov", "edu", "ac", "or", "ne", "go", "gob", "nom", "ltd", "plc", "sch", "mil")

/** Approximates the registrable domain ("eTLD+1") without shipping the public-suffix list. */
fun registrableDomain(host: String): String {
    val h = host.lowercase().removePrefix("www.")
    if (h.isEmpty() || h.contains(':') || h.all { it.isDigit() || it == '.' }) return h
    val labels = h.split('.')
    if (labels.size <= 2) return h
    val tld = labels.last()
    val sld = labels[labels.size - 2]
    val take = if (tld.length == 2 && sld in SECOND_LEVEL) 3 else 2
    return labels.takeLast(take).joinToString(".")
}

private fun hostMatches(host: String, domain: String): Boolean =
    host == domain || (host.length > domain.length && host.endsWith(domain) && host[host.length - domain.length - 1] == '.')

internal class NetRule(
    val pattern: String,
    val leftAnchor: Boolean,
    val rightAnchor: Boolean,
    val hostAnchor: Boolean,
    val types: Int,
    val notTypes: Int,
    /** 0 = any, 1 = third-party only, 2 = first-party only. */
    val party: Int,
    val domains: Array<String>?,
    val notDomains: Array<String>?,
    val important: Boolean
) {
    private val special = hostAnchor || pattern.indexOf('*') >= 0 || pattern.indexOf('^') >= 0

    @Volatile
    private var regex: Pattern? = null

    fun urlMatches(url: String): Boolean {
        if (!special) {
            return when {
                leftAnchor && rightAnchor -> url == pattern
                leftAnchor -> url.startsWith(pattern)
                rightAnchor -> url.endsWith(pattern)
                else -> url.contains(pattern)
            }
        }
        var p = regex
        if (p == null) {
            p = compile()
            regex = p
        }
        return p.matcher(url).find()
    }

    private fun compile(): Pattern {
        val sb = StringBuilder()
        if (hostAnchor) sb.append("^[a-z][a-z0-9+.\\-]*://(?:[^/?#]*\\.)?") else if (leftAnchor) sb.append('^')
        for (c in pattern) {
            when {
                c == '*' -> sb.append(".*")
                c == '^' -> sb.append("(?:[^a-z0-9_.%\\-]|$)")
                c in 'a'..'z' || c in '0'..'9' -> sb.append(c)
                else -> sb.append('\\').append(c)
            }
        }
        if (rightAnchor) sb.append('$')
        return Pattern.compile(sb.toString())
    }

    fun optionsMatch(type: Int, thirdParty: Boolean, topHost: String): Boolean {
        if (types != 0) {
            if (types and type == 0) return false
        } else if (type and ResourceType.ALL_SUBRESOURCES == 0) {
            return false
        }
        if (notTypes and type != 0) return false
        if (party == 1 && !thirdParty) return false
        if (party == 2 && thirdParty) return false
        if (domains != null && domains.none { hostMatches(topHost, it) }) return false
        if (notDomains != null && notDomains.any { hostMatches(topHost, it) }) return false
        return true
    }
}

/** Rules bucketed by the host they are anchored to, or by a rare token in the pattern, so a request only tests a handful of rules. */
internal class RuleIndex {
    private val hostBuild = HashMap<String, ArrayList<NetRule>>()
    private val tokenBuild = HashMap<String, ArrayList<NetRule>>()
    private val genericBuild = ArrayList<NetRule>()
    private var hostMap: Map<String, Array<NetRule>> = emptyMap()
    private var tokenMap: Map<String, Array<NetRule>> = emptyMap()
    private var generic: Array<NetRule> = emptyArray()
    var size = 0
        private set

    fun add(rule: NetRule) {
        size++
        if (rule.hostAnchor) {
            val key = hostKey(rule.pattern)
            if (key != null) {
                hostBuild.getOrPut(key) { ArrayList(2) }.add(rule)
                return
            }
        }
        val token = pickToken(rule)
        if (token != null) tokenBuild.getOrPut(token) { ArrayList(2) }.add(rule) else genericBuild.add(rule)
    }

    fun freeze() {
        hostMap = hostBuild.mapValues { it.value.toTypedArray() }
        tokenMap = tokenBuild.mapValues { it.value.toTypedArray() }
        generic = genericBuild.toTypedArray()
        hostBuild.clear(); tokenBuild.clear(); genericBuild.clear()
    }

    fun find(url: String, host: String, topHost: String, type: Int, thirdParty: Boolean): NetRule? {
        var h = host
        while (true) {
            val bucket = hostMap[h]
            if (bucket != null) for (r in bucket) if (r.optionsMatch(type, thirdParty, topHost) && r.urlMatches(url)) return r
            val dot = h.indexOf('.')
            if (dot < 0) break
            h = h.substring(dot + 1)
            if (h.indexOf('.') < 0) break
        }
        if (tokenMap.isNotEmpty()) {
            val limit = minOf(url.length, 2048)
            var i = url.indexOf("://").let { if (it < 0) 0 else it + 3 }
            while (i < limit) {
                if (isAlnum(url[i])) {
                    val start = i
                    while (i < limit && isAlnum(url[i])) i++
                    if (i - start >= 3) {
                        val bucket = tokenMap[url.substring(start, i)]
                        if (bucket != null) for (r in bucket) if (r.optionsMatch(type, thirdParty, topHost) && r.urlMatches(url)) return r
                    }
                } else i++
            }
        }
        for (r in generic) if (r.optionsMatch(type, thirdParty, topHost) && r.urlMatches(url)) return r
        return null
    }

    private fun isAlnum(c: Char) = c in 'a'..'z' || c in '0'..'9'

    private fun hostKey(pattern: String): String? {
        var e = 0
        while (e < pattern.length && (isAlnum(pattern[e]) || pattern[e] == '.' || pattern[e] == '-' || pattern[e] == '_')) e++
        if (e == 0) return null
        val key = pattern.substring(0, e)
        if (!key.contains('.') || key.startsWith('.') || key.endsWith('.')) return null
        if (e < pattern.length && pattern[e] !in "^/:?*") return null
        return key
    }

    /** Longest alphanumeric run that is guaranteed to appear as a whole token in any URL the rule can match. */
    private fun pickToken(rule: NetRule): String? {
        val p = rule.pattern
        var best: String? = null
        var i = 0
        while (i < p.length) {
            if (!isAlnum(p[i])) { i++; continue }
            val s = i
            while (i < p.length && isAlnum(p[i])) i++
            val e = i
            val leftOk = if (s > 0) p[s - 1] != '*' else (rule.leftAnchor || rule.hostAnchor)
            val rightOk = if (e < p.length) p[e] != '*' else rule.rightAnchor
            if (leftOk && rightOk && e - s >= 3 && (best == null || e - s > best.length)) best = p.substring(s, e)
        }
        return best
    }
}

/**
 * An EasyList / uBlock-style content blocker: network rules (host anchors, path patterns with wildcards, `third-party` / type / `domain=` options),
 * exceptions (`@@`), and cosmetic element-hiding rules (`##.ad`). Immutable once built, so it is safe to query from
 * WebView's request threads.
 */
class FilterEngine private constructor(
    private val blocks: RuleIndex,
    private val exceptions: RuleIndex,
    private val popups: RuleIndex,
    private val pageAllow: Set<String>,
    private val noCosmetic: Set<String>,
    private val genericHide: List<String>,
    private val hostHide: Map<String, List<String>>,
    private val hostUnhide: Map<String, Set<String>>,
    val networkRuleCount: Int,
    val cosmeticRuleCount: Int
) {
    /** True when [url] (requested by a page on [topHost]) should be blocked. */
    fun shouldBlock(url: String, requestHost: String, topHost: String, type: Int): Boolean {
        if (blocks.size == 0) return false
        if (topHost.isNotEmpty() && isPageAllowed(topHost)) return false
        val lower = url.lowercase()
        val host = requestHost.lowercase()
        val top = topHost.lowercase()
        val thirdParty = top.isNotEmpty() && registrableDomain(host) != registrableDomain(top)
        val hit = blocks.find(lower, host, top, type, thirdParty) ?: return false
        if (hit.important) return true
        return exceptions.find(lower, host, top, type, thirdParty) == null
    }

    fun shouldBlockPopup(url: String, topHost: String): Boolean {
        if (popups.size == 0) return false
        val host = runCatching { java.net.URI(url).host }.getOrNull()?.lowercase() ?: return false
        val top = topHost.lowercase()
        val thirdParty = top.isNotEmpty() && registrableDomain(host) != registrableDomain(top)
        return popups.find(url.lowercase(), host, top, ResourceType.POPUP, thirdParty) != null
    }

    fun isPageAllowed(host: String): Boolean = suffixes(host.lowercase()).any { it in pageAllow }

    fun cosmeticEnabled(host: String): Boolean = suffixes(host.lowercase()).none { it in noCosmetic } && !isPageAllowed(host)

    fun genericSelectors(): List<String> = genericHide

    /** Hiding selectors that only apply on [host] (and its parent domains), minus any the lists exempt there. */
    fun selectorsFor(host: String): List<String> {
        val h = host.lowercase()
        val out = ArrayList<String>()
        val off = HashSet<String>()
        for (s in suffixes(h)) {
            hostHide[s]?.let { out.addAll(it) }
            hostUnhide[s]?.let { off.addAll(it) }
        }
        return if (off.isEmpty()) out else out.filterNot { it in off }
    }

    /** Selectors in the generic set that the lists exempt on [host]; the page script removes these again. */
    fun genericExemptions(host: String): List<String> {
        val off = LinkedHashSet<String>()
        for (s in suffixes(host.lowercase())) hostUnhide[s]?.let { off.addAll(it) }
        return off.filter { it in genericSet }.toList()
    }

    private val genericSet: Set<String> by lazy { genericHide.toHashSet() }

    private fun suffixes(host: String): Sequence<String> = sequence {
        var h = host
        while (h.isNotEmpty()) {
            yield(h)
            val dot = h.indexOf('.')
            if (dot < 0) break
            h = h.substring(dot + 1)
        }
    }

    class Builder {
        private val blocks = RuleIndex()
        private val exceptions = RuleIndex()
        private val popups = RuleIndex()
        private val pageAllow = HashSet<String>()
        private val noCosmetic = HashSet<String>()
        private val genericHide = LinkedHashSet<String>()
        private val hostHide = HashMap<String, ArrayList<String>>()
        private val hostUnhide = HashMap<String, HashSet<String>>()
        private var cosmetic = 0

        fun addAll(lines: Sequence<String>): Builder {
            for (line in lines) addLine(line)
            return this
        }

        fun addLine(raw: String) {
            val line = raw.trim()
            if (line.isEmpty() || line[0] == '!' || line[0] == '[') return
            if (addCosmetic(line)) return
            addNetwork(line)
        }

        private fun addCosmetic(line: String): Boolean {
            val unhide = line.indexOf("#@#")
            val hide = line.indexOf("##")
            // Anything else with '#' markers is scriptlet / procedural / HTML filtering we can't run.
            if (line.contains("#?#") || line.contains("#$#") || line.contains("#%#") || line.contains("#@$#") ||
                line.contains("#@%#") || line.contains("#@?#") || line.contains("##+js(") || line.contains("##^")
            ) return true
            val idx: Int
            val isUnhide: Boolean
            when {
                unhide >= 0 -> { idx = unhide; isUnhide = true }
                hide >= 0 -> { idx = hide; isUnhide = false }
                else -> return false
            }
            val domains = line.substring(0, idx)
            val selector = line.substring(idx + 3 - if (isUnhide) 0 else 1).trim()
            if (selector.isEmpty() || !isSupportedSelector(selector)) return true
            cosmetic++
            val positives = ArrayList<String>()
            val negatives = ArrayList<String>()
            if (domains.isNotEmpty()) for (d in domains.split(',')) {
                val t = d.trim().lowercase()
                if (t.isEmpty() || t.contains('*')) continue
                if (t.startsWith("~")) negatives.add(t.substring(1)) else positives.add(t)
            }
            if (isUnhide) {
                if (positives.isEmpty()) hostUnhide.getOrPut("") { HashSet() }.add(selector)
                else positives.forEach { hostUnhide.getOrPut(it) { HashSet() }.add(selector) }
                return true
            }
            if (positives.isEmpty()) {
                genericHide.add(selector)
                negatives.forEach { hostUnhide.getOrPut(it) { HashSet() }.add(selector) }
            } else {
                positives.forEach { hostHide.getOrPut(it) { ArrayList() }.add(selector) }
                negatives.forEach { hostUnhide.getOrPut(it) { HashSet() }.add(selector) }
            }
            return true
        }

        private fun isSupportedSelector(s: String): Boolean {
            if (s.length > 400) return false
            for (bad in UNSUPPORTED_SELECTOR_PARTS) if (s.contains(bad)) return false
            return true
        }

        private fun addNetwork(rawLine: String) {
            var line = rawLine
            var isException = false
            if (line.startsWith("@@")) { isException = true; line = line.substring(2) }
            var options = ""
            val dollar = line.lastIndexOf('$')
            if (dollar >= 0) {
                val tail = line.substring(dollar + 1)
                if (tail.isNotEmpty() && !tail.contains('/') && !tail.contains('*') && tail.all { it.isLetterOrDigit() || it in "~,=|._-:" }) {
                    options = tail
                    line = line.substring(0, dollar)
                }
            }
            if (line.length >= 2 && line.startsWith("/") && line.endsWith("/")) return // regex rules are not supported
            var types = 0
            var notTypes = 0
            var party = 0
            var important = false
            var domains: ArrayList<String>? = null
            var notDomains: ArrayList<String>? = null
            var docLevel = false
            var elemhide = false
            if (options.isNotEmpty()) {
                for (opt in options.split(',')) {
                    var o = opt.trim().lowercase()
                    if (o.isEmpty()) continue
                    val neg = o.startsWith("~")
                    if (neg) o = o.substring(1)
                    when {
                        o == "third-party" || o == "3p" || o == "strict3p" -> party = if (neg) 2 else 1
                        o == "first-party" || o == "1p" || o == "strict1p" -> party = if (neg) 1 else 2
                        o == "important" -> important = true
                        o == "match-case" -> Unit
                        o == "all" -> { docLevel = true }
                        o == "document" || o == "doc" -> { if (neg) notTypes = notTypes or ResourceType.DOCUMENT else { docLevel = true } }
                        o == "elemhide" || o == "ehide" || o == "generichide" || o == "ghide" || o == "specifichide" || o == "shide" -> elemhide = true
                        o.startsWith("redirect=") || o.startsWith("redirect-rule=") -> Unit
                        o.startsWith("domain=") -> {
                            for (d in o.substring(7).split('|')) {
                                if (d.isEmpty() || d.contains('*')) continue
                                if (d.startsWith("~")) (notDomains ?: ArrayList<String>().also { notDomains = it }).add(d.substring(1))
                                else (domains ?: ArrayList<String>().also { domains = it }).add(d)
                            }
                        }
                        else -> {
                            val t = TYPE_OPTIONS[o] ?: return // unknown or unsupported option: skip the whole rule
                            if (neg) notTypes = notTypes or t else types = types or t
                        }
                    }
                }
            }
            var pattern = line
            var host = false
            var left = false
            var right = false
            if (pattern.startsWith("||")) { host = true; pattern = pattern.substring(2) }
            else if (pattern.startsWith("|")) { left = true; pattern = pattern.substring(1) }
            if (pattern.endsWith("|")) { right = true; pattern = pattern.substring(0, pattern.length - 1) }
            pattern = pattern.lowercase()

            if (isException && (docLevel || elemhide) && (host || left)) {
                val h = pattern.removePrefix("https://").removePrefix("http://").takeWhile { it != '^' && it != '/' && it != '*' && it != ':' }
                if (h.contains('.')) {
                    if (docLevel) pageAllow.add(h) else noCosmetic.add(h)
                }
                return
            }
            if (docLevel && !isException) return
            if (pattern.isEmpty() && !host) return
            val bare = pattern.replace("*", "").replace("^", "")
            if (!host && !left && bare.length < 3) return // too generic to be safe

            val rule = NetRule(
                pattern, left, right, host, types and ResourceType.POPUP.inv(), notTypes, party,
                domains?.toTypedArray(), notDomains?.toTypedArray(), important
            )
            val popupOnly = types and ResourceType.POPUP != 0 && types and ResourceType.POPUP.inv() == 0
            when {
                popupOnly -> if (!isException) popups.add(NetRule(pattern, left, right, host, ResourceType.POPUP, 0, party, domains?.toTypedArray(), notDomains?.toTypedArray(), important))
                isException -> exceptions.add(rule)
                else -> blocks.add(rule)
            }
        }

        fun build(): FilterEngine {
            blocks.freeze(); exceptions.freeze(); popups.freeze()
            val globalUnhide = hostUnhide[""]
            val generic = if (globalUnhide == null) genericHide.toList() else genericHide.filterNot { it in globalUnhide }
            return FilterEngine(
                blocks, exceptions, popups, pageAllow, noCosmetic, generic,
                hostHide, hostUnhide.filterKeys { it.isNotEmpty() },
                blocks.size + exceptions.size + popups.size, cosmetic
            )
        }
    }

    companion object {
        val EMPTY: FilterEngine by lazy { Builder().build() }

        private val TYPE_OPTIONS = mapOf(
            "script" to ResourceType.SCRIPT, "image" to ResourceType.IMAGE, "stylesheet" to ResourceType.STYLESHEET,
            "css" to ResourceType.STYLESHEET, "xmlhttprequest" to ResourceType.XHR, "xhr" to ResourceType.XHR,
            "subdocument" to ResourceType.SUBDOCUMENT, "frame" to ResourceType.SUBDOCUMENT, "media" to ResourceType.MEDIA,
            "font" to ResourceType.FONT, "other" to ResourceType.OTHER, "ping" to ResourceType.OTHER,
            "object" to ResourceType.OTHER, "object-subrequest" to ResourceType.OTHER, "popup" to ResourceType.POPUP
        )

        private val UNSUPPORTED_SELECTOR_PARTS = listOf(
            ":-abp-", ":has-text", ":contains(", ":xpath(", ":matches-css", ":matches-attr", ":matches-property",
            ":min-text-length", ":upward(", ":nth-ancestor(", ":others(", ":watch-attr(", ":remove(", ":style(",
            ":if(", ":if-not(", ":not-x", ":-js-", "{", "}", "<"
        )
    }
}
