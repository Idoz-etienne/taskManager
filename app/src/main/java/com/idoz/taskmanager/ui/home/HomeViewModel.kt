package com.idoz.taskmanager.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.idoz.taskmanager.core.Absence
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class HomeUiState(
    val today: LocalDate,
    val weekStart: LocalDate,
    val days: List<DayPlan> = emptyList(),
    val todayItems: List<OccurrenceView> = emptyList(),
    val loaded: Boolean = false,
    /** Conflits d'absence à arbitrer (bandeau et badge, US-31). */
    val pendingConflicts: Int = 0,
    /** Absences en cours aujourd'hui. */
    val absentToday: List<Absence> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(private val repository: TaskRepository) : ViewModel() {

    /** Date du jour et semaine affichée, modifiées ensemble pour éviter tout état intermédiaire. */
    private data class Period(val today: LocalDate, val weekStart: LocalDate)

    private val period = MutableStateFlow(repository.today().let { Period(it, Planner.weekStart(it)) })

    val state: StateFlow<HomeUiState> = period
        .flatMapLatest { (t, w) ->
            // Une seule requête couvre la semaine affichée et aujourd'hui.
            val from = minOf(w, t)
            val to = maxOf(w.plusDays(6), t)
            // Les créneaux en retard s'affichent sur aujourd'hui, même s'ils datent d'avant (US-22).
            combine(
                repository.observeBetween(from, to),
                repository.observeOverdue(t),
                repository.observeCalendar(),
                repository.observePendingCount(),
            ) { inRange, overdue, calendar, conflicts ->
                val occurrences = (inRange + overdue).distinctBy { it.occurrenceId }
                HomeUiState(
                    today = t,
                    weekStart = w,
                    days = Planner.week(w, t, occurrences, calendar),
                    todayItems = Planner.todayList(t, occurrences, calendar),
                    loaded = true,
                    pendingConflicts = conflicts,
                    absentToday = calendar.absencesOn(t),
                )
            }
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            HomeUiState(today = period.value.today, weekStart = period.value.weekStart),
        )

    /**
     * À appeler au retour dans l'app et au changement de jour : horizon prolongé à un an,
     * statuts mis à jour (décalages, retards, manquées : US-19), date du jour avancée.
     */
    fun refreshToday() {
        viewModelScope.launch { repository.refreshDay() }
        val now = repository.today()
        period.update { p ->
            if (now == p.today) return@update p
            val wasOnCurrentWeek = p.weekStart == Planner.weekStart(p.today)
            Period(now, if (wasOnCurrentWeek) Planner.weekStart(now) else p.weekStart)
        }
    }

    /** Appelé régulièrement pendant que l'app est ouverte : ne fait rien tant que le jour n'a pas changé. */
    fun onTick() {
        if (repository.today() != period.value.today) refreshToday()
    }

    fun previousWeek() = period.update { it.copy(weekStart = it.weekStart.minusWeeks(1)) }
    fun nextWeek() = period.update { it.copy(weekStart = it.weekStart.plusWeeks(1)) }
    fun backToToday() = period.update { it.copy(weekStart = Planner.weekStart(it.today)) }

    fun markDone(occurrenceId: Long) {
        viewModelScope.launch { repository.markDone(occurrenceId) }
    }

    /** Fixe [day] dans le créneau, ou retire le jour fixé si [day] est null (US-15). */
    fun pinDay(occurrenceId: Long, day: LocalDate?) {
        viewModelScope.launch { repository.pinDay(occurrenceId, day) }
    }

    fun undoDone(occurrenceId: Long) {
        viewModelScope.launch { repository.undoDone(occurrenceId) }
    }
}
