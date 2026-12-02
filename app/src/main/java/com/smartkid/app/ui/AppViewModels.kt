@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.smartkid.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.smartkid.app.AppContainer
import com.smartkid.app.SmartKidApp
import com.smartkid.app.data.repository.AppSettings
import com.smartkid.app.domain.logic.DayStats
import com.smartkid.app.domain.logic.Motivation
import com.smartkid.app.domain.logic.PeriodSummary
import com.smartkid.app.domain.logic.ScheduleRules
import com.smartkid.app.domain.logic.StatsCalculator
import com.smartkid.app.domain.model.Appreciation
import com.smartkid.app.domain.model.Habit
import com.smartkid.app.domain.model.Occurrence
import com.smartkid.app.domain.model.ScheduleItem
import com.smartkid.app.domain.model.TaskLog
import com.smartkid.app.domain.model.TaskStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

@Composable
inline fun <reified VM : ViewModel> appViewModel(
    key: String? = null,
    crossinline create: (AppContainer) -> VM,
): VM {
    val app = LocalContext.current.applicationContext as SmartKidApp
    return viewModel(key = key, factory = viewModelFactory { initializer { create(app.container) } })
}

/** Jam yang berdetak tiap 20 detik agar status "Sekarang" & tanggal selalu benar. */
fun clockFlow(): Flow<LocalDateTime> = flow {
    while (true) {
        emit(LocalDateTime.now())
        delay(20_000)
    }
}

data class HabitToday(val habit: Habit, val doneToday: Boolean, val streak: Int)

data class HomeUiState(
    val loading: Boolean = true,
    val settings: AppSettings = AppSettings(),
    val now: LocalDateTime = LocalDateTime.now(),
    val occurrences: List<Occurrence> = emptyList(),
    val today: DayStats? = null,
    val streak: Int = 0,
    val motivation: String = "",
    val habits: List<HabitToday> = emptyList(),
    val unseenAppreciations: List<Appreciation> = emptyList(),
) {
    val todo: List<Occurrence> get() = occurrences.filter { it.status != TaskStatus.DONE && it.status != TaskStatus.SKIPPED }
    val done: List<Occurrence> get() = occurrences.filter { it.status == TaskStatus.DONE }
    val nowMinute: Int get() = now.hour * 60 + now.minute
    fun isNow(o: Occurrence) = nowMinute in o.item.startMinute until o.item.endMinute
    fun isPast(o: Occurrence) = nowMinute >= o.item.endMinute
}

class HomeViewModel(private val c: AppContainer) : ViewModel() {

    private val clock = clockFlow().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LocalDateTime.now())
    private val todayFlow = clock.map { it.toLocalDate() }.distinctUntilChanged()

    private val scheduleData: Flow<Pair<List<ScheduleItem>, List<TaskLog>>> = todayFlow.flatMapLatest { today ->
        val e = today.toEpochDay()
        combine(c.scheduleRepository.allSchedules, c.scheduleRepository.logsBetween(e - 120, e + 1)) { s, l -> s to l }
    }

    private val habitData: Flow<List<HabitToday>> = todayFlow.flatMapLatest { today ->
        val e = today.toEpochDay()
        combine(c.habitRepository.habits, c.habitRepository.logsBetween(e - 120, e)) { habits, logs ->
            habits.filter { it.isActive }.map { h ->
                val days = logs.filter { it.habitId == h.id }.map { it.epochDay }.toSet()
                HabitToday(h, e in days, StatsCalculator.habitStreak(days, today))
            }
        }
    }

    val state: StateFlow<HomeUiState> = combine(
        c.settingsRepository.settings, clock, scheduleData, habitData, c.appreciationRepository.all,
    ) { settings, now, (schedules, logs), habits, appreciations ->
        val today = now.toLocalDate()
        HomeUiState(
            loading = false,
            settings = settings,
            now = now,
            occurrences = ScheduleRules.occurrencesFor(today, schedules, logs),
            today = StatsCalculator.dayStats(today, schedules, logs),
            streak = StatsCalculator.disciplineStreak(today, schedules, logs, maxDays = 119),
            motivation = Motivation.forDay(today.toEpochDay()),
            habits = habits,
            unseenAppreciations = appreciations.filter { !it.seen },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())

    fun toggleDone(o: Occurrence) = viewModelScope.launch {
        val next = if (o.status == TaskStatus.DONE) TaskStatus.PENDING else TaskStatus.DONE
        c.scheduleRepository.setStatus(o.item.id, o.epochDay, next)
    }

    fun setStatus(o: Occurrence, status: TaskStatus) = viewModelScope.launch {
        c.scheduleRepository.setStatus(o.item.id, o.epochDay, status)
    }

    fun toggleHabit(habitId: Long) = viewModelScope.launch {
        c.habitRepository.toggle(habitId, LocalDate.now().toEpochDay())
    }

    fun markAppreciationsSeen() = viewModelScope.launch { c.appreciationRepository.markAllSeen() }
}

/** Tampilan jadwal anak per tanggal. */
class ScheduleViewModel(private val c: AppContainer) : ViewModel() {
    val selectedDate = MutableStateFlow(LocalDate.now())

    val occurrences: StateFlow<List<Occurrence>> = selectedDate.flatMapLatest { date ->
        val e = date.toEpochDay()
        combine(c.scheduleRepository.allSchedules, c.scheduleRepository.logsBetween(e, e)) { s, l ->
            ScheduleRules.occurrencesFor(date, s, l)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun select(date: LocalDate) {
        selectedDate.value = date
    }

    fun setStatus(o: Occurrence, status: TaskStatus) = viewModelScope.launch {
        c.scheduleRepository.setStatus(o.item.id, o.epochDay, status)
    }
}

/** Data kebiasaan untuk Habit Tracker (kalender & grafik). */
data class HabitTrackerState(
    val habits: List<Habit> = emptyList(),
    val logs: Map<Long, Set<Long>> = emptyMap(),
    val today: LocalDate = LocalDate.now(),
)

class HabitViewModel(private val c: AppContainer) : ViewModel() {
    private val today = LocalDate.now()
    val state: StateFlow<HabitTrackerState> = combine(
        c.habitRepository.habits,
        c.habitRepository.logsBetween(today.toEpochDay() - 400, today.toEpochDay()),
    ) { habits, logs ->
        HabitTrackerState(
            habits = habits.filter { it.isActive },
            logs = logs.groupBy { it.habitId }.mapValues { (_, l) -> l.map { it.epochDay }.toSet() },
            today = today,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HabitTrackerState())

    fun toggle(habitId: Long, epochDay: Long) = viewModelScope.launch {
        if (epochDay <= LocalDate.now().toEpochDay()) c.habitRepository.toggle(habitId, epochDay)
    }
}

/** Data ringkasan untuk Profil & Parent Dashboard. */
data class ReportState(
    val loading: Boolean = true,
    val settings: AppSettings = AppSettings(),
    val today: PeriodSummary? = null,
    val week: PeriodSummary? = null,
    val month: PeriodSummary? = null,
    val streak: Int = 0,
    val bestStreak: Int = 0,
    val totalDone: Int = 0,
    val habitWeekRate: Float = 0f,
    val habitDaysThisWeek: List<Float> = emptyList(),
)

class ReportViewModel(private val c: AppContainer) : ViewModel() {
    private val todayDate = LocalDate.now()

    val state: StateFlow<ReportState> = combine(
        c.settingsRepository.settings,
        c.scheduleRepository.allSchedules,
        c.scheduleRepository.logsBetween(todayDate.toEpochDay() - 120, todayDate.toEpochDay()),
        c.scheduleRepository.totalDone,
        combine(c.habitRepository.habits, c.habitRepository.logsBetween(todayDate.toEpochDay() - 6, todayDate.toEpochDay())) { h, l -> h to l },
    ) { settings, schedules, logs, totalDone, (habits, habitLogs) ->
        val t = todayDate
        val active = habits.filter { it.isActive }
        val habitDays = (6 downTo 0).map { back ->
            val e = t.minusDays(back.toLong()).toEpochDay()
            if (active.isEmpty()) 0f else habitLogs.count { it.epochDay == e && active.any { h -> h.id == it.habitId } }.toFloat() / active.size
        }
        ReportState(
            loading = false,
            settings = settings,
            today = StatsCalculator.period(t, t, schedules, logs),
            week = StatsCalculator.period(t.minusDays(6), t, schedules, logs),
            month = StatsCalculator.period(t.minusDays(29), t, schedules, logs),
            streak = StatsCalculator.disciplineStreak(t, schedules, logs, maxDays = 119),
            bestStreak = bestStreak(StatsCalculator.period(t.minusDays(119), t, schedules, logs)),
            totalDone = totalDone,
            habitWeekRate = habitDays.average().toFloat(),
            habitDaysThisWeek = habitDays,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ReportState())

    private fun bestStreak(p: PeriodSummary): Int {
        var best = 0
        var cur = 0
        p.days.forEach { d ->
            if (d.total == 0) return@forEach
            if (StatsCalculator.isDisciplined(d)) {
                cur++; best = maxOf(best, cur)
            } else cur = 0
        }
        return best
    }
}
