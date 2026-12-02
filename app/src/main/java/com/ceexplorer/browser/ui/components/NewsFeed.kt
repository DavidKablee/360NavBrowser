package com.ceexplorer.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.ceexplorer.browser.data.NewsArticle
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Newspaper
import com.composables.icons.lucide.RefreshCw
import java.util.concurrent.TimeUnit

/** Header above the stories, with the only control the feed needs: reload. */
@Composable
fun NewsSectionHeader(loading: Boolean, onRefresh: () -> Unit, modifier: Modifier = Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Lucide.Newspaper, contentDescription = null, tint = muted, modifier = Modifier.size(16.dp))
        Text(
            text = "News",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            color = muted,
            modifier = Modifier.padding(start = 8.dp).weight(1f)
        )
        if (loading) {
            CircularProgressIndicator(strokeWidth = 2.dp, color = muted, modifier = Modifier.size(16.dp))
        } else {
            Icon(
                Lucide.RefreshCw,
                contentDescription = "Reload news",
                tint = muted,
                modifier = Modifier.size(16.dp).clickable(onClick = onRefresh)
            )
        }
    }
}

/** The opening story: full-width picture with the headline beneath it. */
@Composable
fun NewsLeadCard(article: NewsArticle, onClick: (String) -> Unit, modifier: Modifier = Modifier) {
    NewsSurface(modifier = modifier.fillMaxWidth().clickable { onClick(article.url) }) {
        Column {
            ArticleImage(
                url = article.imageUrl,
                description = article.title,
                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
            )
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                Text(
                    text = article.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                if (article.summary.isNotBlank()) {
                    Text(
                        text = article.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                Byline(article, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}

/** Every story after the first: headline on the left, thumbnail on the right. */
@Composable
fun NewsRowCard(article: NewsArticle, onClick: (String) -> Unit, modifier: Modifier = Modifier) {
    NewsSurface(modifier = modifier.fillMaxWidth().clickable { onClick(article.url) }) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = article.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Byline(article, modifier = Modifier.padding(top = 6.dp))
            }
            ArticleImage(
                url = article.imageUrl,
                description = article.title,
                modifier = Modifier.size(78.dp)
            )
        }
    }
}

/** Shown in place of the stories when none have loaded yet. */
@Composable
fun NewsEmptyCard(loading: Boolean, modifier: Modifier = Modifier) {
    NewsSurface(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier.fillMaxWidth().height(96.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (loading) "Loading news…" else "News isn't available right now.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun Byline(article: NewsArticle, modifier: Modifier = Modifier) {
    val when_ = relativeTime(article.publishedAt)
    Text(
        text = if (when_.isBlank()) article.source else "${article.source} · $when_",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
private fun ArticleImage(url: String, description: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(14.dp)
    Box(modifier = modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceVariant)) {
        if (url.isNotBlank()) {
            AsyncImage(
                model = url,
                contentDescription = description,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    Lucide.Newspaper,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

/** The same flat surface the rest of the home screen uses: solid fill, hairline border, no shadow. */
@Composable
private fun NewsSurface(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val colors = HomeSearchColors.themed()
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = colors.container,
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        content = content
    )
}

/** "14m", "3h", "Yesterday", "4d" — blank when the story carries no usable date. */
internal fun relativeTime(publishedAt: Long, now: Long = System.currentTimeMillis()): String {
    if (publishedAt <= 0L) return ""
    val elapsed = now - publishedAt
    if (elapsed < 0L) return "Just now"
    val minutes = TimeUnit.MILLISECONDS.toMinutes(elapsed)
    val hours = TimeUnit.MILLISECONDS.toHours(elapsed)
    val days = TimeUnit.MILLISECONDS.toDays(elapsed)
    return when {
        minutes < 1 -> "Just now"
        minutes < 60 -> "${minutes}m"
        hours < 24 -> "${hours}h"
        days < 2 -> "Yesterday"
        days < 7 -> "${days}d"
        days < 365 -> "${days / 7}w"
        else -> "${days / 365}y"
    }
}
