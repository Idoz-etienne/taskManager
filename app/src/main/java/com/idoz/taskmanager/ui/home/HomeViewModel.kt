package com.idoz.taskmanager.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.idoz.taskmanager.core.Absence
import com.idoz.taskmanager.core.AheadRules
import com.idoz.taskmanager.core.TaskAhead
import com.idoz.taskmanager.core.DateSpan
import com.idoz.taskmanager.core.DayDone
import com.idoz.taskmanager.core.DayPlan
import com.idoz.taskmanager.core.Encouragements
import com.idoz.taskmanager.data.InMemoryReturnGreetingStore
import com.idoz.taskmanager.data.ReturnGreetingStore
import kotlin.random.Random
import com.idoz.taskmanager.core.Greetings
import com.idoz.taskmanager.core.MonthGrid
import com.idoz.taskmanager.core.PeriodKind
import com.idoz.taskmanager.core.QuickAdd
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
import java.time.YearMonth

data class HomeUiState(
    val today: LocalDate,
    val weekStart: LocalDate,
    /** Vue affichée : semaine (défaut) ou mois (US-16). */
    val view: PeriodKind = PeriodKind.WEEK,
    /** Mois affiché en vue mois. */
    val month: YearMonth = YearMonth.from(weekStart),
    /** Jours affichés : les 7 de la semaine, ou la grille du mois (semaines complètes). */
    val days: List<DayPlan> = emptyList(),
    val todayItems: List<OccurrenceView> = emptyList(),
    /** Tout ce qui était prévu aujourd'hui est fait : la carte remplace la liste (règle S08, [DayDone]). */
    val allDone: Boolean = false,
    /** « Fait aujourd'hui », sous la carte. */
    val doneToday: List<OccurrenceView> = emptyList(),
    val loaded: Boolean = false,
    /** Conflits d'absence à arbitrer (bandeau et badge, US-31). */
    val pendingConflicts: Int = 0,
    /** Absences en cours aujourd'hui. */
    val absentToday: List<Absence> = emptyList(),
    /** Prénom de l'accueil (US-17), vide si non renseigné. */
    val firstName: String = "",
    /** Message du jour (US-17), choisi selon la situation du jour (incrément 9, US-57). */
    val message: String = "",
    /** Prise d'avance (US-36) : prochaine occurrence à faire et dernière faite en avance, par tâche. */
    val ahead: Map<Long, TaskAhead> = emptyMap(),
) {
    /** « Marquer faite » proposé dans la fenêtre du jour (US-36). */
    fun canMarkDone(o: OccurrenceView): Boolean =
        AheadRules.canMarkDone(o.occurrenceId, o.date, o.status, ahead[o.taskId]?.next?.id, today)

    /** « Bonjour Camille, » ou « Bonjour, ». */
    val greeting: String get() = if (firstName.isBlank()) "Bonjour," else "Bonjour $firstName,"

    /** Période affichée : la semaine, ou le mois calendaire (sans les jours voisins). */
    val period: DateSpan get() = when (view) {
        PeriodKind.WEEK -> DateSpan(weekStart, weekStart.plusDays(6))
        PeriodKind.MONTH -> DateSpan(month.atDay(1), month.atEndOfMonth())
    }

    /** La période affichée contient aujourd'hui (sinon : bouton « Aujourd'hui »). */
    val showsToday: Boolean get() = today in period

    /** Légende des absences (incrément 7) : absences qui touchent la période affichée, par date. */
    val periodAbsences: List<Absence>
        get() = days.flatMap { it.absences }
            .distinctBy { it.id }
            .filter { !it.end.isBefore(period.start) && !it.start.isAfter(period.end) }
            .sortedWith(compareBy({ it.start }, { it.id }))

    /** Bouton + (US-18) : date proposée pour une nouvelle tâche. */
    val newTaskDate: LocalDate get() = QuickAdd.taskDate(period.start, period.end, today)

    /** Bouton + (US-18) : dates proposées pour une nouvelle absence. */
    val newAbsence: DateSpan get() = QuickAdd.absence(period.start, period.end, view, today)
}

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val repository: TaskRepository,
    /** Prénom de l'accueil (réglages) ; vide par défaut. */
    private val firstName: StateFlow<String> = MutableStateFlow(""),
    private val greetings: Greetings = Greetings.DEFAULT,
    /** Retour d'absence déjà salué (réglages) ; en mémoire par défaut (tests). */
    private val returnGreetings: ReturnGreetingStore = InMemoryReturnGreetingStore(),
    /** Tirage des messages « tâche faite ». */
    private val random: Random = Random.Default,
) : ViewModel() {

    /**
     * Date du jour, vue, semaine et mois affichés, modifiés ensemble pour éviter tout état
     * intermédiaire.
     */
    private data class Period(
        val today: LocalDate,
        val weekStart: LocalDate,
        val view: PeriodKind = PeriodKind.WEEK,
        val month: YearMonth = YearMonth.from(today),
    ) {
        val days: List<LocalDate>
            get() = if (view == PeriodKind.WEEK) Planner.weekDays(weekStart) else MonthGrid.days(month)
    }

    private val period = MutableStateFlow(repository.today().let { Period(it, Planner.weekStart(it)) })

    val state: StateFlow<HomeUiState> = period
        .flatMapLatest { p ->
            val t = p.today
            val shown = p.days
            // Une seule requête couvre les jours affichés et aujourd'hui.
            val from = minOf(shown.first(), t)
            val to = maxOf(shown.last(), t)
            // Les créneaux en retard s'affichent sur aujourd'hui, même s'ils datent d'avant (US-22).
            combine(
                repository.observeBetween(from, to),
                combine(repository.observeOverdue(t), repository.observeDoneOn(t), ::Pair),
                combine(repository.observeCalendar(), repository.observePendingCount(), ::Pair),
                repository.observeAhead(t),
                firstName,
            ) { inRange, (overdue, doneToday), (calendar, conflicts), ahead, name ->
                val occurrences = (inRange + overdue).distinctBy { it.occurrenceId }
                val todayItems = Planner.todayList(t, occurrences, calendar)
                // Retour d'absence salué à la 1re ouverture après l'absence (inc.10).
                val previous = returnGreetings.read()
                val check = Encouragements.returnCheck(t, calendar, previous)
                if (check.record != previous) returnGreetings.write(check.record)
                HomeUiState(
                    today = t,
                    weekStart = p.weekStart,
                    view = p.view,
                    month = p.month,
                    days = Planner.days(shown, t, occurrences, calendar),
                    todayItems = todayItems,
                    allDone = DayDone.isAllDone(t, occurrences, todayItems),
                    doneToday = doneToday,
                    loaded = true,
                    pendingConflicts = conflicts,
                    absentToday = calendar.absencesOn(t),
                    firstName = name,
                    // Message bienveillant selon la situation du jour (incrément 9).
                    message = Encouragements.welcome(t, Encouragements.hasLate(todayItems, t), check.greet, greetings),
                    ahead = ahead,
                )
            }
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            HomeUiState(today = period.value.today, weekStart = period.value.weekStart, month = period.value.month),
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
            val wasOnCurrentMonth = p.month == YearMonth.from(p.today)
            p.copy(
                today = now,
                weekStart = if (wasOnCurrentWeek) Planner.weekStart(now) else p.weekStart,
                month = if (wasOnCurrentMonth) YearMonth.from(now) else p.month,
            )
        }
    }

    /** Appelé régulièrement pendant que l'app est ouverte : ne fait rien tant que le jour n'a pas changé. */
    fun onTick() {
        if (repository.today() != period.value.today) refreshToday()
    }

    fun previousWeek() = period.update { it.copy(weekStart = it.weekStart.minusWeeks(1)) }
    fun nextWeek() = period.update { it.copy(weekStart = it.weekStart.plusWeeks(1)) }

    /** Période précédente / suivante de la vue affichée (semaine ou mois). */
    fun previous() = period.update {
        if (it.view == PeriodKind.WEEK) it.copy(weekStart = it.weekStart.minusWeeks(1)) else it.copy(month = it.month.minusMonths(1))
    }

    fun next() = period.update {
        if (it.view == PeriodKind.WEEK) it.copy(weekStart = it.weekStart.plusWeeks(1)) else it.copy(month = it.month.plusMonths(1))
    }

    /** Retour à la semaine et au mois du jour (la vue affichée ne change pas). */
    fun backToToday() = period.update { it.copy(weekStart = Planner.weekStart(it.today), month = YearMonth.from(it.today)) }

    /**
     * Bascule semaine ↔ mois (US-16). Vers le mois : celui qui contient la semaine affichée
     * (le mois du jour si elle contient aujourd'hui). Vers la semaine : celle du jour si le mois
     * affiché le contient, sinon la 1ʳᵉ semaine du mois.
     */
    fun showView(view: PeriodKind) = period.update { p ->
        if (p.view == view) return@update p
        when (view) {
            PeriodKind.MONTH -> {
                val inWeek = p.today in DateSpan(p.weekStart, p.weekStart.plusDays(6))
                p.copy(view = view, month = if (inWeek) YearMonth.from(p.today) else YearMonth.from(p.weekStart.plusDays(3)))
            }
            PeriodKind.WEEK -> {
                val week = if (YearMonth.from(p.today) == p.month) Planner.weekStart(p.today) else Planner.weekStart(p.month.atDay(1))
                p.copy(view = view, weekStart = week)
            }
        }
    }

    /** Dernier message « tâche faite » montré : le suivant est différent. */
    private var lastDone: String? = null

    /**
     * Texte de confirmation après avoir coché (incrément 9, US-58) : « « Balai » faite. Une de
     * moins ! ». Message tiré au hasard depuis l'inc.10, et général (sans le nom de la tâche).
     */
    fun doneMessage(taskName: String): String {
        val message = Encouragements.randomDone(random, lastDone)
        lastDone = message
        return "« $taskName » faite. $message"
    }

    /** [fromDay] : jour du calendrier d'où l'on coche ; un jour passé compte pour R05 (22 déc.). */
    fun markDone(occurrenceId: Long, fromDay: LocalDate? = null) {
        val pastDay = fromDay != null && fromDay.isBefore(repository.today())
        viewModelScope.launch { repository.markDone(occurrenceId, fromPastDay = pastDay) }
    }

    /** Fixe [day] dans le créneau, ou retire le jour fixé si [day] est null (US-15). */
    fun pinDay(occurrenceId: Long, day: LocalDate?) {
        viewModelScope.launch { repository.pinDay(occurrenceId, day) }
    }

    /** Rattraper une manquée (incrément 13, RAT-01). */
    fun catchUp(occurrenceId: Long) {
        viewModelScope.launch { repository.catchUp(occurrenceId) }
    }

    /** « Annuler » du rattrapage : l'occurrence redevient manquée. */
    fun undoCatchUp(occurrenceId: Long) {
        viewModelScope.launch { repository.undoCatchUp(occurrenceId) }
    }

    /** Annule « faite » : bouton « Annuler » proposé juste après avoir coché (swipe ou fenêtre du jour). */
    fun undoDone(occurrenceId: Long) {
        viewModelScope.launch { repository.undoDone(occurrenceId) }
    }
}
