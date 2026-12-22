package com.idoz.taskmanager.ui.create

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.idoz.taskmanager.core.Category
import com.idoz.taskmanager.core.CategoryRules
import com.idoz.taskmanager.core.Absence
import com.idoz.taskmanager.core.Activity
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
    /** Modification : dernier changement enregistré automatiquement, annulable 5 s (barre « Annuler »). */
    val undo: UndoNotice? = null,
    /** Activité (F5, modification d'une tâche récurrente) : toute l'année, saison ou pause. */
    val activityMode: ActivityMode = ActivityMode.ALWAYS,
    /** Mois de la saison choisis (mode [ActivityMode.SEASON]). */
    val seasonMonths: Set<java.time.Month> = emptySet(),
    /** Date de reprise choisie (mode [ActivityMode.PAUSE]), obligatoire. */
    val resumeOn: LocalDate? = null,
) {
    /** Activité choisie, ou null tant qu'elle n'est pas valable (saison sans mois, pause sans date). */
    val activity: Activity?
        get() = when (activityMode) {
            ActivityMode.ALWAYS -> Activity.ALWAYS
            ActivityMode.SEASON -> if (seasonMonths.isEmpty()) null else Activity(seasonMonths = Activity.season(seasonMonths))
            ActivityMode.PAUSE -> resumeOn?.takeIf { Activity.validResume(it, today) }?.let { Activity(resumeOn = it) }
        }

    /** Le bloc « Activité » n'existe que pour une tâche récurrente. */
    val canHaveActivity: Boolean get() = repetition != Repetition.NONE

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

/** Réglage enregistré automatiquement en modification (texte de la barre « … enregistré »). */
enum class SavedWhat { NAME, DATE, REPETITION, FIRM, AWAY, CATEGORY, STICKER, ACTIVITY }

/** Activité d'une tâche (F5) : les trois choix du bloc « Activité ». */
enum class ActivityMode { ALWAYS, SEASON, PAUSE }

/** Valeurs enregistrées d'une tâche modifiée : ce que « Annuler » remet. */
data class EditSnapshot(
    val name: String,
    val pick: DatePick,
    val repetition: Repetition,
    val weeks: Int,
    val monthMode: MonthMode,
    val firm: Boolean,
    val awayOk: Boolean,
    val sticker: Sticker?,
    val categoryId: Long?,
    val activity: Activity = Activity.ALWAYS,
)

/** Barre « … enregistrée · Annuler » : [id] change à chaque enregistrement (relance des 5 s). */
data class UndoNotice(val id: Long, val what: SavedWhat, val previous: EditSnapshot)

/**
 * Formulaire de tâche. En modification (1.3.0, maquette du 22 déc.), chaque changement valable
 * est enregistré aussitôt, sauf le nom (à la fermeture du clavier, [commitName]) et la date
 * (après [dateSaveDelayMs] sans nouveau toucher, pour qu'un créneau en cours de sélection ne
 * soit pas enregistré comme date fixe). Un réglage invalide n'est pas enregistré.
 */
class CreateTaskViewModel(
    private val repository: TaskRepository,
    private val dateSaveDelayMs: Long = 1_500L,
) : ViewModel() {

    /** Dernières valeurs enregistrées de la tâche modifiée. */
    private var committed: EditSnapshot? = null
    private var pendingDate: Job? = null
    private var undoCounter = 0L

    /** Nombre d'appuis sur « Annuler » : un enregistrement demandé avant un appui est périmé. */
    private var undoneCount = 0
    private val saveLock = Mutex()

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

    private fun applyCategory(category: Category?) {
        updateCategory(category)
        changed(SavedWhat.CATEGORY)
    }

    private fun updateCategory(category: Category?) = _state.update { s ->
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
        clearAutosave()
        val today = repository.today()
        _state.value = CreateTaskUiState(today = today, month = YearMonth.from(maxOf(date, today)), absences = _state.value.absences)
    }

    /** Gommette choisie dans le sélecteur (US-07). */
    fun onStickerChange(sticker: Sticker) {
        _state.update { it.copy(sticker = sticker) }
        changed(SavedWhat.STICKER)
    }

    /** Formulaire pré-rempli pour modifier une tâche existante (US-09). */
    fun startEdit(taskId: Long) {
        clearAutosave()
        val today = repository.today()
        val absences = _state.value.absences
        _state.value = CreateTaskUiState(today = today, editingId = taskId, saving = true, absences = absences)
        viewModelScope.launch {
            val task = repository.task(taskId)
            val loaded = if (task == null) {
                CreateTaskUiState(today = today, finished = true, absences = absences)
            } else {
                stateOf(task, today).copy(absences = _state.value.absences)
            }
            // Référence des enregistrements posée avant d'afficher : dès que le formulaire est
            // visible, une modification doit pouvoir être comparée à la tâche enregistrée.
            committed = if (task == null) null else loaded.snapshot()
            _state.value = loaded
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
            activityMode = when {
                task.activity.isPaused(today) -> ActivityMode.PAUSE
                task.activity.seasonMonths != null -> ActivityMode.SEASON
                else -> ActivityMode.ALWAYS
            },
            seasonMonths = task.activity.seasonMonths.orEmpty(),
            resumeOn = task.activity.resumeOn?.takeIf { task.activity.isPaused(today) },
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
    fun onDayTap(day: LocalDate) {
        _state.update {
            if (!TaskForm.selectable(day, it.today, it.allowedPast)) it
            else it.copy(pick = it.pick.tap(day), awayLockMessage = false)
        }
        changed(SavedWhat.DATE)
    }

    /** Lien « Effacer » : plus aucun jour choisi (rien n'est enregistré tant qu'il n'y a pas de date). */
    fun onClearDates() {
        _state.update { it.copy(pick = DatePick(), awayLockMessage = false) }
        changed(SavedWhat.DATE)
    }

    /** Mois affiché ; la sélection en cours est gardée (créneau sur deux mois). */
    fun onMonthChange(month: YearMonth) = _state.update { it.copy(month = month) }

    fun onRepetitionChange(tab: Repetition) {
        _state.update { it.copy(repetition = tab) }
        changed(SavedWhat.REPETITION)
    }

    fun onMonthModeChange(mode: MonthMode) {
        _state.update { it.copy(monthMode = mode) }
        changed(SavedWhat.REPETITION)
    }

    fun onFirmChange(firm: Boolean) {
        _state.update { it.copy(firm = firm) }
        changed(SavedWhat.FIRM)
    }

    /**
     * « Faisable hors domicile ». Verrouillé quand la date tombe pendant une absence : la case
     * reste cochée et le message « Impossible de décocher » s'affiche.
     */
    fun onAwayOkChange(awayOk: Boolean) {
        _state.update {
            if (it.awayForced) it.copy(awayLockMessage = true) else it.copy(awayOk = awayOk, awayLockMessage = false)
        }
        changed(SavedWhat.AWAY)
    }

    /** « Chaque semaine » (1) à « Toutes les 52 semaines ». */
    fun onWeeksChange(weeks: Int) {
        _state.update { it.copy(weeks = weeks.coerceIn(1, TaskRules.MAX_WEEKS)) }
        changed(SavedWhat.REPETITION)
    }

    /** Bloc « Activité » (F5) : toute l'année, saison ou pause. */
    fun onActivityModeChange(mode: ActivityMode) {
        _state.update { it.copy(activityMode = mode) }
        changed(SavedWhat.ACTIVITY)
    }

    /** Mois touché dans la saison : ajouté ou retiré. */
    fun onSeasonMonthToggle(month: java.time.Month) {
        _state.update { s -> s.copy(seasonMonths = if (month in s.seasonMonths) s.seasonMonths - month else s.seasonMonths + month) }
        changed(SavedWhat.ACTIVITY)
    }

    /** Date de reprise de la pause (après aujourd'hui). */
    fun onResumeChange(day: LocalDate) {
        _state.update { it.copy(resumeOn = day) }
        changed(SavedWhat.ACTIVITY)
    }

    // ------------------------------------------------------------ Sauvegarde automatique (modification)

    private fun clearAutosave() {
        pendingDate?.cancel()
        pendingDate = null
        committed = null
        _state.update { it.copy(undo = null) }
    }

    /** Un réglage a changé : en modification, il est enregistré (la date, après un court délai). */
    private fun changed(what: SavedWhat) {
        if (committed == null) return
        pendingDate?.cancel()
        pendingDate = null
        val asked = undoneCount
        if (what == SavedWhat.DATE) {
            pendingDate = viewModelScope.launch {
                delay(dateSaveDelayMs)
                persist(what, asked)
            }
        } else {
            viewModelScope.launch { persist(what, asked) }
        }
    }

    /**
     * Nom : enregistré quand le clavier se ferme. Vide ou trop long : refusé (message sous le
     * champ), l'ancien nom reste enregistré.
     */
    fun commitName() {
        val base = committed ?: return
        val error = TaskRules.validateName(_state.value.name)
        if (error != null) {
            _state.update { it.copy(nameError = error) }
            return
        }
        _state.update { it.copy(nameError = null) }
        val asked = undoneCount
        if (_state.value.name.trim() != base.name.trim()) viewModelScope.launch { persist(SavedWhat.NAME, asked) }
    }

    /** En quittant l'écran : la date en attente est enregistrée tout de suite. */
    fun flush() {
        val pending = pendingDate ?: return
        if (!pending.isActive) return
        pending.cancel()
        pendingDate = null
        viewModelScope.launch { persist(SavedWhat.DATE, undoneCount) }
    }

    /** « Annuler » : remet les valeurs d'avant le dernier enregistrement, et les enregistre. */
    fun undo() {
        val notice = _state.value.undo ?: return
        pendingDate?.cancel()
        pendingDate = null
        undoneCount++
        val previous = notice.previous
        _state.update {
            it.copy(
                name = previous.name,
                nameError = null,
                pick = previous.pick,
                repetition = previous.repetition,
                weeks = previous.weeks,
                monthMode = previous.monthMode,
                firm = previous.firm,
                awayOk = previous.awayOk,
                sticker = previous.sticker,
                categoryId = previous.categoryId,
                activityMode = when {
                    previous.activity.resumeOn != null -> ActivityMode.PAUSE
                    previous.activity.seasonMonths != null -> ActivityMode.SEASON
                    else -> ActivityMode.ALWAYS
                },
                seasonMonths = previous.activity.seasonMonths.orEmpty(),
                resumeOn = previous.activity.resumeOn,
                undo = null,
            )
        }
        viewModelScope.launch {
            saveLock.withLock {
                val id = _state.value.editingId ?: return@withLock
                write(id, previous)
                committed = previous
            }
        }
    }

    /** La barre « Annuler » a fini ses 5 s. */
    fun dismissUndo(id: Long) = _state.update { if (it.undo?.id == id) it.copy(undo = null) else it }

    /** [asked] : valeur de [undoneCount] au moment du changement. */
    private suspend fun persist(what: SavedWhat, asked: Int) = saveLock.withLock {
        if (asked != undoneCount) return@withLock // « Annuler » touché entre-temps : il remet tout
        val base = committed ?: return@withLock
        val s = _state.value
        val id = s.editingId ?: return@withLock
        if (s.schedule() == null || s.scheduleError != null || s.activity == null) return@withLock
        // Le nom n'est repris que quand on l'enregistre lui-même (fermeture du clavier).
        val name = if (what == SavedWhat.NAME) s.name.trim() else base.name
        if (TaskRules.validateName(name) != null) return@withLock
        val next = s.snapshot().copy(name = name)
        if (next == base) return@withLock
        write(id, next)
        committed = next
        // « Annuler » touché pendant l'écriture : la barre ne doit pas revenir.
        if (asked != undoneCount) return@withLock
        // Plusieurs changements du même réglage à la suite : « Annuler » revient avant le premier.
        val previous = _state.value.undo?.takeIf { it.what == what }?.previous ?: base
        _state.update { it.copy(undo = UndoNotice(++undoCounter, what, previous)) }
    }

    private suspend fun write(id: Long, snap: EditSnapshot) {
        val schedule = snap.pick.schedule(TaskForm.recurrence(snap.repetition, snap.weeks, snap.monthMode)) ?: return
        val forced = TaskForm.awayForced(snap.pick, _state.value.calendar)
        repository.updateTask(
            id,
            snap.name,
            schedule,
            snap.firm && snap.pick.isFixed,
            awayOk = snap.awayOk || forced,
            sticker = snap.sticker,
            categoryId = snap.categoryId,
            activity = snap.activity,
        )
    }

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
        pendingDate?.cancel()
        _state.update { it.copy(saving = true, undo = null) }
        viewModelScope.launch {
            repository.deleteTask(id)
            _state.update { it.copy(saving = false, finished = true) }
        }
    }
}

private fun CreateTaskUiState.snapshot() = EditSnapshot(
    name = name.trim(),
    pick = pick,
    repetition = repetition,
    weeks = weeks,
    monthMode = monthMode,
    firm = firm,
    awayOk = awayOk,
    sticker = sticker,
    categoryId = categoryId,
    activity = if (repetition == Repetition.NONE) Activity.ALWAYS else activity ?: Activity.ALWAYS,
)
