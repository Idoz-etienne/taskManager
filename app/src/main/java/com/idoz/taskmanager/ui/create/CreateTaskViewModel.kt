package com.idoz.taskmanager.ui.create

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.idoz.taskmanager.core.Category
import com.idoz.taskmanager.core.CategoryRules
import com.idoz.taskmanager.core.Planner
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

enum class ScheduleKind { FIXED, SLOT }

enum class RecurrenceChoice { NONE, WEEKLY, EVERY_N_WEEKS, MONTHLY_DATE, MONTHLY_WEEKDAY }

data class CreateTaskUiState(
    val name: String = "",
    /** Date fixe, ou premier jour du créneau. */
    val date: LocalDate,
    /** Aujourd'hui : aucune date antérieure ne peut être choisie. */
    val today: LocalDate = date,
    val kind: ScheduleKind = ScheduleKind.FIXED,
    /** Dernier jour du créneau. */
    val endDate: LocalDate = date,
    val recurrence: RecurrenceChoice = RecurrenceChoice.NONE,
    /** N de « toutes les N semaines ». */
    val weeks: Int = 2,
    /** Date ferme (US-05) ; faux = date flexible (défaut). Sans effet pour un créneau. */
    val firm: Boolean = false,
    /** Faisable hors domicile (US-06) : « non » par défaut. */
    val awayOk: Boolean = false,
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

    fun schedule(): Schedule {
        val r = when (recurrence) {
            RecurrenceChoice.NONE -> Recurrence.None
            RecurrenceChoice.WEEKLY -> Recurrence.EveryWeeks(1)
            RecurrenceChoice.EVERY_N_WEEKS -> Recurrence.EveryWeeks(weeks)
            RecurrenceChoice.MONTHLY_DATE -> Recurrence.MonthlySameDate
            RecurrenceChoice.MONTHLY_WEEKDAY -> Recurrence.MonthlySameWeekday
        }
        return when (kind) {
            ScheduleKind.FIXED -> Schedule.Fixed(date, r)
            ScheduleKind.SLOT -> Schedule.Slot(date, endDate, r)
        }
    }

    /** Erreur de planification, affichée en direct (fin avant début, créneau trop long, passé…). */
    val scheduleError: TaskRules.ScheduleError? get() = TaskRules.validateSchedule(schedule(), today, original)

    /** Date d'origine encore sélectionnable bien que passée (modification d'une tâche ancienne). */
    val allowedPastDate: LocalDate? get() = original?.start?.takeIf { it.isBefore(today) }

    /** Date jamais antérieure à aujourd'hui, sauf la date d'origine de la tâche modifiée. */
    fun notPast(day: LocalDate): LocalDate = if (day.isBefore(today) && day != allowedPastDate) today else day
}

class CreateTaskViewModel(private val repository: TaskRepository) : ViewModel() {

    private val _state = MutableStateFlow(CreateTaskUiState(date = repository.today()))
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

    /** Formulaire neuf pour une création, à la date [date] (bouton + pré-rempli, US-18). */
    fun reset(date: LocalDate = repository.today()) {
        val today = repository.today()
        _state.value = CreateTaskUiState(date = maxOf(date, today), today = today)
    }

    /** Gommette choisie dans le sélecteur (US-07). */
    fun onStickerChange(sticker: Sticker) = _state.update { it.copy(sticker = sticker) }

    /** Formulaire pré-rempli pour modifier une tâche existante (US-09). */
    fun startEdit(taskId: Long) {
        _state.value = CreateTaskUiState(date = repository.today(), editingId = taskId, saving = true)
        val today = repository.today()
        viewModelScope.launch {
            val task = repository.task(taskId)
            _state.value = if (task == null) {
                CreateTaskUiState(date = repository.today(), finished = true)
            } else {
                stateOf(task, today)
            }
        }
    }

    private fun stateOf(task: Task, today: LocalDate): CreateTaskUiState {
        val s = task.schedule
        val (choice, weeks) = when (val r = s.recurrence) {
            Recurrence.None -> RecurrenceChoice.NONE to 2
            is Recurrence.EveryWeeks ->
                if (r.weeks == 1) RecurrenceChoice.WEEKLY to 2 else RecurrenceChoice.EVERY_N_WEEKS to r.weeks
            Recurrence.MonthlySameDate -> RecurrenceChoice.MONTHLY_DATE to 2
            Recurrence.MonthlySameWeekday -> RecurrenceChoice.MONTHLY_WEEKDAY to 2
        }
        return CreateTaskUiState(
            name = task.name,
            date = s.start,
            today = today,
            original = s,
            kind = if (s is Schedule.Slot) ScheduleKind.SLOT else ScheduleKind.FIXED,
            endDate = (s as? Schedule.Slot)?.end ?: s.start,
            recurrence = choice,
            weeks = weeks,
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

    /** Date fixe, ou début du créneau : la fin suit pour garder la même durée. */
    fun onDateChange(date: LocalDate) = _state.update {
        val length = java.time.temporal.ChronoUnit.DAYS.between(it.date, it.endDate).coerceAtLeast(0)
        it.copy(date = date, endDate = date.plusDays(length))
    }

    fun onEndDateChange(date: LocalDate) = _state.update { it.copy(endDate = date) }

    /** Période du créneau choisie sur le calendrier : elle définit la 1ʳᵉ occurrence. */
    fun onRangeChange(start: LocalDate, end: LocalDate) = _state.update { it.copy(date = start, endDate = end) }

    /** Passer en créneau propose par défaut la semaine (lundi → dimanche) de la date choisie. */
    fun onKindChange(kind: ScheduleKind) = _state.update {
        when {
            kind == it.kind -> it
            kind == ScheduleKind.SLOT -> {
                // Semaine de la date choisie, ou la semaine en cours si cette date est passée.
                val monday = Planner.weekStart(maxOf(it.date, it.today))
                it.copy(kind = kind, date = monday, endDate = monday.plusDays(6))
            }
            // Le lundi du créneau peut être passé : la date fixe repart alors d'aujourd'hui.
            else -> it.notPast(it.date).let { d -> it.copy(kind = kind, date = d, endDate = d) }
        }
    }

    fun onFirmChange(firm: Boolean) = _state.update { it.copy(firm = firm) }

    fun onAwayOkChange(awayOk: Boolean) = _state.update { it.copy(awayOk = awayOk) }

    fun onRecurrenceChange(choice: RecurrenceChoice) = _state.update { it.copy(recurrence = choice) }

    fun onWeeksChange(weeks: Int) = _state.update { it.copy(weeks = weeks.coerceIn(2, TaskRules.MAX_WEEKS)) }

    fun save() {
        val current = _state.value
        if (current.saving || current.finished) return
        val error = TaskRules.validateName(current.name)
        if (error != null) {
            _state.update { it.copy(nameError = error) }
            return
        }
        if (current.scheduleError != null) return
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            val id = current.editingId
            if (id == null) {
                val allocation = repository.createTask(
                    current.name,
                    current.schedule(),
                    current.firm && current.kind == ScheduleKind.FIXED,
                    awayOk = current.awayOk,
                    sticker = current.sticker,
                    categoryId = current.categoryId,
                )
                _state.update { it.copy(saving = false, saved = allocation, finished = true) }
            } else {
                repository.updateTask(
                    id,
                    current.name,
                    current.schedule(),
                    current.firm && current.kind == ScheduleKind.FIXED,
                    awayOk = current.awayOk,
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
