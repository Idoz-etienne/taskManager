package com.idoz.taskmanager.ui.create

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.idoz.taskmanager.core.Category
import com.idoz.taskmanager.core.CategoryRules
import com.idoz.taskmanager.core.Absence
import com.idoz.taskmanager.core.AbsenceCalendar
import com.idoz.taskmanager.core.DatePick
import com.idoz.taskmanager.core.DateSpan
import com.idoz.taskmanager.core.MonthMode
import com.idoz.taskmanager.core.Repetition
import com.idoz.taskmanager.core.TaskForm
import com.idoz.taskmanager.core.StickerShape
import com.idoz.taskmanager.data.CategoryResult
import com.idoz.taskmanager.core.Recurrence
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.core.Sticker
import com.idoz.taskmanager.core.StickerAllocation
import com.idoz.taskmanager.core.StickerChoice
import com.idoz.taskmanager.core.StickerPicker
import kotlinx.coroutines.flow.combine
import com.idoz.taskmanager.core.Task
import com.idoz.taskmanager.core.TaskRules
import com.idoz.taskmanager.data.TaskRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

/**
 * État du formulaire de tâche (incrément 10) : la date fixe ou le créneau se choisit sur un
 * calendrier ([pick]), la répétition en 3 onglets ([repetition], [weeks], [monthMode]).
 * Une nouvelle tâche s'ouvre sans date (décision du 17 déc.) : la répétition et « Faisable hors
 * domicile » restent grisées, « Date ferme » masquée, tant qu'aucun jour n'est choisi.
 */
data class CreateTaskUiState(
    val name: String = "",
    /** Aujourd'hui : aucune date antérieure ne peut être choisie. */
    val today: LocalDate,
    /** Jours choisis : rien, une date fixe ou un créneau. */
    val pick: DatePick = DatePick(),
    /** Mois affiché par le calendrier. */
    val month: YearMonth = YearMonth.from(today),
    val repetition: Repetition = Repetition.NONE,
    /** N de « toutes les N semaines » (1 = chaque semaine). */
    val weeks: Int = 1,
    val monthMode: MonthMode = MonthMode.SAME_DATE,
    /** Date ferme (US-05) ; faux = date flexible (défaut). Sans effet pour un créneau. */
    val firm: Boolean = false,
    /** Faisable hors domicile (US-06), choisi par l'utilisateur ; voir [awayOkEffective]. */
    val awayOk: Boolean = false,
    /** Message « Impossible de décocher » affiché après une tentative sur la case verrouillée. */
    val awayLockMessage: Boolean = false,
    /** Absences, pour les hachures du calendrier et la case cochée d'office. */
    val absences: List<Absence> = emptyList(),
    /** Gommette choisie (US-07) ; null = attribution automatique (création) ou inchangée (modification). */
    val sticker: Sticker? = null,
    /** Gommette actuelle de la tâche modifiée. */
    val ownSticker: Sticker? = null,
    /** Catégorie choisie (incrément 8), facultative. */
    val categoryId: Long? = null,
    /** Tâche modifiée, ou null pour une création. */
    val editingId: Long? = null,
    /** Planification d'origine de la tâche modifiée : ses dates, même passées, restent permises. */
    val original: Schedule? = null,
    /** Erreur affichée seulement après une tentative d'enregistrement ou une saisie. */
    val nameError: TaskRules.NameError? = null,
    val saving: Boolean = false,
    /** Gommette attribuée après une création. */
    val saved: StickerAllocation? = null,
    /** Enregistrement ou suppression terminé : signale la fin de l'écran. */
    val finished: Boolean = false,
) {
    val isEditing: Boolean get() = editingId != null

    val hasDate: Boolean get() = !pick.isEmpty
    val isSlot: Boolean get() = pick.isSlot
    val isFixed: Boolean get() = pick.isFixed

    val recurrence: Recurrence get() = TaskForm.recurrence(repetition, weeks, monthMode)

    /** Planification, ou null tant qu'aucun jour n'est choisi. */
    fun schedule(): Schedule? = pick.schedule(recurrence)

    val calendar: AbsenceCalendar get() = AbsenceCalendar(absences)

    /** Jour d'absence choisi : « Faisable hors domicile » coché d'office et verrouillé. */
    val awayForced: Boolean get() = TaskForm.awayForced(pick, calendar)

    val awayOkEffective: Boolean get() = awayOk || awayForced

    /** Moins de semaines que n'en demande le créneau : le « − » est bloqué. */
    val minWeeks: Int get() = TaskForm.minWeeks(pick.length)

    /** Erreur de planification, affichée en direct (rythme impossible, passé…). */
    val scheduleError: TaskRules.ScheduleError?
        get() = schedule()?.let { TaskRules.validateSchedule(it, today, original) }

    val canSave: Boolean get() = hasDate && scheduleError == null && !saving

    /** Dates d'origine encore sélectionnables bien que passées (modification d'une tâche ancienne). */
    val allowedPast: Set<LocalDate>
        get() = when (val o = original) {
            null -> emptySet()
            is Schedule.Fixed -> setOf(o.start)
            is Schedule.Slot -> setOf(o.start, o.end)
        }.filter { it.isBefore(today) }.toSet()

    /** Les 3 prochaines périodes, pour le lien « Afficher les 3 prochaines occurrences ». */
    val nextSpans: List<DateSpan> get() = TaskForm.nextSpans(schedule())
}

class CreateTaskViewModel(private val repository: TaskRepository) : ViewModel() {

    private val _state = MutableStateFlow(CreateTaskUiState(today = repository.today()))
    val state: StateFlow<CreateTaskUiState> = _state.asStateFlow()

    val nextSticker: StateFlow<StickerAllocation?> = repository.observeNextSticker()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Les 64 gommettes, libres ou prises par une autre tâche active (US-07). */
    val stickerChoices: StateFlow<List<StickerChoice>> =
        combine(repository.observeUsedStickers(), _state) { used, s -> StickerPicker.choices(used, s.ownSticker) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Catégories existantes, dans l'ordre des noms (incrément 8). */
    val categories: StateFlow<List<Category>> = repository.observeCategories()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        // Absences : hachures du calendrier et case « hors domicile » cochée d'office.
        viewModelScope.launch {
            repository.observeAbsences().collect { list -> _state.update { it.copy(absences = list) } }
        }
    }

    /** Gommettes des tâches actives : couleur libre quand une catégorie impose sa forme. */
    private val usedStickers: StateFlow<List<Sticker>> = repository.observeUsedStickers()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /**
     * Catégorie choisie (US-48), ou null pour aucune. La gommette prend la forme de la catégorie
     * (en gardant sa couleur si le couple est libre) ; sans catégorie, elle ne change pas.
     */
    fun onCategoryChange(categoryId: Long?) = applyCategory(categoryId?.let { id -> categories.value.firstOrNull { it.id == id } })

    private fun applyCategory(category: Category?) = _state.update { s ->
        if (category == null) {
            s.copy(categoryId = null)
        } else {
            val current = s.sticker ?: nextSticker.value?.sticker
            val used = usedStickers.value.toMutableList().apply { s.ownSticker?.let { remove(it) } }
            s.copy(categoryId = category.id, sticker = CategoryRules.stickerFor(category.shape, current?.color, used).sticker)
        }
    }

    /**
     * Nouvelle catégorie créée depuis le formulaire, sans changer d'écran (US-48) : elle est
     * aussitôt choisie pour la tâche. Un nom refusé (doublon créé entre-temps) ne change rien.
     */
    fun createCategory(name: String, shape: StickerShape) {
        viewModelScope.launch {
            val result = repository.createCategory(name, shape)
            if (result is CategoryResult.Saved) applyCategory(result.category)
        }
    }

    /**
     * Formulaire neuf pour une création, sans date choisie (décision du 17 déc.) ; le calendrier
     * s'ouvre sur le mois de [date] (période affichée par le bouton +, US-18).
     */
    fun reset(date: LocalDate = repository.today()) {
        val today = repository.today()
        _state.value = CreateTaskUiState(today = today, month = YearMonth.from(maxOf(date, today)), absences = _state.value.absences)
    }

    /** Gommette choisie dans le sélecteur (US-07). */
    fun onStickerChange(sticker: Sticker) = _state.update { it.copy(sticker = sticker) }

    /** Formulaire pré-rempli pour modifier une tâche existante (US-09). */
    fun startEdit(taskId: Long) {
        val today = repository.today()
        val absences = _state.value.absences
        _state.value = CreateTaskUiState(today = today, editingId = taskId, saving = true, absences = absences)
        viewModelScope.launch {
            val task = repository.task(taskId)
            _state.value = if (task == null) {
                CreateTaskUiState(today = today, finished = true, absences = absences)
            } else {
                stateOf(task, today).copy(absences = _state.value.absences)
            }
        }
    }

    private fun stateOf(task: Task, today: LocalDate): CreateTaskUiState {
        val s = task.schedule
        val (tab, weeks, monthMode) = TaskForm.controlsOf(s.recurrence)
        return CreateTaskUiState(
            name = task.name,
            today = today,
            pick = DatePick.of(s),
            month = YearMonth.from(s.start),
            original = s,
            repetition = tab,
            weeks = weeks,
            monthMode = monthMode,
            firm = task.firm,
            awayOk = task.awayOk,
            editingId = task.id,
            sticker = task.sticker,
            ownSticker = task.sticker,
            categoryId = task.categoryId,
        )
    }

    fun onNameChange(value: String) {
        // Pendant la saisie, seule l'erreur « trop long » s'affiche ; « vide » attend l'enregistrement.
        val error = TaskRules.validateName(value).takeIf { it == TaskRules.NameError.TOO_LONG }
        _state.update { it.copy(name = value, nameError = error) }
    }

    /**
     * Jour touché dans le calendrier : 1 jour = date fixe, 2ᵉ jour = créneau, 3ᵉ toucher = nouvelle
     * sélection, re-toucher la date fixe la désélectionne. Les jours passés du mois en cours sont
     * permis (début d'un créneau en cours), une date seule passée est refusée à l'enregistrement ;
     * les jours plus anciens sont ignorés, sauf les dates d'origine de la tâche modifiée.
     */
    fun onDayTap(day: LocalDate) = _state.update {
        if (!TaskForm.selectable(day, it.today, it.allowedPast)) it
        else it.copy(pick = it.pick.tap(day), awayLockMessage = false)
    }

    /** Lien « Effacer » : plus aucun jour choisi. */
    fun onClearDates() = _state.update { it.copy(pick = DatePick(), awayLockMessage = false) }

    /** Mois affiché ; la sélection en cours est gardée (créneau sur deux mois). */
    fun onMonthChange(month: YearMonth) = _state.update { it.copy(month = month) }

    fun onRepetitionChange(tab: Repetition) = _state.update { it.copy(repetition = tab) }

    fun onMonthModeChange(mode: MonthMode) = _state.update { it.copy(monthMode = mode) }

    fun onFirmChange(firm: Boolean) = _state.update { it.copy(firm = firm) }

    /**
     * « Faisable hors domicile ». Verrouillé quand la date tombe pendant une absence : la case
     * reste cochée et le message « Impossible de décocher » s'affiche.
     */
    fun onAwayOkChange(awayOk: Boolean) = _state.update {
        if (it.awayForced) it.copy(awayLockMessage = true) else it.copy(awayOk = awayOk, awayLockMessage = false)
    }

    /** « Chaque semaine » (1) à « Toutes les 52 semaines ». */
    fun onWeeksChange(weeks: Int) = _state.update { it.copy(weeks = weeks.coerceIn(1, TaskRules.MAX_WEEKS)) }

    fun save() {
        val current = _state.value
        if (current.saving || current.finished) return
        val error = TaskRules.validateName(current.name)
        if (error != null) {
            _state.update { it.copy(nameError = error) }
            return
        }
        val schedule = current.schedule() ?: return
        if (current.scheduleError != null) return
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            val id = current.editingId
            if (id == null) {
                val allocation = repository.createTask(
                    current.name,
                    schedule,
                    current.firm && current.isFixed,
                    awayOk = current.awayOkEffective,
                    sticker = current.sticker,
                    categoryId = current.categoryId,
                )
                _state.update { it.copy(saving = false, saved = allocation, finished = true) }
            } else {
                repository.updateTask(
                    id,
                    current.name,
                    schedule,
                    current.firm && current.isFixed,
                    awayOk = current.awayOkEffective,
                    sticker = current.sticker,
                    categoryId = current.categoryId,
                )
                _state.update { it.copy(saving = false, finished = true) }
            }
        }
    }

    /** Supprime la tâche modifiée (US-10). */
    fun delete() {
        val id = _state.value.editingId ?: return
        if (_state.value.saving) return
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            repository.deleteTask(id)
            _state.update { it.copy(saving = false, finished = true) }
        }
    }
}
