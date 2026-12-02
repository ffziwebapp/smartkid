package com.smartkid.app.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import com.smartkid.app.data.repository.AlarmSync
import com.smartkid.app.data.repository.ScheduleRepository
import com.smartkid.app.domain.logic.ScheduleRules
import com.smartkid.app.domain.model.ScheduleItem
import com.smartkid.app.domain.model.TaskStatus
import java.time.LocalDate
import java.time.ZonedDateTime

/**
 * Menjadwalkan notifikasi dengan AlarmManager.
 * - Alarm presisi (setExactAndAllowWhileIdle) bila diizinkan sistem.
 * - Cadangan: setAndAllowWhileIdle (bisa terlambat beberapa menit) bila izin alarm presisi tidak ada.
 * Satu alarm "utama" per jadwal (kemunculan berikutnya), plus alarm pengingat ulang dan tunda.
 */
class AlarmScheduler(
    private val context: Context,
    private val repo: ScheduleRepository,
) : AlarmSync {

    private val alarmManager: AlarmManager = context.getSystemService(AlarmManager::class.java)

    fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < 31 || alarmManager.canScheduleExactAlarms()

    // ---------- AlarmSync ----------

    override suspend fun onScheduleChanged(scheduleId: Long) {
        val item = repo.getById(scheduleId) ?: return
        cancelAllFor(scheduleId)
        scheduleMain(item)
    }

    override suspend fun onScheduleRemoved(scheduleId: Long) {
        cancelAllFor(scheduleId)
        NotificationHelper.cancel(context, scheduleId)
    }

    override suspend fun onStatusChanged(scheduleId: Long, epochDay: Long, status: TaskStatus) {
        // Status berubah -> hentikan pengingat ulang & tunda untuk kemunculan ini.
        cancel(pendingIntent(TYPE_FOLLOWUP, scheduleId, epochDay, 0, create = false))
        if (status != TaskStatus.SNOOZED) {
            cancel(pendingIntent(TYPE_SNOOZE, scheduleId, epochDay, 0, create = false))
        }
        if (status == TaskStatus.DONE || status == TaskStatus.SKIPPED || status == TaskStatus.SNOOZED) {
            NotificationHelper.cancel(context, scheduleId)
        }
        // Hitung ulang alarm utama (melewati kemunculan yang sudah selesai/dilewati).
        repo.getById(scheduleId)?.let { scheduleMain(it) }
    }

    // ---------- Penjadwalan ----------

    suspend fun rescheduleAll() {
        val items = repo.getActive()
        items.forEach { item ->
            cancel(pendingIntent(TYPE_MAIN, item.id, 0, 0, create = false))
            scheduleMain(item)
        }
        Log.i(TAG, "rescheduleAll: ${items.size} jadwal")
    }

    suspend fun scheduleMain(item: ScheduleItem, now: ZonedDateTime = ZonedDateTime.now()) {
        val today = now.toLocalDate().toEpochDay()
        val closedDays = repo.getLogsBetween(today - 1, today + 31)
            .filter { it.scheduleId == item.id && (it.status == TaskStatus.DONE || it.status == TaskStatus.SKIPPED) }
            .map { it.epochDay }.toSet()
        val next = ScheduleRules.nextTrigger(item, now, isClosed = { it in closedDays })
        val pi = pendingIntent(TYPE_MAIN, item.id, next?.first ?: 0, 0, create = true)!!
        if (next == null) {
            cancel(pi)
            return
        }
        setAlarm(next.second.toInstant().toEpochMilli(), pi)
    }

    fun scheduleFollowUp(item: ScheduleItem, epochDay: Long, index: Int, now: ZonedDateTime = ZonedDateTime.now()) {
        val interval = item.priority.followUpIntervalMinutes
        if (index > item.priority.maxFollowUps || interval <= 0) return
        val at = now.plusMinutes(interval.toLong())
        val end = ScheduleRules.endDateTime(item, epochDay, now.zone)
        if (!at.isBefore(end)) return // jangan mengingatkan setelah kegiatan berakhir
        val pi = pendingIntent(TYPE_FOLLOWUP, item.id, epochDay, index, create = true)!!
        setAlarm(at.toInstant().toEpochMilli(), pi)
    }

    fun scheduleSnooze(scheduleId: Long, epochDay: Long, minutes: Int = SNOOZE_MINUTES) {
        val at = System.currentTimeMillis() + minutes * 60_000L
        val pi = pendingIntent(TYPE_SNOOZE, scheduleId, epochDay, 0, create = true)!!
        setAlarm(at, pi)
    }

    fun scheduleTest(delaySeconds: Int = 60) {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_ALARM
            data = Uri.parse("smartkid://alarm/$TYPE_TEST/0")
            putExtra(EXTRA_TYPE, TYPE_TEST)
        }
        val pi = PendingIntent.getBroadcast(
            context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        setAlarm(System.currentTimeMillis() + delaySeconds * 1000L, pi)
    }

    private fun setAlarm(triggerAtMillis: Long, pi: PendingIntent) {
        try {
            if (canScheduleExact()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Alarm presisi ditolak, memakai cadangan", e)
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }
    }

    private fun cancel(pi: PendingIntent?) {
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }

    private fun cancelAllFor(scheduleId: Long) {
        cancel(pendingIntent(TYPE_MAIN, scheduleId, 0, 0, create = false))
        val today = LocalDate.now().toEpochDay()
        for (d in (today - 1)..(today + 1)) {
            cancel(pendingIntent(TYPE_FOLLOWUP, scheduleId, d, 0, create = false))
            cancel(pendingIntent(TYPE_SNOOZE, scheduleId, d, 0, create = false))
        }
    }

    /**
     * PendingIntent dibedakan oleh URI data. Alarm utama hanya satu per jadwal (URI tanpa tanggal),
     * pengingat ulang & tunda dibedakan per tanggal kemunculan. Index pengingat dikirim lewat extra.
     */
    private fun pendingIntent(
        type: String, scheduleId: Long, epochDay: Long, index: Int, create: Boolean,
    ): PendingIntent? {
        val uri = if (type == TYPE_MAIN) "smartkid://alarm/$type/$scheduleId"
        else "smartkid://alarm/$type/$scheduleId/$epochDay"
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_ALARM
            data = Uri.parse(uri)
            putExtra(EXTRA_TYPE, type)
            putExtra(EXTRA_SCHEDULE_ID, scheduleId)
            putExtra(EXTRA_EPOCH_DAY, epochDay)
            putExtra(EXTRA_INDEX, index)
        }
        val flags = PendingIntent.FLAG_IMMUTABLE or
            if (create) PendingIntent.FLAG_UPDATE_CURRENT else PendingIntent.FLAG_NO_CREATE
        return PendingIntent.getBroadcast(context, scheduleId.toInt(), intent, flags)
    }

    companion object {
        private const val TAG = "SmartKidAlarm"
        const val ACTION_ALARM = "com.smartkid.app.ACTION_ALARM"
        const val EXTRA_TYPE = "type"
        const val EXTRA_SCHEDULE_ID = "schedule_id"
        const val EXTRA_EPOCH_DAY = "epoch_day"
        const val EXTRA_INDEX = "index"
        const val TYPE_MAIN = "main"
        const val TYPE_FOLLOWUP = "followup"
        const val TYPE_SNOOZE = "snooze"
        const val TYPE_TEST = "test"
        const val SNOOZE_MINUTES = 10
    }
}
