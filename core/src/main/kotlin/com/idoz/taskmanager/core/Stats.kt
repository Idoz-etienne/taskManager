package com.idoz.taskmanager.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Une occurrence faite, vue par les statistiques (incrément 9). [doneAt] : heure de réalisation
 * en heure de l'app (null pour un historique sans heure, ex. import ancien) ; [date] : date de
 * l'occurrence, utilisée à défaut.
 */
data class DoneRecord(
    val taskId: Long,
    val taskName: String,
    val sticker: Sticker,
    val categoryId: Long?,
    val taskActive: Boolean,
    val date: LocalDate,
    val doneAt: LocalDateTime?,
) {
    /** Jour où la tâche a été faite : jour de l'app de [doneAt] (journée qui commence à 4 h), sinon [date]. */
    val doneDay: LocalDate get() = doneAt?.let(AppDay::of) ?: date
}

/** Moment de la journée (« moment préféré »). */
enum class DayMoment(val label: String) {
    MORNING("le matin"),
    NOON("le midi"),
    AFTERNOON("l'après-midi"),
    EVENING("le soir"),
    ;

    companion object {
        /** Matin 4 h–12 h, midi 12 h–14 h, après-midi 14 h–18 h, soir 18 h–4 h. */
        fun of(time: LocalTime): DayMoment = when (time.hour) {
            in 4..11 -> MORNING
            in 12..13 -> NOON
            in 14..17 -> AFTERNOON
            else -> EVENING
        }
    }
}

/** Barre d'une semaine : tâches faites, et jours d'absence de la semaine (0 à 7). */
data class WeekBar(val weekStart: LocalDate, val done: Int, val absentDays: Int)

/** Tâches faites d'une catégorie (null = « Sans catégorie »). */
data class CategoryCount(val category: Category?, val done: Int)

/** Tâche parmi les plus faites. */
data class TaskCount(val taskId: Long, val name: String, val sticker: Sticker, val done: Int)

/**
 * Écran Statistiques (incrément 9) : uniquement des compteurs positifs et cumulés. Ni
 * pourcentage, ni tâche manquée, ni série, ni comparaison.
 */
data class StatsSummary(
    /** Chiffre héros : tâches faites depuis le début. */
    val total: Int,
    val thisWeek: Int,
    val thisMonth: Int,
    val thisYear: Int,
    /** Les [Stats.WEEKS] dernières semaines, de la plus ancienne à la semaine en cours. */
    val weeks: List<WeekBar>,
    /** Catégories ayant au moins une tâche faite, de la plus fournie à la moins fournie. */
    val categories: List<CategoryCount>,
    /** Jusqu'à 3 tâches (actives), les plus faites d'abord. */
    val topTasks: List<TaskCount>,
    /** Moment préféré, ou null tant qu'il y a moins de [Stats.MOMENT_THRESHOLD] tâches avec heure. */
    val favoriteMoment: DayMoment?,
    /** Tâches avec heure qu'il manque avant d'afficher le moment préféré (0 quand il s'affiche). */
    val tasksBeforeMoment: Int,
)

object Stats {
    /** Nombre de semaines des barres. */
    const val WEEKS = 8

    /** Tâches faites avec une heure connue avant d'afficher le moment préféré. */
    const val MOMENT_THRESHOLD = 20

    /** Taille du top des tâches. */
    const val TOP = 3

    fun summarize(
        records: List<DoneRecord>,
        today: LocalDate,
        categories: List<Category> = emptyList(),
        absences: AbsenceCalendar = AbsenceCalendar.EMPTY,
    ): StatsSummary {
        val days = records.map { it.doneDay }
        val week = Planner.weekStart(today)
        // Les tâches cochées en avance comptent le jour où elles ont été faites (jamais après aujourd'hui).
        fun countFrom(start: LocalDate) = days.count { !it.isBefore(start) && !it.isAfter(today) }
        return StatsSummary(
            total = records.size,
            thisWeek = countFrom(week),
            thisMonth = countFrom(today.withDayOfMonth(1)),
            thisYear = countFrom(today.withDayOfYear(1)),
            weeks = weekBars(days, today, absences),
            categories = byCategory(records, categories),
            topTasks = topTasks(records),
            favoriteMoment = favoriteMoment(records),
            tasksBeforeMoment = (MOMENT_THRESHOLD - records.count { it.doneAt != null }).coerceAtLeast(0),
        )
    }

    /** Barres des [WEEKS] dernières semaines ; les jours d'absence ne comptent que jusqu'à aujourd'hui. */
    fun weekBars(days: List<LocalDate>, today: LocalDate, absences: AbsenceCalendar): List<WeekBar> {
        val current = Planner.weekStart(today)
        return (WEEKS - 1 downTo 0).map { back ->
            val start = current.minusWeeks(back.toLong())
            val end = start.plusDays(6)
            val absent = Planner.weekDays(start).count { !it.isAfter(today) && absences.isBlocked(it) }
            WeekBar(start, days.count { !it.isBefore(start) && !it.isAfter(end) }, absent)
        }
    }

    /**
     * Tâches faites par catégorie actuelle de la tâche. Une catégorie supprimée n'existe plus :
     * ses tâches sont alors « Sans catégorie ». À égalité, ordre des noms de catégorie, « Sans
     * catégorie » en dernier.
     */
    fun byCategory(records: List<DoneRecord>, categories: List<Category>): List<CategoryCount> {
        val known = categories.associateBy { it.id }
        val counts = records.groupingBy { it.categoryId?.let(known::get) }.eachCount()
        val order = CategoryRules.sorted(categories).withIndex().associate { (i, c) -> c.id to i }
        return counts.entries
            .map { (category, n) -> CategoryCount(category, n) }
            .sortedWith(compareBy({ -it.done }, { it.category?.let { c -> order[c.id] } ?: Int.MAX_VALUE }))
    }

    /** Les [TOP] tâches actives les plus faites ; à égalité, la plus récemment faite d'abord, puis le nom. */
    fun topTasks(records: List<DoneRecord>): List<TaskCount> =
        records.filter { it.taskActive }
            .groupBy { it.taskId }
            .values
            .sortedWith(
                compareByDescending<List<DoneRecord>> { it.size }
                    .thenByDescending { group -> group.maxOf { it.doneDay } }
                    .thenBy { CategoryRules.key(it.last().taskName) },
            )
            .take(TOP)
            .map { group -> group.last().let { TaskCount(it.taskId, it.taskName, it.sticker, group.size) } }

    /**
     * Moment où l'on fait le plus de tâches, à partir de [MOMENT_THRESHOLD] tâches avec heure.
     * À égalité, le plus tôt dans la journée.
     */
    fun favoriteMoment(records: List<DoneRecord>): DayMoment? {
        val times = records.mapNotNull { it.doneAt?.toLocalTime() }
        if (times.size < MOMENT_THRESHOLD) return null
        val counts = times.groupingBy(DayMoment::of).eachCount()
        return DayMoment.entries.maxWith(compareBy<DayMoment> { counts[it] ?: 0 }.thenByDescending { it.ordinal })
    }

    /** Hauteur relative d'une barre (0 à 1) par rapport à la plus haute ; 0 si aucune tâche faite. */
    fun barRatio(bar: WeekBar, bars: List<WeekBar>): Float {
        val max = bars.maxOfOrNull { it.done } ?: 0
        return if (max == 0) 0f else bar.done.toFloat() / max
    }
}

/**
 * Historique fictif pour les Outils de test (incrément 9, APK debug) : [count] tâches faites,
 * réparties sur les [weeks] dernières semaines, jamais après [now]. Heures entre 6 h et 23 h 30,
 * plus nombreuses le soir ; tâches de poids décroissants (la première est la plus faite).
 */
object HistorySample {
    const val COUNT = 60
    const val WEEKS = 10
    const val TASKS = 4

    /** Une tâche faite : rang de la tâche (0 à [tasks] − 1) et heure de réalisation. */
    data class Entry(val task: Int, val at: LocalDateTime)

    private val taskWeights = listOf(40, 25, 20, 15)

    /** Poids des moments : matin, midi, après-midi, soir. */
    private val momentHours = listOf(6..11, 12..13, 14..17, 18..23)
    private val momentWeights = listOf(30, 10, 25, 35)

    fun generate(
        now: LocalDateTime,
        random: kotlin.random.Random,
        count: Int = COUNT,
        weeks: Int = WEEKS,
        tasks: Int = TASKS,
    ): List<Entry> {
        val today = AppDay.of(now)
        val first = today.minusDays(weeks * 7L - 1)
        return List(count) {
            var at: LocalDateTime
            do {
                val day = first.plusDays(random.nextLong(weeks * 7L))
                val hours = momentHours[pick(momentWeights, random)]
                val hour = hours.first + random.nextInt(hours.last - hours.first + 1)
                val minute = if (hour == 23) random.nextInt(31) else random.nextInt(60)
                at = day.atTime(hour, minute)
            } while (at.isAfter(now))
            Entry(pick(taskWeights.take(tasks), random), at)
        }.sortedBy { it.at }
    }

    private fun pick(weights: List<Int>, random: kotlin.random.Random): Int {
        var r = random.nextInt(weights.sum())
        weights.forEachIndexed { i, w ->
            if (r < w) return i
            r -= w
        }
        return weights.lastIndex
    }
}
