package com.idoz.taskmanager.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

data class DayPlan(val date: LocalDate, val isToday: Boolean, val entries: List<OccurrenceView>)

object Planner {

    /** Lundi de la semaine contenant [date]. */
    fun weekStart(date: LocalDate): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun weekDays(weekStart: LocalDate): List<LocalDate> = (0L until 7L).map { weekStart.plusDays(it) }

    /** Les 7 jours (lundi → dimanche) avec leurs gommettes, dans l'ordre de création des tâches. */
    fun week(weekStart: LocalDate, today: LocalDate, occurrences: List<OccurrenceView>): List<DayPlan> {
        val byDate = occurrences.groupBy { it.date }
        return weekDays(weekStart).map { day ->
            DayPlan(
                date = day,
                isToday = day == today,
                entries = byDate[day].orEmpty().sortedWith(compareBy({ it.taskId }, { it.occurrenceId })),
            )
        }
    }

    /** « À faire aujourd'hui » : les occurrences du jour encore à faire. */
    fun todayList(today: LocalDate, occurrences: List<OccurrenceView>): List<OccurrenceView> =
        occurrences
            .filter { it.date == today && it.status == OccurrenceStatus.TODO }
            .sortedWith(compareBy({ it.taskId }, { it.occurrenceId }))

    /** Transition déclenchée par le swipe : seule une occurrence à faire peut passer à « faite ». */
    fun markDone(status: OccurrenceStatus): OccurrenceStatus? =
        if (status == OccurrenceStatus.TODO) OccurrenceStatus.DONE else null

    /** Annulation d'un swipe accidentel. */
    fun undoDone(status: OccurrenceStatus): OccurrenceStatus? =
        if (status == OccurrenceStatus.DONE) OccurrenceStatus.TODO else null
}
