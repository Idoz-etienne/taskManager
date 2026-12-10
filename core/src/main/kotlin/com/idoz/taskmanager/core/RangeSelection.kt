package com.idoz.taskmanager.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/**
 * Sélection d'une plage de dates sur un calendrier mensuel (créneau d'une tâche, absence) :
 * on touche le premier jour, puis le dernier ; la plage est surlignée.
 */
data class RangeSelection(val start: LocalDate? = null, val end: LocalDate? = null) {

    /** Plage complète (premier et dernier jour choisis). */
    val isComplete: Boolean get() = start != null && end != null

    val span: DateSpan? get() = if (start != null && end != null) DateSpan(start, end) else null

    /**
     * Appui sur [day] :
     * - rien de choisi, ou plage déjà complète → [day] devient le premier jour (nouvelle plage) ;
     * - premier jour choisi : un jour postérieur (ou le même) termine la plage, un jour antérieur
     *   devient le nouveau premier jour.
     */
    fun tap(day: LocalDate): RangeSelection = when {
        start == null || end != null -> RangeSelection(day, null)
        day.isBefore(start) -> RangeSelection(day, null)
        else -> RangeSelection(start, day)
    }

    /** Rôle de [day] dans la plage, pour le surlignage. */
    fun roleOf(day: LocalDate): DayRole {
        val s = start ?: return DayRole.NONE
        val e = end
        return when {
            e == null -> if (day == s) DayRole.SINGLE else DayRole.NONE
            s == e && day == s -> DayRole.SINGLE
            day == s -> DayRole.START
            day == e -> DayRole.END
            day.isAfter(s) && day.isBefore(e) -> DayRole.INSIDE
            else -> DayRole.NONE
        }
    }

    enum class DayRole { NONE, SINGLE, START, INSIDE, END }

    companion object {
        fun of(start: LocalDate, end: LocalDate) = RangeSelection(start, end)

        /**
         * Grille du mois [month], semaines du lundi au dimanche : 7 cases par ligne, null pour
         * les cases hors du mois.
         */
        fun monthGrid(month: YearMonth): List<List<LocalDate?>> {
            val first = month.atDay(1)
            val offset = (first.dayOfWeek.value - DayOfWeek.MONDAY.value)
            val cells = List(offset) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
            return cells.chunked(7).map { week -> week + List(7 - week.size) { null } }
        }
    }
}
