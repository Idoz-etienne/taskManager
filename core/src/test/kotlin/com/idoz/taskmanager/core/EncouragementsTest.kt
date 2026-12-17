package com.idoz.taskmanager.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Incrément 9 : messages bienveillants (US-57, US-58). */
class EncouragementsTest {

    private val tuesday = LocalDate.of(2026, 12, 15)
    private val monday = LocalDate.of(2026, 12, 14)
    private val firstOfMonth = LocalDate.of(2027, 2, 1) // aussi un lundi
    private val none = AbsenceCalendar.EMPTY
    private fun absence(start: LocalDate, end: LocalDate) = AbsenceCalendar(listOf(Absence(1, "Voyage", start, end)))

    @Test
    fun `les 26 messages valides, sans doublon`() {
        val all = Encouragements.LATE.messages + Encouragements.MONDAY.messages + Encouragements.NEW_MONTH.messages +
            Encouragements.ABSENCE_RETURN.messages + Encouragements.DONE
        assertEquals(26, all.size)
        assertEquals(26, all.toSet().size)
        assertEquals(listOf(8, 4, 4, 4, 6), listOf(
            Encouragements.LATE.messages.size, Encouragements.MONDAY.messages.size, Encouragements.NEW_MONTH.messages.size,
            Encouragements.ABSENCE_RETURN.messages.size, Encouragements.DONE.size,
        ))
    }

    @Test
    fun `aucun message ne parle de manquee ni ne dit bravo`() {
        val all = Encouragements.LATE.messages + Encouragements.MONDAY.messages + Encouragements.NEW_MONTH.messages +
            Encouragements.ABSENCE_RETURN.messages + Encouragements.DONE
        assertTrue(all.none { it.contains("manqu", ignoreCase = true) || it.contains("bravo", ignoreCase = true) })
    }

    @Test
    fun `jour ordinaire, lundi, premier du mois`() {
        assertEquals(WelcomeContext.ORDINARY, Encouragements.situation(tuesday, false, none))
        assertEquals(WelcomeContext.MONDAY, Encouragements.situation(monday, false, none))
        assertEquals(WelcomeContext.NEW_MONTH, Encouragements.situation(LocalDate.of(2026, 12, 1), false, none))
        // Lundi 1er : le nouveau mois l'emporte.
        assertEquals(WelcomeContext.NEW_MONTH, Encouragements.situation(firstOfMonth, false, none))
    }

    @Test
    fun `le retard passe avant le lundi et le premier du mois`() {
        assertEquals(WelcomeContext.LATE, Encouragements.situation(monday, true, none))
        assertEquals(WelcomeContext.LATE, Encouragements.situation(firstOfMonth, true, none))
    }

    @Test
    fun `retour d absence pendant 3 jours, prioritaire sur tout`() {
        val trip = absence(LocalDate.of(2026, 12, 8), LocalDate.of(2026, 12, 13)) // fin dimanche 13
        assertEquals(WelcomeContext.ABSENCE_RETURN, Encouragements.situation(monday, true, trip))
        assertEquals(WelcomeContext.ABSENCE_RETURN, Encouragements.situation(LocalDate.of(2026, 12, 16), false, trip))
        assertEquals(WelcomeContext.ORDINARY, Encouragements.situation(LocalDate.of(2026, 12, 17), false, trip))
    }

    @Test
    fun `pendant l absence, pas de bon retour`() {
        val trip = absence(LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 20))
        assertNotEquals(WelcomeContext.ABSENCE_RETURN, Encouragements.situation(tuesday, false, trip))
        // Une absence qui finit le 13 et une autre qui couvre aujourd'hui : toujours absent.
        val two = AbsenceCalendar(
            listOf(Absence(1, "A", LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 13)), Absence(2, "B", tuesday, tuesday)),
        )
        assertNotEquals(WelcomeContext.ABSENCE_RETURN, Encouragements.situation(tuesday, false, two))
    }

    @Test
    fun `message de la famille du jour, stable dans la journee`() {
        val msg = Encouragements.welcome(monday, false, none)
        assertTrue(msg in Encouragements.MONDAY.messages)
        assertEquals(msg, Encouragements.welcome(monday, false, none))
        assertTrue(Encouragements.welcome(tuesday, false, none) in Greetings.DEFAULT.messages)
        assertTrue(Encouragements.welcome(tuesday, true, none) in Encouragements.LATE.messages)
    }

    @Test
    fun `retard detecte sur creneau depasse ou date flexible decalee`() {
        val sticker = Sticker(StickerShape.CIRCLE, StickerColor.BLUE)
        val onTime = OccurrenceView(1, 1, "Balai", sticker, tuesday, OccurrenceStatus.TODO)
        val shifted = onTime.copy(occurrenceId = 2, shifts = 1)
        val lateSlot = onTime.copy(occurrenceId = 3, isSlot = true, date = monday.minusDays(7), endDate = monday.minusDays(1))
        assertFalse(Encouragements.hasLate(listOf(onTime), tuesday))
        assertTrue(Encouragements.hasLate(listOf(onTime, shifted), tuesday))
        assertTrue(Encouragements.hasLate(listOf(lateSlot), tuesday))
    }

    @Test
    fun `messages tache faite a la suite, puis recommencent`() {
        val n = Encouragements.DONE.size
        assertEquals((0 until n).map { Encouragements.DONE[it] }, (0 until n).map(Encouragements::done))
        assertEquals(Encouragements.done(0), Encouragements.done(n))
        assertNotEquals(Encouragements.done(0), Encouragements.done(1))
    }
}
