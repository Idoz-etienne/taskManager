package com.idoz.taskmanager.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TaskRulesTest {

    @Test
    fun `nom vide ou blanc refuse`() {
        assertEquals(TaskRules.NameError.EMPTY, TaskRules.validateName(""))
        assertEquals(TaskRules.NameError.EMPTY, TaskRules.validateName("   "))
    }

    @Test
    fun `nom trop long refuse`() {
        assertEquals(TaskRules.NameError.TOO_LONG, TaskRules.validateName("a".repeat(61)))
        assertNull(TaskRules.validateName("a".repeat(60)))
    }

    @Test
    fun `nom normalise`() {
        assertEquals("Payer le loyer", TaskRules.normalizeName("  Payer   le loyer "))
    }

    @Test
    fun `tache ponctuelle = une seule occurrence a sa date`() {
        val date = LocalDate.of(2026, 12, 15)
        assertEquals(listOf(date), OccurrenceEngine.initialSpans(Schedule.Fixed(date), date.plusDays(10)).map { it.start })
    }

    @Test
    fun `dates planifiees limitees a la plage demandee`() {
        val s = Schedule.Fixed(LocalDate.of(2026, 12, 15))
        assertEquals(1, OccurrenceEngine.plannedDates(s, LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 20)).size)
        assertEquals(0, OccurrenceEngine.plannedDates(s, LocalDate.of(2026, 12, 16), LocalDate.of(2026, 12, 20)).size)
    }
}
