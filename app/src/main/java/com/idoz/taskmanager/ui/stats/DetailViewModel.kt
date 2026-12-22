package com.idoz.taskmanager.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.idoz.taskmanager.core.Detail
import com.idoz.taskmanager.core.DetailKind
import com.idoz.taskmanager.core.DetailPeriod
import com.idoz.taskmanager.core.DetailSummary
import com.idoz.taskmanager.data.TaskRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.LocalDate

data class DetailUiState(
    val period: DetailPeriod,
    val summary: DetailSummary? = null,
    /** Des données existent avant la période affichée ; pas de navigation au-delà d'aujourd'hui. */
    val hasPrevious: Boolean = false,
    val hasNext: Boolean = false,
)

/** Écran Détail (palier 7 de l'éclat), depuis le bas des Statistiques. */
class DetailViewModel(private val repository: TaskRepository) : ViewModel() {

    private data class Shown(val today: LocalDate, val period: DetailPeriod)

    private val shown = MutableStateFlow(today())

    private fun today() = repository.today().let { Shown(it, DetailPeriod.of(DetailKind.MONTH, it)) }

    val state: StateFlow<DetailUiState> =
        combine(shown, repository.observeSettled(), repository.observeCategories(), repository.observeCalendar()) { s, records, categories, calendar ->
            DetailUiState(
                period = s.period,
                summary = Detail.summarize(records, s.period, s.today, categories, calendar.absences),
                hasPrevious = records.any { it.day.isBefore(s.period.start) },
                hasNext = s.period.end.isBefore(s.today),
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailUiState(shown.value.period))

    /** À l'ouverture depuis les Statistiques : le mois en cours. */
    fun reset() {
        shown.value = today()
    }

    fun show(kind: DetailKind) = shown.update { it.copy(period = it.period.to(kind, it.today)) }

    fun previous() = shown.update { it.copy(period = it.period.previous()) }

    fun next() = shown.update { it.copy(period = it.period.next()) }
}
