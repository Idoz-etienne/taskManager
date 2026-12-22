package com.idoz.taskmanager.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Affichage des retards : gommette fantôme (US-20), créneau en retard (US-22), liste du jour (US-11). */
class LatePlannerTest {

    private val monday = LocalDate.of(2026, 12, 14)
    private val thursday = LocalDate.of(2026, 12, 17)
    private val sticker = StickerAllocator.order.first()

    private fun fixed(date: LocalDate, shifts: Int = 0, id: Long = 1) =
        OccurrenceView(id, id, "Arroser", sticker, date, OccurrenceStatus.TODO, shifts = shifts)

    private fun slot(start: LocalDate, end: LocalDate, pinned: LocalDate? = null, id: Long = 2) =
        OccurrenceView(id, id, "Balai", sticker, start, OccurrenceStatus.TODO, endDate = end, pinnedDate = pinned, isSlot = true)

    @Test
    fun `date decalee deux fois - gommette sur la nouvelle date, fantomes sur les jours quittes`() {
        val o = fixed(LocalDate.of(2026, 12, 17), shifts = 2)
        assertEquals(listOf(LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 16)), o.ghostDates)
        val week = Planner.week(monday, thursday, listOf(o))
        assertEquals(listOf(0, 1, 1, 0, 0, 0, 0), week.map { it.ghosts.size })
        assertEquals(listOf(0, 0, 0, 1, 0, 0, 0), week.map { it.entries.size })
    }

    @Test
    fun `date decalee - dans la liste du jour, en tete`() {
        val shifted = fixed(thursday, shifts = 1, id = 5)
        val normal = fixed(thursday, id = 1)
        assertEquals(listOf(5L, 1L), Planner.todayList(thursday, listOf(normal, shifted)).map { it.occurrenceId })
    }

    @Test
    fun `creneau en retard - affiche sur aujourd'hui seulement, contour pointille`() {
        val late = slot(monday, monday.plusDays(2)) // lun.–mer., on est jeudi
        assertTrue(Planner.isLate(late, thursday))
        val week = Planner.week(monday, thursday, listOf(late))
        assertEquals(listOf(0, 0, 0, 1, 0, 0, 0), week.map { it.entries.size })
        assertEquals(StickerOutline.LATE, Planner.outlineOn(late, thursday, thursday))
        assertEquals(listOf(late), Planner.todayList(thursday, listOf(late)))
    }

    @Test
    fun `creneau en retard - le contour pointille remplace le contour noir du jour fixe`() {
        val wednesday = monday.plusDays(2)
        val pinned = slot(monday, wednesday, pinned = wednesday)
        assertEquals(StickerOutline.PINNED, Planner.outlineOn(pinned, wednesday, wednesday))
        assertEquals(StickerOutline.LATE, Planner.outlineOn(pinned, thursday, thursday))
        assertEquals(listOf(0, 0, 0, 1, 0, 0, 0), Planner.week(monday, thursday, listOf(pinned)).map { it.entries.size })
    }

    @Test
    fun `creneau en cours ou fait - pas en retard`() {
        assertFalse(Planner.isLate(slot(monday, thursday), thursday))
        val done = slot(monday, monday.plusDays(2)).copy(status = OccurrenceStatus.DONE)
        assertFalse(Planner.isLate(done, thursday))
        // Fait sans jour connu : affiché sur son premier jour seulement (finitions 1.1.0).
        assertEquals(listOf(1, 0, 0, 0, 0, 0, 0), Planner.week(monday, thursday, listOf(done)).map { it.entries.size })
    }

    @Test
    fun `creneau manque - rouge sur son dernier jour seulement (1-1-0)`() {
        val missed = slot(monday, monday.plusDays(2)).copy(status = OccurrenceStatus.MISSED)
        val week = Planner.week(monday, thursday, listOf(missed))
        assertEquals(listOf(0, 0, 1, 0, 0, 0, 0), week.map { it.entries.size })
        assertEquals(listOf(0, 0, 1, 0, 0, 0, 0), week.map { it.stickers.size })
        assertTrue(Planner.todayList(thursday, listOf(missed)).isEmpty())
    }

    @Test
    fun `creneau fait - dialogue et grille sur le jour fait seulement (1-1-0)`() {
        val done = slot(monday, monday.plusDays(6)).copy(status = OccurrenceStatus.DONE, doneDay = monday.plusDays(1))
        val week = Planner.week(monday, thursday, listOf(done))
        assertEquals(listOf(0, 1, 0, 0, 0, 0, 0), week.map { it.entries.size })
        assertEquals(listOf(0, 1, 0, 0, 0, 0, 0), week.map { it.stickers.size })
        // Coché en avance (fait avant le créneau) : sur son premier jour.
        val ahead = done.copy(doneDay = monday.minusDays(3))
        assertEquals(listOf(1, 0, 0, 0, 0, 0, 0), Planner.week(monday, thursday, listOf(ahead)).map { it.entries.size })
    }

    @Test
    fun `creneau a faire - toujours sur chaque jour, jour fixe inchange (1-1-0)`() {
        val todo = slot(monday, monday.plusDays(6))
        assertEquals(listOf(1, 1, 1, 1, 1, 1, 1), Planner.week(monday, thursday, listOf(todo)).map { it.entries.size })
        val pinnedDone = slot(monday, monday.plusDays(6), pinned = monday.plusDays(4)).copy(status = OccurrenceStatus.DONE, doneDay = monday.plusDays(1))
        assertEquals(listOf(0, 0, 0, 0, 1, 0, 0), Planner.week(monday, thursday, listOf(pinnedDone)).map { it.entries.size })
    }

    @Test
    fun `un jour ne peut pas etre fixe dans un creneau en retard`() {
        assertFalse(Planner.canPin(slot(monday, monday.plusDays(2)), thursday, thursday))
    }
}
