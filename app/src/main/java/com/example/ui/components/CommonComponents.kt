package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.NewsCategory
import com.example.data.local.CachedArticleEntity
import com.example.data.local.CachedQuoteEntity
import com.example.data.remote.LiveMarketDataSource
import com.example.data.remote.VideoBriefItem
import com.example.ui.state.RefreshBannerState
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CrimsonBear
import com.example.ui.theme.CrimsonBearMuted
import com.example.ui.theme.EmeraldBull
import com.example.ui.theme.EmeraldBullMuted
import com.example.ui.theme.IceCyan
import com.example.ui.theme.IceCyanMuted
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.TickerNumberStyle
import java.util.Locale

@Composable
fun LivePulseDot(
    isOffline: Boolean,
    isRefreshing: Boolean,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "pulse")
    val alpha by transition.animateFloat(
        initialValue = if (isOffline) 0.85f else 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isRefreshing) 450 else 1200),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_alpha",
    )
    val dotColor = when {
        isOffline -> AmberAlert
        isRefreshing -> IceCyan
        else -> EmeraldBull
    }
    Box(
        modifier = modifier
            .size(8.dp)
            .alpha(alpha)
            .clip(CircleShape)
            .background(dotColor)
    )
}

@Composable
fun RefreshStatusBar(
    refreshState: RefreshBannerState,
    autoRefreshSec: Long,
    onRefreshClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val statusText = when {
        refreshState.isRefreshing -> "Refreshing live feeds..."
        refreshState.isOffline -> "Offline · Showing cached data"
        refreshState.lastSyncedEpochMs > 0L -> "Live · ${LiveMarketDataSource.formatRelativeTime(refreshState.lastSyncedEpochMs)}"
        else -> "Connecting live feed..."
    }
    val subText = if (autoRefreshSec > 0L && !refreshState.isRefreshing) {
        "Next ${refreshState.secondsToNextRefresh}s"
    } else if (autoRefreshSec == 0L) {
        "Manual"
    } else null

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, if (refreshState.isOffline) AmberAlert.copy(alpha = 0.4f) else ObsidianBorder),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                if (refreshState.isOffline) {
                    Icon(
                        imageVector = Icons.Rounded.CloudOff,
                        contentDescription = "Offline mode",
                        tint = AmberAlert,
                        modifier = Modifier.size(16.dp),
                    )
                } else {
                    LivePulseDot(isOffline = false, isRefreshing = refreshState.isRefreshing)
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (refreshState.isOffline) AmberAlert else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (subText != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ObsidianSurfaceElevated,
                    ) {
                        Text(
                            text = subText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
                IconButton(
                    onClick = onRefreshClick,
                    enabled = !refreshState.isRefreshing,
                    modifier = Modifier.testTag("refresh_now_button"),
                ) {
                    if (refreshState.isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = EmeraldBull,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh news and quotes now",
                            tint = EmeraldBull,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MiniSparkline(
    csvPoints: String,
    isPositive: Boolean,
    modifier: Modifier = Modifier,
) {
    val points = csvPoints.split(",").mapNotNull { it.trim().toDoubleOrNull() }
    val strokeColor = if (isPositive) EmeraldBull else CrimsonBear
    Canvas(modifier = modifier) {
        if (points.size < 2) {
            drawLine(
                color = strokeColor.copy(alpha = 0.6f),
                start = Offset(0f, size.height / 2f),
                end = Offset(size.width, size.height / 2f),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
            return@Canvas
        }
        val minVal = points.minOrNull() ?: 0.0
        val maxVal = points.maxOrNull() ?: 1.0
        val span = (maxVal - minVal).takeIf { it > 0.00001 } ?: 1.0
        val padY = size.height * 0.12f
        val drawH = (size.height - padY * 2f).coerceAtLeast(1f)
        val stepX = size.width / (points.size - 1).coerceAtLeast(1)

        val linePath = Path()
        val fillPath = Path()
        points.forEachIndexed { idx, value ->
            val x = idx * stepX
            val normalized = ((value - minVal) / span).toFloat()
            val y = size.height - padY - (normalized * drawH)
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(size.width, size.height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(strokeColor.copy(alpha = 0.28f), Color.Transparent),
            ),
        )
        drawPath(
            path = linePath,
            color = strokeColor,
            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
fun MarketTickerStrip(
    indices: List<CachedQuoteEntity>,
    usdInrRate: Double = 84.50,
    onTickerClick: (CachedQuoteEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (indices.isEmpty()) {
        LazyRow(
            modifier = modifier,
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(listOf("NIFTY 50", "SENSEX", "BANK NIFTY", "USD/INR")) { label ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianSurface,
                    border = BorderStroke(1.dp, ObsidianBorder),
                    modifier = Modifier.width(136.dp).height(82.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Loading...", style = TickerNumberStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        return
    }

    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(indices, key = { it.symbol }) { quote ->
            val positive = quote.changePercent >= 0.0
            val deltaColor = if (positive) EmeraldBull else CrimsonBear
            val deltaBg = if (positive) EmeraldBullMuted else CrimsonBearMuted
            val isPointsIndex = quote.symbol.startsWith("^")
            val formattedPrice = if (quote.symbol == "USDINR=X") {
                "₹${String.format(Locale.forLanguageTag("en-IN"), "%.2f", quote.price)}"
            } else {
                formatPrice(
                    price = quote.price,
                    currency = quote.currency,
                    usdInrRate = usdInrRate,
                    isIndexPoints = isPointsIndex,
                )
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianBorder),
                modifier = Modifier
                    .width(152.dp)
                    .clickable { onTickerClick(quote) }
                    .testTag("index_card_${quote.symbol}"),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = quote.displayName,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                        Icon(
                            imageVector = if (positive) Icons.Rounded.TrendingUp else Icons.Rounded.TrendingDown,
                            contentDescription = null,
                            tint = deltaColor,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = formattedPrice,
                                style = TickerNumberStyle.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = deltaBg,
                            ) {
                                Text(
                                    text = formatPercent(quote.changePercent),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = deltaColor,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                )
                            }
                        }
                        MiniSparkline(
                            csvPoints = quote.sparklineCsv,
                            isPositive = positive,
                            modifier = Modifier.width(46.dp).height(26.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NewsArticleCard(
    article: CachedArticleEntity,
    isSaved: Boolean,
    compactMode: Boolean,
    onOpenArticle: () -> Unit,
    onToggleSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val category = NewsCategory.fromRaw(article.category)
    val catColor = when (category) {
        NewsCategory.MARKETS -> EmeraldBull
        NewsCategory.STOCKS -> IceCyan
        NewsCategory.GLOBAL -> Color(0xFFA78BFA)
        NewsCategory.TECH -> Color(0xFF38BDF8)
        NewsCategory.MACRO -> AmberAlert
    }
    val sentimentColor = when (article.sentiment) {
        "BULL" -> EmeraldBull
        "BEAR" -> CrimsonBear
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onOpenArticle() }
            .testTag("article_card_${article.articleKey.take(18)}"),
        shape = RoundedCornerShape(16.dp),
        color = ObsidianSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (article.isBreaking) EmeraldBull.copy(alpha = 0.35f) else ObsidianBorder,
        ),
    ) {
        Column(
            modifier = Modifier.padding(
                start = 14.dp,
                end = 4.dp,
                top = if (compactMode) 10.dp else 13.dp,
                bottom = if (compactMode) 10.dp else 13.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(if (compactMode) 5.dp else 8.dp),
        ) {
            // Top meta row + Bookmark target
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    if (article.isBreaking) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = CrimsonBearMuted,
                        ) {
                            Text(
                                text = "LIVE",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = CrimsonBear,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = catColor.copy(alpha = 0.14f),
                    ) {
                        Text(
                            text = category.displayName.uppercase(Locale.US),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = catColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    if (article.relatedTicker.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = sentimentColor.copy(alpha = 0.14f),
                        ) {
                            Text(
                                text = "$${article.relatedTicker}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = sentimentColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onToggleSave,
                    modifier = Modifier.testTag("save_article_btn"),
                ) {
                    Icon(
                        imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = if (isSaved) "Remove saved article" else "Save for offline reading",
                        tint = if (isSaved) EmeraldBull else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            // Headline
            Text(
                text = article.title,
                style = if (compactMode) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = if (compactMode) 2 else 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 10.dp),
            )

            // Scannable summary (hidden in ultra-compact mode)
            if (!compactMode) {
                Text(
                    text = article.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 10.dp),
                )
            }

            // Footer: Source & timestamp
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${article.source} · ${LiveMarketDataSource.formatRelativeTime(article.publishedEpochMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isSaved) {
                    Text(
                        text = "OFFLINE READY",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = EmeraldBull,
                    )
                }
            }
        }
    }
}

@Composable
fun VideoBriefCard(
    video: VideoBriefItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fallbackRes = when (video.fallbackArtKey) {
        "brief2" -> R.drawable.img_video_brief_2
        "global" -> R.drawable.img_global_brief
        "markets" -> R.drawable.img_hero_markets
        else -> R.drawable.img_video_brief_1
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("video_card_${video.id.take(16)}"),
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, ObsidianBorder),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)),
            ) {
                if (video.thumbnailUrl.isNotBlank()) {
                    AsyncImage(
                        model = video.thumbnailUrl,
                        contentDescription = video.title,
                        contentScale = ContentScale.Crop,
                        placeholder = painterResource(fallbackRes),
                        error = painterResource(fallbackRes),
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Image(
                        painter = painterResource(fallbackRes),
                        contentDescription = video.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))
                            )
                        )
                )
                // Center play button
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .align(Alignment.Center)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.62f))
                        .padding(start = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Play video briefing",
                        tint = EmeraldBull,
                        modifier = Modifier.size(30.dp),
                    )
                }
                // Channel badge
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                ) {
                    Text(
                        text = video.channel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = EmeraldBull,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp),
                ) {
                    Text(
                        text = video.durationLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${video.category} · ${video.publishedLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArticleReaderSheet(
    article: CachedArticleEntity,
    isSaved: Boolean,
    onDismiss: () -> Unit,
    onToggleSave: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(shape = RoundedCornerShape(6.dp), color = IceCyanMuted) {
                    Text(
                        text = NewsCategory.fromRaw(article.category).displayName.uppercase(Locale.US),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = IceCyan,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                if (article.relatedTicker.isNotBlank()) {
                    Surface(shape = RoundedCornerShape(6.dp), color = EmeraldBullMuted) {
                        Text(
                            text = "$${article.relatedTicker}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = EmeraldBull,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "CACHED OFFLINE",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldBull,
                )
            }

            Text(
                text = article.title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Text(
                text = "${article.source} · ${LiveMarketDataSource.formatRelativeTime(article.publishedEpochMs)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            HorizontalDivider(color = ObsidianBorder)

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianSurfaceElevated,
                border = BorderStroke(1.dp, ObsidianBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "QUICK TAKEAWAY",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = EmeraldBull,
                    )
                    Text(
                        text = article.summary,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onToggleSave,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (isSaved) EmeraldBull else ObsidianBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("reader_save_button"),
                ) {
                    Icon(
                        imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = null,
                        tint = if (isSaved) EmeraldBull else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isSaved) "Saved" else "Save Offline",
                        color = if (isSaved) EmeraldBull else MaterialTheme.colorScheme.onSurface,
                    )
                }
                OutlinedButton(
                    onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "${article.title} — ${article.source}\n${article.articleUrl}",
                            )
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share headline"))
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ObsidianBorder),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("reader_share_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Share headline",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            if (article.articleUrl.isNotBlank()) {
                Button(
                    onClick = {
                        try {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(article.articleUrl))
                            context.startActivity(intent)
                        } catch (_: Exception) {
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldBull,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("reader_open_source_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Read Full Report at Source")
                }
            }
        }
    }
}

fun formatPrice(
    price: Double,
    currency: String = "INR",
    usdInrRate: Double = 84.50,
    isIndexPoints: Boolean = false,
): String {
    val inIndiaLocale = Locale.forLanguageTag("en-IN")
    if (isIndexPoints) {
        return String.format(inIndiaLocale, "%,.2f", price)
    }
    val convertedInr = when (currency.uppercase(Locale.US)) {
        "USD" -> price * usdInrRate
        "EUR" -> price * usdInrRate * 1.08
        "GBP" -> price * usdInrRate * 1.27
        else -> price
    }
    return when {
        convertedInr >= 100000.0 -> "₹${String.format(inIndiaLocale, "%,.0f", convertedInr)}"
        convertedInr >= 100.0 -> "₹${String.format(inIndiaLocale, "%,.2f", convertedInr)}"
        convertedInr >= 1.0 -> "₹${String.format(inIndiaLocale, "%.2f", convertedInr)}"
        else -> "₹${String.format(inIndiaLocale, "%.4f", convertedInr)}"
    }
}

fun formatDisplaySymbol(rawSymbol: String): String =
    rawSymbol.removeSuffix(".NS").removeSuffix(".BO")

fun formatPercent(pct: Double): String {
    val sign = if (pct >= 0.0) "+" else ""
    return "$sign${String.format(Locale.US, "%.2f", pct)}%"
}
