package com.smartkid.app.data.repository

import com.smartkid.app.data.local.AppreciationDao
import com.smartkid.app.data.local.AppreciationEntity
import com.smartkid.app.data.local.HabitDao
import com.smartkid.app.data.local.HabitEntity
import com.smartkid.app.data.local.HabitLogEntity
import com.smartkid.app.data.local.ScheduleDao
import com.smartkid.app.data.local.ScheduleEntity
import com.smartkid.app.data.local.SmartKidDatabase
import com.smartkid.app.data.local.TaskLogDao
import com.smartkid.app.data.local.TaskLogEntity
import com.smartkid.app.domain.logic.ScheduleTemplate
import com.smartkid.app.domain.logic.Templates
import com.smartkid.app.domain.model.Appreciation
import com.smartkid.app.domain.model.Category
import com.smartkid.app.domain.model.Habit
import com.smartkid.app.domain.model.Priority
import com.smartkid.app.domain.model.RepeatType
import com.smartkid.app.domain.model.ScheduleItem
import com.smartkid.app.domain.model.TaskLog
import com.smartkid.app.domain.model.TaskStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Antarmuka agar repository bisa memberi tahu sistem alarm tanpa bergantung langsung pada Android. */
interface AlarmSync {
    suspend fun onScheduleChanged(scheduleId: Long)
    suspend fun onScheduleRemoved(scheduleId: Long)
    suspend fun onStatusChanged(scheduleId: Long, epochDay: Long, status: TaskStatus)
}

fun ScheduleEntity.toDomain() = ScheduleItem(
    id = id, title = title, category = Category.fromName(category), description = description,
    priority = Priority.fromName(priority), startMinute = startMinute, endMinute = endMinute,
    repeatType = RepeatType.fromName(repeatType), daysMask = daysMask, dateEpochDay = dateEpochDay,
    notifyEnabled = notifyEnabled, remindBeforeMinutes = remindBeforeMinutes,
    createdEpochDay = createdEpochDay, deletedEpochDay = deletedEpochDay,
)

fun ScheduleItem.toEntity() = ScheduleEntity(
    id = id, title = title, category = category.name, description = description,
    priority = priority.name, startMinute = startMinute, endMinute = endMinute,
    repeatType = repeatType.name, daysMask = daysMask, dateEpochDay = dateEpochDay,
    notifyEnabled = notifyEnabled, remindBeforeMinutes = remindBeforeMinutes,
    createdEpochDay = createdEpochDay, deletedEpochDay = deletedEpochDay,
)

fun TaskLogEntity.toDomain() = TaskLog(scheduleId, epochDay, TaskStatus.fromName(status), updatedAtMillis, snoozeCount)

class ScheduleRepository(
    private val scheduleDao: ScheduleDao,
    private val logDao: TaskLogDao,
    var alarmSync: AlarmSync? = null,
) {
    val activeSchedules: Flow<List<ScheduleItem>> = scheduleDao.observeActive().map { l -> l.map { it.toDomain() } }
    val allSchedules: Flow<List<ScheduleItem>> = scheduleDao.observeAll().map { l -> l.map { it.toDomain() } }
    val totalDone: Flow<Int> = logDao.observeTotalDone()

    fun logsBetween(from: Long, to: Long): Flow<List<TaskLog>> =
        logDao.observeRange(from, to).map { l -> l.map { it.toDomain() } }

    suspend fun getLogsBetween(from: Long, to: Long): List<TaskLog> = logDao.getRange(from, to).map { it.toDomain() }
    suspend fun getAll(): List<ScheduleItem> = scheduleDao.getAll().map { it.toDomain() }
    suspend fun getActive(): List<ScheduleItem> = scheduleDao.getActive().map { it.toDomain() }
    suspend fun getById(id: Long): ScheduleItem? = scheduleDao.getById(id)?.toDomain()
    suspend fun getLog(scheduleId: Long, epochDay: Long): TaskLog? = logDao.get(scheduleId, epochDay)?.toDomain()

    suspend fun save(item: ScheduleItem): Long {
        val id = if (item.id == 0L) scheduleDao.insert(item.toEntity()) else {
            scheduleDao.update(item.toEntity()); item.id
        }
        alarmSync?.onScheduleChanged(id)
        return id
    }

    suspend fun delete(id: Long, todayEpochDay: Long = LocalDate.now().toEpochDay()) {
        scheduleDao.softDelete(id, todayEpochDay)
        alarmSync?.onScheduleRemoved(id)
    }

    suspend fun applyTemplate(template: ScheduleTemplate, todayEpochDay: Long = LocalDate.now().toEpochDay()) {
        val ids = scheduleDao.insertAll(Templates.build(template, todayEpochDay).map { it.toEntity() })
        ids.forEach { alarmSync?.onScheduleChanged(it) }
    }

    /** Hapus semua jadwal aktif (soft delete) — dipakai sebelum mengganti dengan template baru. */
    suspend fun clearActive(todayEpochDay: Long = LocalDate.now().toEpochDay()) {
        scheduleDao.getActive().forEach {
            scheduleDao.softDelete(it.id, todayEpochDay)
            alarmSync?.onScheduleRemoved(it.id)
        }
    }

    suspend fun isEmpty(): Boolean = scheduleDao.count() == 0

    suspend fun setStatus(
        scheduleId: Long,
        epochDay: Long,
        status: TaskStatus,
        nowMillis: Long = System.currentTimeMillis(),
    ) {
        if (status == TaskStatus.PENDING) {
            logDao.delete(scheduleId, epochDay)
        } else {
            val prev = logDao.get(scheduleId, epochDay)
            val snoozes = (prev?.snoozeCount ?: 0) + if (status == TaskStatus.SNOOZED) 1 else 0
            logDao.upsert(TaskLogEntity(scheduleId, epochDay, status.name, nowMillis, snoozes))
        }
        alarmSync?.onStatusChanged(scheduleId, epochDay, status)
    }
}

class HabitRepository(private val dao: HabitDao) {
    val habits: Flow<List<Habit>> = dao.observeAll().map { l ->
        l.map { Habit(it.id, it.name, it.emoji, it.isActive, it.sortOrder) }
    }

    fun logsBetween(from: Long, to: Long): Flow<List<HabitLogEntity>> = dao.observeLogs(from, to)

    suspend fun seedDefaultsIfEmpty() {
        if (dao.count() == 0) {
            dao.insertAll(Templates.defaultHabits.map { HabitEntity(0, it.name, it.emoji, true, it.sortOrder) })
        }
    }

    suspend fun toggle(habitId: Long, epochDay: Long) {
        if (dao.logExists(habitId, epochDay) > 0) dao.deleteLog(habitId, epochDay)
        else dao.insertLog(HabitLogEntity(habitId, epochDay))
    }

    suspend fun add(name: String, emoji: String, sortOrder: Int) {
        dao.insert(HabitEntity(0, name.trim().take(40), emoji.ifBlank { "⭐" }, true, sortOrder))
    }

    suspend fun setActive(habit: Habit, active: Boolean) {
        dao.update(HabitEntity(habit.id, habit.name, habit.emoji, active, habit.sortOrder))
    }

    suspend fun delete(id: Long) = dao.delete(id)
}

class AppreciationRepository(private val dao: AppreciationDao) {
    val all: Flow<List<Appreciation>> = dao.observeAll().map { l ->
        l.map { Appreciation(it.id, it.message, it.createdAtMillis, it.seen) }
    }

    suspend fun send(message: String) {
        dao.insert(AppreciationEntity(0, message.trim().take(300), System.currentTimeMillis(), false))
    }

    suspend fun markAllSeen() = dao.markAllSeen()
    suspend fun delete(id: Long) = dao.delete(id)
}

class DataWiper(private val db: SmartKidDatabase, private val settings: SettingsRepository) {
    suspend fun wipeAll() {
        withContext(Dispatchers.IO) { db.clearAllTables() }
        settings.clearAll()
    }
}
