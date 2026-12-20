package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.NewsCategory
import com.example.data.SavedArticle
import com.example.data.local.CachedArticleEntity
import com.example.data.remote.VideoBriefItem
import com.example.ui.components.VideoBriefCard
import com.example.ui.state.UiState
import com.example.ui.theme.CrimsonBear
import com.example.ui.theme.EmeraldBull
import com.example.ui.theme.IceCyan
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BriefsLibraryScreen(
    videos: List<VideoBriefItem>,
    isVideoLoading: Boolean,
    savedState: UiState<List<SavedArticle>>,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onOpenSavedArticle: (CachedArticleEntity) -> Unit,
    onRemoveSaved: (String) -> Unit,
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val savedCount = (savedState as? UiState.Success)?.data?.size ?: 0

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp, start = 16.dp, end = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Briefs & Offline Library",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Watch rapid market briefings or read saved stories without signal.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = EmeraldBull.copy(alpha = 0.2f),
                            activeContentColor = EmeraldBull,
                            inactiveContainerColor = ObsidianSurface,
                            inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        icon = { Icon(Icons.Rounded.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        label = { Text("Videos (${videos.size})") },
                        modifier = Modifier.testTag("briefs_tab_videos"),
                    )
                    SegmentedButton(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = IceCyan.copy(alpha = 0.2f),
                            activeContentColor = IceCyan,
                            inactiveContainerColor = ObsidianSurface,
                            inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        icon = { Icon(Icons.Rounded.Bookmark, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        label = { Text("Offline ($savedCount)") },
                        modifier = Modifier.testTag("briefs_tab_offline"),
                    )
                }
            }

            if (selectedTab == 0) {
                if (isVideoLoading && videos.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(color = EmeraldBull)
                            Text("Loading video briefings...", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else if (videos.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = ObsidianSurface,
                            border = BorderStroke(1.dp, ObsidianBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Rounded.PlayCircle, contentDescription = null, tint = EmeraldBull, modifier = Modifier.size(36.dp))
                                Text("Video briefings offline", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Connect to the internet and pull down to load CNBC, Bloomberg, and Yahoo Finance clips.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    items(videos, key = { it.id }) { video ->
                        VideoBriefCard(
                            video = video,
                            onClick = {
                                try {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(video.watchUrl)))
                                } catch (_: Exception) {
                                }
                            },
                        )
                    }
                }
            } else {
                when (savedState) {
                    is UiState.Loading -> {
                        item {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                CircularProgressIndicator(color = IceCyan)
                            }
                        }
                    }
                    is UiState.Error -> {
                        item {
                            Text(savedState.message, color = CrimsonBear, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    is UiState.Success -> {
                        val saved = savedState.data
                        if (saved.isEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = ObsidianSurface,
                                    border = BorderStroke(1.dp, ObsidianBorder),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(28.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = IceCyan, modifier = Modifier.size(36.dp))
                                        Text("Your offline library is empty", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "Tap the bookmark icon on any headline to save it for instant offline reading and cloud sync.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        } else {
                            items(saved, key = { it.articleKey.ifBlank { it.id } }) { item ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = ObsidianSurface,
                                    border = BorderStroke(1.dp, ObsidianBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onOpenSavedArticle(
                                                CachedArticleEntity(
                                                    articleKey = item.articleKey,
                                                    title = item.title,
                                                    source = item.source,
                                                    category = item.category,
                                                    summary = item.summary,
                                                    articleUrl = item.articleUrl,
                                                    imageUrl = "",
                                                    publishedLabel = item.publishedLabel,
                                                    publishedEpochMs = (item.createdAt?.seconds ?: 0L) * 1000L,
                                                    relatedTicker = item.relatedTicker,
                                                    sentiment = "NEUTRAL",
                                                    cachedAtMs = System.currentTimeMillis(),
                                                    isBreaking = false,
                                                )
                                            )
                                        }
                                        .testTag("saved_article_${item.articleKey.take(16)}"),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Surface(shape = RoundedCornerShape(6.dp), color = ObsidianSurfaceElevated) {
                                                    Text(
                                                        text = NewsCategory.fromRaw(item.category).displayName.uppercase(Locale.US),
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = IceCyan,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    )
                                                }
                                                if (item.relatedTicker.isNotBlank()) {
                                                    Text(
                                                        text = "$${item.relatedTicker}",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = EmeraldBull,
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "OFFLINE",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = EmeraldBull,
                                                )
                                            }
                                            IconButton(onClick = { onRemoveSaved(item.articleKey) }) {
                                                Icon(
                                                    imageVector = Icons.Rounded.DeleteOutline,
                                                    contentDescription = "Remove saved article",
                                                    tint = CrimsonBear.copy(alpha = 0.85f),
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(end = 10.dp),
                                        )
                                        Text(
                                            text = item.summary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(end = 10.dp),
                                        )
                                        Text(
                                            text = "${item.source} · ${item.publishedLabel}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }
}
