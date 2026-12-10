package com.idoz.taskmanager.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Absences : saisie et liste (US-26), hachures (US-27), jours bloqués, premier jour (US-33). */
class AbsenceCalendarTest {

    private val today = LocalDate.of(2026, 12, 15)
    private fun day(n: Int) = LocalDate.of(2026, 12, n)

    @Test
    fun `hachures en rotation dans l ordre de creation`() {
        assertEquals(listOf("/", "\\", "_", "|", "/"), (1L..5L).map { Hatch.forIndex(it).symbol })
        assertEquals(Hatch.BACKSLASH, Absence(6, "x", today, today).hatch)
    }

    @Test
    fun `les absences qui se touchent ou se chevauchent forment un bloc`() {
        val cal = AbsenceCalendar(
            listOf(Absence(1, "A", day(10), day(12)), Absence(2, "B", day(13), day(14)), Absence(3, "C", day(20), day(22))),
        )
        assertEquals(listOf(DateSpan(day(10), day(14)), DateSpan(day(20), day(22))), cal.blocks)
        assertTrue(cal.isBlocked(day(13)))
        assertFalse(cal.isBlocked(day(15)))
        assertEquals(day(14), cal.blockEnd(day(11)))
    }

    @Test
    fun `premier jour d une absence - seulement au debut du bloc`() {
        val cal = AbsenceCalendar(listOf(Absence(1, "A", day(10), day(12)), Absence(2, "B", day(12), day(14))))
        assertEquals("A", cal.startingOn(day(10))?.name)
        assertNull(cal.startingOn(day(12)))
        assertNull(cal.startingOn(day(9)))
    }

    @Test
    fun `nom facultatif et dates validees`() {
        assertEquals("Absence", AbsenceRules.normalizeName("  "))
        assertEquals("Lyon", AbsenceRules.normalizeName(" Lyon "))
        assertNull(AbsenceRules.validate("", day(20), day(20), today))
        assertEquals(AbsenceRules.Error.END_BEFORE_START, AbsenceRules.validate("x", day(20), day(19), today))
        assertEquals(AbsenceRules.Error.IN_THE_PAST, AbsenceRules.validate("x", day(10), day(14), today))
        assertNull(AbsenceRules.validate("x", day(10), today, today)) // en cours : acceptée
        assertEquals(AbsenceRules.Error.NAME_TOO_LONG, AbsenceRules.validate("x".repeat(41), day(20), day(20), today))
    }

    @Test
    fun `liste - en cours et 30 prochains jours, plus tard a part, jamais les passees`() {
        val past = Absence(1, "Passée", day(1), day(14))
        val current = Absence(2, "En cours", day(14), day(16))
        val soon = Absence(3, "Bientôt", LocalDate.of(2027, 1, 14), LocalDate.of(2027, 1, 20)) // J+30
        val later = Absence(4, "Plus tard", LocalDate.of(2027, 1, 15), LocalDate.of(2027, 1, 16))
        val listing = AbsenceRules.listing(listOf(later, soon, past, current), today)
        assertEquals(listOf("En cours", "Bientôt"), listing.shown.map { it.name })
        assertEquals(listOf("Plus tard"), listing.later.map { it.name })
    }
}
