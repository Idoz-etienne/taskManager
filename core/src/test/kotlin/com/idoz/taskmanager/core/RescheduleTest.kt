package com.idoz.taskmanager.core

import com.idoz.taskmanager.core.OccurrenceStatus.DONE
import com.idoz.taskmanager.core.OccurrenceStatus.MISSED
import com.idoz.taskmanager.core.OccurrenceStatus.TODO
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** US-09 : modifier une tâche ne change que les occurrences à venir. */
class RescheduleTest {

    private val today = LocalDate.of(2026, 12, 15) // mardi
    private fun d(m: Int, day: Int) = LocalDate.of(2026, m, day)
    private fun occ(id: Long, start: LocalDate, status: OccurrenceStatus, end: LocalDate = start) =
        Occurrence(id, 1, start, status, end)

    @Test
    fun `passe conserve, futur recalcule`() {
        val old = Schedule.Fixed(d(12, 1), Recurrence.EveryWeeks(1))
        val existing = listOf(
            occ(1, d(12, 1), DONE),
            occ(2, d(12, 8), MISSED),
            occ(3, d(12, 15), TODO),
            occ(4, d(12, 22), TODO),
        )
        val new = Schedule.Fixed(d(12, 3), Recurrence.EveryWeeks(1)) // passe au jeudi
        val plan = OccurrenceEngine.reschedule(existing, old, new, today)
        assertEquals(listOf(3L, 4L), plan.deleteIds)
        assertEquals(d(12, 17), plan.create.first().start)
    }

    @Test
    fun `une periode en cours deja faite n'est pas recreee`() {
        val old = Schedule.Slot(d(12, 14), d(12, 20), Recurrence.EveryWeeks(1))
        val existing = listOf(occ(1, d(12, 14), DONE, d(12, 20)), occ(2, d(12, 21), TODO, d(12, 27)))
        val plan = OccurrenceEngine.reschedule(existing, old, old.copy(recurrence = Recurrence.EveryWeeks(1)), today)
        assertEquals(listOf(2L), plan.deleteIds)
        assertEquals(DateSpan(d(12, 21), d(12, 27)), plan.create.first())
    }

    @Test
    fun `une periode en cours non faite est recalculee`() {
        val old = Schedule.Slot(d(12, 14), d(12, 20), Recurrence.EveryWeeks(1))
        val existing = listOf(occ(1, d(12, 7), DONE, d(12, 13)), occ(2, d(12, 14), TODO, d(12, 20)))
        val new = Schedule.Slot(d(12, 14), d(12, 16), Recurrence.EveryWeeks(1))
        val plan = OccurrenceEngine.reschedule(existing, old, new, today)
        assertEquals(listOf(2L), plan.deleteIds)
        assertEquals(DateSpan(d(12, 14), d(12, 16)), plan.create.first())
    }

    @Test
    fun `toutes les deux semaines a partir de l'ancre`() {
        val old = Schedule.Slot(d(12, 7), d(12, 13), Recurrence.EveryWeeks(1))
        val existing = listOf(occ(1, d(12, 7), DONE, d(12, 13)), occ(2, d(12, 14), TODO, d(12, 20)))
        val new = old.copy(recurrence = Recurrence.EveryWeeks(2))
        val plan = OccurrenceEngine.reschedule(existing, old, new, today)
        assertEquals(listOf(2L), plan.deleteIds)
        assertEquals(listOf(d(12, 21), LocalDate.of(2027, 1, 4)), plan.create.take(2).map { it.start })
    }

    @Test
    fun `tache ponctuelle a faire deplacee, meme si sa date est passee`() {
        val old = Schedule.Fixed(d(12, 10))
        val plan = OccurrenceEngine.reschedule(listOf(occ(1, d(12, 10), TODO)), old, Schedule.Fixed(d(12, 18)), today)
        assertEquals(listOf(1L), plan.deleteIds)
        assertEquals(listOf(DateSpan(d(12, 18), d(12, 18))), plan.create)
    }

    @Test
    fun `tache ponctuelle deja faite non recreee`() {
        val old = Schedule.Fixed(d(12, 10))
        val plan = OccurrenceEngine.reschedule(listOf(occ(1, d(12, 10), DONE)), old, Schedule.Fixed(d(12, 18)), today)
        assertTrue(plan.deleteIds.isEmpty())
        assertTrue(plan.create.isEmpty())
    }

    @Test
    fun `ponctuelle devenue recurrente`() {
        val old = Schedule.Fixed(d(12, 18))
        val plan = OccurrenceEngine.reschedule(
            listOf(occ(1, d(12, 18), TODO)), old, Schedule.Fixed(d(12, 18), Recurrence.MonthlySameDate), today,
        )
        assertEquals(listOf(1L), plan.deleteIds)
        assertEquals(listOf(d(12, 18), LocalDate.of(2027, 1, 18)), plan.create.take(2).map { it.start })
    }

    @Test
    fun `recurrente devenue ponctuelle`() {
        val old = Schedule.Fixed(d(12, 1), Recurrence.EveryWeeks(1))
        val existing = listOf(occ(1, d(12, 8), DONE), occ(2, d(12, 15), TODO), occ(3, d(12, 22), TODO))
        val plan = OccurrenceEngine.reschedule(existing, old, Schedule.Fixed(d(12, 24)), today)
        assertEquals(listOf(2L, 3L), plan.deleteIds)
        assertEquals(listOf(DateSpan(d(12, 24), d(12, 24))), plan.create)
    }
}
