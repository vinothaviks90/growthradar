package ca.growthradar.data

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

@Entity(tableName = "holdings")
data class HoldingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ticker: String,
    val accountType: String,          // tfsa | rrsp | non-registered
    val qty: Double,
    val avgCost: Double,
    val realizedPnl: Double = 0.0,
    val thesis: String = ""
)

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ticker: String,
    val side: String,                 // buy | sell | dividend
    val qty: Double,
    val price: Double,
    val accountType: String,
    val timestamp: Long = System.currentTimeMillis(),
    val note: String = ""
)

@Entity(tableName = "watchlist")
data class WatchlistEntity(@PrimaryKey val ticker: String, val addedAt: Long = System.currentTimeMillis())

@Entity(tableName = "sold_positions")
data class SoldPositionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ticker: String,
    val purchasePrice: Double,
    val qtySold: Double,
    val salePrice: Double,
    val saleDate: Long = System.currentTimeMillis(),
    val realizedPnl: Double,
    val thesis: String = "",
    val reasonForSelling: String = "",
    val scoreAtSale: Double = 0.0,
    val recommendationAtSale: String = ""
)

@Entity(tableName = "recommendations")
data class RecommendationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ticker: String,
    val recommendation: String,
    val priceAtRecommendation: Double,
    val score: Double,
    val confidence: Double,
    val thesis: String,
    val risks: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "alerts")
data class AlertEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ticker: String,
    val category: String,
    val message: String,
    val dedupeKey: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Dao
interface GrowthDao {
    @Query("SELECT * FROM holdings WHERE qty > 0 ORDER BY ticker")
    fun holdings(): Flow<List<HoldingEntity>>

    @Query("SELECT * FROM holdings WHERE ticker = :ticker AND accountType = :account LIMIT 1")
    suspend fun holding(ticker: String, account: String): HoldingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHolding(h: HoldingEntity)

    @Insert
    suspend fun addTransaction(t: TransactionEntity)

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC LIMIT 200")
    fun transactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM watchlist ORDER BY addedAt DESC")
    fun watchlist(): Flow<List<WatchlistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun watch(w: WatchlistEntity)

    @Query("DELETE FROM watchlist WHERE ticker = :ticker")
    suspend fun unwatch(ticker: String)

    @Query("SELECT * FROM sold_positions ORDER BY saleDate DESC")
    fun soldPositions(): Flow<List<SoldPositionEntity>>

    @Insert
    suspend fun addSoldPosition(s: SoldPositionEntity)

    @Query("SELECT * FROM recommendations ORDER BY timestamp DESC")
    fun recommendations(): Flow<List<RecommendationEntity>>

    @Insert
    suspend fun addRecommendation(r: RecommendationEntity)

    @Query("SELECT * FROM alerts ORDER BY timestamp DESC LIMIT 200")
    fun alerts(): Flow<List<AlertEntity>>

    @Insert
    suspend fun addAlert(a: AlertEntity)

    @Query("SELECT COUNT(*) FROM alerts WHERE dedupeKey = :key AND timestamp > :since")
    suspend fun alertCountSince(key: String, since: Long): Int
}

@Database(
    entities = [HoldingEntity::class, TransactionEntity::class, WatchlistEntity::class,
        SoldPositionEntity::class, RecommendationEntity::class, AlertEntity::class],
    version = 1, exportSchema = false
)
abstract class GrowthDatabase : RoomDatabase() {
    abstract fun dao(): GrowthDao

    companion object {
        @Volatile private var INSTANCE: GrowthDatabase? = null
        fun get(context: Context): GrowthDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(context.applicationContext, GrowthDatabase::class.java, "growthradar.db")
                .build().also { INSTANCE = it }
        }
    }
}
