package com.example.ui.state

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AlertType
import com.example.data.CustomAlert
import com.example.data.PulseWireRepository
import com.example.data.SavedArticle
import com.example.data.UserPreferences
import com.example.data.WatchlistItem
import com.example.data.local.CachedArticleEntity
import com.example.data.local.CachedQuoteEntity
import com.example.data.local.PulseWireDatabase
import com.example.data.remote.LiveMarketDataSource
import com.example.data.remote.VideoBriefItem
import com.example.notifications.NotificationHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class RefreshBannerState(
    val isRefreshing: Boolean = false,
    val isOffline: Boolean = false,
    val lastSyncedEpochMs: Long = 0L,
    val secondsToNextRefresh: Int = 30,
    val statusMessage: String? = null,
)

data class TickerSuggestion(
    val symbol: String,
    val name: String,
    val sector: String,
)

val PopularTickers = listOf(
    TickerSuggestion("RELIANCE.NS", "Reliance Industries", "Energy & Telecom"),
    TickerSuggestion("TCS.NS", "Tata Consultancy", "IT Services"),
    TickerSuggestion("HDFCBANK.NS", "HDFC Bank Ltd.", "Banking"),
    TickerSuggestion("INFY.NS", "Infosys Ltd.", "IT Services"),
    TickerSuggestion("ICICIBANK.NS", "ICICI Bank Ltd.", "Banking"),
    TickerSuggestion("TATAMOTORS.NS", "Tata Motors Ltd.", "Automobiles"),
    TickerSuggestion("ITC.NS", "ITC Ltd.", "FMCG"),
    TickerSuggestion("BHARTIARTL.NS", "Bharti Airtel", "Telecom"),
    TickerSuggestion("SBIN.NS", "State Bank of India", "PSU Banking"),
    TickerSuggestion("NVDA", "NVIDIA Corp.", "Semiconductors"),
    TickerSuggestion("AAPL", "Apple Inc.", "Consumer Tech"),
    TickerSuggestion("BTC-USD", "Bitcoin", "Digital Assets"),
)

class PulseWireViewModel(
    private val repository: PulseWireRepository,
    private val database: PulseWireDatabase,
    private val liveSource: LiveMarketDataSource,
    private val appContext: Context,
    private val currentUserId: String,
) : ViewModel() {

    private val _refreshState = MutableStateFlow(RefreshBannerState())
    val refreshState: StateFlow<RefreshBannerState> = _refreshState.asStateFlow()

    private val _videoBriefs = MutableStateFlow<List<VideoBriefItem>>(emptyList())
    val videoBriefs: StateFlow<List<VideoBriefItem>> = _videoBriefs.asStateFlow()

    private val _isVideoLoading = MutableStateFlow(false)
    val isVideoLoading: StateFlow<Boolean> = _isVideoLoading.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    // Track already-notified alert headlines in memory to prevent spam during rapid refreshes
    private val notifiedNewsKeys = mutableSetOf<String>()
    private var autoRefreshJob: Job? = null
    private var activeWatchSymbols: List<String> = emptyList()
    private var activeAlertsSnapshot: List<CustomAlert> = emptyList()
    private var activePrefsSnapshot: UserPreferences = UserPreferences(userId = currentUserId)

    // --- Firestore Real-Time Streams with Two-Tier CancellationException Unwrapping ---

    val watchlistState: StateFlow<UiState<List<WatchlistItem>>> = repository.observeWatchlist(currentUserId)
        .map<List<WatchlistItem>, UiState<List<WatchlistItem>>> { items ->
            activeWatchSymbols = items.map { it.symbol }
            UiState.Success(items)
        }
        .catch { error -> emit(unwrapFirestoreError("watchlist", error)) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading,
        )

    val alertsState: StateFlow<UiState<List<CustomAlert>>> = repository.observeAlerts(currentUserId)
        .map<List<CustomAlert>, UiState<List<CustomAlert>>> { items ->
            activeAlertsSnapshot = items
            UiState.Success(items)
        }
        .catch { error -> emit(unwrapFirestoreError("alerts", error)) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading,
        )

    val savedArticlesState: StateFlow<UiState<List<SavedArticle>>> = repository.observeSavedArticles(currentUserId)
        .map<List<SavedArticle>, UiState<List<SavedArticle>>> { UiState.Success(it) }
        .catch { error -> emit(unwrapFirestoreError("saved_articles", error)) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading,
        )

    val preferencesState: StateFlow<UserPreferences> = repository.observePreferences(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Preferences stream fallback", error)
            emit(UserPreferences(userId = currentUserId))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UserPreferences(userId = currentUserId),
        )

    // --- Local Room Offline Cache Streams ---

    val articles: StateFlow<List<CachedArticleEntity>> = database.articleDao().observeArticles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val cachedArticleCount: StateFlow<Int> = database.articleDao().observeCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    val quotes: StateFlow<Map<String, CachedQuoteEntity>> = database.quoteDao().observeQuotes()
        .map { list -> list.associateBy { it.symbol.uppercase(Locale.US) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyMap())

    val marketIndices: StateFlow<List<CachedQuoteEntity>> = quotes
        .map { map ->
            liveSource.coreIndices.mapNotNull { spec ->
                map[spec.symbol.uppercase(Locale.US)]
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val usdInrRate: StateFlow<Double> = quotes
        .map { map ->
            map["USDINR=X"]?.price?.takeIf { it > 10.0 } ?: 84.50
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 84.50)

    val savedKeys: StateFlow<Set<String>> = savedArticlesState
        .map { state ->
            if (state is UiState.Success) state.data.map { it.articleKey }.toSet() else emptySet()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    init {
        NotificationHelper.ensureChannels(appContext)
        // Observe preferences to drive dynamic auto-refresh loop
        viewModelScope.launch {
            preferencesState
                .map { it }
                .distinctUntilChanged()
                .collect { prefs ->
                    val intervalChanged = activePrefsSnapshot.refreshIntervalSec != prefs.refreshIntervalSec
                    activePrefsSnapshot = prefs
                    if (intervalChanged || autoRefreshJob == null) {
                        restartAutoRefreshLoop(prefs.refreshIntervalSec)
                    }
                }
        }

        // Refresh quotes whenever watchlist symbol set changes
        viewModelScope.launch {
            combine(watchlistState, quotes) { wl, _ ->
                if (wl is UiState.Success) wl.data.map { it.symbol } else emptyList()
            }
                .distinctUntilChanged()
                .collect { symbols ->
                    if (symbols.isNotEmpty()) {
                        refreshQuotesOnly(symbols)
                    }
                }
        }

        // Kick off initial parallel live refresh on launch
        refreshAll(userInitiated = false)
    }

    private fun unwrapFirestoreError(streamName: String, error: Throwable): UiState.Error {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing $streamName", rootError)
        return UiState.Error(rootError.message ?: "Unable to sync $streamName.")
    }

    private fun restartAutoRefreshLoop(intervalSec: Long) {
        autoRefreshJob?.cancel()
        if (intervalSec <= 0L) {
            _refreshState.value = _refreshState.value.copy(secondsToNextRefresh = 0)
            return
        }
        val safeSec = intervalSec.toInt().coerceIn(15, 300)
        autoRefreshJob = viewModelScope.launch {
            var remaining = safeSec
            while (isActive) {
                _refreshState.value = _refreshState.value.copy(secondsToNextRefresh = remaining)
                delay(1000L)
                remaining -= 1
                if (remaining <= 0) {
                    refreshAll(userInitiated = false)
                    remaining = safeSec
                }
            }
        }
    }

    fun refreshAll(userInitiated: Boolean) {
        if (_refreshState.value.isRefreshing) return
        viewModelScope.launch {
            _refreshState.value = _refreshState.value.copy(isRefreshing = true, statusMessage = null)
            _isVideoLoading.value = _videoBriefs.value.isEmpty()

            val newsResult = liveSource.fetchLiveNews()
            val indexSymbols = liveSource.coreIndices.map { it.symbol }
            val allSymbols = (indexSymbols + activeWatchSymbols).distinct()
            val quotesResult = liveSource.fetchQuotes(allSymbols)
            val videosResult = liveSource.fetchVideoBriefs()

            var anySuccess = false

            newsResult.onSuccess { fetchedArticles ->
                anySuccess = true
                database.articleDao().upsertArticles(fetchedArticles)
                evaluateKeywordAlerts(fetchedArticles)
            }

            quotesResult.onSuccess { fetchedQuotes ->
                anySuccess = true
                database.quoteDao().upsertQuotes(fetchedQuotes)
                evaluatePriceAlerts(fetchedQuotes)
            }

            videosResult.onSuccess { fetchedVideos ->
                anySuccess = true
                _videoBriefs.value = fetchedVideos
            }

            _isVideoLoading.value = false
            val interval = activePrefsSnapshot.refreshIntervalSec.toInt().coerceAtLeast(0)

            if (anySuccess) {
                _refreshState.value = _refreshState.value.copy(
                    isRefreshing = false,
                    isOffline = false,
                    lastSyncedEpochMs = System.currentTimeMillis(),
                    secondsToNextRefresh = interval,
                    statusMessage = null,
                )
                if (userInitiated) {
                    _snackbarEvents.tryEmit("Feeds and live market quotes updated.")
                }
            } else {
                _refreshState.value = _refreshState.value.copy(
                    isRefreshing = false,
                    isOffline = true,
                    secondsToNextRefresh = interval,
                    statusMessage = "Offline — showing cached briefings",
                )
                if (userInitiated) {
                    _snackbarEvents.tryEmit("Offline mode: showing cached articles & last quotes.")
                }
            }
        }
    }

    private fun refreshQuotesOnly(symbols: List<String>) {
        viewModelScope.launch {
            val allSymbols = (liveSource.coreIndices.map { it.symbol } + symbols).distinct()
            liveSource.fetchQuotes(allSymbols).onSuccess { fetched ->
                database.quoteDao().upsertQuotes(fetched)
                evaluatePriceAlerts(fetched)
            }
        }
    }

    private fun evaluatePriceAlerts(quotesList: List<CachedQuoteEntity>) {
        if (!activePrefsSnapshot.pushNotificationsEnabled) return
        val quoteMap = quotesList.associateBy { it.symbol.uppercase(Locale.US) }
        activeAlertsSnapshot.filter { it.enabled && !it.triggered }.forEach { alert ->
            val type = AlertType.fromRaw(alert.alertType)
            if (type == AlertType.PRICE_ABOVE || type == AlertType.PRICE_BELOW) {
                val quote = quoteMap[alert.symbolOrKeyword.uppercase(Locale.US)] ?: return@forEach
                val hit = (type == AlertType.PRICE_ABOVE && quote.price >= alert.thresholdValue) ||
                    (type == AlertType.PRICE_BELOW && quote.price <= alert.thresholdValue)
                if (hit) {
                    val priceInInr = if (quote.currency.equals("USD", ignoreCase = true)) quote.price * usdInrRate.value else quote.price
                    val direction = if (type == AlertType.PRICE_ABOVE) "above" else "below"
                    NotificationHelper.sendAlertNotification(
                        context = appContext,
                        notificationId = alert.id.hashCode(),
                        title = "${quote.symbol.removeSuffix(".NS")} hit ₹${String.format(Locale("en", "IN"), "%,.2f", priceInInr)}",
                        body = "Triggered alert: ${quote.symbol.removeSuffix(".NS")} moved $direction ₹${String.format(Locale("en", "IN"), "%,.2f", alert.thresholdValue)}.",
                    )
                    if (alert.id.isNotBlank()) {
                        viewModelScope.launch {
                            repository.updateAlertState(alert.id, enabled = true, triggered = true)
                        }
                    }
                }
            }
        }
    }

    private fun evaluateKeywordAlerts(articlesList: List<CachedArticleEntity>) {
        if (!activePrefsSnapshot.pushNotificationsEnabled) return
        val breakingOnly = activePrefsSnapshot.breakingOnlyAlerts
        val keywordAlerts = activeAlertsSnapshot.filter {
            it.enabled && AlertType.fromRaw(it.alertType) == AlertType.NEWS_KEYWORD
        }
        keywordAlerts.forEach { alert ->
            val kw = alert.symbolOrKeyword.lowercase(Locale.US)
            val match = articlesList.firstOrNull { art ->
                (!breakingOnly || art.isBreaking) &&
                    art.title.lowercase(Locale.US).contains(kw) &&
                    !notifiedNewsKeys.contains("${alert.id}_${art.articleKey}")
            }
            if (match != null) {
                notifiedNewsKeys.add("${alert.id}_${match.articleKey}")
                NotificationHelper.sendAlertNotification(
                    context = appContext,
                    notificationId = ("${alert.id}_${match.articleKey}").hashCode(),
                    title = "Alert: \"${alert.symbolOrKeyword}\"",
                    body = "${match.source}: ${match.title}",
                )
            }
        }
    }

    // --- Watchlist Actions ---

    fun addOrUpdateWatchlist(
        symbol: String,
        name: String,
        sector: String,
        targetPriceText: String,
        notes: String,
        isUpdate: Boolean = false,
    ) {
        val cleanSym = symbol.trim().uppercase(Locale.US)
        if (cleanSym.isEmpty()) {
            _snackbarEvents.tryEmit("Please enter a ticker symbol (e.g. NVDA).")
            return
        }
        val target = targetPriceText.trim().toDoubleOrNull()
        viewModelScope.launch {
            val result = repository.upsertWatchlistItem(
                symbol = cleanSym,
                name = name.ifBlank { cleanSym },
                sector = sector.ifBlank { "Equities" },
                targetPrice = target,
                notes = notes,
                isUpdate = isUpdate,
            )
            result.onSuccess {
                _snackbarEvents.tryEmit(if (isUpdate) "Updated $cleanSym" else "Added $cleanSym to watchlist")
                // Immediately fetch live quote for the newly added symbol
                liveSource.fetchSingleQuote(cleanSym, name).onSuccess { quote ->
                    database.quoteDao().upsertQuotes(listOf(quote))
                }
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.message ?: "Failed to save $cleanSym")
            }
        }
    }

    fun deleteWatchlistItem(item: WatchlistItem) {
        val docId = item.id.ifBlank { item.symbol }
        viewModelScope.launch {
            repository.deleteWatchlistItem(docId)
                .onSuccess {
                    database.quoteDao().deleteCustomQuote(item.symbol)
                    _snackbarEvents.tryEmit("Removed ${item.symbol} from watchlist")
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.message ?: "Failed to remove ${item.symbol}")
                }
        }
    }

    // --- Alert Actions ---

    fun createAlert(
        type: AlertType,
        symbolOrKeyword: String,
        thresholdText: String,
        customLabel: String,
    ) {
        val cleanTarget = symbolOrKeyword.trim()
        if (cleanTarget.isEmpty()) {
            _snackbarEvents.tryEmit("Enter a stock ticker or news keyword.")
            return
        }
        val threshold = if (type == AlertType.NEWS_KEYWORD) {
            0.0
        } else {
            val parsed = thresholdText.trim().toDoubleOrNull()
            if (parsed == null || parsed <= 0.0) {
                _snackbarEvents.tryEmit("Enter a valid positive price threshold.")
                return
            }
            parsed
        }
        viewModelScope.launch {
            repository.addAlert(type, cleanTarget, threshold, customLabel)
                .onSuccess { _snackbarEvents.tryEmit("Alert created for $cleanTarget") }
                .onFailure { err -> _snackbarEvents.tryEmit(err.message ?: "Failed to create alert") }
        }
    }

    fun toggleAlert(alert: CustomAlert, enabled: Boolean) {
        viewModelScope.launch {
            repository.updateAlertState(alert.id, enabled = enabled, triggered = if (enabled) false else alert.triggered)
                .onFailure { err -> _snackbarEvents.tryEmit(err.message ?: "Unable to update alert") }
        }
    }

    fun resetAlertTrigger(alert: CustomAlert) {
        viewModelScope.launch {
            repository.updateAlertState(alert.id, enabled = true, triggered = false)
                .onSuccess { _snackbarEvents.tryEmit("Alert re-armed") }
                .onFailure { err -> _snackbarEvents.tryEmit(err.message ?: "Unable to reset alert") }
        }
    }

    fun deleteAlert(alert: CustomAlert) {
        viewModelScope.launch {
            repository.deleteAlert(alert.id)
                .onSuccess { _snackbarEvents.tryEmit("Alert deleted") }
                .onFailure { err -> _snackbarEvents.tryEmit(err.message ?: "Unable to delete alert") }
        }
    }

    fun sendTestNotification() {
        val sent = NotificationHelper.sendAlertNotification(
            context = appContext,
            notificationId = 9001,
            title = "PulseWire Live Alert Test",
            body = "Notifications are active. You'll be alerted instantly when watchlist targets or news keywords trigger.",
        )
        if (sent) {
            _snackbarEvents.tryEmit("Test alert sent to notification shade.")
        } else {
            _snackbarEvents.tryEmit("Enable notification permission to receive alerts.")
        }
    }

    // --- Saved Offline Articles ---

    fun toggleSaveArticle(article: CachedArticleEntity) {
        val isCurrentlySaved = article.articleKey in savedKeys.value
        viewModelScope.launch {
            if (isCurrentlySaved) {
                repository.removeSavedArticle(article.articleKey)
                    .onSuccess { _snackbarEvents.tryEmit("Removed from offline library") }
                    .onFailure { _snackbarEvents.tryEmit("Unable to remove bookmark") }
            } else {
                repository.saveArticle(
                    articleKey = article.articleKey,
                    title = article.title,
                    source = article.source,
                    category = article.category,
                    summary = article.summary,
                    articleUrl = article.articleUrl,
                    publishedLabel = article.publishedLabel,
                    relatedTicker = article.relatedTicker,
                ).onSuccess {
                    // Ensure cached in Room too for instant offline open
                    database.articleDao().upsertArticles(listOf(article))
                    _snackbarEvents.tryEmit("Saved for offline reading")
                }.onFailure {
                    _snackbarEvents.tryEmit("Unable to save article")
                }
            }
        }
    }

    fun removeSavedArticle(articleKey: String) {
        viewModelScope.launch {
            repository.removeSavedArticle(articleKey)
                .onSuccess { _snackbarEvents.tryEmit("Removed saved article") }
                .onFailure { _snackbarEvents.tryEmit("Unable to remove saved article") }
        }
    }

    // --- Preferences & Offline Cache ---

    fun updatePreferences(
        refreshIntervalSec: Long = activePrefsSnapshot.refreshIntervalSec,
        pushNotificationsEnabled: Boolean = activePrefsSnapshot.pushNotificationsEnabled,
        compactMode: Boolean = activePrefsSnapshot.compactMode,
        breakingOnlyAlerts: Boolean = activePrefsSnapshot.breakingOnlyAlerts,
    ) {
        viewModelScope.launch {
            repository.savePreferences(
                refreshIntervalSec = refreshIntervalSec,
                pushNotificationsEnabled = pushNotificationsEnabled,
                compactMode = compactMode,
                breakingOnlyAlerts = breakingOnlyAlerts,
                planTier = activePrefsSnapshot.planTier,
                subscriptionBilling = activePrefsSnapshot.subscriptionBilling,
                lastPaymentId = activePrefsSnapshot.lastPaymentId.takeIf { it.isNotBlank() },
            ).onFailure { err ->
                _snackbarEvents.tryEmit(err.message ?: "Unable to save settings")
            }
        }
    }

    fun activateProSubscription(billingCode: String, paymentId: String) {
        viewModelScope.launch {
            repository.savePreferences(
                refreshIntervalSec = 15L,
                pushNotificationsEnabled = activePrefsSnapshot.pushNotificationsEnabled,
                compactMode = activePrefsSnapshot.compactMode,
                breakingOnlyAlerts = activePrefsSnapshot.breakingOnlyAlerts,
                planTier = "PRO",
                subscriptionBilling = billingCode,
                lastPaymentId = paymentId,
            ).onSuccess {
                _snackbarEvents.tryEmit("PulseWire Pro activated! Ads removed & 15s refresh unlocked.")
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.message ?: "Payment received, but failed to sync subscription.")
            }
        }
    }

    fun clearOfflineCache() {
        viewModelScope.launch {
            database.articleDao().clearAll()
            _snackbarEvents.tryEmit("Local offline cache cleared")
        }
    }

    companion object {
        private const val TAG = "PulseWireVM"
        private const val STOP_TIMEOUT_MS = 5000L
    }
}
