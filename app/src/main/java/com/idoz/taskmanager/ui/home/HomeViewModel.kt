package com.idoz.taskmanager.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.idoz.taskmanager.core.DayPlan
import com.idoz.taskmanager.core.OccurrenceView
import com.idoz.taskmanager.core.Planner
import com.idoz.taskmanager.data.TaskRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class HomeUiState(
    val today: LocalDate,
    val weekStart: LocalDate,
    val days: List<DayPlan> = emptyList(),
    val todayItems: List<OccurrenceView> = emptyList(),
    val loaded: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(private val repository: TaskRepository) : ViewModel() {

    private val today = MutableStateFlow(repository.today())
    private val weekStart = MutableStateFlow(Planner.weekStart(today.value))

    val state: StateFlow<HomeUiState> = combine(today, weekStart) { t, w -> t to w }
        .flatMapLatest { (t, w) ->
            // Une seule requête couvre la semaine affichée et aujourd'hui.
            val from = minOf(w, t)
            val to = maxOf(w.plusDays(6), t)
            repository.observeBetween(from, to).map { occurrences ->
                HomeUiState(
                    today = t,
                    weekStart = w,
                    days = Planner.week(w, t, occurrences),
                    todayItems = Planner.todayList(t, occurrences),
                    loaded = true,
                )
            }
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            HomeUiState(today = today.value, weekStart = weekStart.value),
        )

    /** À appeler au retour dans l'app : la date du jour a pu changer depuis. */
    fun refreshToday() {
        val now = repository.today()
        if (now != today.value) {
            val wasOnCurrentWeek = weekStart.value == Planner.weekStart(today.value)
            today.value = now
            if (wasOnCurrentWeek) weekStart.value = Planner.weekStart(now)
        }
    }

    fun previousWeek() { weekStart.value = weekStart.value.minusWeeks(1) }
    fun nextWeek() { weekStart.value = weekStart.value.plusWeeks(1) }
    fun backToToday() { weekStart.value = Planner.weekStart(today.value) }

    fun markDone(occurrenceId: Long) {
        viewModelScope.launch { repository.markDone(occurrenceId) }
    }

    fun undoDone(occurrenceId: Long) {
        viewModelScope.launch { repository.undoDone(occurrenceId) }
    }
}
