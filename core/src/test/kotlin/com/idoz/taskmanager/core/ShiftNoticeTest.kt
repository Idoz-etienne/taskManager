package com.idoz.taskmanager.core

import com.idoz.taskmanager.core.OccurrenceStatus.CANCELLED
import com.idoz.taskmanager.core.OccurrenceStatus.DONE
import com.idoz.taskmanager.core.OccurrenceStatus.MISSED
import com.idoz.taskmanager.core.OccurrenceStatus.TODO
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** US-25 : quels décalages notifier, et effet du bouton « Déjà faite ». */
class ShiftNoticeTest {

    private val d15 = LocalDate.of(2026, 12, 15)
    private fun day(n: Int) = LocalDate.of(2026, 12, n)
    private fun occ(date: LocalDate, status: OccurrenceStatus = TODO, shifts: Int = 0) =
        Occurrence(7, 1, date, status, shifts = shifts)

    private fun update(o: Occurrence, today: LocalDate) = DelayEngine.update(o, DelayPolicy.FLEXIBLE, null, today)

    @Test
    fun `un decalage d'un jour est notifie`() {
        val before = occ(d15)
        val after = update(before, day(16))
        assertTrue(DelayEngine.shiftToNotify(before, after))
    }

    @Test
    fun `rattrapage de deux jours - un seul avis, sur l'etat final`() {
        val before = occ(d15)
        val after = update(before, day(17))
        assertEquals(2, after.shifts)
        assertTrue(DelayEngine.shiftToNotify(before, after))
    }

    @Test
    fun `decale puis manque pendant le rattrapage - rien a notifier`() {
        val before = occ(d15)
        val after = update(before, day(20))
        assertEquals(MISSED, after.status)
        assertFalse(DelayEngine.shiftToNotify(before, after))
    }

    @Test
    fun `date ferme manquee - rien a notifier`() {
        val before = occ(d15)
        val after = DelayEngine.update(before, DelayPolicy.FIRM, null, day(16))
        assertFalse(DelayEngine.shiftToNotify(before, after))
    }

    @Test
    fun `aucun changement - rien a notifier`() {
        val o = occ(day(16), shifts = 1)
        assertFalse(DelayEngine.shiftToNotify(o, o))
    }

    @Test
    fun `deja faite - faite a la date d'origine, decalage annule`() {
        val done = DelayEngine.doneAtOrigin(occ(day(17), shifts = 2))
        assertEquals(occ(d15, DONE), done)
    }

    @Test
    fun `deja faite sur une occurrence manquee apres ses decalages`() {
        assertEquals(occ(d15, DONE), DelayEngine.doneAtOrigin(occ(day(17), MISSED, shifts = 2)))
    }

    @Test
    fun `deja faite sans effet - pas decalee, deja faite ou annulee`() {
        assertNull(DelayEngine.doneAtOrigin(occ(d15)))
        assertNull(DelayEngine.doneAtOrigin(occ(day(16), DONE, shifts = 1)))
        assertNull(DelayEngine.doneAtOrigin(occ(day(16), CANCELLED, shifts = 1)))
    }

    @Test
    fun `dernier decalage signale`() {
        assertFalse(ShiftNotice(1, 7, "Arroser", d15, day(16), 1).isLast)
        assertTrue(ShiftNotice(1, 7, "Arroser", d15, day(17), 2).isLast)
    }
}
