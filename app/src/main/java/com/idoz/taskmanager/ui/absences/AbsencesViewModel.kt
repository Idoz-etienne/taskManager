package com.idoz.taskmanager.ui.absences

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.idoz.taskmanager.core.Absence
import com.idoz.taskmanager.core.AbsenceRules
import com.idoz.taskmanager.core.DateSpan
import com.idoz.taskmanager.core.RangeSelection
import com.idoz.taskmanager.data.TaskRepository
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Ce qu'une modification vient d'enregistrer, pour la barre « Annuler ». */
enum class AbsenceSaved { NAME, DATES }

/** Dernier enregistrement automatique : [previousName] et dates d'avant, remis par « Annuler ». */
data class AbsenceUndo(val id: Long, val what: AbsenceSaved, val previousName: String, val previous: DateSpan)

/** Formulaire d'absence : création, ou modification de [editingId]. */
data class AbsenceForm(
    val name: String = "",
    val start: LocalDate,
    val end: LocalDate = start,
    /** Premier jour touché, dernier jour attendu : l'absence dure un jour en attendant. */
    val pickingEnd: Boolean = false,
    val editingId: Long? = null,
    /** Erreur affichée après une tentative d'enregistrement. */
    val error: AbsenceRules.Error? = null,
    /** Dates choisies par l'utilisateur, pas seulement proposées. */
    val datesTouched: Boolean = false,
    val undo: AbsenceUndo? = null,
    /** La page peut se fermer ; [openConflicts] : des conflits ont été créés, on les ouvre (US-31). */
    val finished: Boolean = false,
    val openConflicts: Boolean = false,
) {
    /** Création où quelque chose a été saisi : « Retour » demande avant de le perdre. */
    val dirty: Boolean get() = editingId == null && (name.isNotBlank() || datesTouched)

    val selection: RangeSelection get() = RangeSelection(start, end.takeIf { !pickingEnd })
}

data class AbsenceRow(val absence: Absence, val conflicts: Int)

data class AbsencesUiState(
    val today: LocalDate,
    /** En cours et dans les 30 prochains jours (US-26). */
    val shown: List<AbsenceRow> = emptyList(),
    /** Plus lointaines : derrière « Plus tard : N absences ». */
    val later: List<AbsenceRow> = emptyList(),
    val loaded: Boolean = false,
)

/**
 * Liste des absences et leur formulaire. En modification (1.16.0), chaque changement est enregistré :
 * le nom à la fermeture du clavier, les dates dès que la plage est complète (ou après
 * [dateSaveDelayMs] pour un seul jour), avec « Annuler ». Comme pour une tâche.
 */
class AbsencesViewModel(
    private val repository: TaskRepository,
    private val dateSaveDelayMs: Long = 1_500L,
) : ViewModel() {

    private val _form = MutableStateFlow(AbsenceForm(start = repository.today()))
    val form: StateFlow<AbsenceForm> = _form.asStateFlow()

    /** Vrai pendant un enregistrement ; empêche les doubles appuis. */
    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving.asStateFlow()

    /** Dernières valeurs enregistrées de l'absence modifiée ; null en création. */
    private var committed: Committed? = null
    private var pendingDates: Job? = null
    private val saveLock = Mutex()
    private var undoCounter = 0L

    /** Incrémenté par « Annuler » : un enregistrement demandé avant est abandonné. */
    private var undoneCount = 0

    /** Conflits en attente à l'ouverture de la modification. */
    private var conflictsBefore = 0

    private data class Committed(val name: String, val span: DateSpan)

    val state: StateFlow<AbsencesUiState> =
        combine(repository.observeAbsences(), repository.observeConflicts()) { absences, conflicts ->
            val today = repository.today()
            val listing = AbsenceRules.listing(absences, today)
            fun row(a: Absence) = AbsenceRow(a, conflicts.count { c -> c.absences.any { it.id == a.id } })
            AbsencesUiState(today, listing.shown.map(::row), listing.later.map(::row), loaded = true)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AbsencesUiState(repository.today()))

    /** Page « Nouvelle absence », avec ces dates proposées (lien de l'en-tête, bouton + US-18, raccourci). */
    fun startNew(start: LocalDate = repository.today(), end: LocalDate = start) {
        open(AbsenceForm(start = start, end = end), null)
    }

    fun startEdit(absence: Absence) {
        open(AbsenceForm(absence.name, absence.start, absence.end, editingId = absence.id), Committed(absence.name, absence.span))
        viewModelScope.launch { saveLock.withLock { conflictsBefore = repository.observePendingCount().first() } }
    }

    /** Après une recréation de l'activité : l'absence est relue ; supprimée entre-temps, la page se ferme. */
    fun startEdit(id: Long) {
        viewModelScope.launch {
            val absence = repository.observeAbsences().first().firstOrNull { it.id == id }
            if (absence != null) startEdit(absence) else _form.update { it.copy(finished = true) }
        }
    }

    private fun open(form: AbsenceForm, base: Committed?) {
        pendingDates?.cancel()
        pendingDates = null
        undoneCount++
        committed = base
        _saving.value = false
        _form.value = form
    }

    fun onNameChange(value: String) = _form.update { it.copy(name = value, error = null) }

    /** Jour touché : premier jour, puis dernier. */
    fun onDayTap(day: LocalDate) {
        _form.update {
            val next = it.selection.tap(day)
            val start = next.start ?: day
            it.copy(start = start, end = next.end ?: start, pickingEnd = next.end == null, datesTouched = true, error = null)
        }
        if (committed == null) return
        pendingDates?.cancel()
        val asked = undoneCount
        val wait = _form.value.pickingEnd
        pendingDates = viewModelScope.launch {
            if (wait) delay(dateSaveDelayMs)
            persist(AbsenceSaved.DATES, asked)
        }
    }

    /** Modification : le nom est enregistré quand le clavier se ferme ; trop long, il est refusé. */
    fun commitName() {
        val base = committed ?: return
        val f = _form.value
        if (AbsenceRules.normalizeName(f.name) == base.name) return
        val asked = undoneCount
        viewModelScope.launch { persist(AbsenceSaved.NAME, asked) }
    }

    private suspend fun persist(what: AbsenceSaved, asked: Int) = saveLock.withLock {
        if (asked != undoneCount) return@withLock // « Annuler » touché, ou autre absence ouverte
        val base = committed ?: return@withLock
        val f = _form.value
        val id = f.editingId ?: return@withLock
        val next = when (what) {
            AbsenceSaved.NAME -> base.copy(name = AbsenceRules.normalizeName(f.name))
            AbsenceSaved.DATES -> base.copy(span = DateSpan(f.start, f.end))
        }
        if (next == base) return@withLock
        // Seul le réglage qui change est vérifié : une absence en cours garde ses dates.
        val error = AbsenceRules.validate(if (what == AbsenceSaved.NAME) f.name else base.name, next.span.start, next.span.end, repository.today())
        if (error != null) {
            _form.update { it.copy(error = error) }
            return@withLock
        }
        repository.updateAbsence(id, next.name, next.span.start, next.span.end)
        if (asked != undoneCount) return@withLock
        committed = next
        // Plusieurs changements du même réglage à la suite : « Annuler » revient avant le premier.
        _form.update {
            val kept = it.undo?.takeIf { u -> u.what == what }
            it.copy(undo = AbsenceUndo(++undoCounter, what, kept?.previousName ?: base.name, kept?.previous ?: base.span))
        }
    }

    /** « Annuler » : remet les valeurs d'avant le dernier enregistrement, et les enregistre. */
    fun undo() {
        val notice = _form.value.undo ?: return
        val id = _form.value.editingId ?: return
        pendingDates?.cancel()
        val asked = ++undoneCount
        val previous = Committed(notice.previousName, notice.previous)
        _form.update {
            it.copy(name = previous.name, start = previous.span.start, end = previous.span.end, pickingEnd = false, error = null, undo = null)
        }
        viewModelScope.launch {
            saveLock.withLock {
                repository.updateAbsence(id, previous.name, previous.span.start, previous.span.end)
                if (asked == undoneCount) committed = previous
            }
        }
    }

    /** La barre « Annuler » a fini ses 5 s. */
    fun dismissUndo(id: Long) = _form.update { if (it.undo?.id == id) it.copy(undo = null) else it }

    /**
     * « Retour » en modification : ce qui est en attente est enregistré, puis la page se ferme. Les
     * conflits créés pendant la modification s'ouvrent à ce moment-là (choix du 23 déc.).
     */
    fun leave() {
        if (_saving.value) return
        _saving.value = true
        pendingDates?.cancel()
        val asked = undoneCount
        viewModelScope.launch {
            persist(AbsenceSaved.NAME, asked)
            persist(AbsenceSaved.DATES, asked)
            val after = saveLock.withLock { repository.observePendingCount().first() }
            finish(openConflicts = after > conflictsBefore)
        }
    }

    private fun finish(openConflicts: Boolean) {
        _saving.value = false
        _form.update { it.copy(finished = true, openConflicts = openConflicts, undo = null) }
    }

    /** « Enregistrer » d'une nouvelle absence. */
    fun save() {
        val f = _form.value
        if (_saving.value || f.finished || f.editingId != null) return
        val error = AbsenceRules.validate(f.name, f.start, f.end, repository.today())
        if (error != null) {
            _form.update { it.copy(error = error) }
            return
        }
        _saving.value = true
        viewModelScope.launch {
            val before = repository.observePendingCount().first()
            repository.addAbsence(f.name, f.start, f.end)
            finish(openConflicts = repository.observePendingCount().first() > before)
        }
    }

    /** « Supprimer l'absence », en bas de la modification. */
    fun delete() {
        val id = _form.value.editingId ?: return
        if (_saving.value) return
        _saving.value = true
        pendingDates?.cancel()
        undoneCount++
        viewModelScope.launch {
            saveLock.withLock { repository.deleteAbsence(id) }
            finish(openConflicts = false)
        }
    }
}

/**
 * Raccourci « Nouvelle absence » (B12) : même règle que le bouton + sur la semaine en cours,
 * d'aujourd'hui jusqu'au dimanche.
 */
fun shortcutAbsenceSpan(today: LocalDate): DateSpan =
    DateSpan(today, today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)))
