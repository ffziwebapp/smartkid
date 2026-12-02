package com.smartkid.app.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "schedules")
data class ScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String,
    val description: String,
    val priority: String,
    val startMinute: Int,
    val endMinute: Int,
    val repeatType: String,
    val daysMask: Int,
    val dateEpochDay: Long?,
    val notifyEnabled: Boolean,
    val remindBeforeMinutes: Int,
    val createdEpochDay: Long,
    val deletedEpochDay: Long?,
)

@Entity(
    tableName = "task_logs",
    primaryKeys = ["scheduleId", "epochDay"],
    foreignKeys = [ForeignKey(
        entity = ScheduleEntity::class,
        parentColumns = ["id"],
        childColumns = ["scheduleId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("epochDay")],
)
data class TaskLogEntity(
    val scheduleId: Long,
    val epochDay: Long,
    val status: String,
    val updatedAtMillis: Long,
    val snoozeCount: Int,
)

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val emoji: String,
    val isActive: Boolean,
    val sortOrder: Int,
)

@Entity(
    tableName = "habit_logs",
    primaryKeys = ["habitId", "epochDay"],
    foreignKeys = [ForeignKey(
        entity = HabitEntity::class,
        parentColumns = ["id"],
        childColumns = ["habitId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("epochDay")],
)
data class HabitLogEntity(
    val habitId: Long,
    val epochDay: Long,
)

@Entity(tableName = "appreciations")
data class AppreciationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val message: String,
    val createdAtMillis: Long,
    val seen: Boolean,
)

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedules WHERE deletedEpochDay IS NULL ORDER BY startMinute, endMinute")
    fun observeActive(): Flow<List<ScheduleEntity>>

    /** Termasuk yang sudah dihapus, untuk perhitungan riwayat/laporan. */
    @Query("SELECT * FROM schedules")
    fun observeAll(): Flow<List<ScheduleEntity>>

    @Query("SELECT * FROM schedules")
    suspend fun getAll(): List<ScheduleEntity>

    @Query("SELECT * FROM schedules WHERE deletedEpochDay IS NULL")
    suspend fun getActive(): List<ScheduleEntity>

    @Query("SELECT * FROM schedules WHERE id = :id")
    suspend fun getById(id: Long): ScheduleEntity?

    @Insert
    suspend fun insert(entity: ScheduleEntity): Long

    @Insert
    suspend fun insertAll(entities: List<ScheduleEntity>): List<Long>

    @Update
    suspend fun update(entity: ScheduleEntity)

    @Query("UPDATE schedules SET deletedEpochDay = :epochDay WHERE id = :id")
    suspend fun softDelete(id: Long, epochDay: Long)

    @Query("SELECT COUNT(*) FROM schedules")
    suspend fun count(): Int
}

@Dao
interface TaskLogDao {
    @Query("SELECT * FROM task_logs WHERE epochDay BETWEEN :from AND :to")
    fun observeRange(from: Long, to: Long): Flow<List<TaskLogEntity>>

    @Query("SELECT * FROM task_logs WHERE epochDay BETWEEN :from AND :to")
    suspend fun getRange(from: Long, to: Long): List<TaskLogEntity>

    @Query("SELECT * FROM task_logs WHERE scheduleId = :scheduleId AND epochDay = :epochDay")
    suspend fun get(scheduleId: Long, epochDay: Long): TaskLogEntity?

    @Upsert
    suspend fun upsert(entity: TaskLogEntity)

    @Query("DELETE FROM task_logs WHERE scheduleId = :scheduleId AND epochDay = :epochDay")
    suspend fun delete(scheduleId: Long, epochDay: Long)

    @Query("SELECT COUNT(*) FROM task_logs WHERE status = 'DONE'")
    fun observeTotalDone(): Flow<Int>
}

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<HabitEntity>>

    @Insert
    suspend fun insertAll(entities: List<HabitEntity>)

    @Insert
    suspend fun insert(entity: HabitEntity): Long

    @Update
    suspend fun update(entity: HabitEntity)

    @Query("DELETE FROM habits WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT COUNT(*) FROM habits")
    suspend fun count(): Int

    @Query("SELECT * FROM habit_logs WHERE epochDay BETWEEN :from AND :to")
    fun observeLogs(from: Long, to: Long): Flow<List<HabitLogEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLog(entity: HabitLogEntity)

    @Query("DELETE FROM habit_logs WHERE habitId = :habitId AND epochDay = :epochDay")
    suspend fun deleteLog(habitId: Long, epochDay: Long)

    @Query("SELECT COUNT(*) FROM habit_logs WHERE habitId = :habitId AND epochDay = :epochDay")
    suspend fun logExists(habitId: Long, epochDay: Long): Int
}

@Dao
interface AppreciationDao {
    @Query("SELECT * FROM appreciations ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<AppreciationEntity>>

    @Insert
    suspend fun insert(entity: AppreciationEntity)

    @Query("UPDATE appreciations SET seen = 1 WHERE seen = 0")
    suspend fun markAllSeen()

    @Query("DELETE FROM appreciations WHERE id = :id")
    suspend fun delete(id: Long)
}

@Database(
    entities = [
        ScheduleEntity::class,
        TaskLogEntity::class,
        HabitEntity::class,
        HabitLogEntity::class,
        AppreciationEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class SmartKidDatabase : RoomDatabase() {
    abstract fun scheduleDao(): ScheduleDao
    abstract fun taskLogDao(): TaskLogDao
    abstract fun habitDao(): HabitDao
    abstract fun appreciationDao(): AppreciationDao

    companion object {
        fun create(context: Context): SmartKidDatabase =
            Room.databaseBuilder(context, SmartKidDatabase::class.java, "smartkid.db").build()
    }
}
