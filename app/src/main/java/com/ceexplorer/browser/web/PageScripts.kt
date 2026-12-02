package com.ceexplorer.browser.web

import android.webkit.WebView
import androidx.webkit.ScriptHandler
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.ceexplorer.browser.data.UserScript
import com.ceexplorer.browser.data.userScriptPatternToRegex
import org.json.JSONArray
import org.json.JSONObject

/**
 * JavaScript that runs inside pages: the bridge runtime (media hook, Notification API shim), cosmetic filtering,
 * per-site CSS and userscripts. Everything is registered as a document-start script so it runs before the page does.
 */
object PageScripts {

    /** Shared secret that userscript wrappers hold in a closure, as a second guard on the GM bridge. */
    val gmToken: String = java.util.UUID.randomUUID().toString()

    private fun randomName(prefix: String) = prefix + java.util.UUID.randomUUID().toString().replace("-", "")

    /** Name of the app channel for userscripts. It is removed from the page before any page script runs. */
    val gmChannel: String = randomName("__gm")

    /** Where the first script leaves the channel for the userscripts after it; removed by the last one. */
    private val gmStash: String = randomName("__gs")

    private val CORE = """
(function(){
  var B = window.NavBridge;
  if (!B || window.__navCore) return;
  window.__navCore = true;
  var cb = Object.create(null);
  var seq = 0, perm = 'default', playing = false, active = null;
  function send(o){ try { B.postMessage(JSON.stringify(o)); } catch(e){} }
  B.onmessage = function(e){
    try {
      var m = JSON.parse(e.data);
      var f = cb[m.id];
      if (f) { delete cb[m.id]; f(m); }
    } catch(_){}
  };
  window.__navSetPerm = function(p){ perm = p; };

  /* ---- Autofill: say what kind of box has the cursor, never what is in it ---- */
  if (window === window.top) {
${Autofill.CLASSIFY_JS}
    var tell = function(el){ var k = kindOf(el); send({t:'fill-focus', kind:k, field:k ? field(el) : ''}); };
    document.addEventListener('focusin', function(e){ tell(e.target); }, true);
    document.addEventListener('click', function(e){ if (e.target === document.activeElement && kindOf(e.target)) tell(e.target); }, true);
    document.addEventListener('DOMContentLoaded', function(){ if (kindOf(document.activeElement)) tell(document.activeElement); });
  }

  /* ---- Notification API (WebView has none) ---- */
  function post(title, o){
    o = o || {};
    send({t:'notif', title:String(title).slice(0,120), body:String(o.body||'').slice(0,300), tag:String(o.tag||'')});
  }
  var N = function(title, o){
    o = o || {};
    this.title = String(title); this.body = o.body || ''; this.tag = o.tag || ''; this.data = o.data;
    this.onclick = null; this.onclose = null; this.onerror = null; this.onshow = null;
    if (perm === 'granted') post(title, o);
    var self = this;
    setTimeout(function(){ if (self.onshow) { try { self.onshow(new Event('show')); } catch(_){} } }, 0);
  };
  N.prototype.close = function(){};
  N.prototype.addEventListener = function(){};
  N.prototype.removeEventListener = function(){};
  Object.defineProperty(N, 'permission', { get: function(){ return perm; }, configurable: true });
  N.maxActions = 0;
  N.requestPermission = function(done){
    return new Promise(function(res){
      if (perm !== 'default') { if (done) done(perm); return res(perm); }
      var id = 'n' + (++seq);
      cb[id] = function(m){ perm = m.state; if (done) done(perm); res(perm); };
      send({t:'notif-req', id:id});
    });
  };
  try { Object.defineProperty(window, 'Notification', { value: N, configurable: true, writable: true }); } catch(_){ window.Notification = N; }
  if (window.ServiceWorkerRegistration) {
    ServiceWorkerRegistration.prototype.showNotification = function(title, o){
      if (perm === 'granted') post(title, o);
      return Promise.resolve();
    };
  }
  /* ---- Permissions API: some WebViews have none, and meeting sites then never ask for the microphone ---- */
  if (!navigator.permissions) {
    var used = { microphone: false, camera: false };
    try {
      var md = navigator.mediaDevices, gum = md && md.getUserMedia && md.getUserMedia.bind(md);
      if (gum) md.getUserMedia = function(c){
        return gum(c).then(function(s){
          try {
            if (s.getAudioTracks().length) used.microphone = true;
            if (s.getVideoTracks().length) used.camera = true;
          } catch(_){}
          return s;
        });
      };
    } catch(_){}
    var status = function(name){
      var state = (name === 'microphone' || name === 'camera') && used[name] ? 'granted' : 'prompt';
      return { name: name, state: state, onchange: null, addEventListener: function(){}, removeEventListener: function(){}, dispatchEvent: function(){ return false; } };
    };
    var shim = {
      query: function(d){
        var n = d && d.name;
        if (n === 'microphone' || n === 'camera' || n === 'geolocation' || n === 'notifications') return Promise.resolve(status(n));
        return Promise.reject(new TypeError("Failed to execute 'query' on 'Permissions': The provided value '" + n + "' is not a valid enum value of type PermissionName."));
      }
    };
    try { Object.defineProperty(Navigator.prototype, 'permissions', { get: function(){ return shim; }, configurable: true }); } catch(_){}
  }
  if (navigator.permissions && navigator.permissions.query) {
    var q = navigator.permissions.query.bind(navigator.permissions);
    navigator.permissions.query = function(d){
      if (d && d.name === 'notifications') {
        return Promise.resolve({ state: perm === 'default' ? 'prompt' : perm, onchange: null,
          addEventListener: function(){}, removeEventListener: function(){} });
      }
      return q(d);
    };
  }

  /* ---- Media: lock-screen controls, background playback, downloadable sources ---- */
  function meta(){
    var md = navigator.mediaSession && navigator.mediaSession.metadata;
    var art = '';
    if (md && md.artwork && md.artwork.length) art = md.artwork[md.artwork.length - 1].src || '';
    return { title: (md && md.title) || document.title || '', artist: (md && md.artist) || location.hostname, art: art };
  }
  function report(el, isPlaying){
    playing = isPlaying;
    var m = meta();
    send({t:'media', playing:isPlaying, title:m.title, artist:m.artist, art:m.art, video:el.tagName === 'VIDEO',
          dur:isFinite(el.duration) ? el.duration : 0, pos:el.currentTime || 0, host:location.hostname});
  }
  function noteSource(el){
    var s = el.currentSrc;
    if (s && /^https?:/.test(s)) send({t:'src', url:s, video:el.tagName === 'VIDEO'});
  }
  function isMedia(x){ return typeof HTMLMediaElement !== 'undefined' && x instanceof HTMLMediaElement; }
  document.addEventListener('loadedmetadata', function(e){ if (isMedia(e.target)) noteSource(e.target); }, true);
  document.addEventListener('play', function(e){
    var el = e.target; if (!isMedia(el)) return;
    noteSource(el);
    if (el.muted || el.volume === 0) return;
    active = el; report(el, true);
  }, true);
  document.addEventListener('playing', function(e){ var el = e.target; if (isMedia(el) && el === active) report(el, true); }, true);
  document.addEventListener('pause', function(e){ if (e.target === active) report(active, false); }, true);
  document.addEventListener('ended', function(e){ if (e.target === active) report(active, false); }, true);
  document.addEventListener('seeked', function(e){ if (e.target === active) report(active, !active.paused); }, true);
  function cmd(c, a){
    var el = active || document.querySelector('video,audio');
    if (!el) return;
    if (c === 'play') el.play();
    else if (c === 'pause' || c === 'stop') el.pause();
    else if (c === 'toggle') { if (el.paused) el.play(); else el.pause(); }
    else if (c === 'seek') el.currentTime = Math.max(0, el.currentTime + a);
    else if (c === 'seekto') el.currentTime = Math.max(0, a);
  }
  window.__navMediaCmd = function(c, a){
    cmd(c, a);
    var fs = document.getElementsByTagName('iframe');
    for (var i = 0; i < fs.length; i++) { try { fs[i].contentWindow.postMessage({__navMedia:[c, a]}, '*'); } catch(_){} }
  };
  window.addEventListener('message', function(e){ var d = e.data; if (d && d.__navMedia) cmd(d.__navMedia[0], d.__navMedia[1]); });
  // Sites pause media when the tab is hidden; while something is playing we report the page as visible so
  // audio keeps going after you leave the app.
  try {
    var hid = Object.getOwnPropertyDescriptor(Document.prototype, 'hidden');
    var vis = Object.getOwnPropertyDescriptor(Document.prototype, 'visibilityState');
    Object.defineProperty(document, 'hidden', { configurable: true, get: function(){ return playing ? false : hid.get.call(document); } });
    Object.defineProperty(document, 'visibilityState', { configurable: true, get: function(){ return playing ? 'visible' : vis.get.call(document); } });
    document.addEventListener('visibilitychange', function(e){ if (playing) e.stopImmediatePropagation(); }, true);
  } catch(_){}
})();
"""

    fun core(): String = CORE

    /** Makes the page-visible Do Not Track / Global Privacy Control signals match the request headers we send. */
    fun privacySignals(): String = """
(function(){
  try { Object.defineProperty(Navigator.prototype, 'doNotTrack', { get: function(){ return '1'; }, configurable: true }); } catch(e){}
  try { Object.defineProperty(Navigator.prototype, 'globalPrivacyControl', { get: function(){ return true; }, configurable: true }); } catch(e){}
})();
"""

    /**
     * Hides banners a site sells itself, which no filter list names: a picture linking to another site, inside a box
     * or served from a folder that calls itself an ad. Links within the same site are left alone, so a marketplace's
     * own "ads" (its listings) stay.
     */
    fun directBanners(offHosts: Set<String>): String = """
(function(){
  if (window !== window.top || window.__navBanner) return;
  window.__navBanner = true;
  var off = ${JSONArray(offHosts.toList())};
  var h = location.hostname.toLowerCase();
  for (var i = 0; i < off.length; i++) { if (h === off[i] || h.endsWith('.' + off[i])) return; }
  var NAMED = /(^|[\s_-])(ad|ads|adv|advert|adverts|advertisement)(${'$'}|[\s_-])/i;
  var FOLDER = /\/(ads|advert|adverts|advertss|adverti[sz]ements?|ad[_-]?banners?)\//i;
  function site(host){
    var p = host.toLowerCase().replace(/^www\./, '').split('.');
    var n = p.length > 2 && p[p.length - 1].length === 2 && p[p.length - 2].length <= 3 ? 3 : 2;
    return p.slice(-n).join('.');
  }
  function sweep(){
    var imgs = document.querySelectorAll('a[href] img');
    for (var i = 0; i < imgs.length; i++) {
      var img = imgs[i], a = img.closest('a');
      if (!/^https?:${'$'}/.test(a.protocol) || site(a.hostname) === site(location.hostname)) continue;
      var box = null;
      for (var n = a, d = 0; n && n !== document.body && d < 4; n = n.parentElement, d++) {
        if (NAMED.test((n.getAttribute('class') || '') + ' ' + (n.id || ''))) box = n;
      }
      var src = img.getAttribute('data-src') || img.getAttribute('src') || '';
      if (!box && !FOLDER.test(src.split('?')[0])) continue;
      // Take the whole box with it, unless the box also holds something to read.
      var target = box && box.textContent.trim().length < 60 ? box : a;
      target.style.setProperty('display', 'none', 'important');
    }
  }
  var queued = false;
  function later(){ if (!queued) { queued = true; setTimeout(function(){ queued = false; sweep(); }, 300); } }
  new MutationObserver(later).observe(document, { childList: true, subtree: true });
  document.addEventListener('DOMContentLoaded', sweep);
  window.addEventListener('load', sweep);
})();
"""

    /** Generic element-hiding rules for every page, skipped on hosts where blocking is turned off. */
    fun cosmetic(selectors: List<String>, offHosts: Set<String>): String {
        if (selectors.isEmpty()) return ""
        return """
(function(){
  if (window !== window.top || window.__navCosm) return;
  window.__navCosm = true;
  var off = ${JSONArray(offHosts.toList())};
  var h = location.hostname.toLowerCase();
  for (var i = 0; i < off.length; i++) { if (h === off[i] || h.endsWith('.' + off[i])) return; }
  var S = ${JSONArray(selectors)};
  function mount(){
    var root = document.head || document.documentElement;
    if (!root) return false;
    var st = document.createElement('style');
    st.id = '__nav_cosm';
    root.appendChild(st);
    var sheet = st.sheet;
    for (var j = 0; j < S.length; j += 40) {
      var chunk = S.slice(j, j + 40);
      var n = sheet.cssRules.length;
      try { sheet.insertRule(chunk.join(',') + '{display:none!important}', n); } catch(e){}
      if (sheet.cssRules.length === n) {
        for (var k = 0; k < chunk.length; k++) { try { sheet.insertRule(chunk[k] + '{display:none!important}', sheet.cssRules.length); } catch(e){} }
      }
    }
    return true;
  }
  if (!mount()) {
    var mo = new MutationObserver(function(){ if (mount()) mo.disconnect(); });
    mo.observe(document, { childList: true, subtree: true });
  }
})();
"""
    }

    /** Selectors that only apply to the current site (and exemptions from the generic set), injected per navigation. */
    fun hostCosmetic(selectors: List<String>, exempt: List<String>): String {
        if (selectors.isEmpty() && exempt.isEmpty()) return ""
        return """
(function(){
  if (window !== window.top || window.__navHostCosm) return;
  window.__navHostCosm = true;
  var S = ${JSONArray(selectors)}, X = ${JSONArray(exempt)};
  function add(sheet, list, decl){
    for (var j = 0; j < list.length; j += 40) {
      var chunk = list.slice(j, j + 40);
      var n = sheet.cssRules.length;
      try { sheet.insertRule(chunk.join(',') + '{' + decl + '}', n); } catch(e){}
      if (sheet.cssRules.length === n) {
        for (var k = 0; k < chunk.length; k++) { try { sheet.insertRule(chunk[k] + '{' + decl + '}', sheet.cssRules.length); } catch(e){} }
      }
    }
  }
  function mount(){
    var root = document.head || document.documentElement;
    if (!root) return false;
    var st = document.createElement('style');
    st.id = '__nav_host_cosm';
    root.appendChild(st);
    add(st.sheet, S, 'display:none!important');
    add(st.sheet, X, 'display:revert!important');
    return true;
  }
  if (!mount()) {
    var mo = new MutationObserver(function(){ if (mount()) mo.disconnect(); });
    mo.observe(document, { childList: true, subtree: true });
  }
})();
"""
    }

    /** Per-site custom CSS, matched by hostname so one registered script covers every customised site. */
    fun siteCss(cssByHost: Map<String, String>): String {
        val map = JSONObject()
        cssByHost.forEach { (h, css) -> if (css.isNotBlank()) map.put(h, css) }
        if (map.length() == 0) return ""
        return """
(function(){
  if (window !== window.top) return;
  var M = $map;
  var h = location.hostname.toLowerCase(), css = '';
  for (var k in M) { if (h === k || h.endsWith('.' + k)) css += M[k] + '\n'; }
  if (!css) return;
  function mount(){
    var root = document.head || document.documentElement;
    if (!root) return false;
    var st = document.createElement('style');
    st.id = '__nav_site_css';
    st.textContent = css;
    root.appendChild(st);
    return true;
  }
  if (!mount()) {
    var mo = new MutationObserver(function(){ if (mount()) mo.disconnect(); });
    mo.observe(document, { childList: true, subtree: true });
  }
})();
"""
    }

    /**
     * Goes before every userscript: takes the app channel off the page and keeps hold of it, with its own copies of the
     * few browser functions it needs, so nothing a page redefines later is involved in sending a request.
     */
    fun userScriptBridgeOpen(): String = """
(function(){
  'use strict';
  var G = window['$gmChannel'];
  if (!G) return;
  try { delete window['$gmChannel']; } catch(e) {}
  if (window['$gmChannel'] || window !== window.top) return;
  var apply = Reflect.apply, parse = JSON.parse, stringify = JSON.stringify, create = Object.create, keys = Object.keys,
      own = Object.prototype.hasOwnProperty, text = String, post = G.postMessage;
  var eventData = (Object.getOwnPropertyDescriptor(MessageEvent.prototype, 'data') || {}).get;
  var waiting = create(null);
  G.onmessage = function(e){
    try {
      var m = parse(apply(own, e, ['data']) ? e.data : apply(eventData, e, []));
      var f = waiting[m.id];
      if (f) { delete waiting[m.id]; f(m); }
    } catch(_) {}
  };
  function plain(source){
    var out = create(null), names = keys(source);
    for (var i = 0; i < names.length; i++) {
      var v = source[names[i]], kind = typeof v;
      out[names[i]] = v === null || v === undefined ? null : kind === 'object' ? plain(v) : kind === 'number' || kind === 'boolean' ? v : text(v);
    }
    return out;
  }
  Object.defineProperty(window, '$gmStash', { configurable: true, value: {
    send: function(token, message){ apply(post, G, [token + '\n' + stringify(plain(message))]); },
    wait: function(id, f){ waiting[id] = f; },
    has: function(o, name){ return apply(own, o, [name]); }
  } });
})();
"""

    /** Goes after every userscript, before the page's own scripts start. */
    fun userScriptBridgeClose(): String = """
(function(){ try { delete window['$gmStash']; } catch(e) {} })();
"""

    /** Wraps one userscript with a GM_* runtime. A syntax error only breaks this script, never the others. */
    fun userScript(script: UserScript, offHosts: Set<String>): String {
        val matches = JSONArray(script.matches.map { userScriptPatternToRegex(it) })
        val excludes = JSONArray(script.excludes.map { userScriptPatternToRegex(it) })
        val info = JSONObject().put("name", script.name).put("version", script.version).put("description", script.description)
        // The token appears only inside the strict function at the bottom, whose source a page can never read.
        return """
(function(bridge){
  if (window !== window.top) return;
  var OFF = ${JSONArray(offHosts.toList())}, host = location.hostname.toLowerCase();
  for (var o = 0; o < OFF.length; o++) { if (host === OFF[o] || host.endsWith('.' + OFF[o])) return; }
  var M = $matches, X = $excludes, href = location.href;
  function any(list){ for (var i = 0; i < list.length; i++) { try { if (new RegExp(list[i]).test(href)) return true; } catch(e){} } return false; }
  if (M.length && !any(M)) return;
  if (X.length && any(X)) return;
  var NS = '__gm_${script.id}_', INFO = $info;
  var unsafeWindow = window;
  var GM_info = { script: INFO, scriptHandler: '360 Nav', version: '1' };
  function GM_getValue(k, d){ try { var v = localStorage.getItem(NS + k); return v === null ? d : JSON.parse(v); } catch(e){ return d; } }
  function GM_setValue(k, v){ try { localStorage.setItem(NS + k, JSON.stringify(v)); } catch(e){} }
  function GM_deleteValue(k){ try { localStorage.removeItem(NS + k); } catch(e){} }
  function GM_listValues(){ var r = []; try { for (var i = 0; i < localStorage.length; i++) { var k = localStorage.key(i); if (k.indexOf(NS) === 0) r.push(k.slice(NS.length)); } } catch(e){} return r; }
  function GM_addStyle(css){ var s = document.createElement('style'); s.textContent = css; (document.head || document.documentElement).appendChild(s); return s; }
  function GM_log(){ console.log.apply(console, arguments); }
  function GM_setClipboard(t){ if (bridge) bridge.clip(String(t)); }
  function GM_openInTab(u){ if (bridge) bridge.tab(String(u)); }
  function GM_registerMenuCommand(){}
  function GM_xmlhttpRequest(d){
    if (bridge) bridge.xhr(d); else if (d.onerror) d.onerror({error:'bridge unavailable'});
    return { abort: function(){} };
  }
  var GM = {
    getValue: function(k, d){ return Promise.resolve(GM_getValue(k, d)); },
    setValue: function(k, v){ return Promise.resolve(GM_setValue(k, v)); },
    deleteValue: function(k){ return Promise.resolve(GM_deleteValue(k)); },
    listValues: function(){ return Promise.resolve(GM_listValues()); },
    addStyle: function(c){ return Promise.resolve(GM_addStyle(c)); },
    setClipboard: function(t){ return Promise.resolve(GM_setClipboard(t)); },
    openInTab: function(u){ return Promise.resolve(GM_openInTab(u)); },
    xmlHttpRequest: function(d){ return new Promise(function(res, rej){ d.onload = res; d.onerror = rej; GM_xmlhttpRequest(d); }); },
    info: GM_info
  };
  function run(){
    try {
      (function(){
${script.code}
      }).call(window);
    } catch(e){ console.error('[360 Nav userscript] ' + INFO.name, e); }
  }
  var when = ${JSONObject.quote(script.runAt.key)};
  if (when === 'document-start') run();
  else if (when === 'document-end') { if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', run); else run(); }
  else { if (document.readyState === 'complete') setTimeout(run, 0); else window.addEventListener('load', function(){ setTimeout(run, 0); }); }
})((function(){
  'use strict';
  var api = window['$gmStash'];
  if (!api) return null;
  var TOKEN = ${JSONObject.quote(gmToken)}, seq = 0;
  return {
    clip: function(t){ api.send(TOKEN, {t:'gm-clip', text:t}); },
    tab: function(u){ api.send(TOKEN, {t:'gm-tab', url:u}); },
    xhr: function(d){
      function given(name){ return d && api.has(d, name) ? d[name] : undefined; }
      var id = 'x${script.id}_' + (++seq), load = given('onload'), fail = given('onerror'), end = given('onloadend');
      api.wait(id, function(m){
        var r = { status:m.status, statusText:m.statusText, responseText:m.responseText, response:m.responseText,
                  finalUrl:m.finalUrl, responseHeaders:m.headers || '', readyState:4 };
        if (m.status === 0) { if (fail) fail(r); } else if (load) load(r);
        if (end) end(r);
      });
      api.send(TOKEN, {t:'gm-xhr', id:id, method:given('method') || 'GET', url:given('url'), headers:given('headers') || {}, data:given('data')});
    }
  };
})());
"""
    }
}

/** Keeps the page scripts registered on a WebView, replacing them when their inputs change. */
class ScriptInstaller(private val webView: WebView) {
    private var handlers: List<ScriptHandler> = emptyList()
    private var signature: Int = 0
    var fallback: List<String> = emptyList()
        private set

    val supported: Boolean get() = WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)

    fun install(scripts: List<String>) {
        val nonEmpty = scripts.filter { it.isNotBlank() }
        val sig = nonEmpty.hashCode()
        if (sig == signature && (handlers.isNotEmpty() || nonEmpty.isEmpty() || !supported)) return
        signature = sig
        handlers.forEach { runCatching { it.remove() } }
        handlers = emptyList()
        fallback = nonEmpty
        if (!supported) return
        handlers = nonEmpty.mapNotNull { runCatching { WebViewCompat.addDocumentStartJavaScript(webView, it, setOf("*")) }.getOrNull() }
    }
}
