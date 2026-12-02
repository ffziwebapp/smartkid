package com.smartkid.app.domain.logic

import com.smartkid.app.domain.model.DaysMask
import com.smartkid.app.domain.model.Occurrence
import com.smartkid.app.domain.model.RepeatType
import com.smartkid.app.domain.model.ScheduleItem
import com.smartkid.app.domain.model.TaskLog
import com.smartkid.app.domain.model.TaskStatus
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** Aturan murni (tanpa Android) untuk kemunculan jadwal dan waktu alarm. Diuji dengan unit test. */
object ScheduleRules {

    fun occursOn(item: ScheduleItem, date: LocalDate): Boolean {
        val day = date.toEpochDay()
        if (day < item.createdEpochDay && item.repeatType != RepeatType.NONE) return false
        item.deletedEpochDay?.let { if (day >= it) return false }
        return when (item.repeatType) {
            RepeatType.NONE -> item.dateEpochDay == day
            RepeatType.DAILY -> item.dateEpochDay?.let { day >= it } ?: true
            RepeatType.WEEKLY -> (item.dateEpochDay?.let { day >= it } ?: true) &&
                DaysMask.contains(item.daysMask, date.dayOfWeek)
        }
    }

    /** Semua kemunculan pada tanggal tertentu, urut jam mulai, digabung dengan log status. */
    fun occurrencesFor(
        date: LocalDate,
        items: List<ScheduleItem>,
        logs: List<TaskLog>,
    ): List<Occurrence> {
        val day = date.toEpochDay()
        val logMap = logs.filter { it.epochDay == day }.associateBy { it.scheduleId }
        return items.filter { occursOn(it, date) }
            .sortedWith(compareBy({ it.startMinute }, { it.endMinute }, { it.id }))
            .map { item ->
                val log = logMap[item.id]
                Occurrence(
                    item = item,
                    epochDay = day,
                    status = log?.status ?: TaskStatus.PENDING,
                    completedAtMillis = log?.updatedAtMillis?.takeIf { log.status == TaskStatus.DONE },
                    snoozeCount = log?.snoozeCount ?: 0,
                )
            }
    }

    /** Waktu notifikasi utama untuk kemunculan pada [date]. */
    fun triggerDateTime(item: ScheduleItem, date: LocalDate): LocalDateTime {
        val start = date.atTime(LocalTime.of(item.startMinute / 60, item.startMinute % 60))
        return start.minusMinutes(item.remindBeforeMinutes.toLong())
    }

    /**
     * Kemunculan berikutnya yang notifikasinya jatuh SETELAH [now].
     * [isClosed] mengembalikan true bila kemunculan pada epochDay itu sudah selesai/dilewati,
     * sehingga tidak perlu diingatkan lagi.
     * Mengembalikan pasangan (epochDay kemunculan, waktu trigger) atau null.
     */
    fun nextTrigger(
        item: ScheduleItem,
        now: ZonedDateTime,
        isClosed: (Long) -> Boolean = { false },
        searchDays: Int = 400,
    ): Pair<Long, ZonedDateTime>? {
        if (!item.notifyEnabled || item.isDeleted) return null
        val zone: ZoneId = now.zone
        // Mulai dari kemarin: pengingat 'X menit sebelum' untuk jadwal 00:05 bisa jatuh di hari sebelumnya.
        var date = now.toLocalDate().minusDays(1)
        repeat(searchDays + 2) {
            if (occursOn(item, date) && !isClosed(date.toEpochDay())) {
                val trigger = triggerDateTime(item, date).atZone(zone)
                if (trigger.isAfter(now)) return date.toEpochDay() to trigger
            }
            date = date.plusDays(1)
            if (item.repeatType == RepeatType.NONE && item.dateEpochDay != null &&
                date.toEpochDay() > item.dateEpochDay
            ) return null
        }
        return null
    }

    /** Akhir kemunculan (dipakai untuk menghentikan pengingat ulang setelah kegiatan berakhir). */
    fun endDateTime(item: ScheduleItem, epochDay: Long, zone: ZoneId): ZonedDateTime {
        val date = LocalDate.ofEpochDay(epochDay)
        val endDay = if (item.endMinute <= item.startMinute) date.plusDays(1) else date
        return endDay.atTime(LocalTime.of(item.endMinute / 60 % 24, item.endMinute % 60)).atZone(zone)
    }

    fun formatMinute(minute: Int): String = "%02d.%02d".format((minute / 60) % 24, minute % 60)

    fun formatRange(item: ScheduleItem): String =
        "${formatMinute(item.startMinute)}–${formatMinute(item.endMinute)}"
}
