package com.idoz.taskmanager.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.idoz.taskmanager.core.StatsSummary
import com.idoz.taskmanager.data.TaskRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

data class StatsUiState(
    val today: LocalDate,
    val summary: StatsSummary? = null,
    /** A/B (incrément 9) : absences hachurées dans les barres (A) ou non montrées (B). */
    val showAbsences: Boolean = true,
) {
    val loaded: Boolean get() = summary != null
}

/** Écran Statistiques (incrément 9), depuis le menu. */
@OptIn(ExperimentalCoroutinesApi::class)
class StatsViewModel(
    private val repository: TaskRepository,
    private val showAbsences: StateFlow<Boolean> = MutableStateFlow(true),
) : ViewModel() {

    private val today = MutableStateFlow(repository.today())

    val state: StateFlow<StatsUiState> = today
        .flatMapLatest { day ->
            combine(repository.observeStats(day), showAbsences) { summary, absences ->
                StatsUiState(day, summary, absences)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState(today.value))

    /** À l'ouverture de l'écran : compteurs recalculés sur le jour de l'app. */
    fun refresh() {
        today.value = repository.today()
    }
}
