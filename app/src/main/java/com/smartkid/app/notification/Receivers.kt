package com.smartkid.app.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.smartkid.app.SmartKidApp
import com.smartkid.app.domain.logic.ScheduleRules
import com.smartkid.app.domain.model.TaskStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

private const val TAG = "SmartKidReceiver"

/** Menjalankan pekerjaan suspend di receiver tanpa memblokir thread utama. */
private fun BroadcastReceiver.runAsync(block: suspend () -> Unit) {
    val pending = goAsync()
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
        try {
            block()
        } catch (e: Exception) {
            Log.e(TAG, "Gagal memproses broadcast", e)
        } finally {
            pending.finish()
        }
    }
}

private val Context.container get() = (applicationContext as SmartKidApp).container

/** Dipanggil AlarmManager pada waktu jadwal, pengingat ulang, atau setelah ditunda. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != AlarmScheduler.ACTION_ALARM) return
        val type = intent.getStringExtra(AlarmScheduler.EXTRA_TYPE) ?: return
        if (type == AlarmScheduler.TYPE_TEST) {
            NotificationHelper.showTest(context)
            return
        }
        val scheduleId = intent.getLongExtra(AlarmScheduler.EXTRA_SCHEDULE_ID, -1)
        val epochDay = intent.getLongExtra(AlarmScheduler.EXTRA_EPOCH_DAY, -1)
        val index = intent.getIntExtra(AlarmScheduler.EXTRA_INDEX, 0)
        if (scheduleId < 0) return
        Log.i(TAG, "Alarm diterima: type=$type id=$scheduleId day=$epochDay index=$index")

        runAsync {
            val c = context.container
            val repo = c.scheduleRepository
            val scheduler = c.alarmScheduler
            val item = repo.getById(scheduleId) ?: return@runAsync
            val now = ZonedDateTime.now()

            if (item.isDeleted || !item.notifyEnabled) return@runAsync

            val log = repo.getLog(scheduleId, epochDay)
            val closed = log?.status == TaskStatus.DONE || log?.status == TaskStatus.SKIPPED
            val ended = !now.isBefore(ScheduleRules.endDateTime(item, epochDay, now.zone))
            Log.i(TAG, "Proses alarm '${item.title}': closed=$closed ended=$ended")

            when (type) {
                AlarmScheduler.TYPE_MAIN -> {
                    if (!closed && !ended) {
                        NotificationHelper.showSchedule(context, item, epochDay, 0, log?.snoozeCount ?: 0, false)
                        scheduler.scheduleFollowUp(item, epochDay, 1, now)
                    }
                    // Jadwalkan kemunculan berikutnya.
                    scheduler.scheduleMain(item, now)
                }
                AlarmScheduler.TYPE_FOLLOWUP -> {
                    if (!closed && !ended && log?.status != TaskStatus.SNOOZED) {
                        NotificationHelper.showSchedule(context, item, epochDay, index, log?.snoozeCount ?: 0, false)
                        scheduler.scheduleFollowUp(item, epochDay, index + 1, now)
                    }
                }
                AlarmScheduler.TYPE_SNOOZE -> {
                    if (!closed && !ended) {
                        NotificationHelper.showSchedule(context, item, epochDay, 0, log?.snoozeCount ?: 0, true)
                    }
                }
            }
        }
    }
}

/** Tombol pada notifikasi: Selesai / Tunda 10 Menit / Lewati. */
class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val scheduleId = intent.getLongExtra(AlarmScheduler.EXTRA_SCHEDULE_ID, -1)
        val epochDay = intent.getLongExtra(AlarmScheduler.EXTRA_EPOCH_DAY, -1)
        if (scheduleId < 0 || epochDay < 0) return
        NotificationHelper.cancel(context, scheduleId)
        runAsync {
            val c = context.container
            when (intent.action) {
                ACTION_DONE -> c.scheduleRepository.setStatus(scheduleId, epochDay, TaskStatus.DONE)
                ACTION_SKIP -> c.scheduleRepository.setStatus(scheduleId, epochDay, TaskStatus.SKIPPED)
                ACTION_SNOOZE -> {
                    c.scheduleRepository.setStatus(scheduleId, epochDay, TaskStatus.SNOOZED)
                    c.alarmScheduler.scheduleSnooze(scheduleId, epochDay)
                }
            }
        }
    }

    companion object {
        const val ACTION_DONE = "com.smartkid.app.ACTION_DONE"
        const val ACTION_SNOOZE = "com.smartkid.app.ACTION_SNOOZE"
        const val ACTION_SKIP = "com.smartkid.app.ACTION_SKIP"
    }
}

/**
 * Menjadwalkan ulang semua alarm setelah HP restart, aplikasi diperbarui,
 * jam/tanggal/zona waktu diubah, atau izin alarm presisi berubah.
 */
class SystemEventReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Log.i(TAG, "SystemEvent: ${intent.action}")
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON",
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
            -> runAsync {
                NotificationHelper.createChannels(context)
                context.container.alarmScheduler.rescheduleAll()
                RescheduleWorker.enqueue(context)
            }
        }
    }
}

/** Jaring pengaman: setiap 6 jam memastikan alarm masih terpasang (tidak perlu presisi). */
class RescheduleWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        applicationContext.container.alarmScheduler.rescheduleAll()
        return Result.success()
    }

    companion object {
        private const val NAME = "smartkid_reschedule"
        fun enqueue(context: Context) {
            val req = PeriodicWorkRequestBuilder<RescheduleWorker>(6, TimeUnit.HOURS).build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}
