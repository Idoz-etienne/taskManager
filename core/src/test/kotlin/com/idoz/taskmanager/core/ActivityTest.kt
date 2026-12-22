package com.idoz.taskmanager.core

import java.time.LocalDate
import java.time.Month
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** F5 : saison en mois entiers et pause avec date de reprise (maquette validée le 22 déc.). */
class ActivityTest {

    private val today = LocalDate.of(2026, 12, 22) // mardi
    private val aprSep = (4..9).map { Month.of(it) }.toSet()
    private val weekly = Schedule.Fixed(LocalDate.of(2026, 12, 1), Recurrence.EveryWeeks(1))

    @Test
    fun `saison - masque et normalisation`() {
        assertEquals(0b1_1111_1000, Activity.seasonMask(aprSep)) // bits 3 (avril) à 8 (septembre)
        assertEquals(aprSep, Activity.seasonOf(Activity.seasonMask(aprSep)))
        assertNull(Activity.season(emptySet()))
        assertNull(Activity.season(Month.entries.toSet()))
        assertEquals(0, Activity.seasonMask(null))
        assertNull(Activity.seasonOf(0))
    }

    @Test
    fun `saison - occurrences seulement d avril a septembre, chaque annee`() {
        val spans = OccurrenceEngine.initialSpans(weekly, today, Activity(seasonMonths = aprSep))
        assertTrue(spans.isNotEmpty())
        assertTrue(spans.all { it.start.month in aprSep })
        assertEquals(LocalDate.of(2027, 4, 6), spans.first().start) // 1er mardi d'avril, selon la répétition
        assertEquals(Month.SEPTEMBER, spans.last().start.month)
    }

    @Test
    fun `pause - rien avant la reprise, puis la repetition reprend`() {
        val resume = LocalDate.of(2027, 1, 4) // lundi
        val spans = OccurrenceEngine.initialSpans(weekly, today, Activity(resumeOn = resume))
        assertEquals(LocalDate.of(2027, 1, 5), spans.first().start) // le mardi suivant, pas le jour de reprise
        assertTrue(Activity(resumeOn = resume).isPaused(today))
        assertFalse(Activity(resumeOn = resume).isPaused(resume))
        assertFalse(Activity.validResume(today, today))
        assertTrue(Activity.validResume(today.plusDays(1), today))
    }

    @Test
    fun `pause - le creneau en cours disparait sans etre manque, les faites restent`() {
        val slot = Schedule.Slot(LocalDate.of(2026, 12, 21), LocalDate.of(2026, 12, 27), Recurrence.EveryWeeks(1))
        val done = Occurrence(1, 1, LocalDate.of(2026, 12, 14), OccurrenceStatus.DONE, endDate = LocalDate.of(2026, 12, 20))
        val current = Occurrence(2, 1, LocalDate.of(2026, 12, 21), OccurrenceStatus.TODO, endDate = LocalDate.of(2026, 12, 27))
        val next = Occurrence(3, 1, LocalDate.of(2026, 12, 28), OccurrenceStatus.TODO, endDate = LocalDate.of(2027, 1, 3))
        val plan = OccurrenceEngine.reschedule(listOf(done, current, next), slot, slot, today, Activity(resumeOn = LocalDate.of(2027, 1, 11)))
        assertEquals(listOf(2L, 3L), plan.deleteIds)
        assertEquals(LocalDate.of(2027, 1, 11), plan.create.first().start)
    }

    @Test
    fun `prolongation - respecte la saison`() {
        val ext = OccurrenceEngine.extensionSpans(weekly, LocalDate.of(2026, 12, 29), today, Activity(seasonMonths = setOf(Month.JANUARY)))
        assertTrue(ext.all { it.start.month == Month.JANUARY })
        assertEquals(LocalDate.of(2027, 1, 5), ext.first().start)
    }

    @Test
    fun `prochain jour actif`() {
        assertEquals(LocalDate.of(2027, 4, 1), Activity.nextActiveDay(Activity(seasonMonths = aprSep), today))
        assertEquals(LocalDate.of(2027, 1, 4), Activity.nextActiveDay(Activity(resumeOn = LocalDate.of(2027, 1, 4)), today))
        assertEquals(today, Activity.nextActiveDay(Activity.ALWAYS, today))
    }
}
