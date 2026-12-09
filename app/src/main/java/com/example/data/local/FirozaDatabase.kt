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

@Entity(
    tableName = "day_records",
    primaryKeys = ["dateKey", "branchId", "roleId"],
)
data class DayRecordEntity(
    val dateKey: String,
    val branchId: String,
    val roleId: String,
    val doneJson: String,
    val notesJson: String,
    val customItemsJson: String,
    val closingJson: String,
    val closingNote: String,
    val staffName: String,
    val signed: Boolean,
    val signaturePng: String,
)

@Entity(tableName = "periodic_records")
data class PeriodicRecordEntity(
    @PrimaryKey val periodKey: String,
    val doneJson: String,
)

@Entity(
    tableName = "flag_records",
    primaryKeys = ["dateKey", "branchId"],
)
data class FlagRecordEntity(
    val dateKey: String,
    val branchId: String,
    val flagsJson: String,
)

@Dao
interface FirozaDao {
    @Query("SELECT * FROM day_records")
    fun observeAllDays(): Flow<List<DayRecordEntity>>

    @Query("SELECT * FROM periodic_records")
    fun observeAllPeriodics(): Flow<List<PeriodicRecordEntity>>

    @Query("SELECT * FROM flag_records")
    fun observeAllFlags(): Flow<List<FlagRecordEntity>>

    @Query("SELECT * FROM day_records WHERE dateKey = :dateKey AND branchId = :branchId AND roleId = :roleId LIMIT 1")
    suspend fun getDayRecord(dateKey: String, branchId: String, roleId: String): DayRecordEntity?

    @Query("SELECT * FROM day_records WHERE dateKey = :dateKey AND branchId = :branchId AND roleId = :roleId LIMIT 1")
    fun observeDayRecord(dateKey: String, branchId: String, roleId: String): Flow<DayRecordEntity?>

    @Query("SELECT * FROM periodic_records WHERE periodKey = :periodKey LIMIT 1")
    suspend fun getPeriodicRecord(periodKey: String): PeriodicRecordEntity?

    @Query("SELECT * FROM flag_records WHERE dateKey = :dateKey AND branchId = :branchId LIMIT 1")
    suspend fun getFlagRecord(dateKey: String, branchId: String): FlagRecordEntity?

    @Query("SELECT * FROM day_records")
    suspend fun getAllDays(): List<DayRecordEntity>

    @Query("SELECT * FROM periodic_records")
    suspend fun getAllPeriodics(): List<PeriodicRecordEntity>

    @Query("SELECT * FROM flag_records")
    suspend fun getAllFlags(): List<FlagRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDay(entity: DayRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDays(entities: List<DayRecordEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPeriodic(entity: PeriodicRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPeriodics(entities: List<PeriodicRecordEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFlag(entity: FlagRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFlags(entities: List<FlagRecordEntity>)
}

@Database(
    entities = [
        DayRecordEntity::class,
        PeriodicRecordEntity::class,
        FlagRecordEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class FirozaDatabase : RoomDatabase() {
    abstract fun firozaDao(): FirozaDao

    companion object {
        @Volatile
        private var INSTANCE: FirozaDatabase? = null

        fun getInstance(context: Context): FirozaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FirozaDatabase::class.java,
                    "firoza_checklist.db",
                ).build().also { INSTANCE = it }
            }
        }
    }
}
