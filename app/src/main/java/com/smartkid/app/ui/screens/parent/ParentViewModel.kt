package com.smartkid.app.ui.screens.parent

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartkid.app.AppContainer
import com.smartkid.app.domain.logic.ScheduleTemplate
import com.smartkid.app.domain.model.Appreciation
import com.smartkid.app.domain.model.Habit
import com.smartkid.app.domain.model.ScheduleItem
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ParentViewModel(private val c: AppContainer) : ViewModel() {

    val schedules: StateFlow<List<ScheduleItem>> =
        c.scheduleRepository.activeSchedules.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val habits: StateFlow<List<Habit>> =
        c.habitRepository.habits.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val appreciations: StateFlow<List<Appreciation>> =
        c.appreciationRepository.all.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun applyTemplate(t: ScheduleTemplate, replaceExisting: Boolean) = viewModelScope.launch {
        if (replaceExisting) c.scheduleRepository.clearActive()
        c.scheduleRepository.applyTemplate(t)
    }

    fun setTarget(minutes: Int) = viewModelScope.launch { c.settingsRepository.setStudyTarget(minutes) }
    fun setChildName(name: String) = viewModelScope.launch { c.settingsRepository.setChildName(name) }

    fun sendAppreciation(message: String) = viewModelScope.launch {
        if (message.isNotBlank()) c.appreciationRepository.send(message)
    }

    fun deleteAppreciation(id: Long) = viewModelScope.launch { c.appreciationRepository.delete(id) }

    fun addHabit(name: String, emoji: String) = viewModelScope.launch {
        if (name.isNotBlank()) c.habitRepository.add(name, emoji, habits.value.size)
    }

    fun setHabitActive(h: Habit, active: Boolean) = viewModelScope.launch { c.habitRepository.setActive(h, active) }
    fun deleteHabit(id: Long) = viewModelScope.launch { c.habitRepository.delete(id) }

    fun changePin(pin: String, onDone: () -> Unit) = viewModelScope.launch {
        c.settingsRepository.setPin(pin)
        onDone()
    }

    fun wipeAll(onDone: () -> Unit) = viewModelScope.launch {
        c.wipeEverything()
        onDone()
    }
}
