package com.idoz.taskmanager.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** F3 : historique d'une tâche (réalisations seulement, 12 mois glissants, repères). */
class TaskHistoryTest {

    private val today = LocalDate.of(2026, 12, 15)
    private val sticker = StickerAllocator.order.first()

    private fun rec(
        task: Long,
        date: LocalDate,
        doneAt: LocalDateTime? = date.atTime(19, 40),
        caughtUp: Boolean = false,
        end: LocalDate = date,
    ) = DoneRecord(task, "T$task", sticker, null, true, date, doneAt, endDate = end, caughtUp = caughtUp)

    @Test
    fun `totaux, annee en cours et 12 mois glissants`() {
        val records = listOf(
            rec(1, LocalDate.of(2025, 11, 20)), // hors des 12 mois, compte dans le total
            rec(1, LocalDate.of(2026, 1, 6)),
            rec(1, LocalDate.of(2026, 12, 1)),
            rec(1, LocalDate.of(2026, 12, 8)),
            rec(2, LocalDate.of(2026, 12, 9)), // autre tâche
        )
        val h = TaskHistory.of(1, records, today)
        assertEquals(4, h.total)
        assertEquals(3, h.thisYear)
        assertEquals(12, h.months.size)
        assertEquals(YearMonth.of(2026, 1), h.months.first().month)
        assertEquals(YearMonth.of(2026, 12), h.months.last().month)
        assertEquals(1, h.months.first().done)
        assertEquals(2, h.months.last().done)
        assertEquals(1f, TaskHistory.ratio(h.months.last(), h.months))
        assertNull(h.moment) // moins de 20 réalisations avec heure
    }

    @Test
    fun `derniere fois en premier, reperes en avance et rattrapee`() {
        val records = listOf(
            rec(1, LocalDate.of(2026, 12, 3), doneAt = LocalDateTime.of(2026, 12, 10, 21, 5), caughtUp = true),
            rec(1, LocalDate.of(2026, 12, 16), doneAt = LocalDateTime.of(2026, 12, 9, 8, 12)), // en avance
            rec(1, LocalDate.of(2026, 12, 15), doneAt = LocalDateTime.of(2026, 12, 15, 19, 40)),
        )
        val e = TaskHistory.of(1, records, today).entries
        assertEquals(listOf(LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 9)), e.map { it.day })
        assertFalse(e[0].ahead || e[0].caughtUp)
        assertTrue(e[1].caughtUp && !e[1].ahead)
        assertTrue(e[2].ahead)
    }

    @Test
    fun `moment habituel des 20 realisations`() {
        val records = (1..20).map { rec(1, today.minusDays(it.toLong()), doneAt = today.minusDays(it.toLong()).atTime(20, 0)) }
        assertEquals(DayMoment.EVENING, TaskHistory.of(1, records, today).moment)
    }
}
