package com.example.astralite.data.local

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "journal_owners")
data class JournalOwner(@PrimaryKey val uid: String)

@Entity(tableName = "journal_entries", foreignKeys = [ForeignKey(
    entity = JournalOwner::class, parentColumns = ["uid"], childColumns = ["ownerId"],
    onDelete = ForeignKey.CASCADE
)], indices = [Index(value = ["ownerId", "entryDate"])])
data class JournalEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ownerId: String,
    val entryDate: String,
    val title: String,
    val body: String,
    val mood: String?,
    val updatedAt: Long
)

@Dao
abstract class JournalDao {
    @Query("SELECT * FROM journal_entries WHERE ownerId = :uid ORDER BY entryDate DESC, updatedAt DESC, id DESC")
    abstract fun observe(uid: String): Flow<List<JournalEntry>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun ensureOwner(owner: JournalOwner)

    @Insert
    abstract suspend fun insert(entry: JournalEntry): Long

    @Transaction
    open suspend fun create(entry: JournalEntry): Long {
        ensureOwner(JournalOwner(entry.ownerId))
        return insert(entry)
    }

    @Query("UPDATE journal_entries SET entryDate = :date, title = :title, body = :body, mood = :mood, updatedAt = :updated WHERE id = :id AND ownerId = :uid")
    abstract suspend fun edit(uid: String, id: Long, date: String, title: String, body: String, mood: String?, updated: Long): Int

    @Query("DELETE FROM journal_entries WHERE ownerId = :uid AND id = :id")
    abstract suspend fun delete(uid: String, id: Long): Int
}

@Database(entities = [JournalOwner::class, JournalEntry::class, ForecastEntity::class], version = 2, exportSchema = true)
abstract class JournalDatabase : RoomDatabase() {
    abstract fun journalDao(): JournalDao
    abstract fun forecastDao(): ForecastDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS forecast_cache (cacheKey TEXT NOT NULL, ownerId TEXT NOT NULL, period TEXT NOT NULL, forecastDate TEXT NOT NULL, profileKey TEXT NOT NULL, payload TEXT NOT NULL, fetchedAt INTEGER NOT NULL, PRIMARY KEY(cacheKey))")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_forecast_cache_ownerId_period_profileKey ON forecast_cache (ownerId, period, profileKey)")
            }
        }
        @Volatile private var instance: JournalDatabase? = null
        fun get(context: Context): JournalDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, JournalDatabase::class.java,
                "astralite_journal.db").addMigrations(MIGRATION_1_2).build().also { instance = it }
        }
    }
}
