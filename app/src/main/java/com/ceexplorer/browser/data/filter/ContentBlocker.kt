package com.ceexplorer.browser.data.filter

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** A downloadable filter list. Updated from its public URL; parsed by [FilterEngine]. */
enum class FilterList(val id: String, val title: String, val description: String, val url: String, val defaultOn: Boolean) {
    EASYLIST("easylist", "Ads", "EasyList: banners, video ads and sponsored boxes", "https://easylist.to/easylist/easylist.txt", true),
    EASYPRIVACY("easyprivacy", "Trackers", "EasyPrivacy: analytics, fingerprinting and tracking pixels", "https://easylist.to/easylist/easyprivacy.txt", true),
    COOKIE_NOTICES("cookies", "Cookie notices", "Fanboy's Cookie Monster: hides cookie and consent banners", "https://secure.fanboy.co.nz/fanboy-cookiemonster.txt", false),
    UBLOCK("ublock", "uBlock filters", "uBlock Origin's own rules for ads, pop-ups and anti-adblock", "https://ublockorigin.github.io/uAssets/filters/filters.min.txt", false)
}

data class FilterListStatus(
    val list: FilterList,
    val enabled: Boolean,
    val updatedAt: Long?,
    val updating: Boolean = false,
    val error: String? = null
)

data class BlockerState(
    val lists: List<FilterListStatus> = emptyList(),
    val networkRules: Int = 0,
    val cosmeticRules: Int = 0,
    val loading: Boolean = false,
    val customRules: String = ""
)

/**
 * Owns the content-blocking engine: loads the bundled baseline plus any enabled downloaded lists, rebuilds when they
 * change, and keeps them fresh. Readers use [engine], which is swapped atomically and never mutated.
 */
object ContentBlocker {
    private const val PREFS = "content_blocker"
    private const val KEY_ENABLED = "enabled_lists"
    private const val KEY_CUSTOM = "custom_rules"
    private const val KEY_UPDATED = "updated_at"
    private const val STALE_AFTER_MS = 5L * 24 * 60 * 60 * 1000
    private const val MAX_LIST_BYTES = 25 * 1024 * 1024

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var appContext: Context
    private lateinit var prefs: SharedPreferences
    private var initialised = false
    private var rebuildJob: Job? = null

    @Volatile
    var engine: FilterEngine = FilterEngine.EMPTY
        private set

    /** Bumps whenever [engine] is replaced so page scripts that embed its selectors can be refreshed. */
    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version.asStateFlow()

    private val _state = MutableStateFlow(BlockerState())
    val state: StateFlow<BlockerState> = _state.asStateFlow()

    @Synchronized
    fun init(context: Context) {
        if (initialised) return
        initialised = true
        appContext = context.applicationContext
        prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        BlockStats.init(appContext)
        publishLists()
        _state.update { it.copy(customRules = prefs.getString(KEY_CUSTOM, "").orEmpty()) }
        rebuild()
        // A first-run or stale install fetches the lists in the background so blocking improves without any setup.
        scope.launch { updateStale() }
    }

    private fun enabledIds(): Set<String> =
        prefs.getStringSet(KEY_ENABLED, null) ?: FilterList.entries.filter { it.defaultOn }.map { it.id }.toSet()

    private fun updatedMap(): Map<String, Long> {
        val raw = prefs.getString(KEY_UPDATED, null) ?: return emptyMap()
        return runCatching { JSONObject(raw).let { o -> o.keys().asSequence().associateWith { o.getLong(it) } } }.getOrDefault(emptyMap())
    }

    private fun file(list: FilterList) = File(File(appContext.filesDir, "filters").apply { mkdirs() }, "${list.id}.txt")

    private fun publishLists(updating: Set<String> = emptySet(), errors: Map<String, String> = emptyMap()) {
        val enabled = enabledIds()
        val updated = updatedMap()
        _state.update { s ->
            s.copy(lists = FilterList.entries.map {
                FilterListStatus(it, it.id in enabled, updated[it.id], it.id in updating, errors[it.id])
            })
        }
    }

    fun setListEnabled(list: FilterList, enabled: Boolean) {
        val next = enabledIds().toMutableSet().also { if (enabled) it.add(list.id) else it.remove(list.id) }
        prefs.edit().putStringSet(KEY_ENABLED, next).apply()
        publishLists()
        if (enabled && updatedMap()[list.id] == null) scope.launch { download(list) }
        rebuild()
    }

    fun setCustomRules(text: String) {
        prefs.edit().putString(KEY_CUSTOM, text).apply()
        _state.update { it.copy(customRules = text) }
        rebuild()
    }

    /** Downloads every enabled list now. */
    fun updateNow() {
        scope.launch {
            enabledIds().mapNotNull { id -> FilterList.entries.firstOrNull { it.id == id } }.forEach { download(it) }
        }
    }

    private suspend fun updateStale() {
        val updated = updatedMap()
        val now = System.currentTimeMillis()
        FilterList.entries.filter { it.id in enabledIds() }
            .filter { (updated[it.id] ?: 0L) + STALE_AFTER_MS < now }
            .forEach { download(it) }
    }

    private val updating = HashSet<String>()
    private val errors = HashMap<String, String>()

    private fun download(list: FilterList) {
        synchronized(updating) { if (!updating.add(list.id)) return; errors.remove(list.id); publishLists(updating.toSet(), errors.toMap()) }
        try {
            val conn = com.ceexplorer.browser.web.ProxyManager.open(URL(list.url))
            conn.connectTimeout = 15_000
            conn.readTimeout = 30_000
            conn.setRequestProperty("User-Agent", "360NavBrowser filter updater")
            if (conn.responseCode != 200) error("Server returned ${conn.responseCode}")
            val tmp = File(file(list).path + ".tmp")
            var total = 0
            var head = ""
            conn.inputStream.use { input ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(32 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        if (head.length < 200) head += String(buf, 0, minOf(n, 200), Charsets.UTF_8)
                        total += n
                        if (total > MAX_LIST_BYTES) error("List is too large")
                        out.write(buf, 0, n)
                    }
                }
            }
            if (!(head.trimStart().startsWith("[") || head.trimStart().startsWith("!"))) error("Not a filter list")
            tmp.renameTo(file(list))
            val map = updatedMap().toMutableMap().also { it[list.id] = System.currentTimeMillis() }
            prefs.edit().putString(KEY_UPDATED, JSONObject(map as Map<*, *>).toString()).apply()
            rebuild()
        } catch (e: Exception) {
            synchronized(updating) { errors[list.id] = e.message ?: "Update failed" }
        } finally {
            synchronized(updating) { updating.remove(list.id); publishLists(updating.toSet(), errors.toMap()) }
        }
    }

    private fun rebuild() {
        rebuildJob?.cancel()
        rebuildJob = scope.launch {
            _state.update { it.copy(loading = true) }
            val builder = FilterEngine.Builder()
            runCatching { appContext.assets.open("filters/builtin.txt").bufferedReader().useLines { builder.addAll(it) } }
            val enabled = enabledIds()
            for (list in FilterList.entries) {
                if (list.id !in enabled) continue
                val f = file(list)
                if (f.exists()) runCatching { f.bufferedReader().useLines { builder.addAll(it) } }
            }
            prefs.getString(KEY_CUSTOM, "")?.lineSequence()?.let { builder.addAll(it) }
            val built = builder.build()
            engine = built
            _version.update { it + 1 }
            _state.update { it.copy(loading = false, networkRules = built.networkRuleCount, cosmeticRules = built.cosmeticRuleCount) }
        }
    }
}

/** Running totals of what has been blocked, persisted so the privacy dashboard survives restarts. */
data class BlockStatsSnapshot(
    val total: Long = 0,
    val today: Int = 0,
    val lastSevenDays: List<Pair<String, Int>> = emptyList(),
    val topHosts: List<Pair<String, Int>> = emptyList()
)

object BlockStats {
    private const val PREFS = "block_stats"
    private val lock = Any()
    private lateinit var prefs: SharedPreferences
    private var total = 0L
    private val days = LinkedHashMap<String, Int>()
    private val hosts = HashMap<String, Int>()
    private var dirty = false
    private var flushScheduled = false
    private val handler = Handler(Looper.getMainLooper())
    private val dayFormat = SimpleDateFormat("yyyyMMdd", Locale.US)
    private val _snapshot = MutableStateFlow(BlockStatsSnapshot())
    val snapshot: StateFlow<BlockStatsSnapshot> = _snapshot.asStateFlow()

    fun init(context: Context) {
        synchronized(lock) {
            if (::prefs.isInitialized) return
            prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            total = prefs.getLong("total", 0)
            runCatching {
                JSONObject(prefs.getString("days", "{}")!!).let { o -> o.keys().forEach { days[it] = o.getInt(it) } }
                JSONObject(prefs.getString("hosts", "{}")!!).let { o -> o.keys().forEach { hosts[it] = o.getInt(it) } }
            }
            publish()
        }
    }

    /** Called from WebView's request threads for every blocked request. */
    fun record(requestHost: String) {
        synchronized(lock) {
            if (!::prefs.isInitialized) return
            total++
            val day = dayFormat.format(Date())
            days[day] = (days[day] ?: 0) + 1
            val key = registrableDomain(requestHost).ifEmpty { requestHost }
            hosts[key] = (hosts[key] ?: 0) + 1
            dirty = true
            if (!flushScheduled) {
                flushScheduled = true
                handler.postDelayed({ flush() }, 1500)
            }
        }
    }

    fun reset() {
        synchronized(lock) {
            total = 0; days.clear(); hosts.clear(); dirty = true
        }
        flush()
    }

    private fun flush() {
        synchronized(lock) {
            flushScheduled = false
            if (days.size > 30) days.keys.sorted().take(days.size - 30).forEach { days.remove(it) }
            if (hosts.size > 400) hosts.entries.sortedBy { it.value }.take(hosts.size - 300).forEach { hosts.remove(it.key) }
            if (dirty) {
                prefs.edit().putLong("total", total).putString("days", JSONObject(days as Map<*, *>).toString())
                    .putString("hosts", JSONObject(hosts as Map<*, *>).toString()).apply()
                dirty = false
            }
            publish()
        }
    }

    private fun publish() {
        val cal = java.util.Calendar.getInstance()
        val week = (6 downTo 0).map { back ->
            val c = cal.clone() as java.util.Calendar
            c.add(java.util.Calendar.DAY_OF_YEAR, -back)
            val key = dayFormat.format(c.time)
            c.getDisplayName(java.util.Calendar.DAY_OF_WEEK, java.util.Calendar.SHORT, Locale.getDefault()).orEmpty() to (days[key] ?: 0)
        }
        _snapshot.value = BlockStatsSnapshot(
            total = total,
            today = days[dayFormat.format(Date())] ?: 0,
            lastSevenDays = week,
            topHosts = hosts.entries.sortedByDescending { it.value }.take(8).map { it.key to it.value }
        )
    }
}
