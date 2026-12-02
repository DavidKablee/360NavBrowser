package com.ceexplorer.browser.data

import android.text.Html
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/** One story on the home screen. */
data class NewsArticle(
    val id: String,
    val title: String,
    val summary: String,
    val url: String,
    val imageUrl: String,
    /** Publisher name shown under the headline. */
    val source: String,
    /** Milliseconds since the epoch, UTC. */
    val publishedAt: Long
)

/**
 * Where home-screen stories come from. Each source knows how to load itself, so
 * adding another one is a single entry here — the feed, the cache and the UI all
 * work off this list.
 */
enum class NewsSource(val label: String, val host: String) {
    LN24("LN24 International", "ln24international.com");

    internal fun load(count: Int, smallImages: Boolean): List<NewsArticle> = when (this) {
        LN24 -> NewsFeed.loadWordPress(this, count, smallImages)
    }
}

/**
 * Loads the home-screen stories. Deliberately frugal with mobile data: the article
 * request asks only for the fields shown on a card, and images come in the smallest
 * size that still looks sharp (smaller again when the data saver is on).
 */
object NewsFeed {

    /** How long a loaded batch stays good before the home screen asks for more. */
    const val FRESH_FOR_MS = 60 * 60 * 1000L

    /** How many stories to show. */
    const val ARTICLE_COUNT = 12

    private val USER_AGENT = com.ceexplorer.browser.APP_USER_AGENT
    private const val TIMEOUT_CONNECT_MS = 8_000
    private const val TIMEOUT_READ_MS = 15_000

    /** A page far larger than any feed response is a sign something is wrong; stop reading. */
    private const val MAX_RESPONSE_BYTES = 512 * 1024

    suspend fun fetch(smallImages: Boolean): List<NewsArticle> = withContext(Dispatchers.IO) {
        NewsSource.entries
            .flatMap { source ->
                // One failing source must never empty the whole feed.
                runCatching { source.load(ARTICLE_COUNT, smallImages) }.getOrDefault(emptyList())
            }
            .distinctBy { it.title.lowercase().trim() }
            .sortedByDescending { it.publishedAt }
            .take(ARTICLE_COUNT)
    }

    /**
     * Reads a WordPress site through its public JSON API: one request for the articles
     * and one for their images, both trimmed to the fields a card actually shows.
     */
    internal fun loadWordPress(source: NewsSource, count: Int, smallImages: Boolean): List<NewsArticle> {
        val base = "https://${source.host}/wp-json/wp/v2"
        val posts = JSONArray(
            get("$base/posts?per_page=$count&_fields=id,date_gmt,link,title.rendered,excerpt.rendered,featured_media")
        )

        val mediaIds = (0 until posts.length())
            .mapNotNull { posts.optJSONObject(it)?.optInt("featured_media", 0)?.takeIf { id -> id > 0 } }
            .distinct()
        val images = if (mediaIds.isEmpty()) emptyMap() else loadImages(base, mediaIds, smallImages)

        return (0 until posts.length()).mapNotNull { index ->
            val post = posts.optJSONObject(index) ?: return@mapNotNull null
            val title = plainText(post.optJSONObject("title")?.optString("rendered"))
            val url = post.optString("link")
            if (title.isBlank() || !url.startsWith("https://")) return@mapNotNull null
            NewsArticle(
                id = "${source.name}:${post.optInt("id")}",
                title = title,
                summary = plainText(post.optJSONObject("excerpt")?.optString("rendered")).take(220),
                url = url,
                imageUrl = images[post.optInt("featured_media", 0)].orEmpty(),
                source = source.label,
                publishedAt = parseUtc(post.optString("date_gmt"))
            )
        }
    }

    /** Maps each image id to the smallest stored size that still fills a card. */
    private fun loadImages(base: String, ids: List<Int>, smallImages: Boolean): Map<Int, String> {
        val media = runCatching {
            JSONArray(get("$base/media?include=${ids.joinToString(",")}&per_page=${ids.size}&_fields=id,media_details"))
        }.getOrNull() ?: return emptyMap()

        val wanted = if (smallImages) listOf("medium", "medium_large") else listOf("medium_large", "medium", "large")
        return buildMap {
            for (index in 0 until media.length()) {
                val item = media.optJSONObject(index) ?: continue
                val sizes = item.optJSONObject("media_details")?.optJSONObject("sizes") ?: continue
                val url = wanted.firstNotNullOfOrNull { sizes.optJSONObject(it)?.optString("source_url") }
                    ?: sizes.optJSONObject("full")?.optString("source_url")
                if (!url.isNullOrBlank() && url.startsWith("https://")) put(item.optInt("id"), url)
            }
        }
    }

    private fun get(url: String): String {
        val connection = com.ceexplorer.browser.web.ProxyManager.open(URL(url))
        return try {
            connection.connectTimeout = TIMEOUT_CONNECT_MS
            connection.readTimeout = TIMEOUT_READ_MS
            connection.setRequestProperty("User-Agent", USER_AGENT)
            connection.setRequestProperty("Accept", "application/json")
            check(connection.responseCode == HttpURLConnection.HTTP_OK) { "HTTP ${connection.responseCode}" }
            connection.inputStream.use { stream ->
                String(stream.readNBytes(MAX_RESPONSE_BYTES), Charsets.UTF_8)
            }
        } finally {
            connection.disconnect()
        }
    }

    /** Headlines and summaries arrive as HTML; cards show text. */
    private fun plainText(html: String?): String {
        if (html.isNullOrBlank()) return ""
        return Html.fromHtml(html, Html.FROM_HTML_MODE_LEGACY).toString().replace('\n', ' ').trim()
    }

    private fun parseUtc(value: String?): Long {
        if (value.isNullOrBlank()) return 0L
        val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return runCatching { format.parse(value)?.time ?: 0L }.getOrDefault(0L)
    }

    // --- storage ---------------------------------------------------------

    fun toJson(articles: List<NewsArticle>): String {
        val array = JSONArray()
        articles.forEach { article ->
            array.put(
                JSONObject()
                    .put("id", article.id)
                    .put("title", article.title)
                    .put("summary", article.summary)
                    .put("url", article.url)
                    .put("imageUrl", article.imageUrl)
                    .put("source", article.source)
                    .put("publishedAt", article.publishedAt)
            )
        }
        return array.toString()
    }

    fun fromJson(json: String?): List<NewsArticle> {
        if (json.isNullOrBlank()) return emptyList()
        val array = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val url = item.optString("url")
            if (!url.startsWith("https://")) return@mapNotNull null
            NewsArticle(
                id = item.optString("id"),
                title = item.optString("title"),
                summary = item.optString("summary"),
                url = url,
                imageUrl = item.optString("imageUrl"),
                source = item.optString("source"),
                publishedAt = item.optLong("publishedAt")
            )
        }
    }
}
