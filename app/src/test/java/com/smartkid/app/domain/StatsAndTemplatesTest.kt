package com.smartkid.app.domain

import com.smartkid.app.domain.logic.ReportFormatter
import com.smartkid.app.domain.logic.ScheduleTemplate
import com.smartkid.app.domain.logic.StatsCalculator
import com.smartkid.app.domain.logic.Templates
import com.smartkid.app.domain.model.Category
import com.smartkid.app.domain.model.DaysMask
import com.smartkid.app.domain.model.RepeatType
import com.smartkid.app.domain.model.ScheduleItem
import com.smartkid.app.domain.model.TaskLog
import com.smartkid.app.domain.model.TaskStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StatsAndTemplatesTest {
    private val monday = LocalDate.of(2026, 12, 7)

    private fun daily(id: Long, cat: Category, start: Int, end: Int) = ScheduleItem(
        id = id, title = "x$id", category = cat, startMinute = start, endMinute = end,
        repeatType = RepeatType.DAILY, createdEpochDay = monday.minusDays(60).toEpochDay(),
    )

    private val items = listOf(
        daily(1, Category.MATEMATIKA, 16 * 60, 17 * 60),       // 60 mnt belajar
        daily(2, Category.BAHASA_INGGRIS, 17 * 60, 17 * 60 + 30), // 30 mnt belajar
        daily(3, Category.OLAHRAGA, 18 * 60, 19 * 60),
    )

    private fun done(id: Long, d: LocalDate) = TaskLog(id, d.toEpochDay(), TaskStatus.DONE, 0L)

    @Test fun dayStatsCountsDoneAndStudyMinutes() {
        val logs = listOf(done(1, monday), done(3, monday), TaskLog(2, monday.toEpochDay(), TaskStatus.SKIPPED, 0L))
        val s = StatsCalculator.dayStats(monday, items, logs)
        assertEquals(3, s.total)
        assertEquals(2, s.done)
        assertEquals(1, s.skipped)
        assertEquals(60, s.studyMinutes) // olahraga tidak dihitung belajar
    }

    @Test fun streakCountsConsecutiveDisciplinedDays() {
        // 3 hari terakhir (kemarin, 2 hari lalu, 3 hari lalu) semua selesai; 4 hari lalu tidak.
        val logs = (1..3).flatMap { back -> items.map { done(it.id, monday.minusDays(back.toLong())) } }
        assertEquals(3, StatsCalculator.disciplineStreak(monday, items, logs))
        // Hari ini juga selesai -> 4
        val withToday = logs + items.map { done(it.id, monday) }
        assertEquals(4, StatsCalculator.disciplineStreak(monday, items, withToday))
    }

    @Test fun streakThresholdIs70Percent() {
        // 2 dari 3 = 66% -> tidak disiplin
        val logs = listOf(done(1, monday.minusDays(1)), done(2, monday.minusDays(1)))
        assertEquals(0, StatsCalculator.disciplineStreak(monday, items, logs))
    }

    @Test fun habitStreak() {
        val days = setOf(monday.toEpochDay() - 1, monday.toEpochDay() - 2, monday.toEpochDay() - 4)
        assertEquals(2, StatsCalculator.habitStreak(days, monday))
        assertEquals(3, StatsCalculator.habitStreak(days + monday.toEpochDay(), monday))
    }

    @Test fun periodSummaryAndReport() {
        val logs = items.map { done(it.id, monday) }
        val p = StatsCalculator.period(monday.minusDays(6), monday, items, logs)
        assertEquals(21, p.total)
        assertEquals(3, p.done)
        assertEquals(1, p.disciplinedDays)
        val text = ReportFormatter.build("Mingguan", "Raka", p, 1, 120)
        assertTrue(text.contains("Raka"))
        assertTrue(text.contains("3/21"))
    }

    @Test fun formatMinutes() {
        assertEquals("45 mnt", StatsCalculator.formatMinutes(45))
        assertEquals("2 jam", StatsCalculator.formatMinutes(120))
        assertEquals("1 j 30 m", StatsCalculator.formatMinutes(90))
    }

    @Test fun schoolTemplateMatchesSpecification() {
        val t = Templates.build(ScheduleTemplate.SCHOOL_DAY, monday.toEpochDay())
        assertEquals(5 * 60, t.first().startMinute)
        assertEquals("Bangun tidur", t.first().title)
        assertEquals(21 * 60 + 30, t.last().startMinute)
        assertTrue(t.all { it.daysMask == DaysMask.WEEKDAYS && it.repeatType == RepeatType.WEEKLY })
        // Waktu tidur dijaga: tidak ada kegiatan setelah 22.00
        assertTrue(t.all { it.endMinute <= 22 * 60 })
        val starts = t.map { it.startMinute }
        assertEquals(starts.sorted(), starts)
    }

    @Test fun holidayTemplateIsWeekend() {
        val t = Templates.build(ScheduleTemplate.HOLIDAY, monday.toEpochDay())
        assertTrue(t.isNotEmpty())
        assertTrue(t.all { it.daysMask == DaysMask.WEEKEND })
    }
}
