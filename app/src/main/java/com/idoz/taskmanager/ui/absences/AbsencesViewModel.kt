package com.idoz.taskmanager.ui.absences

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.idoz.taskmanager.core.Absence
import com.idoz.taskmanager.core.AbsenceRules
import com.idoz.taskmanager.core.DateSpan
import com.idoz.taskmanager.data.TaskRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** Formulaire d'absence : création, ou modification de [editingId]. */
data class AbsenceForm(
    val name: String = "",
    val start: LocalDate,
    val end: LocalDate = start,
    val editingId: Long? = null,
    /** Erreur affichée après une tentative d'enregistrement (ou en direct pour les dates). */
    val error: AbsenceRules.Error? = null,
)

data class AbsenceRow(val absence: Absence, val conflicts: Int)

data class AbsencesUiState(
    val today: LocalDate,
    /** En cours et dans les 30 prochains jours (US-26). */
    val shown: List<AbsenceRow> = emptyList(),
    /** Plus lointaines : derrière « Plus tard : N absences ». */
    val later: List<AbsenceRow> = emptyList(),
    val loaded: Boolean = false,
)

class AbsencesViewModel(private val repository: TaskRepository) : ViewModel() {

    private val _form = MutableStateFlow(AbsenceForm(start = repository.today()))
    val form: StateFlow<AbsenceForm> = _form.asStateFlow()

    /** Vrai pendant un enregistrement ; empêche les doubles appuis. */
    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving.asStateFlow()

    /** Incrémenté quand un enregistrement crée des conflits : l'écran ouvre « Conflits à arbitrer ». */
    private val _conflictsCreated = MutableStateFlow(0)
    val conflictsCreated: StateFlow<Int> = _conflictsCreated.asStateFlow()

    val state: StateFlow<AbsencesUiState> =
        combine(repository.observeAbsences(), repository.observeConflicts()) { absences, conflicts ->
            val today = repository.today()
            val listing = AbsenceRules.listing(absences, today)
            fun row(a: Absence) = AbsenceRow(a, conflicts.count { c -> c.absences.any { it.id == a.id } })
            AbsencesUiState(today, listing.shown.map(::row), listing.later.map(::row), loaded = true)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AbsencesUiState(repository.today()))

    /** Vrai si le formulaire a été pré-rempli par le bouton + : l'écran défile jusqu'à lui. */
    private val _focusForm = MutableStateFlow(false)
    val focusForm: StateFlow<Boolean> = _focusForm.asStateFlow()

    /**
     * Saisie en cours (incrément 7) : la liste des absences se replie pour laisser tout le
     * formulaire visible ; elle se redéplie à l'enregistrement ou à l'annulation.
     */
    private val _entering = MutableStateFlow(false)
    val entering: StateFlow<Boolean> = _entering.asStateFlow()

    /** Le formulaire prend le focus (champ nom, choix des dates). */
    fun startEntry() {
        _entering.value = true
    }

    /** Formulaire neuf à chaque ouverture de l'écran. */
    fun reset() {
        _form.value = AbsenceForm(start = repository.today())
        _focusForm.value = false
        _entering.value = false
    }

    /** « Nouvelle absence » depuis le bouton + (US-18) : formulaire pré-rempli avec ces dates. */
    fun prefill(start: LocalDate, end: LocalDate) {
        _form.value = AbsenceForm(start = start, end = end)
        _focusForm.value = true
        _entering.value = true
    }

    /** Le défilement vers le formulaire a eu lieu. */
    fun formFocused() {
        _focusForm.value = false
    }

    fun onNameChange(value: String) {
        _entering.value = true
        _form.update { it.copy(name = value, error = null) }
    }

    /** Début : la fin suit pour garder la même durée. */
    fun onStartChange(date: LocalDate) = _form.update {
        val length = java.time.temporal.ChronoUnit.DAYS.between(it.start, it.end).coerceAtLeast(0)
        it.copy(start = date, end = date.plusDays(length), error = null)
    }

    fun onEndChange(date: LocalDate) = _form.update { it.copy(end = date, error = null) }

    /** Dates choisies sur le calendrier (premier jour, dernier jour). */
    fun onRangeChange(start: LocalDate, end: LocalDate) {
        _entering.value = true
        _form.update { it.copy(start = start, end = end, error = null) }
    }

    fun startEdit(absence: Absence) {
        _form.value = AbsenceForm(absence.name, absence.start, absence.end, editingId = absence.id)
        _entering.value = true
    }

    fun cancelEdit() = reset()

    fun save() {
        val f = _form.value
        if (_saving.value) return
        val error = AbsenceRules.validate(f.name, f.start, f.end, repository.today())
        if (error != null) {
            _form.update { it.copy(error = error) }
            return
        }
        _saving.value = true
        viewModelScope.launch {
            val before = repository.observePendingCount().first()
            if (f.editingId == null) {
                repository.addAbsence(f.name, f.start, f.end)
            } else {
                repository.updateAbsence(f.editingId, f.name, f.start, f.end)
            }
            val after = repository.observePendingCount().first()
            reset()
            _saving.value = false
            if (after > before) _conflictsCreated.update { it + 1 }
        }
    }

    fun delete(id: Long) {
        viewModelScope.launch {
            repository.deleteAbsence(id)
            if (_form.value.editingId == id) reset()
        }
    }
}

/**
 * Raccourci « Nouvelle absence » (B12) : même règle que le bouton + sur la semaine en cours,
 * d'aujourd'hui jusqu'au dimanche.
 */
fun shortcutAbsenceSpan(today: LocalDate): DateSpan =
    DateSpan(today, today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)))
