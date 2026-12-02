package com.ceexplorer.browser.web

import android.net.Uri
import java.util.Locale

/** A language pages can be translated into. */
data class TranslateLanguage(val code: String, val name: String, val nativeName: String = "")

/**
 * Page translation with nothing bundled in the app and nothing for the user to set up: the page is opened through the
 * translating address of its site, and the translated text appears in the page. The service's own toolbar is hidden
 * (see [HIDE_JS]) and the app shows its own banner instead.
 */
object WebTranslate {
    private const val SUFFIX = ".translate.goog"

    // ---- addresses ----

    /** True for a page address this can translate (a public http(s) page that isn't already translated or local). */
    fun canTranslate(url: String): Boolean {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val host = uri.host?.lowercase() ?: return false
        if (uri.scheme != "http" && uri.scheme != "https") return false
        if (Search360.matches(url)) return false
        if (host == "localhost" || host.endsWith(".local") || host.all { it.isDigit() || it == '.' } || !host.contains('.')) return false
        return true
    }

    fun isTranslated(url: String): Boolean = runCatching { Uri.parse(url).host?.lowercase()?.endsWith(SUFFIX) == true }.getOrDefault(false)

    /** The translated address of [original]. */
    fun translatedUrl(original: String, targetCode: String): String? {
        if (!canTranslate(original)) return null
        val uri = Uri.parse(original)
        val host = uri.host!!.lowercase()
        // The site's own address becomes one hostname: "-" doubles, "." turns into "-".
        val proxyHost = host.replace("-", "--").replace('.', '-') + SUFFIX
        val b = Uri.Builder().scheme("https").encodedAuthority(proxyHost).encodedPath(uri.encodedPath ?: "/")
        uri.queryParameterNames.filter { !it.startsWith("_x_tr_") }.forEach { n -> uri.getQueryParameters(n).forEach { b.appendQueryParameter(n, it) } }
        b.appendQueryParameter("_x_tr_sl", "auto").appendQueryParameter("_x_tr_tl", targetCode)
            .appendQueryParameter("_x_tr_hl", "en").appendQueryParameter("_x_tr_pto", "wapp")
        uri.encodedFragment?.let { b.encodedFragment(it) }
        return b.build().toString()
    }

    /** The host of the original site behind a translated address, or null if [url] isn't one. */
    fun originalHost(url: String): String? {
        val host = runCatching { Uri.parse(url).host?.lowercase() }.getOrNull() ?: return null
        if (!host.endsWith(SUFFIX)) return null
        return host.removeSuffix(SUFFIX).replace("--", "\u0000").replace('-', '.').replace('\u0000', '-')
    }

    /** The original page's address behind a translated one; other addresses come back unchanged. */
    fun originalUrl(url: String): String? {
        val host = originalHost(url) ?: return url
        val uri = Uri.parse(url)
        val b = Uri.Builder().scheme("https").encodedAuthority(host).encodedPath(uri.encodedPath ?: "/")
        uri.queryParameterNames.filter { !it.startsWith("_x_tr_") }.forEach { n -> uri.getQueryParameters(n).forEach { b.appendQueryParameter(n, it) } }
        uri.encodedFragment?.let { b.encodedFragment(it) }
        return b.build().toString()
    }

    /** The language code a translated address targets. */
    fun targetOf(url: String): String? =
        if (isTranslated(url)) runCatching { Uri.parse(url).getQueryParameter("_x_tr_tl") }.getOrNull() else null

    fun nameOf(code: String): String = languages.firstOrNull { it.code == code }?.name ?: code

    // ---- hiding the service's own toolbar ----

    /** Removes the translation service's toolbar and tooltips so no brand shows; safe to run repeatedly. */
    const val HIDE_JS = """
(function(){
  if (window.__navTrHide || !document.documentElement) return; window.__navTrHide = true;
  var css = '#gt-nvframe,iframe[src*="websitetranslationui"],[class*="VIpgJd-ZVi9od"],[class*="VIpgJd-yAWNEb"],iframe.skiptranslate,#goog-gt-tt,.goog-te-banner-frame,.goog-tooltip,.goog-te-balloon-frame{display:none!important;visibility:hidden!important;height:0!important}' +
            'html,body{top:0!important;margin-top:0!important}';
  var st = document.createElement('style'); st.textContent = css; (document.head || document.documentElement).appendChild(st);
  function fix(){ if (document.body && document.body.style.top) document.body.style.setProperty('top','0','important'); }
  fix();
  new MutationObserver(fix).observe(document.documentElement, {attributes:true, subtree:true, attributeFilter:['style']});
})()
"""

    /**
     * Canary: looks for a toolbar from the translation service that the hiding script missed, whatever its class names
     * are now. It matches a frame pinned across the top of the page that the service created (empty or `#` source, or a
     * Google address), or any element the hiding script targets that is still visible. Returns "broken" or "ok".
     */
    const val DETECT_JS = """
(function(){
  var vw = window.innerWidth, frames = document.querySelectorAll('iframe');
  for (var i = 0; i < frames.length; i++) {
    var f = frames[i], r = f.getBoundingClientRect(), cs = getComputedStyle(f);
    if (r.height < 2 || r.width < 2 || cs.display === 'none' || cs.visibility === 'hidden') continue;
    var src = f.getAttribute('src') || '';
    var theirs = src === '' || src === '#' || src === 'about:blank' || src.indexOf('javascript:') === 0 || /google|gstatic/.test(src);
    if (theirs && (cs.position === 'fixed' || cs.position === 'absolute') && r.top <= 2 && r.width >= vw * 0.6 && r.height <= 160) return 'broken';
  }
  var known = document.querySelectorAll('#gt-nvframe,iframe[src*="websitetranslationui"],[class*="VIpgJd-ZVi9od"],iframe.skiptranslate,#goog-gt-tt');
  for (var j = 0; j < known.length; j++) {
    var b = known[j].getBoundingClientRect();
    if (b.height > 2 && b.width > 2 && getComputedStyle(known[j]).display !== 'none') return 'broken';
  }
  return 'ok';
})()
"""

    // ---- languages ----

    private fun native(code: String): String {
        val tag = when (code) { "iw" -> "he"; "jw" -> "jv"; "zh-CN" -> "zh-CN"; "zh-TW" -> "zh-TW"; else -> code }
        val locale = Locale.forLanguageTag(tag)
        val n = locale.getDisplayLanguage(locale)
        return if (n.isBlank() || n.equals(tag, true) || n.equals(code, true)) "" else n.replaceFirstChar { it.titlecase(locale) }
    }

    private fun l(code: String, name: String) = TranslateLanguage(code, name, native(code))

    val languages: List<TranslateLanguage> by lazy {
        listOf(
            l("af", "Afrikaans"), l("sq", "Albanian"), l("am", "Amharic"), l("ar", "Arabic"), l("hy", "Armenian"),
            l("az", "Azerbaijani"), l("eu", "Basque"), l("be", "Belarusian"), l("bn", "Bengali"), l("bs", "Bosnian"),
            l("bg", "Bulgarian"), l("ca", "Catalan"), l("ceb", "Cebuano"), l("ny", "Chichewa"),
            l("zh-CN", "Chinese (Simplified)"), l("zh-TW", "Chinese (Traditional)"), l("co", "Corsican"),
            l("hr", "Croatian"), l("cs", "Czech"), l("da", "Danish"), l("nl", "Dutch"), l("en", "English"),
            l("eo", "Esperanto"), l("et", "Estonian"), l("tl", "Filipino"), l("fi", "Finnish"), l("fr", "French"),
            l("fy", "Frisian"), l("gl", "Galician"), l("ka", "Georgian"), l("de", "German"), l("el", "Greek"),
            l("gu", "Gujarati"), l("ht", "Haitian Creole"), l("ha", "Hausa"), l("haw", "Hawaiian"), l("iw", "Hebrew"),
            l("hi", "Hindi"), l("hmn", "Hmong"), l("hu", "Hungarian"), l("is", "Icelandic"), l("ig", "Igbo"),
            l("id", "Indonesian"), l("ga", "Irish"), l("it", "Italian"), l("ja", "Japanese"), l("jw", "Javanese"),
            l("kn", "Kannada"), l("kk", "Kazakh"), l("km", "Khmer"), l("rw", "Kinyarwanda"), l("ko", "Korean"),
            l("ku", "Kurdish"), l("ky", "Kyrgyz"), l("lo", "Lao"), l("la", "Latin"), l("lv", "Latvian"),
            l("lt", "Lithuanian"), l("lb", "Luxembourgish"), l("mk", "Macedonian"), l("mg", "Malagasy"), l("ms", "Malay"),
            l("ml", "Malayalam"), l("mt", "Maltese"), l("mi", "Maori"), l("mr", "Marathi"), l("mn", "Mongolian"),
            l("my", "Myanmar (Burmese)"), l("ne", "Nepali"), l("no", "Norwegian"), l("or", "Odia"), l("ps", "Pashto"),
            l("fa", "Persian"), l("pl", "Polish"), l("pt", "Portuguese"), l("pa", "Punjabi"), l("ro", "Romanian"),
            l("ru", "Russian"), l("sm", "Samoan"), l("gd", "Scots Gaelic"), l("sr", "Serbian"), l("st", "Sesotho"),
            l("sn", "Shona"), l("sd", "Sindhi"), l("si", "Sinhala"), l("sk", "Slovak"), l("sl", "Slovenian"),
            l("so", "Somali"), l("es", "Spanish"), l("su", "Sundanese"), l("sw", "Swahili"), l("sv", "Swedish"),
            l("tg", "Tajik"), l("ta", "Tamil"), l("tt", "Tatar"), l("te", "Telugu"), l("th", "Thai"),
            l("tr", "Turkish"), l("tk", "Turkmen"), l("uk", "Ukrainian"), l("ur", "Urdu"), l("ug", "Uyghur"),
            l("uz", "Uzbek"), l("vi", "Vietnamese"), l("cy", "Welsh"), l("xh", "Xhosa"), l("yi", "Yiddish"),
            l("yo", "Yoruba"), l("zu", "Zulu")
        )
    }
}
