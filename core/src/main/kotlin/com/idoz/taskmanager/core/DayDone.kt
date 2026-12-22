package com.idoz.taskmanager.core

import java.time.LocalDate

/**
 * « Tout est fait pour aujourd'hui » (palier 8 de l'éclat, message pour tous). Même règle que les
 * journées « tout est fait » des badges (S08) : au moins une tâche prévue ce jour-là (date fixe, ou
 * jour fixé d'un créneau), toutes faites ; les créneaux sans jour fixé ne comptent pas.
 *
 * Une réserve propre à l'accueil : un créneau en retard ou à son dernier jour est bien « à faire
 * aujourd'hui », le message ne s'affiche donc pas tant qu'il reste.
 */
object DayDone {
    /**
     * [occurrences] : celles qui touchent [today] (les autres sont ignorées) ; [remaining] : la
     * liste « À faire aujourd'hui » ([Planner.todayList]).
     */
    fun isAllDone(today: LocalDate, occurrences: List<OccurrenceView>, remaining: List<OccurrenceView>): Boolean {
        val planned = occurrences.filter { it.status != OccurrenceStatus.CANCELLED && plannedDay(it) == today }
        return planned.isNotEmpty() &&
            planned.all { it.status == OccurrenceStatus.DONE && it.caughtUpAt == null } &&
            remaining.all { canWait(it, today) }
    }

    private fun plannedDay(o: OccurrenceView): LocalDate? = if (o.isSlot) o.pinnedDate else o.date

    /** Créneau en cours, sans jour fixé, qui a encore au moins un jour après aujourd'hui. */
    private fun canWait(o: OccurrenceView, today: LocalDate): Boolean =
        o.isSlot && o.pinnedDate == null && o.endDate.isAfter(today)
}
