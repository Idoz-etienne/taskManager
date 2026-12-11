package com.idoz.taskmanager.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Pas de tâche dans le passé (US-01, US-03, US-04, US-09, US-18). */
class PastDateRulesTest {

    private val today = LocalDate.of(2026, 12, 15) // mardi
    private fun day(n: Int) = LocalDate.of(2026, 12, n)
    private val past = TaskRules.ScheduleError.IN_THE_PAST

    @Test
    fun `date fixe - aujourd'hui et apres permis, hier refuse`() {
        assertNull(TaskRules.validateNotPast(Schedule.Fixed(today), today))
        assertNull(TaskRules.validateNotPast(Schedule.Fixed(day(16)), today))
        assertEquals(past, TaskRules.validateNotPast(Schedule.Fixed(day(14)), today))
        assertEquals(past, TaskRules.validateNotPast(Schedule.Fixed(day(1), Recurrence.EveryWeeks(1)), today))
    }

    @Test
    fun `creneau - en cours permis, termine refuse`() {
        assertNull(TaskRules.validateNotPast(Schedule.Slot(day(14), day(20)), today)) // semaine en cours
        assertNull(TaskRules.validateNotPast(Schedule.Slot(day(10), today), today)) // finit aujourd'hui
        assertEquals(past, TaskRules.validateNotPast(Schedule.Slot(day(7), day(13)), today))
        assertEquals(past, TaskRules.validateNotPast(Schedule.Slot(day(7), day(14), Recurrence.EveryWeeks(1)), today))
    }

    @Test
    fun `modification - dates d'origine passees acceptees telles quelles`() {
        val oldFixed = Schedule.Fixed(day(1), Recurrence.EveryWeeks(1))
        assertNull(TaskRules.validateNotPast(oldFixed.copy(recurrence = Recurrence.EveryWeeks(2)), today, oldFixed))
        val oldSlot = Schedule.Slot(day(1), day(7), Recurrence.EveryWeeks(1))
        assertNull(TaskRules.validateNotPast(oldSlot.copy(recurrence = Recurrence.MonthlySameDate), today, oldSlot))
    }

    @Test
    fun `modification - une autre date passee reste refusee`() {
        val oldFixed = Schedule.Fixed(day(1))
        assertEquals(past, TaskRules.validateNotPast(Schedule.Fixed(day(2)), today, oldFixed))
        val oldSlot = Schedule.Slot(day(1), day(7))
        assertEquals(past, TaskRules.validateNotPast(Schedule.Slot(day(1), day(6)), today, oldSlot))
        // Passer d'une date fixe passée à un créneau passé aux mêmes dates : c'est un changement.
        assertEquals(past, TaskRules.validateNotPast(Schedule.Slot(day(1), day(1)), today, oldFixed))
    }

    @Test
    fun `validation complete - les erreurs de forme passent avant`() {
        assertEquals(
            TaskRules.ScheduleError.END_BEFORE_START,
            TaskRules.validateSchedule(Schedule.Slot(day(10), day(9)), today),
        )
        assertEquals(past, TaskRules.validateSchedule(Schedule.Fixed(day(14)), today))
        assertNull(TaskRules.validateSchedule(Schedule.Fixed(today), today))
    }

    @Test
    fun `bouton plus - jamais de date passee proposee`() {
        assertEquals(today, QuickAdd.taskDate(day(7), day(13), today)) // semaine passée
        assertEquals(today, QuickAdd.taskDate(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), today)) // mois passé
        assertEquals(day(21), QuickAdd.taskDate(day(21), day(27), today))
    }
}
