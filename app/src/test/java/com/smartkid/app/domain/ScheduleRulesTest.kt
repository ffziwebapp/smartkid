package com.smartkid.app.domain

import com.smartkid.app.domain.logic.ScheduleRules
import com.smartkid.app.domain.model.Category
import com.smartkid.app.domain.model.DaysMask
import com.smartkid.app.domain.model.Priority
import com.smartkid.app.domain.model.RepeatType
import com.smartkid.app.domain.model.ScheduleItem
import com.smartkid.app.domain.model.TaskLog
import com.smartkid.app.domain.model.TaskStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class ScheduleRulesTest {
    private val zone = ZoneId.of("Asia/Jakarta")
    // 2026-12-07 adalah hari Senin
    private val monday = LocalDate.of(2026, 12, 7)

    private fun item(
        id: Long = 1,
        start: Int = 16 * 60,
        end: Int = 17 * 60,
        repeat: RepeatType = RepeatType.WEEKLY,
        mask: Int = DaysMask.WEEKDAYS,
        date: Long? = null,
        notify: Boolean = true,
        before: Int = 0,
        created: Long = monday.minusDays(30).toEpochDay(),
        deleted: Long? = null,
    ) = ScheduleItem(
        id = id, title = "Matematika", category = Category.MATEMATIKA, priority = Priority.HIGH,
        startMinute = start, endMinute = end, repeatType = repeat, daysMask = mask, dateEpochDay = date,
        notifyEnabled = notify, remindBeforeMinutes = before, createdEpochDay = created, deletedEpochDay = deleted,
    )

    @Test fun weeklyWeekdaysOccursMondayNotSaturday() {
        val i = item()
        assertTrue(ScheduleRules.occursOn(i, monday))
        assertTrue(ScheduleRules.occursOn(i, monday.plusDays(4))) // Jumat
        assertFalse(ScheduleRules.occursOn(i, monday.plusDays(5))) // Sabtu
        assertFalse(ScheduleRules.occursOn(i, monday.plusDays(6))) // Minggu
    }

    @Test fun oneTimeOccursOnlyOnItsDate() {
        val i = item(repeat = RepeatType.NONE, date = monday.plusDays(2).toEpochDay())
        assertFalse(ScheduleRules.occursOn(i, monday))
        assertTrue(ScheduleRules.occursOn(i, monday.plusDays(2)))
    }

    @Test fun repeatingNotBeforeCreatedAndNotAfterDeleted() {
        val i = item(repeat = RepeatType.DAILY, created = monday.toEpochDay(), deleted = monday.plusDays(3).toEpochDay())
        assertFalse(ScheduleRules.occursOn(i, monday.minusDays(1)))
        assertTrue(ScheduleRules.occursOn(i, monday))
        assertTrue(ScheduleRules.occursOn(i, monday.plusDays(2)))
        assertFalse(ScheduleRules.occursOn(i, monday.plusDays(3)))
    }

    @Test fun nextTriggerSameDayWhenBeforeStart() {
        val now = LocalDateTime.of(monday, java.time.LocalTime.of(15, 30)).atZone(zone)
        val next = ScheduleRules.nextTrigger(item(), now)
        assertNotNull(next)
        assertEquals(monday.toEpochDay(), next!!.first)
        assertEquals(16, next.second.hour)
        assertEquals(0, next.second.minute)
    }

    @Test fun nextTriggerMovesToNextOccurrenceAfterStart() {
        val now = LocalDateTime.of(monday, java.time.LocalTime.of(16, 0)).atZone(zone)
        val next = ScheduleRules.nextTrigger(item(), now)!!
        assertEquals(monday.plusDays(1).toEpochDay(), next.first)
    }

    @Test fun nextTriggerSkipsWeekend() {
        val friday = monday.plusDays(4)
        val now = LocalDateTime.of(friday, java.time.LocalTime.of(18, 0)).atZone(zone)
        val next = ScheduleRules.nextTrigger(item(), now)!!
        assertEquals(monday.plusDays(7).toEpochDay(), next.first) // Senin berikutnya
    }

    @Test fun nextTriggerSkipsClosedOccurrence() {
        val now = LocalDateTime.of(monday, java.time.LocalTime.of(10, 0)).atZone(zone)
        val next = ScheduleRules.nextTrigger(item(), now, isClosed = { it == monday.toEpochDay() })!!
        assertEquals(monday.plusDays(1).toEpochDay(), next.first)
    }

    @Test fun remindBeforeShiftsTrigger() {
        val now = LocalDateTime.of(monday, java.time.LocalTime.of(10, 0)).atZone(zone)
        val next = ScheduleRules.nextTrigger(item(before = 10), now)!!
        assertEquals(15, next.second.hour)
        assertEquals(50, next.second.minute)
    }

    @Test fun remindBeforeCanCrossMidnight() {
        // Jadwal Selasa 00:05, diingatkan 10 menit sebelum -> Senin 23:55
        val i = item(start = 5, end = 30, mask = DaysMask.bit(java.time.DayOfWeek.TUESDAY), before = 10)
        val now = LocalDateTime.of(monday, java.time.LocalTime.of(22, 0)).atZone(zone)
        val next = ScheduleRules.nextTrigger(i, now)!!
        assertEquals(monday.plusDays(1).toEpochDay(), next.first)
        assertEquals(monday, next.second.toLocalDate())
        assertEquals(23, next.second.hour)
        assertEquals(55, next.second.minute)
    }

    @Test fun noTriggerWhenNotifyOffOrPastOneTime() {
        val now = LocalDateTime.of(monday, java.time.LocalTime.of(10, 0)).atZone(zone)
        assertNull(ScheduleRules.nextTrigger(item(notify = false), now))
        val past = item(repeat = RepeatType.NONE, date = monday.minusDays(1).toEpochDay())
        assertNull(ScheduleRules.nextTrigger(past, now))
        val emptyMask = item(mask = 0)
        assertNull(ScheduleRules.nextTrigger(emptyMask, now))
    }

    @Test fun occurrencesSortedAndMergedWithLogs() {
        val a = item(id = 1, start = 17 * 60, end = 18 * 60)
        val b = item(id = 2, start = 5 * 60, end = 6 * 60)
        val logs = listOf(TaskLog(1, monday.toEpochDay(), TaskStatus.DONE, 0L))
        val occ = ScheduleRules.occurrencesFor(monday, listOf(a, b), logs)
        assertEquals(listOf(2L, 1L), occ.map { it.item.id })
        assertEquals(TaskStatus.PENDING, occ[0].status)
        assertEquals(TaskStatus.DONE, occ[1].status)
    }

    @Test fun endDateTimeHandlesOvernight() {
        val i = item(start = 23 * 60, end = 30)
        val end = ScheduleRules.endDateTime(i, monday.toEpochDay(), zone)
        assertEquals(monday.plusDays(1), end.toLocalDate())
        assertEquals(0, end.hour)
        assertEquals(30, end.minute)
        assertEquals(90, i.durationMinutes)
    }

    @Test fun formatting() {
        assertEquals("05.00", ScheduleRules.formatMinute(300))
        assertEquals("20.15", ScheduleRules.formatMinute(20 * 60 + 15))
    }
}
