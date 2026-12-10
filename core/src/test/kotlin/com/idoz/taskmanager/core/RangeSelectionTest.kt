package com.idoz.taskmanager.core

import com.idoz.taskmanager.core.RangeSelection.DayRole
import java.time.LocalDate
import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Sélecteur de plage sur calendrier mensuel (créneau US-04, absence US-26). */
class RangeSelectionTest {

    private fun day(n: Int) = LocalDate.of(2026, 12, n)

    @Test
    fun `premier appui le premier jour, second appui le dernier`() {
        val first = RangeSelection().tap(day(18))
        assertEquals(day(18), first.start)
        assertNull(first.end)
        assertFalse(first.isComplete)
        val range = first.tap(day(20))
        assertEquals(DateSpan(day(18), day(20)), range.span)
        assertTrue(range.isComplete)
    }

    @Test
    fun `un jour avant le premier le remplace, le meme jour donne une plage d un jour`() {
        assertEquals(RangeSelection(day(10), null), RangeSelection(day(18), null).tap(day(10)))
        assertEquals(RangeSelection(day(18), day(18)), RangeSelection(day(18), null).tap(day(18)))
    }

    @Test
    fun `un appui apres une plage complete recommence`() {
        assertEquals(RangeSelection(day(25), null), RangeSelection.of(day(18), day(20)).tap(day(25)))
    }

    @Test
    fun `surlignage - extremites et interieur`() {
        val r = RangeSelection.of(day(18), day(20))
        assertEquals(DayRole.START, r.roleOf(day(18)))
        assertEquals(DayRole.INSIDE, r.roleOf(day(19)))
        assertEquals(DayRole.END, r.roleOf(day(20)))
        assertEquals(DayRole.NONE, r.roleOf(day(21)))
        assertEquals(DayRole.SINGLE, RangeSelection(day(18), null).roleOf(day(18)))
        assertEquals(DayRole.SINGLE, RangeSelection.of(day(18), day(18)).roleOf(day(18)))
    }

    @Test
    fun `grille de decembre 2026 - commence un mardi, 5 semaines du lundi au dimanche`() {
        val grid = RangeSelection.monthGrid(YearMonth.of(2026, 12))
        assertEquals(5, grid.size)
        assertTrue(grid.all { it.size == 7 })
        assertNull(grid[0][0])
        assertEquals(day(1), grid[0][1])
        assertEquals(day(31), grid[4][3])
        assertNull(grid[4][4])
    }
}
