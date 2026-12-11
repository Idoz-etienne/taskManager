package com.idoz.taskmanager.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Prise d'avance (US-36) : cocher la prochaine occurrence, annuler la dernière cochée en avance. */
class AheadRulesTest {

    private val today = LocalDate.of(2026, 12, 11) // vendredi

    private fun occ(id: Long, date: LocalDate, status: OccurrenceStatus = OccurrenceStatus.TODO, taskId: Long = 1, end: LocalDate = date) =
        Occurrence(id, taskId, date, status, endDate = end)

    private val weekly = listOf(
        occ(1, today.plusDays(3)),
        occ(2, today.plusDays(10)),
        occ(3, today.plusDays(17)),
    )

    @Test
    fun `prochaine a faire - la plus proche, meme dans le futur`() {
        assertEquals(1L, AheadRules.nextTodo(weekly)?.id)
    }

    @Test
    fun `seule la prochaine occurrence future se coche`() {
        assertTrue(AheadRules.canMarkDone(weekly[0], weekly, today))
        assertFalse(AheadRules.canMarkDone(weekly[1], weekly, today))
        assertFalse(AheadRules.canMarkDone(weekly[2], weekly, today))
    }

    @Test
    fun `une fois la prochaine cochee, la suivante devient la prochaine - cochable a 7 jours`() {
        val after = listOf(weekly[0].copy(status = OccurrenceStatus.DONE)) + weekly.drop(1)
        assertEquals(2L, AheadRules.nextTodo(after)?.id)
        assertFalse(AheadRules.canMarkDone(after[1], after, today)) // dans 10 jours
        assertTrue(AheadRules.canMarkDone(after[1], after, today.plusDays(3))) // dans 7 jours
    }

    @Test
    fun `au plus 7 jours a l'avance`() {
        val in7 = listOf(occ(1, today.plusDays(7)))
        val in8 = listOf(occ(1, today.plusDays(8)))
        assertTrue(AheadRules.canMarkDone(in7[0], in7, today))
        assertFalse(AheadRules.canMarkDone(in8[0], in8, today))
    }

    @Test
    fun `creneau - la limite porte sur son premier jour`() {
        val slot = listOf(occ(1, today.plusDays(7), end = today.plusDays(13)))
        assertTrue(AheadRules.canMarkDone(slot[0], slot, today))
        assertFalse(AheadRules.canMarkDone(slot[0], slot, today.minusDays(1)))
    }

    @Test
    fun `annulees et manquees ne bloquent pas la prise d'avance`() {
        val list = listOf(
            occ(1, today.minusDays(4), OccurrenceStatus.MISSED),
            occ(2, today.plusDays(3), OccurrenceStatus.CANCELLED),
            occ(3, today.plusDays(6)),
        )
        assertEquals(3L, AheadRules.nextTodo(list)?.id)
        assertTrue(AheadRules.canMarkDone(list[2], list, today))
    }

    @Test
    fun `un creneau en retard passe avant - le futur ne se coche pas tant qu'il est a faire`() {
        val late = occ(1, today.minusDays(7), end = today.minusDays(1))
        val future = occ(2, today.plusDays(7), end = today.plusDays(13))
        val list = listOf(future, late)
        assertEquals(1L, AheadRules.nextTodo(list)?.id)
        assertFalse(AheadRules.canMarkDone(future, list, today))
        assertTrue(AheadRules.canMarkDone(late, list, today))
    }

    @Test
    fun `une occurrence due aujourd'hui se coche toujours - swipe de l'accueil`() {
        val late = occ(1, today.minusDays(7), end = today.minusDays(1))
        val current = occ(2, today, end = today.plusDays(6))
        assertTrue(AheadRules.canMarkDone(current, listOf(late, current), today))
    }

    @Test
    fun `une occurrence deja faite ne se coche pas`() {
        val done = occ(1, today.plusDays(3), OccurrenceStatus.DONE)
        assertFalse(AheadRules.canMarkDone(done, listOf(done), today))
    }

    @Test
    fun `faite en avance - la derniere faite qui commence apres aujourd'hui`() {
        val list = listOf(
            occ(1, today, OccurrenceStatus.DONE),
            occ(2, today.plusDays(7), OccurrenceStatus.DONE),
            occ(3, today.plusDays(14), OccurrenceStatus.DONE),
            occ(4, today.plusDays(21)),
        )
        assertEquals(3L, AheadRules.lastDoneAhead(list, today)?.id)
        assertTrue(AheadRules.canUndoAhead(list[2], list, today))
        assertFalse(AheadRules.canUndoAhead(list[1], list, today))
        assertFalse(AheadRules.canUndoAhead(list[0], list, today)) // faite aujourd'hui : pas « en avance »
    }

    @Test
    fun `creneau commence - fait pendant sa periode, ce n'est pas de l'avance`() {
        val running = occ(1, today.minusDays(2), OccurrenceStatus.DONE, end = today.plusDays(4))
        assertNull(AheadRules.lastDoneAhead(listOf(running), today))
    }

    @Test
    fun `resume par tache`() {
        val other = listOf(occ(10, today.plusDays(1), taskId = 2), occ(11, today.plusDays(2), OccurrenceStatus.DONE, taskId = 2))
        val summary = AheadRules.summarize(weekly + other, today)
        assertEquals(TaskAhead(weekly[0], null), summary[1])
        assertEquals(TaskAhead(other[0], other[1]), summary[2])
    }

    @Test
    fun `tache terminee - rien a cocher`() {
        val list = listOf(occ(1, today.minusDays(3), OccurrenceStatus.DONE))
        assertEquals(TaskAhead(null, null), AheadRules.summarize(list, today)[1])
    }
}
