package com.example.data.remote

import android.util.Log
import android.util.Xml
import com.example.data.NewsCategory
import com.example.data.local.CachedArticleEntity
import com.example.data.local.CachedQuoteEntity
import com.example.data.toSafeDocId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class VideoBriefItem(
    val id: String,
    val title: String,
    val channel: String,
    val durationLabel: String,
    val publishedLabel: String,
    val watchUrl: String,
    val thumbnailUrl: String = "",
    val fallbackArtKey: String = "brief1", // "brief1", "brief2", "markets", "global"
    val category: String = "MARKETS",
)

data class MarketIndexSpec(
    val symbol: String,
    val displayName: String,
)

class LiveMarketDataSource {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .build()

    val coreIndices = listOf(
        MarketIndexSpec("^NSEI", "NIFTY 50"),
        MarketIndexSpec("^BSESN", "SENSEX"),
        MarketIndexSpec("^NSEBANK", "BANK NIFTY"),
        MarketIndexSpec("USDINR=X", "USD/INR"),
        MarketIndexSpec("GC=F", "GOLD"),
        MarketIndexSpec("BTC-USD", "BTC"),
        MarketIndexSpec("^GSPC", "S&P 500"),
    )

    private val feedSources = listOf(
        FeedSpec(
            url = "https://news.google.com/rss/headlines/section/topic/BUSINESS?hl=en-IN&gl=IN&ceid=IN:en",
            category = NewsCategory.MARKETS,
            fallbackSource = "India Markets",
        ),
        FeedSpec(
            url = "https://news.google.com/rss/search?q=NIFTY+OR+Sensex+OR+NSE+OR+RBI+OR+SEBI+when:1d&hl=en-IN&gl=IN&ceid=IN:en",
            category = NewsCategory.STOCKS,
            fallbackSource = "Dalal Street",
        ),
        FeedSpec(
            url = "https://news.google.com/rss/headlines/section/topic/WORLD?hl=en-IN&gl=IN&ceid=IN:en",
            category = NewsCategory.GLOBAL,
            fallbackSource = "Global Desk",
        ),
        FeedSpec(
            url = "https://news.google.com/rss/headlines/section/topic/TECHNOLOGY?hl=en-IN&gl=IN&ceid=IN:en",
            category = NewsCategory.TECH,
            fallbackSource = "Tech Wire",
        ),
        FeedSpec(
            url = "https://news.google.com/rss/search?q=RBI+inflation+OR+India+GDP+OR+Fed+rate+OR+rupee+when:2d&hl=en-IN&gl=IN&ceid=IN:en",
            category = NewsCategory.MACRO,
            fallbackSource = "Macro Brief",
        ),
    )

    private val videoFeedChannels = listOf(
        VideoFeedSpec(
            url = "https://www.youtube.com/feeds/videos.xml?channel_id=UCrp_UI8XtuYfpiqluWLD7Lw",
            channel = "CNBC Television",
            category = "MARKETS",
            fallbackArtKey = "brief1",
        ),
        VideoFeedSpec(
            url = "https://www.youtube.com/feeds/videos.xml?channel_id=UCIALMKvObZNtJ6AmdCLP7Lg",
            channel = "Bloomberg Television",
            category = "GLOBAL",
            fallbackArtKey = "global",
        ),
        VideoFeedSpec(
            url = "https://www.youtube.com/feeds/videos.xml?channel_id=UCEAZeUIeJs0IjQiqTCdVSIg",
            channel = "Yahoo Finance",
            category = "STOCKS",
            fallbackArtKey = "brief2",
        ),
    )

    suspend fun fetchLiveNews(): Result<List<CachedArticleEntity>> = withContext(Dispatchers.IO) {
        try {
            val allArticles = coroutineScope {
                feedSources.map { spec ->
                    async { fetchRssFeed(spec) }
                }.awaitAll().flatten()
            }
            val deduped = allArticles
                .distinctBy { it.title.lowercase(Locale.US).take(60) }
                .sortedByDescending { it.publishedEpochMs }
                .take(70)
            if (deduped.isEmpty()) {
                Result.failure(IllegalStateException("Unable to reach live news feeds right now."))
            } else {
                Result.success(deduped)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed fetching live news", e)
            Result.failure(e)
        }
    }

    suspend fun fetchQuotes(
        symbols: List<String>,
        displayNames: Map<String, String> = emptyMap(),
        indexSymbols: Set<String> = coreIndices.map { it.symbol }.toSet(),
    ): Result<List<CachedQuoteEntity>> = withContext(Dispatchers.IO) {
        try {
            val cleanSymbols = symbols.map { it.trim().uppercase(Locale.US) }.filter { it.isNotEmpty() }.distinct()
            val results = coroutineScope {
                cleanSymbols.map { symbol ->
                    async {
                        fetchYahooQuote(
                            symbol = symbol,
                            displayName = displayNames[symbol] ?: coreIndices.firstOrNull { it.symbol == symbol }?.displayName ?: symbol,
                            isMarketIndex = symbol in indexSymbols,
                        )
                    }
                }.awaitAll().filterNotNull()
            }
            if (results.isEmpty()) {
                Result.failure(IllegalStateException("Live market quotes unavailable."))
            } else {
                Result.success(results)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed fetching quotes", e)
            Result.failure(e)
        }
    }

    suspend fun fetchSingleQuote(symbol: String, fallbackName: String): Result<CachedQuoteEntity> =
        withContext(Dispatchers.IO) {
            val clean = symbol.trim().uppercase(Locale.US)
            val quote = fetchYahooQuote(
                symbol = clean,
                displayName = fallbackName.ifBlank { clean },
                isMarketIndex = coreIndices.any { it.symbol == clean },
            )
            if (quote != null) Result.success(quote)
            else Result.failure(IllegalStateException("Ticker '$clean' not found or offline."))
        }

    suspend fun fetchVideoBriefs(): Result<List<VideoBriefItem>> = withContext(Dispatchers.IO) {
        try {
            val items = coroutineScope {
                videoFeedChannels.map { spec ->
                    async { fetchYouTubeRss(spec) }
                }.awaitAll().flatten()
            }.take(18)
            if (items.isEmpty()) {
                Result.failure(IllegalStateException("Video briefings unavailable offline."))
            } else {
                Result.success(items)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed fetching video briefs", e)
            Result.failure(e)
        }
    }

    private fun fetchYahooQuote(
        symbol: String,
        displayName: String,
        isMarketIndex: Boolean,
    ): CachedQuoteEntity? {
        return try {
            val encoded = URLEncoder.encode(symbol, "UTF-8")
            val url = "https://query1.finance.yahoo.com/v8/finance/chart/$encoded?interval=15m&range=1d"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Android 14; PulseWire News)")
                .header("Accept", "application/json")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string() ?: return null
                val root = JSONObject(body)
                val resultArr = root.optJSONObject("chart")?.optJSONArray("result") ?: return null
                if (resultArr.length() == 0) return null
                val result = resultArr.getJSONObject(0)
                val meta = result.getJSONObject("meta")
                val price = meta.optDouble("regularMarketPrice", Double.NaN)
                if (price.isNaN() || price <= 0.0) return null
                val prevClose = meta.optDouble("chartPreviousClose", price)
                    .takeIf { !it.isNaN() && it > 0.0 } ?: price
                val changePct = if (prevClose > 0.0) ((price - prevClose) / prevClose) * 100.0 else 0.0
                val dayHigh = meta.optDouble("regularMarketDayHigh", price).takeIf { !it.isNaN() && it > 0.0 } ?: price
                val dayLow = meta.optDouble("regularMarketDayLow", price).takeIf { !it.isNaN() && it > 0.0 } ?: price
                val currency = meta.optString("currency", "USD").ifBlank { "USD" }
                val longName = meta.optString("shortName")
                    .ifBlank { meta.optString("longName") }
                    .ifBlank { displayName }

                val closes = mutableListOf<Double>()
                val closeArr = result.optJSONObject("indicators")
                    ?.optJSONArray("quote")
                    ?.optJSONObject(0)
                    ?.optJSONArray("close")
                if (closeArr != null) {
                    for (i in 0 until closeArr.length()) {
                        val value = closeArr.optDouble(i, Double.NaN)
                        if (!value.isNaN() && value > 0.0) {
                            closes.add(value)
                        }
                    }
                }
                if (closes.isEmpty()) {
                    closes.add(prevClose)
                    closes.add(price)
                }
                val sampled = downsample(closes, 20)
                CachedQuoteEntity(
                    symbol = symbol,
                    displayName = if (isMarketIndex) displayName else longName.take(40),
                    price = price,
                    previousClose = prevClose,
                    changePercent = changePct,
                    dayHigh = dayHigh,
                    dayLow = dayLow,
                    currency = currency,
                    sparklineCsv = sampled.joinToString(",") { String.format(Locale.US, "%.4f", it) },
                    isMarketIndex = isMarketIndex,
                    updatedAtMs = System.currentTimeMillis(),
                )
            }
        } catch (e: Exception) {
            Log.d(TAG, "Quote fetch failed for $symbol: ${e.message}")
            null
        }
    }

    private fun fetchRssFeed(spec: FeedSpec): List<CachedArticleEntity> {
        return try {
            val req = Request.Builder()
                .url(spec.url)
                .header("User-Agent", "Mozilla/5.0 (Android 14; PulseWire News)")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val xml = resp.body?.string() ?: return emptyList()
                parseRssXml(xml, spec)
            }
        } catch (e: Exception) {
            Log.d(TAG, "RSS fetch failed for ${spec.category}: ${e.message}")
            emptyList()
        }
    }

    private fun parseRssXml(xml: String, spec: FeedSpec): List<CachedArticleEntity> {
        val articles = mutableListOf<CachedArticleEntity>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xml))

        var eventType = parser.eventType
        var insideItem = false
        var title = ""
        var link = ""
        var description = ""
        var pubDate = ""
        var source = spec.fallbackSource

        while (eventType != XmlPullParser.END_DOCUMENT && articles.size < 16) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name.lowercase(Locale.US)) {
                        "item" -> {
                            insideItem = true
                            title = ""
                            link = ""
                            description = ""
                            pubDate = ""
                            source = spec.fallbackSource
                        }
                        "title" -> if (insideItem) title = parser.nextText().trim()
                        "link" -> if (insideItem) link = parser.nextText().trim()
                        "description" -> if (insideItem) description = parser.nextText().trim()
                        "pubdate" -> if (insideItem) pubDate = parser.nextText().trim()
                        "source" -> if (insideItem) source = parser.nextText().trim().ifBlank { spec.fallbackSource }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name.equals("item", ignoreCase = true) && insideItem) {
                        insideItem = false
                        val cleanedTitle = cleanGoogleHeadline(stripHtml(title), source)
                        if (cleanedTitle.length >= 12) {
                            val epoch = parseRfc822Date(pubDate)
                            val rawSummary = stripHtml(description)
                                .replace(cleanedTitle, "")
                                .trim()
                            val summary = if (rawSummary.length >= 30) {
                                rawSummary.take(420)
                            } else {
                                "Key briefing from $source covering ${spec.category.displayName.lowercase(Locale.US)} developments. Open the source link for full reporting or save for offline review."
                            }
                            val ticker = extractTicker(cleanedTitle)
                            val sentiment = detectSentiment(cleanedTitle)
                            val isBreaking = (System.currentTimeMillis() - epoch) in 0..3_600_000L ||
                                cleanedTitle.contains("breaking", ignoreCase = true) ||
                                cleanedTitle.contains("surge", ignoreCase = true) ||
                                cleanedTitle.contains("plunge", ignoreCase = true) ||
                                cleanedTitle.contains("fed ", ignoreCase = true)
                            articles.add(
                                CachedArticleEntity(
                                    articleKey = (cleanedTitle.take(48) + "_" + abs(link.hashCode())).toSafeDocId(110),
                                    title = cleanedTitle.take(240),
                                    source = source.take(60),
                                    category = spec.category.name,
                                    summary = summary,
                                    articleUrl = link.take(580),
                                    imageUrl = "",
                                    publishedLabel = formatRelativeTime(epoch),
                                    publishedEpochMs = epoch,
                                    relatedTicker = ticker,
                                    sentiment = sentiment,
                                    cachedAtMs = System.currentTimeMillis(),
                                    isBreaking = isBreaking,
                                )
                            )
                        }
                    }
                }
            }
            eventType = parser.next()
        }
        return articles
    }

    private fun fetchYouTubeRss(spec: VideoFeedSpec): List<VideoBriefItem> {
        return try {
            val req = Request.Builder()
                .url(spec.url)
                .header("User-Agent", "Mozilla/5.0 (Android 14; PulseWire News)")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val xml = resp.body?.string() ?: return emptyList()
                parseAtomVideoFeed(xml, spec)
            }
        } catch (e: Exception) {
            Log.d(TAG, "Video RSS failed for ${spec.channel}: ${e.message}")
            emptyList()
        }
    }

    private fun parseAtomVideoFeed(xml: String, spec: VideoFeedSpec): List<VideoBriefItem> {
        val list = mutableListOf<VideoBriefItem>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xml))

        var eventType = parser.eventType
        var insideEntry = false
        var videoId = ""
        var title = ""
        var link = ""
        var published = ""
        var thumb = ""

        while (eventType != XmlPullParser.END_DOCUMENT && list.size < 6) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name.lowercase(Locale.US)
                    when {
                        tag == "entry" -> {
                            insideEntry = true
                            videoId = ""
                            title = ""
                            link = ""
                            published = ""
                            thumb = ""
                        }
                        insideEntry && tag == "yt:videoid" -> videoId = parser.nextText().trim()
                        insideEntry && tag == "title" -> title = parser.nextText().trim()
                        insideEntry && tag == "published" -> published = parser.nextText().trim()
                        insideEntry && tag == "link" -> {
                            val href = parser.getAttributeValue(null, "href")
                            if (!href.isNullOrBlank()) link = href
                        }
                        insideEntry && tag == "media:thumbnail" -> {
                            val url = parser.getAttributeValue(null, "url")
                            if (!url.isNullOrBlank()) thumb = url
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name.equals("entry", ignoreCase = true) && insideEntry) {
                        insideEntry = false
                        val cleanTitle = stripHtml(title)
                        val finalUrl = link.ifBlank {
                            if (videoId.isNotBlank()) "https://www.youtube.com/watch?v=$videoId" else ""
                        }
                        if (cleanTitle.isNotBlank() && finalUrl.isNotBlank()) {
                            val epoch = parseIsoDate(published)
                            list.add(
                                VideoBriefItem(
                                    id = (videoId.ifBlank { cleanTitle }).toSafeDocId(64),
                                    title = cleanTitle.take(160),
                                    channel = spec.channel,
                                    durationLabel = "BRIEF",
                                    publishedLabel = formatRelativeTime(epoch),
                                    watchUrl = finalUrl,
                                    thumbnailUrl = thumb.ifBlank {
                                        if (videoId.isNotBlank()) "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" else ""
                                    },
                                    fallbackArtKey = spec.fallbackArtKey,
                                    category = spec.category,
                                )
                            )
                        }
                    }
                }
            }
            eventType = parser.next()
        }
        return list
    }

    private fun downsample(points: List<Double>, target: Int): List<Double> {
        if (points.size <= target) return points
        val out = mutableListOf<Double>()
        val step = (points.size - 1).toDouble() / (target - 1)
        for (i in 0 until target) {
            out.add(points[(i * step).toInt().coerceIn(0, points.lastIndex)])
        }
        return out
    }

    private fun cleanGoogleHeadline(rawTitle: String, source: String): String {
        val suffix = " - $source"
        return if (rawTitle.endsWith(suffix, ignoreCase = true)) {
            rawTitle.dropLast(suffix.length).trim()
        } else {
            val idx = rawTitle.lastIndexOf(" - ")
            if (idx > 25 && rawTitle.length - idx < 38) rawTitle.substring(0, idx).trim() else rawTitle.trim()
        }
    }

    private fun stripHtml(input: String): String {
        if (input.isBlank()) return ""
        return input
            .replace(Regex("<[^>]*>"), " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun extractTicker(headline: String): String {
        val upper = headline.uppercase(Locale.US)
        val tickerMap = listOf(
            "RELIANCE" to "RELIANCE.NS",
            "TCS" to "TCS.NS",
            "HDFC BANK" to "HDFCBANK.NS", "HDFCBANK" to "HDFCBANK.NS",
            "INFOSYS" to "INFY.NS", "INFY" to "INFY.NS",
            "ICICI BANK" to "ICICIBANK.NS",
            "TATA MOTORS" to "TATAMOTORS.NS",
            "STATE BANK" to "SBIN.NS", "SBI " to "SBIN.NS",
            "ITC " to "ITC.NS",
            "AIRTEL" to "BHARTIARTL.NS",
            "WIPRO" to "WIPRO.NS",
            "NIFTY" to "^NSEI",
            "SENSEX" to "^BSESN",
            "NVIDIA" to "NVDA", "NVDA" to "NVDA",
            "APPLE" to "AAPL", "AAPL" to "AAPL",
            "TESLA" to "TSLA", "TSLA" to "TSLA",
            "MICROSOFT" to "MSFT", "MSFT" to "MSFT",
            "AMAZON" to "AMZN", "AMZN" to "AMZN",
            "GOOGLE" to "GOOGL", "ALPHABET" to "GOOGL", "GOOGL" to "GOOGL",
            "META " to "META",
            "BITCOIN" to "BTC-USD", "CRYPTO" to "BTC-USD",
            "GOLD " to "GC=F",
        )
        return tickerMap.firstOrNull { upper.contains(it.first) }?.second ?: ""
    }

    private fun detectSentiment(headline: String): String {
        val lower = headline.lowercase(Locale.US)
        val bullWords = listOf("surge", "rally", "jump", "gain", "beat", "record", "rise", "soar", "upgrade", "growth", "bull", "climb", "boost")
        val bearWords = listOf("drop", "fall", "plunge", "miss", "cut", "slide", "slump", "downgrade", "warn", "bear", "crash", "selloff", "sink", "risk", "tariff")
        val bullHits = bullWords.count { lower.contains(it) }
        val bearHits = bearWords.count { lower.contains(it) }
        return when {
            bullHits > bearHits -> "BULL"
            bearHits > bullHits -> "BEAR"
            else -> "NEUTRAL"
        }
    }

    private fun parseRfc822Date(dateStr: String): Long {
        if (dateStr.isBlank()) return System.currentTimeMillis()
        val formats = listOf(
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "EEE, dd MMM yyyy HH:mm:ss Z",
        )
        for (pattern in formats) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply { timeZone = TimeZone.getTimeZone("GMT") }
                val parsed = sdf.parse(dateStr)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
            }
        }
        return System.currentTimeMillis()
    }

    private fun parseIsoDate(dateStr: String): Long {
        if (dateStr.isBlank()) return System.currentTimeMillis()
        val formats = listOf(
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
        )
        for (pattern in formats) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
                val parsed = sdf.parse(dateStr)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
            }
        }
        return System.currentTimeMillis()
    }

    private data class FeedSpec(
        val url: String,
        val category: NewsCategory,
        val fallbackSource: String,
    )

    private data class VideoFeedSpec(
        val url: String,
        val channel: String,
        val category: String,
        val fallbackArtKey: String,
    )

    companion object {
        private const val TAG = "LiveMarketDataSource"

        fun formatRelativeTime(epochMs: Long): String {
            val deltaSec = ((System.currentTimeMillis() - epochMs) / 1000L).coerceAtLeast(0L)
            return when {
                deltaSec < 60L -> "Just now"
                deltaSec < 3600L -> "${deltaSec / 60L}m ago"
                deltaSec < 86400L -> "${deltaSec / 3600L}h ago"
                else -> "${deltaSec / 86400L}d ago"
            }
        }
    }
}
