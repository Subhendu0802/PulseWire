package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.WatchlistItem
import com.example.data.local.CachedQuoteEntity
import com.example.ui.components.MiniSparkline
import com.example.ui.components.formatDisplaySymbol
import com.example.ui.components.formatPercent
import com.example.ui.components.formatPrice
import com.example.ui.state.PopularTickers
import com.example.ui.state.UiState
import com.example.ui.theme.CrimsonBear
import com.example.ui.theme.CrimsonBearMuted
import com.example.ui.theme.EmeraldBull
import com.example.ui.theme.EmeraldBullMuted
import com.example.ui.theme.IceCyan
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.TickerNumberStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WatchlistScreen(
    watchlistState: UiState<List<WatchlistItem>>,
    quotes: Map<String, CachedQuoteEntity>,
    usdInrRate: Double,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onAddOrUpdate: (symbol: String, name: String, sector: String, targetPrice: String, notes: String, isUpdate: Boolean) -> Unit,
    onDelete: (WatchlistItem) -> Unit,
) {
    var showDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<WatchlistItem?>(null) }

    val existingSymbols = (watchlistState as? UiState.Success)?.data?.map { it.symbol.uppercase(Locale.US) }?.toSet() ?: emptySet()

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header row + Add Ticker CTA
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Watchlist",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Real-time quotes · Cloud-synced across devices",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(
                        onClick = {
                            editingItem = null
                            showDialog = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldBull,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("add_ticker_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add")
                    }
                }
            }

            // Quick-add popular stocks strip
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "QUICK ADD POPULAR TICKERS",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(PopularTickers.filter { it.symbol !in existingSymbols }, key = { it.symbol }) { sug ->
                            SuggestionChip(
                                onClick = {
                                    onAddOrUpdate(sug.symbol, sug.name, sug.sector, "", "", false)
                                },
                                label = {
                                    Text(
                                        text = "+ ${formatDisplaySymbol(sug.symbol)}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    )
                                },
                                colors = SuggestionChipDefaults.suggestionChipColors(
                                    containerColor = ObsidianSurfaceElevated,
                                    labelColor = IceCyan,
                                ),
                                border = BorderStroke(1.dp, ObsidianBorder),
                                modifier = Modifier.testTag("quick_add_${sug.symbol}"),
                            )
                        }
                    }
                }
            }

            when (watchlistState) {
                is UiState.Loading -> {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(color = EmeraldBull)
                            Text("Syncing watchlist...", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = CrimsonBearMuted,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                        ) {
                            Text(
                                text = watchlistState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CrimsonBear,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    val items = watchlistState.data
                    if (items.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = ObsidianSurface,
                                border = BorderStroke(1.dp, ObsidianBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                            ) {
                                Column(
                                    modifier = Modifier.padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ShowChart,
                                        contentDescription = null,
                                        tint = EmeraldBull,
                                        modifier = Modifier.size(40.dp),
                                    )
                                    Text(
                                        text = "Track your favorite stocks",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Tap any quick-add ticker above or press Add to track real-time prices, intraday sparklines, and target levels.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    } else {
                        items(items, key = { it.id.ifBlank { it.symbol } }) { item ->
                            val quote = quotes[item.symbol.uppercase(Locale.US)]
                            WatchlistStockCard(
                                item = item,
                                quote = quote,
                                usdInrRate = usdInrRate,
                                onEdit = {
                                    editingItem = item
                                    showDialog = true
                                },
                                onDelete = { onDelete(item) },
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        WatchlistEditDialog(
            existing = editingItem,
            onDismiss = { showDialog = false },
            onSave = { symbol, name, sector, target, notes ->
                onAddOrUpdate(symbol, name, sector, target, notes, editingItem != null)
                showDialog = false
            },
        )
    }
}

@Composable
private fun WatchlistStockCard(
    item: WatchlistItem,
    quote: CachedQuoteEntity?,
    usdInrRate: Double,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val positive = (quote?.changePercent ?: 0.0) >= 0.0
    val deltaColor = if (positive) EmeraldBull else CrimsonBear
    val deltaBg = if (positive) EmeraldBullMuted else CrimsonBearMuted
    val priceInInr = quote?.let {
        if (it.currency.equals("USD", ignoreCase = true)) it.price * usdInrRate else it.price
    }
    val targetMet = item.targetPrice != null && priceInInr != null && priceInInr >= item.targetPrice

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onEdit() }
            .testTag("watchlist_card_${item.symbol}"),
        shape = RoundedCornerShape(16.dp),
        color = ObsidianSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (targetMet) EmeraldBull.copy(alpha = 0.6f) else ObsidianBorder,
        ),
    ) {
        Column(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = formatDisplaySymbol(item.symbol),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = ObsidianSurfaceElevated,
                        ) {
                            Text(
                                text = item.sector,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Text(
                        text = quote?.displayName ?: item.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Intraday sparkline
                if (quote != null) {
                    MiniSparkline(
                        csvPoints = quote.sparklineCsv,
                        isPositive = positive,
                        modifier = Modifier
                            .padding(horizontal = 8.dp)
                            .width(64.dp)
                            .height(34.dp),
                    )
                }

                // Price + % change
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.padding(end = 8.dp),
                ) {
                    Text(
                        text = quote?.let { formatPrice(it.price, it.currency, usdInrRate) } ?: "—",
                        style = TickerNumberStyle.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (quote != null) {
                        Surface(shape = RoundedCornerShape(6.dp), color = deltaBg) {
                            Text(
                                text = formatPercent(quote.changePercent),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = deltaColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    } else {
                        Text(
                            text = "Pull to sync",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Bottom row: Target / Notes / Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (item.targetPrice != null) {
                        Text(
                            text = if (targetMet) {
                                "TARGET HIT · ${formatPrice(item.targetPrice, "INR")}"
                            } else {
                                "Target: ${formatPrice(item.targetPrice, "INR")}"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (targetMet) EmeraldBull else IceCyan,
                        )
                    }
                    if (item.notes.isNotBlank()) {
                        Text(
                            text = item.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("edit_ticker_${item.symbol}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit ${item.symbol}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_ticker_${item.symbol}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove ${item.symbol}",
                            tint = CrimsonBear.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WatchlistEditDialog(
    existing: WatchlistItem?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String) -> Unit,
) {
    var symbol by remember { mutableStateOf(existing?.symbol ?: "") }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var sector by remember { mutableStateOf(existing?.sector ?: "Equities") }
    var targetPrice by remember { mutableStateOf(existing?.targetPrice?.toString() ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        title = {
            Text(
                text = if (existing == null) "Add Stock to Watchlist" else "Edit ${existing.symbol}",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = symbol,
                    onValueChange = { symbol = it.uppercase(Locale.US).take(16) },
                    label = { Text("Ticker (e.g. RELIANCE.NS, TCS.NS, NVDA)") },
                    singleLine = true,
                    enabled = existing == null,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier.fillMaxWidth().testTag("watchlist_symbol_input"),
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    label = { Text("Company / Asset Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = sector,
                    onValueChange = { sector = it.take(40) },
                    label = { Text("Sector") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = targetPrice,
                    onValueChange = { targetPrice = it },
                    label = { Text("Target Price in ₹ INR (Optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("watchlist_target_input"),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(240) },
                    label = { Text("Investment Note (Optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            FilledTonalButton(
                onClick = { onSave(symbol, name, sector, targetPrice, notes) },
                enabled = symbol.isNotBlank(),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = EmeraldBull,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier.testTag("watchlist_save_button"),
            ) {
                Text(if (existing == null) "Add Ticker" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
