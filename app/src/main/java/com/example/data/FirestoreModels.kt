package com.example.data

import android.util.Log
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class AlertType(val label: String) {
    PRICE_ABOVE("Price Above"),
    PRICE_BELOW("Price Below"),
    NEWS_KEYWORD("News Keyword");

    companion object {
        fun fromRaw(raw: String): AlertType =
            entries.firstOrNull { it.name == raw } ?: PRICE_ABOVE
    }
}

enum class NewsCategory(val displayName: String) {
    MARKETS("Markets"),
    STOCKS("Stocks"),
    GLOBAL("Global"),
    TECH("Tech"),
    MACRO("Macro");

    companion object {
        fun fromRaw(raw: String): NewsCategory =
            entries.firstOrNull { it.name == raw } ?: MARKETS
    }
}

@Keep
@IgnoreExtraProperties
data class WatchlistItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val symbol: String = "",
    val name: String = "",
    val sector: String = "Equities",
    val targetPrice: Double? = null,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CustomAlert(
    @DocumentId val id: String = "",
    val userId: String = "",
    val alertType: String = AlertType.PRICE_ABOVE.name,
    val symbolOrKeyword: String = "",
    val thresholdValue: Double = 0.0,
    val enabled: Boolean = true,
    val triggered: Boolean = false,
    val label: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SavedArticle(
    @DocumentId val id: String = "",
    val userId: String = "",
    val articleKey: String = "",
    val title: String = "",
    val source: String = "",
    val category: String = NewsCategory.MARKETS.name,
    val summary: String = "",
    val articleUrl: String = "",
    val publishedLabel: String = "",
    val relatedTicker: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserPreferences(
    @DocumentId val id: String = "",
    val userId: String = "",
    val refreshIntervalSec: Long = 30L,
    val pushNotificationsEnabled: Boolean = true,
    val compactMode: Boolean = false,
    val breakingOnlyAlerts: Boolean = false,
    val planTier: String = "FREE",
    val subscriptionBilling: String = "NONE",
    val lastPaymentId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?,
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = try {
        FirebaseAuth.getInstance().currentUser
    } catch (_: Exception) {
        null
    }

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

/**
 * Sanitizes any string into a valid Firestore document ID matching ^[a-zA-Z0-9_-]+$
 */
fun String.toSafeDocId(maxLen: Int = 100): String {
    val cleaned = this.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
    val collapsed = cleaned.replace(Regex("_+"), "_").trim('_')
    return (collapsed.ifEmpty { "item_${hashCode().toUInt()}" }).take(maxLen)
}
