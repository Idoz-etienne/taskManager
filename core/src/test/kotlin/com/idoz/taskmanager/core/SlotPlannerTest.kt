package com.idoz.taskmanager.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** US-14 (créneau et temps restant) et US-15 (jour fixé). */
class SlotPlannerTest {

    private val today = LocalDate.of(2026, 12, 15) // mardi
    private val monday = LocalDate.of(2026, 12, 14)
    private val sunday = LocalDate.of(2026, 12, 20)
    private val sticker = StickerAllocator.order.first()

    private fun slot(pinned: LocalDate? = null, status: OccurrenceStatus = OccurrenceStatus.TODO) =
        OccurrenceView(1, 1, "Balai", sticker, monday, status, endDate = sunday, pinnedDate = pinned, isSlot = true)

    @Test
    fun `gommette repetee sur chaque jour du creneau`() {
        val week = Planner.week(monday, today, listOf(slot()))
        assertTrue(week.all { it.entries.size == 1 })
    }

    @Test
    fun `jour fixe - une seule gommette, avec contour`() {
        val wednesday = monday.plusDays(2)
        val week = Planner.week(monday, today, listOf(slot(pinned = wednesday)))
        assertEquals(listOf(wednesday), week.filter { it.entries.isNotEmpty() }.map { it.date })
        assertTrue(Planner.isPinnedOn(slot(pinned = wednesday), wednesday))
        assertFalse(Planner.isPinnedOn(slot(), wednesday))
    }

    @Test
    fun `creneau d'une semaine a l'autre`() {
        val o = slot().copy(date = LocalDate.of(2026, 12, 18), endDate = LocalDate.of(2026, 12, 22))
        val next = Planner.week(LocalDate.of(2026, 12, 21), today, listOf(o))
        assertEquals(listOf(1, 1, 0, 0, 0, 0, 0), next.map { it.entries.size })
    }

    @Test
    fun `liste du jour - creneau en cours, avant le jour fixe exclu`() {
        assertEquals(1, Planner.todayList(today, listOf(slot())).size)
        assertEquals(0, Planner.todayList(today, listOf(slot(pinned = today.plusDays(1)))).size)
        assertEquals(1, Planner.todayList(today, listOf(slot(pinned = today))).size)
        assertEquals(1, Planner.todayList(today, listOf(slot(pinned = monday))).size)
        assertEquals(0, Planner.todayList(today, listOf(slot(status = OccurrenceStatus.DONE))).size)
        // Depuis l'incrément 3, un créneau terminé non fait reste dans la liste, en retard (US-22).
        assertEquals(1, Planner.todayList(sunday.plusDays(1), listOf(slot())).size)
    }

    @Test
    fun `jours restants, aujourd'hui compris`() {
        assertEquals(6L, Planner.daysLeft(slot(), today))
        assertEquals(1L, Planner.daysLeft(slot(), sunday))
        assertNull(Planner.daysLeft(slot(), sunday.plusDays(1)))
        assertNull(Planner.daysLeft(slot().copy(isSlot = false), today))
    }

    @Test
    fun `jours qu'on peut fixer`() {
        assertTrue(Planner.canPin(slot(), today, today))
        assertTrue(Planner.canPin(slot(), sunday, today))
        assertFalse(Planner.canPin(slot(), monday, today), "jour passé")
        assertFalse(Planner.canPin(slot(), sunday.plusDays(1), today), "hors créneau")
        assertFalse(Planner.canPin(slot(status = OccurrenceStatus.DONE), sunday, today), "déjà faite")
        assertFalse(Planner.canPin(slot().copy(isSlot = false), today, today), "date fixe")
    }
}
