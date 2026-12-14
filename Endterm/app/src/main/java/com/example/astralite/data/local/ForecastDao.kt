package com.example.astralite.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "forecast_cache", indices = [Index(value = ["ownerId", "period", "profileKey"])])
data class ForecastEntity(
    @PrimaryKey val cacheKey: String,
    val ownerId: String,
    val period: String,
    val forecastDate: String,
    val profileKey: String,
    val payload: String,
    val fetchedAt: Long
)

@Dao
abstract class ForecastDao {
    @Query("SELECT * FROM forecast_cache WHERE ownerId = :uid AND cacheKey = :key LIMIT 1")
    abstract suspend fun get(uid: String, key: String): ForecastEntity?

    @Query("SELECT * FROM forecast_cache WHERE ownerId = :uid AND period = :period AND profileKey = :profileKey ORDER BY forecastDate DESC")
    abstract fun observe(uid: String, period: String, profileKey: String): Flow<List<ForecastEntity>>

    @Upsert
    abstract suspend fun upsert(entity: ForecastEntity)

    @Query("DELETE FROM forecast_cache WHERE ownerId = :uid AND cacheKey NOT IN (SELECT cacheKey FROM forecast_cache WHERE ownerId = :uid ORDER BY fetchedAt DESC, cacheKey DESC LIMIT 60)")
    abstract suspend fun prune(uid: String)

    @Transaction
    open suspend fun save(entity: ForecastEntity) {
        upsert(entity)
        prune(entity.ownerId)
    }
}
