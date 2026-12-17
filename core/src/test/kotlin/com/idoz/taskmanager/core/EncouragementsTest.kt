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
        assertEquals(WelcomeContext.ORDINARY, Encouragements.situation(tuesday, false, false))
        assertEquals(WelcomeContext.MONDAY, Encouragements.situation(monday, false, false))
        assertEquals(WelcomeContext.NEW_MONTH, Encouragements.situation(LocalDate.of(2026, 12, 1), false, false))
        // Lundi 1er : le nouveau mois l'emporte.
        assertEquals(WelcomeContext.NEW_MONTH, Encouragements.situation(firstOfMonth, false, false))
    }

    @Test
    fun `inc10 - lundi et premier du mois passent avant le retard`() {
        assertEquals(WelcomeContext.MONDAY, Encouragements.situation(monday, true, false))
        assertEquals(WelcomeContext.NEW_MONTH, Encouragements.situation(firstOfMonth, true, false))
        assertEquals(WelcomeContext.LATE, Encouragements.situation(tuesday, true, false))
        // Le retour d'absence reste prioritaire sur tout.
        assertEquals(WelcomeContext.ABSENCE_RETURN, Encouragements.situation(firstOfMonth, true, true))
    }

    @Test
    fun `inc10 - retour salue a la 1re ouverture apres l absence, puis toute la journee`() {
        val trip = absence(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 8))
        // Absence notée comme vue avant son début (ouverture le 30 nov.).
        val before = Encouragements.returnCheck(LocalDate.of(2026, 11, 30), trip, null)
        assertFalse(before.greet)
        // Pendant l'absence : rien.
        val during = Encouragements.returnCheck(LocalDate.of(2026, 12, 5), trip, before.record)
        assertFalse(during.greet)
        // 1re ouverture le 14, 6 jours après la fin : salué (plus de fenêtre de 3 jours).
        val first = Encouragements.returnCheck(monday, trip, during.record)
        assertTrue(first.greet)
        assertEquals(ReturnGreeting(LocalDate.of(2026, 12, 8), monday, true), first.record)
        // Toute la journée du 14, encore salué ; le lendemain, plus.
        assertTrue(Encouragements.returnCheck(monday, trip, first.record).greet)
        assertFalse(Encouragements.returnCheck(tuesday, trip, first.record).greet)
    }

    @Test
    fun `inc10 - mise en place - retour recent salue, absence ancienne notee sans message`() {
        val trip = absence(LocalDate.of(2026, 12, 8), LocalDate.of(2026, 12, 13))
        assertTrue(Encouragements.returnCheck(LocalDate.of(2026, 12, 16), trip, null).greet)
        val old = Encouragements.returnCheck(LocalDate.of(2026, 12, 17), trip, null)
        assertFalse(old.greet)
        assertEquals(LocalDate.of(2026, 12, 13), old.record.absenceEnd)
        // Aucune absence à la mise en place : la première absence terminée sera saluée.
        val none0 = Encouragements.returnCheck(LocalDate.of(2026, 12, 1), none, null)
        assertFalse(none0.greet)
        assertTrue(Encouragements.returnCheck(LocalDate.of(2026, 12, 30), trip, none0.record).greet)
    }

    @Test
    fun `pendant l absence, pas de bon retour`() {
        val trip = absence(LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 20))
        assertEquals(null, Encouragements.lastReturn(tuesday, trip))
        // Une absence qui finit le 13 et une autre qui couvre aujourd'hui : toujours absent.
        val two = AbsenceCalendar(
            listOf(Absence(1, "A", LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 13)), Absence(2, "B", tuesday, tuesday)),
        )
        assertFalse(Encouragements.returnCheck(tuesday, two, null).greet)
    }

    @Test
    fun `message de la famille du jour, stable dans la journee`() {
        val msg = Encouragements.welcome(monday, false, false)
        assertTrue(msg in Encouragements.MONDAY.messages)
        assertEquals(msg, Encouragements.welcome(monday, false, false))
        assertTrue(Encouragements.welcome(tuesday, false, false) in Greetings.DEFAULT.messages)
        assertTrue(Encouragements.welcome(tuesday, true, false) in Encouragements.LATE.messages)
        assertTrue(Encouragements.welcome(tuesday, false, true) in Encouragements.ABSENCE_RETURN.messages)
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
    fun `inc10 - message tache faite tire au hasard, jamais deux fois de suite le meme`() {
        val random = kotlin.random.Random(42)
        var previous: String? = null
        val seen = mutableSetOf<String>()
        repeat(200) {
            val m = Encouragements.randomDone(random, previous)
            assertTrue(m in Encouragements.DONE)
            assertNotEquals(previous, m)
            seen += m
            previous = m
        }
        assertEquals(Encouragements.DONE.toSet(), seen)
    }

    @Test
    fun `inc10 - accueil reformule - non genre et sans bravo`() {
        val all = Greetings.DEFAULT.messages
        assertTrue("Moins de poussière, plus de fierté ?" in all)
        assertTrue("Vous en faites déjà beaucoup, ça compte." in all)
        assertTrue(all.none { it.contains("Fier de") || it.contains("bravo", ignoreCase = true) })
    }
}
