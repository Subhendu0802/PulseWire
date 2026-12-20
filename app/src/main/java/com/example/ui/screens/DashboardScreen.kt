package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.WatchlistItem
import com.example.data.local.CachedArticleEntity
import com.example.data.local.CachedQuoteEntity
import com.example.ui.components.InlineFeedAdCard
import com.example.ui.components.MarketTickerStrip
import com.example.ui.components.MiniSparkline
import com.example.ui.components.NewsArticleCard
import com.example.ui.components.RefreshStatusBar
import com.example.ui.components.formatDisplaySymbol
import com.example.ui.components.formatPercent
import com.example.ui.components.formatPrice
import com.example.ui.state.RefreshBannerState
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CrimsonBear
import com.example.ui.theme.EmeraldBull
import com.example.ui.theme.IceCyan
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TickerNumberStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    indices: List<CachedQuoteEntity>,
    watchlist: List<WatchlistItem>,
    quotes: Map<String, CachedQuoteEntity>,
    articles: List<CachedArticleEntity>,
    savedKeys: Set<String>,
    activeAlertsCount: Int,
    usdInrRate: Double,
    showAds: Boolean,
    refreshState: RefreshBannerState,
    autoRefreshSec: Long,
    compactMode: Boolean,
    onRefresh: () -> Unit,
    onOpenArticle: (CachedArticleEntity) -> Unit,
    onToggleSave: (CachedArticleEntity) -> Unit,
    onNavigateToPage: (Int) -> Unit,
) {
    val leadArticle = articles.firstOrNull()
    val pulseArticles = articles.drop(1).take(12)

    PullToRefreshBox(
        isRefreshing = refreshState.isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top auto-refresh bar
            item {
                RefreshStatusBar(
                    refreshState = refreshState,
                    autoRefreshSec = autoRefreshSec,
                    onRefreshClick = onRefresh,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            // Minimalist KPI Snapshot Row
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    DashboardStatPill(
                        icon = Icons.Rounded.ShowChart,
                        label = "Watchlist",
                        value = "${watchlist.size}",
                        accent = EmeraldBull,
                        onClick = { onNavigateToPage(2) },
                        modifier = Modifier.weight(1f),
                    )
                    DashboardStatPill(
                        icon = Icons.Rounded.Bookmark,
                        label = "Offline",
                        value = "${savedKeys.size}",
                        accent = IceCyan,
                        onClick = { onNavigateToPage(3) },
                        modifier = Modifier.weight(1f),
                    )
                    DashboardStatPill(
                        icon = Icons.Rounded.NotificationsActive,
                        label = "Alerts",
                        value = "$activeAlertsCount",
                        accent = AmberAlert,
                        onClick = { onNavigateToPage(4) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Horizontal Real-Time Indices Strip
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "LIVE MARKETS",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "Swipe pages →",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldBull,
                        )
                    }
                    MarketTickerStrip(
                        indices = indices,
                        usdInrRate = usdInrRate,
                        onTickerClick = { onNavigateToPage(2) },
                    )
                }
            }

            // Hero Editorial Story Card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = ObsidianSurface,
                    border = BorderStroke(1.dp, ObsidianBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(210.dp)
                        .clickable {
                            if (leadArticle != null) onOpenArticle(leadArticle)
                            else onNavigateToPage(1)
                        }
                        .testTag("hero_lead_story_card"),
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_hero_markets),
                            contentDescription = "Market briefing cover",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Black.copy(alpha = 0.20f),
                                            Color.Black.copy(alpha = 0.88f),
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = EmeraldBull,
                                ) {
                                    Text(
                                        text = "TOP BRIEF",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                                if (leadArticle?.relatedTicker?.isNotBlank() == true) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color.Black.copy(alpha = 0.65f),
                                    ) {
                                        Text(
                                            text = "$${leadArticle.relatedTicker}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = IceCyan,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = leadArticle?.title
                                        ?: "Global Markets & Real-Time Investing Intelligence",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = leadArticle?.let { "${it.source} · Tap for offline takeaway" }
                                        ?: "Pull down to sync latest market headlines and live quotes.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.78f),
                                )
                            }
                        }
                    }
                }
            }

            // Personalized Watchlist Peek (when user has tickers)
            if (watchlist.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "YOUR WATCHLIST",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            TextButton(
                                onClick = { onNavigateToPage(2) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Text("Manage", color = EmeraldBull, style = MaterialTheme.typography.labelLarge)
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = EmeraldBull,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(watchlist.take(8), key = { it.symbol }) { item ->
                                val quote = quotes[item.symbol.uppercase()]
                                val positive = (quote?.changePercent ?: 0.0) >= 0.0
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = ObsidianSurface,
                                    border = BorderStroke(1.dp, ObsidianBorder),
                                    modifier = Modifier
                                        .width(136.dp)
                                        .clickable { onNavigateToPage(2) },
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = formatDisplaySymbol(item.symbol),
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                        )
                                        if (quote != null) {
                                            Text(
                                                text = formatPrice(quote.price, quote.currency, usdInrRate),
                                                style = TickerNumberStyle,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = formatPercent(quote.changePercent),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = if (positive) EmeraldBull else CrimsonBear,
                                                )
                                                MiniSparkline(
                                                    csvPoints = quote.sparklineCsv,
                                                    isPositive = positive,
                                                    modifier = Modifier.width(38.dp).height(18.dp),
                                                )
                                            }
                                        } else {
                                            Text(
                                                text = "Syncing...",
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
            }

            // Section header for Rapid-Grasp Headlines
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "MARKET PULSE",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(
                        onClick = { onNavigateToPage(1) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text("All Global News", color = IceCyan, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            if (pulseArticles.isEmpty()) {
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
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = if (refreshState.isRefreshing) "Fetching live headlines..." else "No cached articles yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Pull down or tap refresh to download real-time market news for offline reading.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(pulseArticles.take(3), key = { it.articleKey }) { article ->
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
                    item(key = "dashboard_inline_ad") {
                        InlineFeedAdCard(
                            isOffline = refreshState.isOffline,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
                items(pulseArticles.drop(3), key = { it.articleKey }) { article ->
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

@Composable
private fun DashboardStatPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, ObsidianBorder),
        modifier = modifier.clickable { onClick() },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp),
                )
            }
            Column {
                Text(
                    text = value,
                    style = TickerNumberStyle.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}
