package com.idoz.taskmanager.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** « Tout est fait pour aujourd'hui » : règle S08 des badges, plus les créneaux qui ne peuvent pas attendre. */
class DayDoneTest {
    private val today = LocalDate.of(2026, 12, 15)
    private var nextId = 1L

    private fun occ(
        date: LocalDate = today,
        status: OccurrenceStatus = OccurrenceStatus.DONE,
        end: LocalDate = date,
        pinned: LocalDate? = null,
        slot: Boolean = false,
    ): OccurrenceView {
        val id = nextId++
        return OccurrenceView(id, id, "T$id", Sticker(StickerShape.CIRCLE, StickerColor.BLUE), date, status, end, pinned, slot)
    }

    private fun allDone(vararg o: OccurrenceView) =
        DayDone.isAllDone(today, o.toList(), Planner.todayList(today, o.toList()))

    @Test
    fun `rien de prevu - pas de message`() {
        assertFalse(allDone())
        assertFalse(allDone(occ(today.plusDays(1)), occ(today.minusDays(1))))
    }

    @Test
    fun `toutes les taches prevues faites`() {
        assertTrue(allDone(occ(), occ()))
        assertFalse(allDone(occ(), occ(status = OccurrenceStatus.TODO)))
        assertFalse(allDone(occ(), occ(status = OccurrenceStatus.MISSED)))
    }

    @Test
    fun `une annulee ne compte pas`() {
        assertTrue(allDone(occ(), occ(status = OccurrenceStatus.CANCELLED)))
        assertFalse(allDone(occ(status = OccurrenceStatus.CANCELLED)))
    }

    @Test
    fun `creneau - seul le jour fixe est prevu`() {
        val monday = today.minusDays(1)
        assertTrue(allDone(occ(monday, end = monday.plusDays(6), pinned = today, slot = true)))
        assertFalse(allDone(occ(monday, OccurrenceStatus.TODO, monday.plusDays(6), pinned = today, slot = true)))
        assertFalse(allDone(occ(monday, end = monday.plusDays(6), slot = true)), "un créneau sans jour fixé ne suffit pas")
    }

    @Test
    fun `creneau restant - il attend s il a encore un jour, pas s il est au dernier jour ou en retard`() {
        val monday = today.minusDays(1)
        val open = occ(monday, OccurrenceStatus.TODO, today.plusDays(1), slot = true)
        val lastDay = occ(monday, OccurrenceStatus.TODO, today, slot = true)
        val late = occ(monday.minusDays(3), OccurrenceStatus.TODO, monday, slot = true)
        val pinnedPast = occ(monday, OccurrenceStatus.TODO, today.plusDays(3), pinned = monday, slot = true)
        assertTrue(allDone(occ(), open))
        assertFalse(allDone(occ(), lastDay))
        assertFalse(allDone(occ(), late))
        assertFalse(allDone(occ(), pinnedPast))
    }
}
