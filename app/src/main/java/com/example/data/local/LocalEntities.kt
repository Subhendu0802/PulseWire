package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cached_articles")
data class CachedArticleEntity(
    @PrimaryKey val articleKey: String,
    val title: String,
    val source: String,
    val category: String,
    val summary: String,
    val articleUrl: String,
    val imageUrl: String,
    val publishedLabel: String,
    val publishedEpochMs: Long,
    val relatedTicker: String,
    val sentiment: String, // BULL, BEAR, NEUTRAL
    val cachedAtMs: Long,
    val isBreaking: Boolean,
)

@Entity(tableName = "cached_quotes")
data class CachedQuoteEntity(
    @PrimaryKey val symbol: String,
    val displayName: String,
    val price: Double,
    val previousClose: Double,
    val changePercent: Double,
    val dayHigh: Double,
    val dayLow: Double,
    val currency: String,
    val sparklineCsv: String,
    val isMarketIndex: Boolean,
    val updatedAtMs: Long,
)

@Dao
interface ArticleDao {
    @Query("SELECT * FROM cached_articles ORDER BY publishedEpochMs DESC LIMIT 80")
    fun observeArticles(): Flow<List<CachedArticleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertArticles(articles: List<CachedArticleEntity>)

    @Query("SELECT COUNT(*) FROM cached_articles")
    fun observeCount(): Flow<Int>

    @Query("DELETE FROM cached_articles")
    suspend fun clearAll()
}

@Dao
interface QuoteDao {
    @Query("SELECT * FROM cached_quotes ORDER BY isMarketIndex DESC, symbol ASC")
    fun observeQuotes(): Flow<List<CachedQuoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQuotes(quotes: List<CachedQuoteEntity>)

    @Query("DELETE FROM cached_quotes WHERE symbol = :symbol AND isMarketIndex = 0")
    suspend fun deleteCustomQuote(symbol: String)

    @Query("DELETE FROM cached_quotes")
    suspend fun clearAll()
}

@Database(
    entities = [CachedArticleEntity::class, CachedQuoteEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class PulseWireDatabase : RoomDatabase() {
    abstract fun articleDao(): ArticleDao
    abstract fun quoteDao(): QuoteDao

    companion object {
        @Volatile
        private var instance: PulseWireDatabase? = null

        fun getInstance(context: Context): PulseWireDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PulseWireDatabase::class.java,
                    "pulsewire_offline.db",
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
    }
}
