package com.idoz.taskmanager.core

import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

/** Une réalisation de la liste « Dernières fois » (F3) : jour réel, heure, repères. */
data class HistoryEntry(
    val day: LocalDate,
    val time: LocalTime?,
    /** Faite avant son jour prévu (prise d'avance). */
    val ahead: Boolean,
    /** Rattrapée après avoir été manquée (incrément 13). */
    val caughtUp: Boolean,
)

/** Barre d'un mois du graphique (12 mois glissants). */
data class MonthCount(val month: YearMonth, val done: Int)

/**
 * Historique d'une tâche (F3, maquette validée le 22 déc.) : 100 % positif comme les
 * statistiques, seulement les réalisations (jamais les manquées), pas de série ni de %.
 */
data class TaskHistory(
    val total: Int,
    /** Année en cours (celle de [thisYear]). */
    val year: Int,
    val thisYear: Int,
    /** Moment habituel (dès [Stats.MOMENT_THRESHOLD] réalisations avec heure), sinon null. */
    val moment: DayMoment?,
    /** Les 12 derniers mois, du plus ancien au mois en cours. */
    val months: List<MonthCount>,
    /** Réalisations, de la plus récente à la plus ancienne. */
    val entries: List<HistoryEntry>,
) {
    companion object {
        /** Lignes de « Dernières fois » avant « Tout afficher ». */
        const val RECENT = 4

        /**
         * Historique de la tâche [taskId] parmi les réalisations [records], au jour [today]. Une
         * réalisation compte pour le jour retenu par les statistiques ([DoneRecord.plannedDay]).
         */
        fun of(taskId: Long, records: List<DoneRecord>, today: LocalDate): TaskHistory {
            val own = records.filter { it.taskId == taskId }
            val current = YearMonth.from(today)
            val months = (11 downTo 0).map { back ->
                val m = current.minusMonths(back.toLong())
                MonthCount(m, own.count { YearMonth.from(it.plannedDay) == m })
            }
            val entries = own
                .sortedWith(compareByDescending<DoneRecord> { it.doneAt ?: it.doneDay.atStartOfDay() }.thenByDescending { it.date })
                .map { r ->
                    HistoryEntry(
                        day = r.doneDay,
                        time = r.doneAt?.toLocalTime(),
                        ahead = !r.caughtUp && r.doneDay.isBefore(r.pinnedDate ?: r.date),
                        caughtUp = r.caughtUp,
                    )
                }
            return TaskHistory(
                total = own.size,
                year = today.year,
                thisYear = own.count { it.plannedDay.year == today.year },
                moment = Stats.favoriteMoment(own),
                months = months,
                entries = entries,
            )
        }

        /** Hauteur relative d'une barre (0 à 1) ; 0 si aucun mois n'a de réalisation. */
        fun ratio(bar: MonthCount, bars: List<MonthCount>): Float {
            val max = bars.maxOfOrNull { it.done } ?: 0
            return if (max == 0) 0f else bar.done.toFloat() / max
        }
    }
}
