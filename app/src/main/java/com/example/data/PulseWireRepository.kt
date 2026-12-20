package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

class PulseWireRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to sync your PulseWire data.")

    private fun <T> Flow<T>.logFirestoreErrors(uid: String, path: String, op: OperationType): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(exceptionToLog, op, path)
            }
            throw error
        }

    // --- Watchlist ---

    fun observeWatchlist(userId: String): Flow<List<WatchlistItem>> = flow {
        val path = "users/$userId/watchlist"
        emitAll(
            db.collection("users").document(userId).collection("watchlist")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(WatchlistItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.symbol }
                }
                .logFirestoreErrors(userId, path, OperationType.LIST)
        )
    }

    suspend fun upsertWatchlistItem(
        symbol: String,
        name: String,
        sector: String,
        targetPrice: Double?,
        notes: String,
        isUpdate: Boolean = false,
    ): Result<Unit> {
        val cleanSymbol = symbol.trim().uppercase(Locale.US).take(16)
        val docId = cleanSymbol.toSafeDocId(128)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/watchlist/$docId"
        return try {
            val uid = requireUserId()
            require(cleanSymbol.isNotEmpty()) { "Ticker symbol is required" }
            val cleanName = name.trim().ifBlank { cleanSymbol }.take(80)
            val cleanSector = sector.trim().ifBlank { "Equities" }.take(40)
            val cleanNotes = notes.trim().take(240)
            val safeTarget = targetPrice?.takeIf { !it.isNaN() && it >= 0.0 && it <= 10_000_000.0 }

            val docRef = db.collection("users").document(uid).collection("watchlist").document(docId)
            docPath = docRef.path
            val existingSnap = docRef.get().await()
            if (existingSnap.exists() || isUpdate) {
                val updates = mutableMapOf<String, Any?>(
                    "name" to cleanName,
                    "sector" to cleanSector,
                    "notes" to cleanNotes,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (safeTarget != null) {
                    updates["targetPrice"] = safeTarget
                }
                docRef.update(updates.filterValues { it != null }).await()
            } else {
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "symbol" to cleanSymbol,
                    "name" to cleanName,
                    "sector" to cleanSector,
                    "notes" to cleanNotes,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (safeTarget != null) {
                    payload["targetPrice"] = safeTarget
                }
                docRef.set(payload.filterValues { it != null }).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isUpdate) OperationType.UPDATE else OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteWatchlistItem(docId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/watchlist/$docId"
        return try {
            val uid = requireUserId()
            require(docId.isNotBlank()) { "Watchlist ID missing" }
            val docRef = db.collection("users").document(uid).collection("watchlist").document(docId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Custom Alerts ---

    fun observeAlerts(userId: String): Flow<List<CustomAlert>> = flow {
        val path = "users/$userId/alerts"
        emitAll(
            db.collection("users").document(userId).collection("alerts")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CustomAlert::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(userId, path, OperationType.LIST)
        )
    }

    suspend fun addAlert(
        alertType: AlertType,
        symbolOrKeyword: String,
        thresholdValue: Double,
        label: String,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/alerts"
        return try {
            val uid = requireUserId()
            val cleanTarget = symbolOrKeyword.trim().take(40)
            require(cleanTarget.isNotEmpty()) { "Symbol or keyword is required" }
            val normalizedTarget = if (alertType == AlertType.NEWS_KEYWORD) cleanTarget else cleanTarget.uppercase(Locale.US)
            val safeThreshold = thresholdValue.coerceIn(0.0, 10_000_000.0)
            val cleanLabel = label.trim().ifBlank {
                when (alertType) {
                    AlertType.PRICE_ABOVE -> "$normalizedTarget above $$safeThreshold"
                    AlertType.PRICE_BELOW -> "$normalizedTarget below $$safeThreshold"
                    AlertType.NEWS_KEYWORD -> "News mentioning \"$normalizedTarget\""
                }
            }.take(120)

            val docRef = db.collection("users").document(uid).collection("alerts").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "alertType" to alertType.name,
                "symbolOrKeyword" to normalizedTarget,
                "thresholdValue" to safeThreshold,
                "enabled" to true,
                "triggered" to false,
                "label" to cleanLabel,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateAlertState(alertId: String, enabled: Boolean, triggered: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/alerts/$alertId"
        return try {
            val uid = requireUserId()
            require(alertId.isNotBlank()) { "Alert ID required" }
            val docRef = db.collection("users").document(uid).collection("alerts").document(alertId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "enabled" to enabled,
                    "triggered" to triggered,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAlert(alertId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/alerts/$alertId"
        return try {
            val uid = requireUserId()
            require(alertId.isNotBlank()) { "Alert ID required" }
            val docRef = db.collection("users").document(uid).collection("alerts").document(alertId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Saved Offline Articles ---

    fun observeSavedArticles(userId: String): Flow<List<SavedArticle>> = flow {
        val path = "users/$userId/saved_articles"
        emitAll(
            db.collection("users").document(userId).collection("saved_articles")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SavedArticle::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(userId, path, OperationType.LIST)
        )
    }

    suspend fun saveArticle(
        articleKey: String,
        title: String,
        source: String,
        category: String,
        summary: String,
        articleUrl: String,
        publishedLabel: String,
        relatedTicker: String,
    ): Result<Unit> {
        val docId = articleKey.toSafeDocId(128)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/saved_articles/$docId"
        return try {
            val uid = requireUserId()
            val validCat = NewsCategory.fromRaw(category).name
            val docRef = db.collection("users").document(uid).collection("saved_articles").document(docId)
            docPath = docRef.path
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "articleKey" to docId,
                "title" to title.trim().ifBlank { "Market Update" }.take(260),
                "source" to source.trim().ifBlank { "PulseWire" }.take(80),
                "category" to validCat,
                "summary" to summary.trim().ifBlank { title.trim() }.take(1200),
                "publishedLabel" to publishedLabel.trim().ifBlank { "Saved" }.take(60),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (articleUrl.isNotBlank()) payload["articleUrl"] = articleUrl.trim().take(600)
            if (relatedTicker.isNotBlank()) payload["relatedTicker"] = relatedTicker.trim().uppercase(Locale.US).take(16)
            docRef.set(payload.filterValues { it != null }).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun removeSavedArticle(articleKey: String): Result<Unit> {
        val docId = articleKey.toSafeDocId(128)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/saved_articles/$docId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("saved_articles").document(docId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- User Preferences ---

    fun observePreferences(userId: String): Flow<UserPreferences> = flow {
        val path = "users/$userId/preferences/settings"
        emitAll(
            db.collection("users").document(userId).collection("preferences").document("settings")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserPreferences::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: UserPreferences(userId = userId)
                    } else {
                        UserPreferences(userId = userId)
                    }
                }
                .logFirestoreErrors(userId, path, OperationType.GET)
        )
    }

    suspend fun savePreferences(
        refreshIntervalSec: Long,
        pushNotificationsEnabled: Boolean,
        compactMode: Boolean,
        breakingOnlyAlerts: Boolean,
        planTier: String = "FREE",
        subscriptionBilling: String = "NONE",
        lastPaymentId: String? = null,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/preferences/settings"
        return try {
            val uid = requireUserId()
            val safeInterval = refreshIntervalSec.coerceIn(0L, 600L)
            val validTier = if (planTier == "PRO") "PRO" else "FREE"
            val validBilling = if (subscriptionBilling in listOf("NONE", "MONTHLY", "YEARLY")) subscriptionBilling else "NONE"
            val cleanPaymentId = lastPaymentId?.trim()?.takeIf { it.isNotEmpty() }?.take(80)

            val docRef = db.collection("users").document(uid).collection("preferences").document("settings")
            docPath = docRef.path
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val updates = mutableMapOf<String, Any?>(
                    "refreshIntervalSec" to safeInterval,
                    "pushNotificationsEnabled" to pushNotificationsEnabled,
                    "compactMode" to compactMode,
                    "breakingOnlyAlerts" to breakingOnlyAlerts,
                    "planTier" to validTier,
                    "subscriptionBilling" to validBilling,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (cleanPaymentId != null) updates["lastPaymentId"] = cleanPaymentId
                docRef.update(updates.filterValues { it != null }).await()
            } else {
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "refreshIntervalSec" to safeInterval,
                    "pushNotificationsEnabled" to pushNotificationsEnabled,
                    "compactMode" to compactMode,
                    "breakingOnlyAlerts" to breakingOnlyAlerts,
                    "planTier" to validTier,
                    "subscriptionBilling" to validBilling,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (cleanPaymentId != null) payload["lastPaymentId"] = cleanPaymentId
                docRef.set(payload.filterValues { it != null }).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
