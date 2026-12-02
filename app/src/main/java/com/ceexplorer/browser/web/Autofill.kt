package com.ceexplorer.browser.web

import com.ceexplorer.browser.data.ContactAddress
import com.ceexplorer.browser.data.IdentityDocument
import com.ceexplorer.browser.data.PasswordEntry
import com.ceexplorer.browser.data.PaymentCard
import org.json.JSONArray
import org.json.JSONObject

/**
 * Puts saved passwords, cards, addresses and ID documents into web forms. A page only ever says which kind of box has
 * the cursor; nothing is written into it until the person picks an entry and unlocks.
 */
object Autofill {

    private data class Address(val scheme: String, val host: String, val port: Int?)

    private fun parse(url: String): Address? {
        val scheme = url.substringBefore("://", "").lowercase()
        if (scheme != "http" && scheme != "https") return null
        val authority = url.substringAfter("://").takeWhile { it != '/' && it != '?' && it != '#' }.substringAfterLast('@')
        val bracketed = authority.startsWith("[")
        val host = (if (bracketed) authority.substringBefore(']') + "]" else authority.substringBefore(':')).lowercase()
        if (host.isEmpty()) return null
        val port = authority.drop(host.length).removePrefix(":").toIntOrNull()
        return Address(scheme, host, port?.takeIf { it != if (scheme == "https") 443 else 80 })
    }

    /** The page's origin exactly as JavaScript's location.origin writes it, or null if it isn't a web page. */
    fun origin(url: String): String? = parse(url)?.let { "${it.scheme}://${it.host}" + (it.port?.let { p -> ":$p" } ?: "") }

    /** Saved details are only offered over https, or on this device and the local network. */
    fun isSafePage(url: String): Boolean {
        val page = parse(url) ?: return false
        return page.scheme == "https" || ProxyManager.bypasses(page.host)
    }

    /** Entries saved for exactly this site. Other subdomains don't count: they can belong to someone else. */
    fun passwordsFor(url: String, saved: List<PasswordEntry>): List<PasswordEntry> {
        val page = parse(url) ?: return emptyList()
        return saved.filter { entry ->
            val text = entry.origin.trim()
            val hasScheme = text.contains("://")
            val site = parse(if (hasScheme) text else "https://$text") ?: return@filter false
            val sameHost = site.host.removePrefix("www.") == page.host.removePrefix("www.")
            val samePort = site.port == null && !text.substringAfter("://").substringBefore('/').contains(':') || site.port == page.port
            val allowedScheme = isSafePage(url) || (hasScheme && site.scheme == "http")
            sameHost && samePort && allowedScheme
        }
    }

    fun passwordValues(entry: PasswordEntry): JSONObject =
        JSONObject().put("username", entry.username).put("password", entry.password)

    fun cardValues(card: PaymentCard): JSONObject {
        val month = card.expiryMonth.toString()
        val mm = month.padStart(2, '0')
        val yyyy = (if (card.expiryYear < 100) 2000 + card.expiryYear else card.expiryYear).toString()
        val yy = yyyy.takeLast(2)
        return JSONObject()
            .put("cc-name", values(card.cardholderName))
            .put("cc-number", values(card.cardNumber.filter { it.isDigit() }))
            .put("cc-exp", values("$mm/$yy", "$mm/$yyyy", "$yyyy-$mm"))
            .put("cc-exp-month", values(mm, month))
            .put("cc-exp-year", values(yyyy, yy))
    }

    fun addressValues(a: ContactAddress): JSONObject = names(a.fullName)
        .put("email", values(a.email))
        .put("tel", values(a.phone))
        .put("line1", values(a.line1))
        .put("line2", values(a.line2))
        .put("city", values(a.city))
        .put("state", values(a.state))
        .put("postal", values(a.postalCode))
        .put("country", values(a.country))

    fun identityValues(d: IdentityDocument): JSONObject = names(d.fullName)
        .put("id-number", values(d.documentNumber))
        .put("id-expiry", values(d.expiryDate))
        .put("country", values(d.issuingCountry))

    private fun names(full: String): JSONObject {
        val trimmed = full.trim()
        return JSONObject()
            .put("name", values(trimmed))
            .put("given", values(trimmed.substringBefore(' ')))
            .put("family", values(trimmed.substringAfter(' ', "")))
    }

    private fun values(vararg forms: String) = JSONArray(forms.filter { it.isNotBlank() })

    /** Works out what a form box is for. Shared by the focus reporter and the filler. */
    const val CLASSIFY_JS = """
  var AC = {'username':'username','cc-name':'cc-name','cc-number':'cc-number','cc-exp':'cc-exp','cc-exp-month':'cc-exp-month',
    'cc-exp-year':'cc-exp-year','name':'name','given-name':'given','family-name':'family','email':'email','tel':'tel',
    'tel-national':'tel','street-address':'line1','address-line1':'line1','address-line2':'line2','address-level2':'city',
    'address-level1':'state','postal-code':'postal','country':'country','country-name':'country'};
  function textLike(el){ return el.tagName === 'INPUT' && /^(text|email|tel|number|)$/.test((el.getAttribute('type') || '').toLowerCase()); }
  function field(el){
    if (!el || !el.tagName) return '';
    var tag = el.tagName, type = String(el.type || '').toLowerCase();
    if (tag !== 'INPUT' && tag !== 'SELECT' && tag !== 'TEXTAREA') return '';
    if (/^(hidden|submit|button|checkbox|radio|file|image|reset|range|color|search)${'$'}/.test(type)) return '';
    if (type === 'password') return 'password';
    var ac = String(el.getAttribute('autocomplete') || '').toLowerCase().split(/\s+/);
    var last = ac[ac.length - 1];
    if (Object.prototype.hasOwnProperty.call(AC, last)) return AC[last];
    var label = el.labels && el.labels[0] ? el.labels[0].textContent : '';
    var h = [el.name, el.id, el.getAttribute('placeholder'), el.getAttribute('aria-label'), label].join(' ')
      .toLowerCase().replace(/[_\-\[\].:*]+/g, ' ').replace(/\s+/g, ' ').trim().slice(0, 300);
    if (/card ?holder|name on card|cc ?name/.test(h)) return 'cc-name';
    if (/card ?(number|num\b|no\b)|cc ?(number|num\b|no\b)/.test(h)) return 'cc-number';
    if (/\b(exp|cc).*month/.test(h)) return 'cc-exp-month';
    if (/\b(exp|cc).*year/.test(h)) return 'cc-exp-year';
    if (/(passport|licen[cs]e|\bid\b|identity).*expir/.test(h)) return 'id-expiry';
    if (/passport|licen[cs]e ?(no\b|num)|(national|identity) ?(id|card)? ?(number|num\b|no\b)|\bid (number|no\b)|\bnin\b/.test(h)) return 'id-number';
    if (/expir|exp ?date|mm ?\/ ?yy/.test(h)) return 'cc-exp';
    if (type === 'email' || /e ?mail/.test(h)) return 'email';
    if (type === 'tel' || /phone|mobile|\btel\b/.test(h)) return 'tel';
    if (/user ?name|user ?id|\blogin\b/.test(h)) return 'username';
    if (/first ?name|given ?name|\bfname\b/.test(h)) return 'given';
    if (/last ?name|sur ?name|family ?name|\blname\b/.test(h)) return 'family';
    if (/(address|street).*(2|two)\b|apartment|\bsuite\b/.test(h)) return 'line2';
    if (/address|street/.test(h)) return 'line1';
    if (/\bcity\b|\btown\b/.test(h)) return 'city';
    if (/\bstate\b|province|\bregion\b|\bcounty\b/.test(h)) return 'state';
    if (/post ?code|\bzip\b|postal/.test(h)) return 'postal';
    if (/\bcountry\b/.test(h)) return 'country';
    if (/\bname\b/.test(h) && !/company|business|organi|product|file|domain|search/.test(h)) return 'name';
    return '';
  }
  function kindOf(el){
    var f = field(el);
    if (f === 'password' || f === 'username') return 'password';
    if (el && el.form && el.form.querySelector('input[type=password]') && textLike(el)) return 'password';
    if (!f) return '';
    if (f.indexOf('cc-') === 0) return 'card';
    if (f.indexOf('id-') === 0) return 'identity';
    return 'address';
  }
"""

    /** JavaScript that writes [values] into the form on the page, but only if the page is still [origin]. */
    fun fillScript(origin: String, kind: String, values: JSONObject): String = """
(function(){
  if (location.origin !== ${JSONObject.quote(origin)}) return 0;
$CLASSIFY_JS
  var D = $values, KIND = ${JSONObject.quote(kind)};
  var at = document.activeElement, form = at && at.form;
  var all = Array.prototype.slice.call((form || document).querySelectorAll('input,select,textarea'));
  function usable(el){
    if (el.disabled || el.readOnly) return false;
    var box = el.getBoundingClientRect();
    if (box.width < 2 || box.height < 2) return false;
    var style = getComputedStyle(el);
    return style.visibility !== 'hidden' && style.display !== 'none' && style.opacity !== '0';
  }
  function put(el, value){
    var proto = el.tagName === 'SELECT' ? HTMLSelectElement.prototype : el.tagName === 'TEXTAREA' ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype;
    Object.getOwnPropertyDescriptor(proto, 'value').set.call(el, value);
    el.dispatchEvent(new Event('input', { bubbles: true }));
    el.dispatchEvent(new Event('change', { bubbles: true }));
  }
  var done = 0;
  if (KIND === 'password') {
    var secrets = all.filter(function(el){ return el.type === 'password' && usable(el) && !/new-password/.test(el.getAttribute('autocomplete') || ''); });
    var secret = secrets.indexOf(at) >= 0 ? at : secrets[0];
    var before = all.slice(0, secret ? all.indexOf(secret) : all.length).filter(function(el){ return textLike(el) && usable(el); });
    var named = before.filter(function(el){ var f = field(el); return f === 'username' || f === 'email'; });
    var user = secret ? (named[named.length - 1] || before[before.length - 1]) : (at && textLike(at) ? at : named[0]);
    if (user && D.username) { put(user, D.username); done++; }
    if (secret) { put(secret, D.password); done++; }
    return done;
  }
  all.forEach(function(el){
    if (!usable(el)) return;
    var f = field(el), forms = D[f];
    if (!f || !forms || !forms.length) return;
    if (el.tagName === 'SELECT') {
      var wanted = forms.map(function(v){ return String(v).toLowerCase(); });
      for (var i = 0; i < el.options.length; i++) {
        var option = el.options[i];
        if (wanted.indexOf(option.value.toLowerCase()) >= 0 || wanted.indexOf(option.text.trim().toLowerCase()) >= 0) { put(el, option.value); done++; break; }
      }
      return;
    }
    var value = forms[0], max = el.maxLength;
    if (f === 'cc-exp') value = el.type === 'month' ? forms[2] : (max >= 7 ? forms[1] : forms[0]);
    if (f === 'cc-exp-year' && max === 2) value = forms[1];
    put(el, value); done++;
  });
  return done;
})()
"""
}
