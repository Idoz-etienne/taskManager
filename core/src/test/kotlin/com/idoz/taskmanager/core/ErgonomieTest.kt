package com.idoz.taskmanager.core

import com.idoz.taskmanager.core.OccurrenceStatus.CANCELLED
import com.idoz.taskmanager.core.OccurrenceStatus.DONE
import com.idoz.taskmanager.core.OccurrenceStatus.MISSED
import com.idoz.taskmanager.core.OccurrenceStatus.TODO
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Incrément 7 : ordre d'affichage (US-37) et « Décaler » depuis une notification (US-44). */
class ErgonomieTest {

    private val monday = LocalDate.of(2026, 12, 14)
    private val d16 = LocalDate.of(2026, 12, 16) // mercredi = aujourd'hui
    private val sticker = StickerAllocator.order.first()

    private fun view(id: Long, status: OccurrenceStatus, date: LocalDate = d16, shifts: Int = 0) =
        OccurrenceView(id, id, "T$id", sticker, date, status, shifts = shifts)

    private fun lateSlot(id: Long) =
        OccurrenceView(id, id, "T$id", sticker, monday.minusDays(7), TODO, endDate = monday.minusDays(1), isSlot = true)

    @Test
    fun `un jour du calendrier - en retard, puis a faire, puis faites, puis manquees et annulees`() {
        // Tâches créées dans l'ordre 1..6 ; l'ordre de création ne compte qu'à rang égal.
        val all = listOf(
            view(1, DONE),
            view(2, MISSED),
            view(3, TODO),
            lateSlot(4),
            view(5, TODO, shifts = 1),
            view(6, CANCELLED),
        )
        val day = Planner.week(monday, d16, all).first { it.date == d16 }
        assertEquals(listOf(4L, 5L, 3L, 1L, 2L, 6L), day.entries.map { it.taskId })
    }

    @Test
    fun `liste du jour - retards en tete puis a faire dans l'ordre de creation`() {
        val list = Planner.todayList(d16, listOf(view(3, TODO), view(1, TODO), lateSlot(9), view(5, TODO, shifts = 2)))
        assertEquals(listOf(5L, 9L, 1L, 3L), list.map { it.taskId })
    }

    // --- Décaler depuis la notification ---

    private fun occ(date: LocalDate = d16, shifts: Int = 0, status: OccurrenceStatus = TODO) =
        Occurrence(1, 1, date, status, shifts = shifts)

    @Test
    fun `decaler une date flexible du jour - au lendemain, compte dans les 2 decalages`() {
        val after = DelayEngine.postpone(occ(), DelayPolicy.FLEXIBLE, null, d16)
        assertEquals(d16.plusDays(1), after?.date)
        assertEquals(1, after?.shifts)
        assertEquals(2, DelayEngine.postpone(occ(shifts = 1), DelayPolicy.FLEXIBLE, null, d16)?.shifts)
        assertNull(DelayEngine.postpone(occ(shifts = 2), DelayPolicy.FLEXIBLE, null, d16))
    }

    @Test
    fun `decaler refuse - date ferme, creneau, autre jour, deja faite`() {
        assertNull(DelayEngine.postpone(occ(), DelayPolicy.FIRM, null, d16))
        assertNull(DelayEngine.postpone(occ(), DelayPolicy.SLOT, null, d16))
        assertNull(DelayEngine.postpone(occ(date = d16.plusDays(1)), DelayPolicy.FLEXIBLE, null, d16))
        assertNull(DelayEngine.postpone(occ(status = DONE), DelayPolicy.FLEXIBLE, null, d16))
    }

    @Test
    fun `decaler refuse - occurrence suivante le lendemain ou lendemain en absence`() {
        assertNull(DelayEngine.postpone(occ(), DelayPolicy.FLEXIBLE, d16.plusDays(1), d16))
        assertNull(DelayEngine.postpone(occ(), DelayPolicy.FLEXIBLE, null, d16) { it == d16.plusDays(1) })
        assertEquals(d16.plusDays(1), DelayEngine.postpone(occ(), DelayPolicy.FLEXIBLE, d16.plusDays(2), d16)?.date)
    }
}
