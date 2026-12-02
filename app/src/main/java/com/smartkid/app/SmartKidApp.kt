package com.smartkid.app

import android.app.Application
import android.content.Context
import com.smartkid.app.data.local.SmartKidDatabase
import com.smartkid.app.data.repository.AppreciationRepository
import com.smartkid.app.data.repository.DataWiper
import com.smartkid.app.data.repository.HabitRepository
import com.smartkid.app.data.repository.ScheduleRepository
import com.smartkid.app.data.repository.SettingsRepository
import com.smartkid.app.domain.logic.ScheduleTemplate
import com.smartkid.app.notification.AlarmScheduler
import com.smartkid.app.notification.NotificationHelper
import com.smartkid.app.notification.RescheduleWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Dependency injection sederhana (manual) untuk seluruh aplikasi. */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val database: SmartKidDatabase = SmartKidDatabase.create(appContext)
    val settingsRepository = SettingsRepository(appContext)
    val scheduleRepository = ScheduleRepository(database.scheduleDao(), database.taskLogDao())
    val habitRepository = HabitRepository(database.habitDao())
    val appreciationRepository = AppreciationRepository(database.appreciationDao())
    val alarmScheduler = AlarmScheduler(appContext, scheduleRepository)
    val dataWiper = DataWiper(database, settingsRepository)
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        scheduleRepository.alarmSync = alarmScheduler
    }

    /** Isi data awal (contoh jadwal & kebiasaan) satu kali saat pertama dipakai. */
    suspend fun seedIfNeeded() {
        val s = settingsRepository.current()
        if (!s.seeded) {
            if (scheduleRepository.isEmpty()) {
                scheduleRepository.applyTemplate(ScheduleTemplate.SCHOOL_DAY)
                scheduleRepository.applyTemplate(ScheduleTemplate.HOLIDAY)
            }
            habitRepository.seedDefaultsIfEmpty()
            settingsRepository.setSeeded()
        }
    }

    suspend fun wipeEverything() {
        scheduleRepository.getAll().forEach { alarmScheduler.onScheduleRemoved(it.id) }
        dataWiper.wipeAll()
    }
}

class SmartKidApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationHelper.createChannels(this)
        RescheduleWorker.enqueue(this)
        container.appScope.launch {
            container.seedIfNeeded()
            container.alarmScheduler.rescheduleAll()
        }
    }
}
