package com.idoz.taskmanager.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** Ce qu'est devenue une occurrence, dans l'écran Détail (palier 7 de l'éclat). */
enum class DetailOutcome { DONE, CAUGHT_UP, MISSED, CANCELLED }

/** Occurrence réglée (faite, rattrapée, manquée ou annulée), avec sa tâche. */
data class SettledRecord(
    val taskId: Long,
    val taskName: String,
    val sticker: Sticker,
    val categoryId: Long?,
    val outcome: DetailOutcome,
    /** Jour où elle compte : voir [dayOf]. */
    val day: LocalDate,
    /** Heure de réalisation, null si elle est inconnue ou si la tâche n'a pas été faite. */
    val doneAt: LocalDateTime? = null,
) {
    companion object {
        /**
         * Même jour que partout ailleurs : faite ou rattrapée = celui des statistiques
         * ([DoneRecord.plannedDay]) ; manquée = date prévue, ou dernier jour du créneau ; annulée =
         * date prévue, ou premier jour du créneau (là où est la gommette de l'accueil).
         */
        fun dayOf(outcome: DetailOutcome, record: DoneRecord): LocalDate = when (outcome) {
            DetailOutcome.DONE, DetailOutcome.CAUGHT_UP -> record.plannedDay
            DetailOutcome.MISSED -> record.endDate
            DetailOutcome.CANCELLED -> record.date
        }
    }
}

enum class DetailKind { WEEK, MONTH, YEAR }

/** Semaine, mois ou année affichés dans le Détail. */
data class DetailPeriod(val kind: DetailKind, val start: LocalDate) {
    val end: LocalDate
        get() = when (kind) {
            DetailKind.WEEK -> start.plusDays(6)
            DetailKind.MONTH -> start.plusMonths(1).minusDays(1)
            DetailKind.YEAR -> start.plusYears(1).minusDays(1)
        }

    operator fun contains(day: LocalDate): Boolean = !day.isBefore(start) && !day.isAfter(end)

    fun previous(): DetailPeriod = of(kind, start.minusDays(1))
    fun next(): DetailPeriod = of(kind, end.plusDays(1))

    /** Même endroit du calendrier dans une autre vue : autour d'aujourd'hui si la période le contient. */
    fun to(kind: DetailKind, today: LocalDate): DetailPeriod = of(kind, if (today in this) today else start)

    companion object {
        fun of(kind: DetailKind, day: LocalDate) = DetailPeriod(
            kind,
            when (kind) {
                DetailKind.WEEK -> Planner.weekStart(day)
                DetailKind.MONTH -> day.withDayOfMonth(1)
                DetailKind.YEAR -> day.withDayOfYear(1)
            },
        )
    }
}

/** Les quatre totaux ; une rattrapée n'est comptée ni dans les faites, ni dans les manquées. */
data class DetailCounts(val done: Int = 0, val caughtUp: Int = 0, val missed: Int = 0, val cancelled: Int = 0) {
    companion object {
        fun of(outcomes: List<DetailOutcome>) = DetailCounts(
            done = outcomes.count { it == DetailOutcome.DONE },
            caughtUp = outcomes.count { it == DetailOutcome.CAUGHT_UP },
            missed = outcomes.count { it == DetailOutcome.MISSED },
            cancelled = outcomes.count { it == DetailOutcome.CANCELLED },
        )
    }
}

/** Une tâche du Détail ; [outcomes] : ses occurrences de la période, dans l'ordre des jours. */
data class DetailTask(val taskId: Long, val name: String, val sticker: Sticker, val outcomes: List<DetailOutcome>) {
    val counts: DetailCounts = DetailCounts.of(outcomes)
}

/** Un mois de la vue Année : [done] compte les rattrapées avec les faites. */
data class DetailMonth(val month: YearMonth, val done: Int, val missed: Int)

/** Une catégorie (null = « Sans catégorie ») selon le moment de la journée. */
data class DetailCategory(val category: Category?, val moments: Map<DayMoment, Int>) {
    val total: Int get() = moments.values.sum()

    /**
     * Moment préféré (règle H4) : plus de la moitié des tâches de la catégorie, à partir de
     * [Detail.MIN_FOR_VERDICT] tâches ; sinon null.
     */
    val verdict: DayMoment?
        get() = if (total < Detail.MIN_FOR_VERDICT) null else moments.entries.firstOrNull { it.value * 2 > total }?.key
}

data class DetailSummary(
    val counts: DetailCounts,
    /** Jours d'absence de la période déjà commencés, et nombre d'absences concernées. */
    val absentDays: Int,
    val absences: Int,
    /** Tâches qui ont au moins une occurrence réglée, les plus manquées d'abord. */
    val tasks: List<DetailTask>,
    /** Les douze mois en vue Année, sinon vide. */
    val months: List<DetailMonth>,
    /** 24 nombres, de 4 h (début de la journée) à 3 h. */
    val hours: List<Int>,
    val categories: List<DetailCategory>,
) {
    /** Heure la plus chargée (la première s'il y en a plusieurs), null si aucune heure n'est connue. */
    val busiestHour: Int? get() = hours.max().takeIf { it > 0 }?.let { Detail.hourAt(hours.indexOf(it)) }
}

/**
 * Écran Détail (palier 7, maquette validée le 21 déc.) : le seul endroit qui montre les manquées.
 * Des nombres, jamais de pourcentage.
 */
object Detail {
    const val MIN_FOR_VERDICT = 10

    private val FIRST_HOUR = AppDay.START.hour

    /** Heure du [index]-ième bâton : 4 h, 5 h… 23 h, 0 h… 3 h. */
    fun hourAt(index: Int): Int = (FIRST_HOUR + index) % 24

    fun summarize(
        records: List<SettledRecord>,
        period: DetailPeriod,
        today: LocalDate,
        categories: List<Category>,
        absences: List<Absence>,
    ): DetailSummary {
        // Une occurrence à venir déjà annulée par une absence n'est pas encore du passé ; une tâche
        // faite en avance, elle, est bien faite.
        fun isDone(r: SettledRecord) = r.outcome == DetailOutcome.DONE || r.outcome == DetailOutcome.CAUGHT_UP
        val inPeriod = records.filter { it.day in period && (isDone(it) || !it.day.isAfter(today)) }
        val timed = inPeriod.filter { isDone(it) && it.doneAt != null }

        val tasks = inPeriod.groupBy { it.taskId }.map { (id, list) ->
            DetailTask(id, list.first().taskName, list.first().sticker, list.sortedBy { it.day }.map { it.outcome })
        }.sortedWith(compareByDescending<DetailTask> { it.counts.missed }.thenByDescending { it.counts.done }.thenBy { it.name.lowercase() })

        val months = if (period.kind != DetailKind.YEAR) {
            emptyList()
        } else {
            (1..12).map { m ->
                val month = YearMonth.of(period.start.year, m)
                val list = inPeriod.filter { YearMonth.from(it.day) == month }
                DetailMonth(month, list.count(::isDone), list.count { it.outcome == DetailOutcome.MISSED })
            }
        }

        val lastDay = minOf(period.end, today)
        val touched = absences.filter { !it.start.isAfter(lastDay) && !it.end.isBefore(period.start) }
        val absentDays = if (lastDay.isBefore(period.start)) {
            0
        } else {
            (0..ChronoUnit.DAYS.between(period.start, lastDay)).count { d -> touched.any { period.start.plusDays(d) in it } }
        }

        val names = categories.associateBy { it.id }
        val byCategory = timed.groupBy { r -> r.categoryId?.let(names::get) }.map { (category, list) ->
            DetailCategory(category, DayMoment.entries.associateWith { m -> list.count { DayMoment.of(it.doneAt!!.toLocalTime()) == m } })
        }.sortedWith(compareBy<DetailCategory> { it.category == null }.thenByDescending { it.total }.thenBy { it.category?.name?.lowercase() })

        return DetailSummary(
            counts = DetailCounts.of(inPeriod.map { it.outcome }),
            absentDays = absentDays,
            absences = touched.size,
            tasks = tasks,
            months = months,
            hours = (0 until 24).map { i -> timed.count { it.doneAt!!.hour == hourAt(i) } },
            categories = if (byCategory.any { it.category != null }) byCategory else emptyList(),
        )
    }
}
