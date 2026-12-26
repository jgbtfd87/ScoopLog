package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.DeepCleanLog
import com.example.data.model.LitterBox
import com.example.data.model.ScoopLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

@Dao
interface LitterBoxDao {
    @Query("SELECT * FROM litter_boxes WHERE isArchived = 0 ORDER BY sortOrder ASC, id ASC")
    fun observeActiveBoxes(): Flow<List<LitterBox>>

    @Query("SELECT * FROM litter_boxes WHERE isArchived = 0 ORDER BY sortOrder ASC, id ASC")
    suspend fun getActiveBoxesOnce(): List<LitterBox>

    @Query("SELECT * FROM litter_boxes WHERE id = :id LIMIT 1")
    suspend fun getBoxById(id: Long): LitterBox?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(box: LitterBox): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(boxes: List<LitterBox>)

    @Update
    suspend fun update(box: LitterBox)

    @Delete
    suspend fun delete(box: LitterBox)

    @Query("SELECT COUNT(*) FROM litter_boxes")
    suspend fun countAll(): Int
}

@Dao
interface ScoopLogDao {
    @Query("SELECT * FROM scoop_logs ORDER BY timestampEpochMillis DESC")
    fun observeAll(): Flow<List<ScoopLog>>

    @Query("SELECT * FROM scoop_logs ORDER BY timestampEpochMillis DESC")
    suspend fun getAllOnce(): List<ScoopLog>

    @Query("SELECT * FROM scoop_logs WHERE localDateIso = :dateIso ORDER BY timestampEpochMillis DESC")
    suspend fun getByDate(dateIso: String): List<ScoopLog>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: ScoopLog): Long

    @Update
    suspend fun update(log: ScoopLog)

    @Delete
    suspend fun delete(log: ScoopLog)

    @Query("DELETE FROM scoop_logs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM scoop_logs")
    suspend fun clearAll()
}

@Dao
interface DeepCleanLogDao {
    @Query("SELECT * FROM deep_clean_logs ORDER BY timestampEpochMillis DESC")
    fun observeAll(): Flow<List<DeepCleanLog>>

    @Query("SELECT * FROM deep_clean_logs ORDER BY timestampEpochMillis DESC")
    suspend fun getAllOnce(): List<DeepCleanLog>

    @Query("SELECT * FROM deep_clean_logs WHERE boxId = :boxId ORDER BY timestampEpochMillis DESC LIMIT 1")
    suspend fun getLatestForBox(boxId: Long): DeepCleanLog?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: DeepCleanLog): Long

    @Update
    suspend fun update(log: DeepCleanLog)

    @Delete
    suspend fun delete(log: DeepCleanLog)

    @Query("DELETE FROM deep_clean_logs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM deep_clean_logs")
    suspend fun clearAll()
}

@Database(
    entities = [LitterBox::class, ScoopLog::class, DeepCleanLog::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun litterBoxDao(): LitterBoxDao
    abstract fun scoopLogDao(): ScoopLogDao
    abstract fun deepCleanLogDao(): DeepCleanLogDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val DEFAULT_BOXES = listOf(
            LitterBox(name = "Foyer 1", locationHint = "Foyer", iconKey = "foyer", deepCleanIntervalDays = 28, sortOrder = 0),
            LitterBox(name = "Foyer 2", locationHint = "Foyer", iconKey = "foyer", deepCleanIntervalDays = 28, sortOrder = 1),
            LitterBox(name = "Foyer 3", locationHint = "Foyer", iconKey = "foyer", deepCleanIntervalDays = 28, sortOrder = 2),
            LitterBox(name = "Downstairs", locationHint = "Downstairs", iconKey = "downstairs", deepCleanIntervalDays = 28, sortOrder = 3)
        )

        val LEGACY_DEFAULT_RENAMES = mapOf(
            "Main Bath" to DEFAULT_BOXES[0],
            "Hallway" to DEFAULT_BOXES[1],
            "Guest Room" to DEFAULT_BOXES[2],
            "Sunroom" to DEFAULT_BOXES[3]
        )

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE deep_clean_logs ADD COLUMN batchId TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "scooplog.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            CoroutineScope(Dispatchers.IO).launch {
                                getInstance(context).litterBoxDao().insertAll(DEFAULT_BOXES)
                            }
                        }
                    })
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
