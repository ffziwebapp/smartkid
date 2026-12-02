package com.smartkid.app.domain.logic

import com.smartkid.app.domain.model.Category
import com.smartkid.app.domain.model.ScheduleItem
import com.smartkid.app.domain.model.TaskLog
import com.smartkid.app.domain.model.TaskStatus
import java.time.LocalDate

data class DayStats(
    val date: LocalDate,
    val total: Int,
    val done: Int,
    val skipped: Int,
    val studyMinutes: Int,
    val perCategory: Map<Category, CategoryStat>,
) {
    /** 0.0–1.0; hari tanpa jadwal dianggap null (tidak dihitung). */
    val completionRate: Float? get() = if (total == 0) null else done.toFloat() / total
}

data class CategoryStat(val total: Int, val done: Int, val minutes: Int) {
    val rate: Float get() = if (total == 0) 0f else done.toFloat() / total
}

data class PeriodSummary(
    val days: List<DayStats>,
    val total: Int,
    val done: Int,
    val skipped: Int,
    val studyMinutes: Int,
    val activeDays: Int,
    val disciplinedDays: Int,
    val perCategory: Map<Category, CategoryStat>,
) {
    val completionRate: Float get() = if (total == 0) 0f else done.toFloat() / total
    val strongest: List<Pair<Category, CategoryStat>>
        get() = perCategory.entries.filter { it.key.isStudy && it.value.total >= 2 }
            .sortedByDescending { it.value.rate }.take(2).map { it.key to it.value }
    val needsWork: List<Pair<Category, CategoryStat>>
        get() = perCategory.entries.filter { it.key.isStudy && it.value.total >= 2 && it.value.rate < 0.7f }
            .sortedBy { it.value.rate }.take(2).map { it.key to it.value }
}

object StatsCalculator {

    /** Hari dianggap "disiplin" bila minimal 70% jadwal selesai. */
    const val DISCIPLINE_THRESHOLD = 0.7f

    fun dayStats(date: LocalDate, items: List<ScheduleItem>, logs: List<TaskLog>): DayStats {
        val occ = ScheduleRules.occurrencesFor(date, items, logs)
        val perCat = occ.groupBy { it.item.category }.mapValues { (_, list) ->
            val done = list.filter { it.status == TaskStatus.DONE }
            CategoryStat(list.size, done.size, done.sumOf { it.item.durationMinutes })
        }
        val done = occ.filter { it.status == TaskStatus.DONE }
        return DayStats(
            date = date,
            total = occ.size,
            done = done.size,
            skipped = occ.count { it.status == TaskStatus.SKIPPED },
            studyMinutes = done.filter { it.item.category.isStudy }.sumOf { it.item.durationMinutes },
            perCategory = perCat,
        )
    }

    fun period(
        from: LocalDate,
        to: LocalDate,
        items: List<ScheduleItem>,
        logs: List<TaskLog>,
        extraStudyMinutesByDay: Map<Long, Int> = emptyMap(),
    ): PeriodSummary {
        val days = generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }
            .map { d ->
                val s = dayStats(d, items, logs)
                s.copy(studyMinutes = s.studyMinutes + (extraStudyMinutesByDay[d.toEpochDay()] ?: 0))
            }.toList()
        val perCat = mutableMapOf<Category, CategoryStat>()
        days.forEach { d ->
            d.perCategory.forEach { (c, st) ->
                val prev = perCat[c] ?: CategoryStat(0, 0, 0)
                perCat[c] = CategoryStat(prev.total + st.total, prev.done + st.done, prev.minutes + st.minutes)
            }
        }
        return PeriodSummary(
            days = days,
            total = days.sumOf { it.total },
            done = days.sumOf { it.done },
            skipped = days.sumOf { it.skipped },
            studyMinutes = days.sumOf { it.studyMinutes },
            activeDays = days.count { it.total > 0 },
            disciplinedDays = days.count { isDisciplined(it) },
            perCategory = perCat,
        )
    }

    fun isDisciplined(d: DayStats): Boolean = (d.completionRate ?: 0f) >= DISCIPLINE_THRESHOLD

    /**
     * Streak kedisiplinan: jumlah hari berturut-turut (mundur dari kemarin) yang memenuhi ambang.
     * Hari ini ikut dihitung jika sudah memenuhi ambang. Hari tanpa jadwal dilewati (tidak memutus streak).
     */
    fun disciplineStreak(today: LocalDate, items: List<ScheduleItem>, logs: List<TaskLog>, maxDays: Int = 365): Int {
        var streak = 0
        val todayStats = dayStats(today, items, logs)
        if (isDisciplined(todayStats)) streak++
        var d = today.minusDays(1)
        var checked = 0
        while (checked < maxDays) {
            val s = dayStats(d, items, logs)
            if (s.total > 0) {
                if (isDisciplined(s)) streak++ else break
            }
            if (items.none { d.toEpochDay() >= it.createdEpochDay }) break
            d = d.minusDays(1)
            checked++
        }
        return streak
    }

    /** Streak kebiasaan: hari berturut-turut ditandai (hari ini boleh belum). */
    fun habitStreak(doneDays: Set<Long>, today: LocalDate): Int {
        var d = today.toEpochDay()
        if (d !in doneDays) d -= 1
        var streak = 0
        while (d in doneDays) {
            streak++
            d -= 1
        }
        return streak
    }

    fun formatMinutes(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h == 0 -> "$m mnt"
            m == 0 -> "$h jam"
            else -> "$h j $m m"
        }
    }
}
