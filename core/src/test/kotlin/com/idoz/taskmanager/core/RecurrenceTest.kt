package com.idoz.taskmanager.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** US-03 (récurrence) et US-04 (créneaux) : calcul des occurrences. */
class RecurrenceTest {

    private fun d(m: Int, day: Int, y: Int = 2026) = LocalDate.of(y, m, day)
    private fun starts(s: Schedule, n: Int) = (0 until n).map { OccurrenceEngine.nthStart(s, it) }

    @Test
    fun `chaque semaine`() {
        val s = Schedule.Fixed(d(12, 15), Recurrence.EveryWeeks(1))
        assertEquals(listOf(d(12, 15), d(12, 22), d(12, 29), d(1, 5, 2027)), starts(s, 4))
    }

    @Test
    fun `toutes les 3 semaines`() {
        val s = Schedule.Fixed(d(12, 15), Recurrence.EveryWeeks(3))
        assertEquals(listOf(d(12, 15), d(1, 5, 2027), d(1, 26, 2027)), starts(s, 3))
    }

    @Test
    fun `chaque mois meme date`() {
        val s = Schedule.Fixed(d(1, 15), Recurrence.MonthlySameDate)
        assertEquals(listOf(d(1, 15), d(2, 15), d(3, 15)), starts(s, 3))
    }

    @Test
    fun `le 31 devient le dernier jour des mois courts puis redevient le 31`() {
        val s = Schedule.Fixed(d(1, 31), Recurrence.MonthlySameDate)
        assertEquals(listOf(d(1, 31), d(2, 28), d(3, 31), d(4, 30), d(5, 31)), starts(s, 5))
    }

    @Test
    fun `le 29 fevrier d'une annee bissextile`() {
        val s = Schedule.Fixed(LocalDate.of(2028, 1, 29), Recurrence.MonthlySameDate)
        assertEquals(LocalDate.of(2028, 2, 29), OccurrenceEngine.nthStart(s, 1))
        assertEquals(LocalDate.of(2029, 2, 28), OccurrenceEngine.nthStart(s, 13))
    }

    @Test
    fun `premier samedi du mois`() {
        // 5 décembre 2026 = 1er samedi.
        val s = Schedule.Fixed(d(12, 5), Recurrence.MonthlySameWeekday)
        assertEquals(listOf(d(12, 5), d(1, 2, 2027), d(2, 6, 2027), d(3, 6, 2027)), starts(s, 4))
    }

    @Test
    fun `troisieme mardi du mois`() {
        val s = Schedule.Fixed(d(12, 15), Recurrence.MonthlySameWeekday)
        assertEquals(listOf(d(12, 15), d(1, 19, 2027), d(2, 16, 2027)), starts(s, 3))
    }

    @Test
    fun `un cinquieme jour de semaine devient le dernier du mois`() {
        // 29 décembre 2026 = 5ᵉ mardi → « dernier mardi » : 26 janvier, 23 février, 30 mars.
        assertEquals(-1, TaskRules.weekdayOrdinal(d(12, 29)))
        val s = Schedule.Fixed(d(12, 29), Recurrence.MonthlySameWeekday)
        assertEquals(listOf(d(12, 29), d(1, 26, 2027), d(2, 23, 2027), d(3, 30, 2027)), starts(s, 4))
    }

    @Test
    fun `rang du jour de semaine`() {
        assertEquals(1, TaskRules.weekdayOrdinal(d(12, 1)))
        assertEquals(1, TaskRules.weekdayOrdinal(d(12, 7)))
        assertEquals(2, TaskRules.weekdayOrdinal(d(12, 8)))
        assertEquals(4, TaskRules.weekdayOrdinal(d(12, 28)))
    }

    @Test
    fun `creneau hebdomadaire lundi dimanche`() {
        val s = Schedule.Slot(d(12, 14), d(12, 20), Recurrence.EveryWeeks(1))
        assertEquals(DateSpan(d(12, 14), d(12, 20)), OccurrenceEngine.nthSpan(s, 0))
        assertEquals(DateSpan(d(12, 21), d(12, 27)), OccurrenceEngine.nthSpan(s, 1))
    }

    @Test
    fun `creneau mensuel du 1er au 10`() {
        val s = Schedule.Slot(d(1, 1, 2027), d(1, 10, 2027), Recurrence.MonthlySameDate)
        assertEquals(DateSpan(d(2, 1, 2027), d(2, 10, 2027)), OccurrenceEngine.nthSpan(s, 1))
    }

    @Test
    fun `dates planifiees d'un creneau qui chevauche la plage`() {
        val s = Schedule.Slot(d(12, 14), d(12, 20), Recurrence.EveryWeeks(1))
        // Plage mer. 16 → mar. 22 : période en cours + la suivante.
        assertEquals(listOf(d(12, 14), d(12, 21)), OccurrenceEngine.plannedDates(s, d(12, 16), d(12, 22)))
    }

    @Test
    fun `creation recurrente - periodes non terminees jusqu'a un an`() {
        val today = d(12, 15)
        val spans = OccurrenceEngine.initialSpans(Schedule.Fixed(d(12, 1), Recurrence.EveryWeeks(1)), today)
        // Les mardis passés (1er et 8) ne sont pas créés ; le 15 l'est.
        assertEquals(today, spans.first().start)
        assertEquals(today.plusWeeks(52), spans.last().start) // ≤ horizon d'un an
        assertEquals(53, spans.size)
    }

    @Test
    fun `creation d'un creneau commence a la periode en cours`() {
        val spans = OccurrenceEngine.initialSpans(Schedule.Slot(d(12, 7), d(12, 13), Recurrence.EveryWeeks(1)), d(12, 15))
        assertEquals(DateSpan(d(12, 14), d(12, 20)), spans.first())
    }

    @Test
    fun `creation ponctuelle passee conservee`() {
        val spans = OccurrenceEngine.initialSpans(Schedule.Slot(d(12, 1), d(12, 3)), d(12, 15))
        assertEquals(listOf(DateSpan(d(12, 1), d(12, 3))), spans)
    }

    @Test
    fun `prolongement de l'horizon apres la derniere occurrence`() {
        val s = Schedule.Fixed(d(12, 15), Recurrence.EveryWeeks(1))
        val next = OccurrenceEngine.extensionSpans(s, lastStart = d(12, 15).plusWeeks(52), today = d(12, 29))
        assertEquals(listOf(d(12, 15).plusWeeks(53), d(12, 15).plusWeeks(54)), next.map { it.start })
        assertEquals(emptyList(), OccurrenceEngine.extensionSpans(Schedule.Fixed(d(12, 15)), null, d(12, 15)))
    }

    @Test
    fun `validation des creneaux`() {
        assertNull(TaskRules.validateSchedule(Schedule.Slot(d(12, 14), d(12, 20), Recurrence.EveryWeeks(1))))
        assertEquals(
            TaskRules.ScheduleError.END_BEFORE_START,
            TaskRules.validateSchedule(Schedule.Slot(d(12, 14), d(12, 13))),
        )
        assertEquals(
            TaskRules.ScheduleError.SLOT_TOO_LONG,
            TaskRules.validateSchedule(Schedule.Slot(d(12, 14), d(12, 21), Recurrence.EveryWeeks(1))),
        )
        assertNull(TaskRules.validateSchedule(Schedule.Slot(d(12, 14), d(12, 27), Recurrence.EveryWeeks(2))))
        assertEquals(
            TaskRules.ScheduleError.SLOT_TOO_LONG,
            TaskRules.validateSchedule(Schedule.Slot(d(2, 1), d(3, 1), Recurrence.MonthlySameDate)),
        )
        assertEquals(
            TaskRules.ScheduleError.INVALID_INTERVAL,
            TaskRules.validateSchedule(Schedule.Fixed(d(2, 1), Recurrence.EveryWeeks(0))),
        )
        assertEquals(
            TaskRules.ScheduleError.INVALID_INTERVAL,
            TaskRules.validateSchedule(Schedule.Fixed(d(2, 1), Recurrence.EveryWeeks(53))),
        )
    }
}
