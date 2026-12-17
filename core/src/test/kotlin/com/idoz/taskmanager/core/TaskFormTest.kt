package com.idoz.taskmanager.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Incrément 10 : formulaire date/créneau sur calendrier et répétition compacte (US-61 à US-64). */
class TaskFormTest {

    private fun d(day: Int) = LocalDate.of(2026, 12, day)

    // ------------------------------------------------------------------ US-61 sélection au calendrier

    @Test
    fun `1 jour = date fixe, 2e jour = creneau, 3e toucher = nouvelle selection`() {
        var p = DatePick()
        assertTrue(p.isEmpty)
        p = p.tap(d(21))
        assertTrue(p.isFixed)
        assertEquals(Schedule.Fixed(d(21)), p.schedule(Recurrence.None))
        p = p.tap(d(24))
        assertTrue(p.isSlot)
        assertEquals(4, p.length)
        assertEquals(Schedule.Slot(d(21), d(24)), p.schedule(Recurrence.None))
        p = p.tap(d(28))
        assertEquals(DatePick(d(28)), p)
    }

    @Test
    fun `2e jour avant le 1er - les bornes sont remises dans l ordre`() {
        assertEquals(DatePick(d(18), d(24)), DatePick(d(24)).tap(d(18)))
    }

    @Test
    fun `retoucher la date fixe la deselectionne`() {
        assertEquals(DatePick(), DatePick(d(21)).tap(d(21)))
        assertNull(DatePick().schedule(Recurrence.None))
    }

    @Test
    fun `creneau a cheval sur deux mois`() {
        val p = DatePick(d(28)).tap(LocalDate.of(2027, 1, 3))
        assertEquals(7, p.length)
        assertTrue(p.contains(LocalDate.of(2027, 1, 1)))
        assertFalse(p.contains(d(27)))
    }

    @Test
    fun `jours passes du mois en cours selectionnables, avant non, sauf date d origine`() {
        assertTrue(TaskForm.selectable(d(16), d(17))) // début d'un créneau en cours
        assertTrue(TaskForm.selectable(d(1), d(17)))
        assertTrue(TaskForm.selectable(d(17), d(17)))
        assertFalse(TaskForm.selectable(LocalDate.of(2026, 11, 30), d(17)))
        assertTrue(TaskForm.selectable(LocalDate.of(2026, 11, 3), d(17), setOf(LocalDate.of(2026, 11, 3))))
    }

    // ------------------------------------------------------------------ US-62 répétition en onglets

    @Test
    fun `onglets vers recurrence et retour`() {
        assertEquals(Recurrence.None, TaskForm.recurrence(Repetition.NONE, 3, MonthMode.SAME_WEEKDAY))
        assertEquals(Recurrence.EveryWeeks(1), TaskForm.recurrence(Repetition.WEEKS, 1, MonthMode.SAME_DATE))
        assertEquals(Recurrence.EveryWeeks(3), TaskForm.recurrence(Repetition.WEEKS, 3, MonthMode.SAME_DATE))
        assertEquals(Recurrence.MonthlySameDate, TaskForm.recurrence(Repetition.MONTH, 1, MonthMode.SAME_DATE))
        assertEquals(Recurrence.MonthlySameWeekday, TaskForm.recurrence(Repetition.MONTH, 1, MonthMode.SAME_WEEKDAY))
        listOf(Recurrence.None, Recurrence.EveryWeeks(1), Recurrence.EveryWeeks(4), Recurrence.MonthlySameDate, Recurrence.MonthlySameWeekday)
            .forEach { r ->
                val (tab, weeks, mode) = TaskForm.controlsOf(r)
                assertEquals(r, TaskForm.recurrence(tab, weeks, mode))
            }
    }

    @Test
    fun `rythmes impossibles pour la longueur du creneau`() {
        assertEquals(1, TaskForm.minWeeks(1))
        assertEquals(1, TaskForm.minWeeks(7))
        assertEquals(2, TaskForm.minWeeks(10))
        assertEquals(3, TaskForm.minWeeks(15))
        assertFalse(TaskForm.tooLongForMonth(28))
        assertTrue(TaskForm.tooLongForMonth(29))
        // Cohérent avec la règle d'enregistrement.
        assertEquals(
            TaskRules.ScheduleError.SLOT_TOO_LONG,
            TaskRules.validateSchedule(Schedule.Slot(d(21), d(30), Recurrence.EveryWeeks(1))),
        )
        assertNull(TaskRules.validateSchedule(Schedule.Slot(d(21), d(30), Recurrence.EveryWeeks(2))))
    }

    // ------------------------------------------------------------------ US-63 3 prochaines occurrences

    @Test
    fun `3 prochaines occurrences, vide sans repetition`() {
        assertTrue(TaskForm.nextSpans(Schedule.Fixed(d(24))).isEmpty())
        assertTrue(TaskForm.nextSpans(null).isEmpty())
        assertEquals(
            listOf(d(24), LocalDate.of(2027, 1, 24), LocalDate.of(2027, 2, 24)),
            TaskForm.nextSpans(Schedule.Fixed(d(24), Recurrence.MonthlySameDate)).map { it.start },
        )
        val slot = TaskForm.nextSpans(Schedule.Slot(d(21), d(23), Recurrence.EveryWeeks(2)))
        assertEquals(listOf(DateSpan(d(21), d(23)), DateSpan(LocalDate.of(2027, 1, 4), LocalDate.of(2027, 1, 6)), DateSpan(LocalDate.of(2027, 1, 18), LocalDate.of(2027, 1, 20))), slot)
    }

    // ------------------------------------------------------------------ US-64 hors domicile d'office

    private val trip = AbsenceCalendar(listOf(Absence(1, "Voyage", d(26), d(29))))

    @Test
    fun `date fixe dans une absence - hors domicile coche d office`() {
        assertTrue(TaskForm.awayForced(DatePick(d(27)), trip))
        assertFalse(TaskForm.awayForced(DatePick(d(25)), trip))
        assertFalse(TaskForm.awayForced(DatePick(), trip))
    }

    @Test
    fun `creneau - seulement s il est entierement dans l absence`() {
        assertTrue(TaskForm.awayForced(DatePick(d(26), d(29)), trip))
        assertTrue(TaskForm.awayForced(DatePick(d(27), d(28)), trip))
        assertFalse(TaskForm.awayForced(DatePick(d(25), d(28)), trip))
        // Deux absences qui se touchent forment un bloc.
        val two = AbsenceCalendar(listOf(Absence(1, "A", d(26), d(27)), Absence(2, "B", d(28), d(29))))
        assertTrue(TaskForm.awayForced(DatePick(d(26), d(29)), two))
    }
}
