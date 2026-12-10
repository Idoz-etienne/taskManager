package com.idoz.taskmanager.core

import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlannerTest {

    private val clock = FixedClock(LocalDate.of(2026, 12, 15)) // un mardi
    private val sticker = StickerAllocator.order.first()

    private fun occ(id: Long, taskId: Long, date: LocalDate, status: OccurrenceStatus = OccurrenceStatus.TODO) =
        OccurrenceView(id, taskId, "Tâche $taskId", sticker, date, status)

    @Test
    fun `la semaine commence le lundi`() {
        assertEquals(LocalDate.of(2026, 12, 14), Planner.weekStart(clock.today()))
        assertEquals(LocalDate.of(2026, 12, 14), Planner.weekStart(LocalDate.of(2026, 12, 14)))
        assertEquals(LocalDate.of(2026, 12, 14), Planner.weekStart(LocalDate.of(2026, 12, 20)))
    }

    @Test
    fun `semaine a cheval sur deux annees`() {
        val days = Planner.weekDays(Planner.weekStart(LocalDate.of(2027, 1, 1)))
        assertEquals(LocalDate.of(2026, 12, 28), days.first())
        assertEquals(LocalDate.of(2027, 1, 3), days.last())
        assertEquals(DayOfWeek.SUNDAY, days.last().dayOfWeek)
    }

    @Test
    fun `les gommettes sont rangees sous leur jour`() {
        val start = Planner.weekStart(clock.today())
        val week = Planner.week(
            start, clock.today(),
            listOf(occ(1, 1, LocalDate.of(2026, 12, 15)), occ(2, 2, LocalDate.of(2026, 12, 17))),
        )
        assertEquals(7, week.size)
        assertTrue(week[1].isToday)
        assertEquals(listOf(1L), week[1].entries.map { it.occurrenceId })
        assertEquals(listOf(2L), week[3].entries.map { it.occurrenceId })
        assertTrue(week[0].entries.isEmpty())
    }

    @Test
    fun `liste du jour = occurrences du jour encore a faire`() {
        val today = clock.today()
        val list = Planner.todayList(
            today,
            listOf(
                occ(1, 1, today),
                occ(2, 2, today, OccurrenceStatus.DONE),
                occ(3, 3, today.plusDays(1)),
            ),
        )
        assertEquals(listOf(1L), list.map { it.occurrenceId })
    }

    @Test
    fun `liste du jour vide sans tache`() {
        assertTrue(Planner.todayList(clock.today(), emptyList()).isEmpty())
    }

    @Test
    fun `swipe passe a faite et peut etre annule`() {
        assertEquals(OccurrenceStatus.DONE, Planner.markDone(OccurrenceStatus.TODO))
        assertNull(Planner.markDone(OccurrenceStatus.CANCELLED))
        assertEquals(OccurrenceStatus.TODO, Planner.undoDone(OccurrenceStatus.DONE))
        assertNull(Planner.undoDone(OccurrenceStatus.TODO))
    }
}
