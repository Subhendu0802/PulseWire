package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CandlestickChart
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.rounded.CandlestickChart
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.PulseWireRepository
import com.example.data.local.CachedArticleEntity
import com.example.data.local.PulseWireDatabase
import com.example.data.remote.LiveMarketDataSource
import com.example.ui.auth.signOutUser
import com.example.ui.components.ArticleReaderSheet
import com.example.ui.components.LivePulseDot
import com.example.ui.components.PulseWireBannerAd
import com.example.ui.screens.AlertsSettingsScreen
import com.example.ui.screens.BriefsLibraryScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GlobalNewsScreen
import com.example.ui.screens.WatchlistScreen
import com.example.ui.state.PulseWireViewModel
import com.example.ui.state.UiState
import com.example.ui.theme.EmeraldBull
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private data class NavDestination(
    val index: Int,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val PulseWireDestinations = listOf(
    NavDestination(0, "Pulse", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard, "nav_pulse"),
    NavDestination(1, "Global", Icons.Rounded.Public, Icons.Outlined.Public, "nav_global"),
    NavDestination(2, "Watch", Icons.Rounded.CandlestickChart, Icons.Outlined.CandlestickChart, "nav_watch"),
    NavDestination(3, "Briefs", Icons.Rounded.PlayCircle, Icons.Outlined.PlayCircle, "nav_briefs"),
    NavDestination(4, "Alerts", Icons.Rounded.Notifications, Icons.Outlined.Notifications, "nav_alerts"),
)

@Composable
fun PulseWireApp(
    currentUserId: String,
    userEmail: String,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val scope = rememberCoroutineScope()

    val viewModel: PulseWireViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                PulseWireViewModel(
                    repository = PulseWireRepository(db),
                    database = PulseWireDatabase.getInstance(app),
                    liveSource = LiveMarketDataSource(),
                    appContext = app.applicationContext,
                    currentUserId = currentUserId,
                )
            }
        },
    )

    val watchlistState by viewModel.watchlistState.collectAsStateWithLifecycle()
    val alertsState by viewModel.alertsState.collectAsStateWithLifecycle()
    val savedArticlesState by viewModel.savedArticlesState.collectAsStateWithLifecycle()
    val preferences by viewModel.preferencesState.collectAsStateWithLifecycle()
    val articles by viewModel.articles.collectAsStateWithLifecycle()
    val cachedArticleCount by viewModel.cachedArticleCount.collectAsStateWithLifecycle()
    val quotes by viewModel.quotes.collectAsStateWithLifecycle()
    val indices by viewModel.marketIndices.collectAsStateWithLifecycle()
    val usdInrRate by viewModel.usdInrRate.collectAsStateWithLifecycle()
    val savedKeys by viewModel.savedKeys.collectAsStateWithLifecycle()
    val refreshState by viewModel.refreshState.collectAsStateWithLifecycle()
    val videoBriefs by viewModel.videoBriefs.collectAsStateWithLifecycle()
    val isVideoLoading by viewModel.isVideoLoading.collectAsStateWithLifecycle()

    val isPro = preferences.planTier == "PRO"
    val showAds = !isPro
    val watchlistItems = (watchlistState as? UiState.Success)?.data ?: emptyList()
    val activeAlertsCount = (alertsState as? UiState.Success)?.data?.count { it.enabled } ?: 0
    val triggeredAlertsCount = (alertsState as? UiState.Success)?.data?.count { it.triggered } ?: 0

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { PulseWireDestinations.size })
    val snackbarHostState = remember { SnackbarHostState() }
    var readerArticle by remember { mutableStateOf<CachedArticleEntity?>(null) }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    BackHandler(enabled = pagerState.currentPage != 0) {
        scope.launch { pagerState.animateScrollToPage(0) }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        val useRail = maxWidth >= 720.dp

        Scaffold(
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                Surface(
                    color = ObsidianBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars),
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(ObsidianSurface)
                                        .border(1.dp, ObsidianBorder, RoundedCornerShape(9.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_pulsewire_mark),
                                        contentDescription = "PulseWire",
                                        modifier = Modifier.size(26.dp).clip(RoundedCornerShape(6.dp)),
                                    )
                                }
                                Column {
                                    Text(
                                        text = "PulseWire",
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onBackground,
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        LivePulseDot(
                                            isOffline = refreshState.isOffline,
                                            isRefreshing = refreshState.isRefreshing,
                                        )
                                        Text(
                                            text = if (refreshState.isOffline) "OFFLINE CACHE" else "LIVE · ${PulseWireDestinations[pagerState.currentPage].label.uppercase()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (refreshState.isOffline) {
                                                MaterialTheme.colorScheme.tertiary
                                            } else {
                                                EmeraldBull
                                            },
                                        )
                                    }
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (isPro) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = EmeraldBull.copy(alpha = 0.18f),
                                    ) {
                                        Text(
                                            text = "PRO",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = EmeraldBull,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { viewModel.refreshAll(userInitiated = true) },
                                    enabled = !refreshState.isRefreshing,
                                    modifier = Modifier.testTag("topbar_refresh_button"),
                                ) {
                                    if (refreshState.isRefreshing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp,
                                            color = EmeraldBull,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = "Refresh all feeds",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = ObsidianBorder.copy(alpha = 0.7f))
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (showAds) {
                            PulseWireBannerAd(
                                isOffline = refreshState.isOffline,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        NavigationBar(
                        containerColor = ObsidianSurface,
                        tonalElevation = 0.dp,
                        windowInsets = WindowInsets.navigationBars,
                    ) {
                        PulseWireDestinations.forEach { dest ->
                            val selected = pagerState.currentPage == dest.index
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    scope.launch { pagerState.animateScrollToPage(dest.index) }
                                },
                                icon = {
                                    if (dest.index == 4 && triggeredAlertsCount > 0) {
                                        BadgedBox(badge = { Badge { Text("$triggeredAlertsCount") } }) {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.label,
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label,
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = dest.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        ),
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = EmeraldBull,
                                    selectedTextColor = EmeraldBull,
                                    indicatorColor = EmeraldBull.copy(alpha = 0.16f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = ObsidianSurface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars),
                    ) {
                        Spacer(modifier = Modifier.weight(0.2f))
                        PulseWireDestinations.forEach { dest ->
                            val selected = pagerState.currentPage == dest.index
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    scope.launch { pagerState.animateScrollToPage(dest.index) }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label,
                                    )
                                },
                                label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = EmeraldBull,
                                    selectedTextColor = EmeraldBull,
                                    indicatorColor = EmeraldBull.copy(alpha = 0.16f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag("rail_${dest.testTag}"),
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                    VerticalDivider(color = ObsidianBorder)
                }

                // Smooth horizontal drag/swipe pager across all 5 PulseWire pages
                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 2,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("main_horizontal_pager"),
                ) { page ->
                    when (page) {
                        0 -> DashboardScreen(
                            indices = indices,
                            watchlist = watchlistItems,
                            quotes = quotes,
                            articles = articles,
                            savedKeys = savedKeys,
                            activeAlertsCount = activeAlertsCount,
                            usdInrRate = usdInrRate,
                            showAds = showAds,
                            refreshState = refreshState,
                            autoRefreshSec = preferences.refreshIntervalSec,
                            compactMode = preferences.compactMode,
                            onRefresh = { viewModel.refreshAll(userInitiated = true) },
                            onOpenArticle = { readerArticle = it },
                            onToggleSave = { viewModel.toggleSaveArticle(it) },
                            onNavigateToPage = { target ->
                                scope.launch { pagerState.animateScrollToPage(target) }
                            },
                        )

                        1 -> GlobalNewsScreen(
                            articles = articles,
                            savedKeys = savedKeys,
                            showAds = showAds,
                            refreshState = refreshState,
                            autoRefreshSec = preferences.refreshIntervalSec,
                            compactMode = preferences.compactMode,
                            onRefresh = { viewModel.refreshAll(userInitiated = true) },
                            onOpenArticle = { readerArticle = it },
                            onToggleSave = { viewModel.toggleSaveArticle(it) },
                        )

                        2 -> WatchlistScreen(
                            watchlistState = watchlistState,
                            quotes = quotes,
                            usdInrRate = usdInrRate,
                            isRefreshing = refreshState.isRefreshing,
                            onRefresh = { viewModel.refreshAll(userInitiated = true) },
                            onAddOrUpdate = { sym, name, sector, target, notes, isUpdate ->
                                viewModel.addOrUpdateWatchlist(sym, name, sector, target, notes, isUpdate)
                            },
                            onDelete = { viewModel.deleteWatchlistItem(it) },
                        )

                        3 -> BriefsLibraryScreen(
                            videos = videoBriefs,
                            isVideoLoading = isVideoLoading,
                            savedState = savedArticlesState,
                            isRefreshing = refreshState.isRefreshing,
                            onRefresh = { viewModel.refreshAll(userInitiated = true) },
                            onOpenSavedArticle = { readerArticle = it },
                            onRemoveSaved = { viewModel.removeSavedArticle(it) },
                        )

                        4 -> AlertsSettingsScreen(
                            userEmail = userEmail,
                            alertsState = alertsState,
                            preferences = preferences,
                            cachedArticleCount = cachedArticleCount,
                            onCreateAlert = { type, target, threshold, label ->
                                viewModel.createAlert(type, target, threshold, label)
                            },
                            onToggleAlert = { alert, enabled -> viewModel.toggleAlert(alert, enabled) },
                            onResetAlert = { alert -> viewModel.resetAlertTrigger(alert) },
                            onDeleteAlert = { alert -> viewModel.deleteAlert(alert) },
                            onSendTestNotification = { viewModel.sendTestNotification() },
                            onUpdatePreferences = { interval, push, compact, breakingOnly ->
                                viewModel.updatePreferences(interval, push, compact, breakingOnly)
                            },
                            onSubscriptionSuccess = { billingCode, paymentId ->
                                viewModel.activateProSubscription(billingCode, paymentId)
                            },
                            onShowMessage = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                            onClearCache = { viewModel.clearOfflineCache() },
                            onSignOut = {
                                signOutUser(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onSignOutComplete = onSignedOut,
                                )
                            },
                        )
                    }
                }
            }
        }
    }

    readerArticle?.let { art ->
        ArticleReaderSheet(
            article = art,
            isSaved = art.articleKey in savedKeys,
            onDismiss = { readerArticle = null },
            onToggleSave = { viewModel.toggleSaveArticle(art) },
        )
    }
}
