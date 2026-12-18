package com.idoz.taskmanager.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Une occurrence faite, vue par les statistiques (incrément 9). [doneAt] : heure de réalisation
 * en heure de l'app (null pour un historique sans heure, ex. import ancien) ; [date] : date
 * prévue de l'occurrence (après décalages), ou premier jour du créneau jusqu'à [endDate] ;
 * [pinnedDate] : jour fixé dans le créneau.
 */
data class DoneRecord(
    val taskId: Long,
    val taskName: String,
    val sticker: Sticker,
    val categoryId: Long?,
    val taskActive: Boolean,
    val date: LocalDate,
    val doneAt: LocalDateTime?,
    val endDate: LocalDate = date,
    val pinnedDate: LocalDate? = null,
    /** Rattrapée après avoir été manquée (incrément 13, RAT-03) : compte au jour du rattrapage. */
    val caughtUp: Boolean = false,
) {
    /** Jour où la tâche a été faite : jour de l'app de [doneAt] (journée qui commence à 4 h), sinon [date]. */
    val doneDay: LocalDate get() = doneAt?.let(AppDay::of) ?: date

    /**
     * Jour pour lequel la tâche compte (choix tranchés le 17 déc., inc.10). Date fixe : le jour
     * PRÉVU (sa date après décalages), même cochée en avance ou en retard. Créneau : le jour où
     * elle a été faite, même hors du créneau et même si un jour était fixé.
     */
    val plannedDay: LocalDate
        get() = if (endDate == date && !caughtUp) date else doneDay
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
        val days = records.map { it.plannedDay }
        val week = Planner.weekStart(today)
        // Chaque tâche compte pour son jour prévu : cochée en avance, elle peut compter pour un
        // jour à venir de la semaine, du mois ou de l'année en cours.
        fun countIn(start: LocalDate, end: LocalDate) = days.count { !it.isBefore(start) && !it.isAfter(end) }
        return StatsSummary(
            total = records.size,
            thisWeek = countIn(week, week.plusDays(6)),
            thisMonth = countIn(today.withDayOfMonth(1), today.withDayOfMonth(today.lengthOfMonth())),
            thisYear = countIn(today.withDayOfYear(1), today.withDayOfYear(today.lengthOfYear())),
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
                    .thenByDescending { group -> group.maxOf { it.plannedDay } }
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

    /** Fenêtre du moment habituel du rappel (inc.14 C4) : les 8 dernières semaines. */
    const val RECENT_MOMENT_DAYS = 56L

    /**
     * Moment habituel pour le rappel (inc.14 C4) : [favoriteMoment] sur les tâches faites les
     * [RECENT_MOMENT_DAYS] derniers jours (jour réel), aujourd'hui compris.
     */
    fun recentMoment(records: List<DoneRecord>, today: LocalDate): DayMoment? {
        val from = today.minusDays(RECENT_MOMENT_DAYS - 1)
        return favoriteMoment(records.filter { !it.doneDay.isBefore(from) && !it.doneDay.isAfter(today) })
    }

    /** Hauteur relative d'une barre (0 à 1) par rapport à la plus haute ; 0 si aucune tâche faite. */
    fun barRatio(bar: WeekBar, bars: List<WeekBar>): Float {
        val max = bars.maxOfOrNull { it.done } ?: 0
        return if (max == 0) 0f else bar.done.toFloat() / max
    }
}

/**
 * Historique fictif pour les Outils de test (APK debug) : [COUNT] = 100 occurrences sur les
 * [WEEKS] dernières semaines (répartition validée le 17 déc., inc.10) :
 * - [DONE] ≈ 70 faites, dont environ 1 sur 3 après 1 ou 2 décalages (fantômes sur les jours quittés) ;
 * - [MISSED] ≈ 25 manquées (la moitié après 2 décalages) ;
 * - [LATE] ≈ 5 en retard aujourd'hui (date flexible décalée 1 ou 2 fois, à faire).
 * Seules les faites comptent dans les statistiques. Heures entre 6 h et 23 h 30, plus
 * nombreuses le soir ; tâches de poids décroissants (la première est la plus fréquente).
 */
object HistorySample {
    const val COUNT = 100
    const val DONE = 70
    const val MISSED = 25
    const val LATE = 5
    const val WEEKS = 10
    const val TASKS = 4

    /**
     * Une occurrence fictive : rang de la tâche (0 à [TASKS] − 1), date actuelle (après
     * [shifts] décalages), statut, et heure de réalisation pour une faite.
     */
    data class Entry(
        val task: Int,
        val date: LocalDate,
        val status: OccurrenceStatus,
        val shifts: Int = 0,
        val at: LocalDateTime? = null,
    )

    private val taskWeights = listOf(40, 25, 20, 15)

    /** Poids des moments : matin, midi, après-midi, soir. */
    private val momentHours = listOf(6..11, 12..13, 14..17, 18..23)
    private val momentWeights = listOf(30, 10, 25, 35)

    fun generate(now: LocalDateTime, random: kotlin.random.Random): List<Entry> {
        val today = AppDay.of(now)
        val first = today.minusDays(WEEKS * 7L - 1)
        fun task() = pick(taskWeights, random)
        fun shifts() = 1 + random.nextInt(2)

        val done = List(DONE) {
            val shifted = random.nextInt(3) == 0
            var at: LocalDateTime
            do {
                val day = first.plusDays(random.nextLong(WEEKS * 7L))
                val hours = momentHours[pick(momentWeights, random)]
                val hour = hours.first + random.nextInt(hours.last - hours.first + 1)
                val minute = if (hour == 23) random.nextInt(31) else random.nextInt(60)
                at = day.atTime(hour, minute)
            } while (at.isAfter(now))
            val day = AppDay.of(at)
            // Décalée : l'origine (day − shifts) doit rester dans la période.
            val n = if (shifted) shifts().coerceAtMost(java.time.temporal.ChronoUnit.DAYS.between(first, day).toInt()) else 0
            Entry(task(), day, OccurrenceStatus.DONE, n, at)
        }
        val missed = List(MISSED) {
            val day = first.plusDays(random.nextLong(WEEKS * 7L - 1)) // jamais aujourd'hui
            val n = if (random.nextBoolean()) 2.coerceAtMost(java.time.temporal.ChronoUnit.DAYS.between(first, day).toInt()) else 0
            Entry(task(), day, OccurrenceStatus.MISSED, n)
        }
        val late = List(LATE) { Entry(task(), today, OccurrenceStatus.TODO, shifts()) }
        return (done + missed + late).sortedWith(compareBy({ it.date }, { it.at }))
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
