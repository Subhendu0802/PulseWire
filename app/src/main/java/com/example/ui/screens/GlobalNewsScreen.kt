package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.NewsCategory
import com.example.data.local.CachedArticleEntity
import com.example.ui.components.InlineFeedAdCard
import com.example.ui.components.NewsArticleCard
import com.example.ui.components.RefreshStatusBar
import com.example.ui.state.RefreshBannerState
import com.example.ui.theme.EmeraldBull
import com.example.ui.theme.IceCyan
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalNewsScreen(
    articles: List<CachedArticleEntity>,
    savedKeys: Set<String>,
    showAds: Boolean,
    refreshState: RefreshBannerState,
    autoRefreshSec: Long,
    compactMode: Boolean,
    onRefresh: () -> Unit,
    onOpenArticle: (CachedArticleEntity) -> Unit,
    onToggleSave: (CachedArticleEntity) -> Unit,
) {
    var selectedFilter by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }

    val filters = remember {
        listOf("ALL" to "All") + NewsCategory.entries.map { it.name to it.displayName }
    }

    val filteredArticles by remember(articles, selectedFilter, searchQuery) {
        derivedStateOf {
            val q = searchQuery.trim().lowercase()
            articles.filter { article ->
                val catOk = selectedFilter == "ALL" || article.category == selectedFilter
                val searchOk = q.isEmpty() ||
                    article.title.lowercase().contains(q) ||
                    article.source.lowercase().contains(q) ||
                    article.relatedTicker.lowercase().contains(q)
                catOk && searchOk
            }
        }
    }

    PullToRefreshBox(
        isRefreshing = refreshState.isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                RefreshStatusBar(
                    refreshState = refreshState,
                    autoRefreshSec = autoRefreshSec,
                    onRefreshClick = onRefresh,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            // World Intel Hero Header
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, ObsidianBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(132.dp),
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_global_brief),
                            contentDescription = "Global news intelligence map",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            Color.Black.copy(alpha = 0.85f),
                                            Color.Black.copy(alpha = 0.35f),
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "WORLD & MACRO WIRE",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = IceCyan,
                            )
                            Text(
                                text = "Global Developments",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White,
                            )
                            Text(
                                text = "${filteredArticles.size} cached briefings ready offline",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.78f),
                            )
                        }
                    }
                }
            }

            // Search input
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search ticker, country, or headline...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ObsidianSurface,
                        unfocusedContainerColor = ObsidianSurface,
                        focusedBorderColor = EmeraldBull,
                        unfocusedBorderColor = ObsidianBorder,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("global_search_input"),
                )
            }

            // Category chips
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filters, key = { it.first }) { (key, label) ->
                        val selected = selectedFilter == key
                        FilterChip(
                            selected = selected,
                            onClick = { selectedFilter = key },
                            label = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldBull.copy(alpha = 0.18f),
                                selectedLabelColor = EmeraldBull,
                                containerColor = ObsidianSurfaceElevated,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = ObsidianBorder,
                                selectedBorderColor = EmeraldBull,
                            ),
                            modifier = Modifier.testTag("filter_chip_$key"),
                        )
                    }
                }
            }

            if (filteredArticles.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ObsidianSurface,
                        border = BorderStroke(1.dp, ObsidianBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Public,
                                contentDescription = null,
                                tint = IceCyan,
                                modifier = Modifier.size(34.dp),
                            )
                            Text(
                                text = "No matching stories",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Try clearing your search filter or pull down to refresh live feeds.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(filteredArticles.take(4), key = { it.articleKey }) { article ->
                    NewsArticleCard(
                        article = article,
                        isSaved = article.articleKey in savedKeys,
                        compactMode = compactMode,
                        onOpenArticle = { onOpenArticle(article) },
                        onToggleSave = { onToggleSave(article) },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
                if (showAds) {
                    item(key = "global_inline_ad") {
                        InlineFeedAdCard(
                            isOffline = refreshState.isOffline,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
                items(filteredArticles.drop(4), key = { it.articleKey }) { article ->
                    NewsArticleCard(
                        article = article,
                        isSaved = article.articleKey in savedKeys,
                        compactMode = compactMode,
                        onOpenArticle = { onOpenArticle(article) },
                        onToggleSave = { onToggleSave(article) },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
        }
    }
}
