package com.idoz.taskmanager.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

/** Absences dans la semaine et la liste du jour (US-27, US-28, US-33), décalage bloqué (US-20). */
class AbsencePlannerTest {

    private fun day(n: Int) = LocalDate.of(2026, 12, n)
    private val sticker = StickerAllocator.order.first()
    private val cal = AbsenceCalendar(listOf(Absence(1, "Lyon", day(16), day(17))))

    private fun slot(id: Long, awayOk: Boolean = false) =
        OccurrenceView(id, id, "C$id", sticker, day(14), OccurrenceStatus.TODO, day(20), isSlot = true, awayOk = awayOk)

    private fun fixed(id: Long, date: LocalDate, awayOk: Boolean = false) =
        OccurrenceView(id, id, "F$id", sticker, date, OccurrenceStatus.TODO, awayOk = awayOk)

    @Test
    fun `les jours d absence portent l absence et masquent le creneau domicile uniquement`() {
        val week = Planner.week(day(14), day(15), listOf(slot(1), slot(2, awayOk = true)), cal)
        assertEquals(listOf("Lyon"), week[2].absences.map { it.name })
        assertEquals(emptyList(), week[1].absences)
        assertEquals(listOf(2L), week[2].entries.map { it.occurrenceId })
        assertEquals(listOf(1L, 2L), week[1].entries.map { it.occurrenceId })
    }

    @Test
    fun `un jour d absence, la liste du jour ne garde que les taches faisables hors domicile`() {
        val list = Planner.todayList(day(16), listOf(fixed(1, day(16)), fixed(2, day(16), awayOk = true), slot(3)), cal)
        assertEquals(listOf(2L), list.map { it.occurrenceId })
        assertEquals(3, Planner.todayList(day(15), listOf(fixed(1, day(15)), fixed(2, day(15)), slot(3)), cal).size)
    }

    @Test
    fun `une date flexible n est pas decalee dans une absence - elle est manquee`() {
        val o = Occurrence(1, 1, day(15), OccurrenceStatus.TODO)
        val updated = DelayEngine.update(o, DelayPolicy.FLEXIBLE, null, day(16)) { cal.isBlocked(it) }
        assertEquals(OccurrenceStatus.MISSED, updated.status)
        assertEquals(0, updated.shifts)
        // Sans absence : décalée normalement.
        assertEquals(1, DelayEngine.update(o, DelayPolicy.FLEXIBLE, null, day(16)).shifts)
    }

    @Test
    fun `creneau annule - une seule gommette grise sur son premier jour`() {
        val cancelled = slot(1).copy(status = OccurrenceStatus.CANCELLED)
        val week = Planner.week(day(14), day(15), listOf(cancelled), cal)
        assertEquals(listOf(1, 0, 0, 0, 0, 0, 0), week.map { it.entries.size })
    }
}
