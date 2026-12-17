package com.idoz.taskmanager.core

import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Incrément 13 : rattraper une tâche manquée (RAT-01 à RAT-03). */
class CatchUpTest {

    private fun d(day: Int, month: Int = 12) = LocalDate.of(2026, month, day)
    private val sticker = StickerAllocator.order.first()

    private fun missed(date: LocalDate, missedOn: LocalDate?, status: OccurrenceStatus = OccurrenceStatus.MISSED) =
        OccurrenceView(1, 1, "Vitres", sticker, date, status, missedOn = missedOn)

    @Test
    fun `RAT-02 jour de manque selon la regle de retard`() {
        val fixed = Occurrence(1, 1, d(10), OccurrenceStatus.MISSED)
        assertEquals(d(11), CatchUp.missedOn(fixed, DelayPolicy.FIRM, null))
        assertEquals(d(11), CatchUp.missedOn(fixed, DelayPolicy.FLEXIBLE, d(17)))
        val slot = Occurrence(1, 1, d(7), OccurrenceStatus.MISSED, endDate = d(13))
        assertEquals(d(14), CatchUp.missedOn(slot, DelayPolicy.SLOT, d(14))) // début de l'occurrence suivante
        assertEquals(d(20), CatchUp.missedOn(slot, DelayPolicy.SLOT, null)) // ponctuel : 7 jours après la fin
        assertEquals(d(14), CatchUp.fallbackMissedOn(d(7), d(13)))
    }

    @Test
    fun `RAT-02 rattrapable du jour de manque au 7e jour suivant inclus`() {
        val o = missed(d(10), missedOn = d(11))
        assertEquals(d(18), o.catchUpUntil)
        assertTrue(CatchUp.canCatchUp(o, d(11)))
        assertTrue(CatchUp.canCatchUp(o, d(18)))
        assertFalse(CatchUp.canCatchUp(o, d(19)))
    }

    @Test
    fun `RAT-01 seule une manquee est rattrapable`() {
        listOf(OccurrenceStatus.TODO, OccurrenceStatus.DONE, OccurrenceStatus.CANCELLED).forEach {
            val o = missed(d(10), missedOn = d(11), status = it)
            assertNull(o.catchUpUntil)
            assertFalse(CatchUp.canCatchUp(o, d(12)))
        }
        assertFalse(CatchUp.canCatchUp(missed(d(10), missedOn = null), d(12)))
    }

    @Test
    fun `RAT-03 stats - une rattrapee compte au jour du rattrapage, meme une date fixe`() {
        val r = DoneRecord(1, "Vitres", sticker, null, true, d(10), d(15).atTime(LocalTime.of(3, 30)), caughtUp = true)
        assertEquals(d(14), r.plannedDay) // 3 h 30 : encore la veille (journée à 4 h)
        assertEquals(d(10), r.copy(caughtUp = false).plannedDay)
    }

    @Test
    fun `RAT-03 badges - compte pour les cumuls, ne boucle pas la journee passee`() {
        val t = listOf(BadgeTask(1, sticker, Recurrence.None, slot = false, firm = false, active = true, createdOn = d(1)), BadgeTask(2, sticker, Recurrence.None, slot = false, firm = false, active = true, createdOn = d(1)))
        val normal = BadgeOccurrence(1, d(10), OccurrenceStatus.DONE, doneAt = d(10).atTime(10, 0))
        val caught = BadgeOccurrence(2, d(10), OccurrenceStatus.DONE, doneAt = d(14).atTime(10, 0), caughtUp = true)
        val h = BadgeHistory(t, listOf(normal, caught))
        assertEquals(2, BadgeEngine.score("S01", 2026, h, d(31)))
        assertEquals(2, BadgeEngine.score("H01", 2026, h, d(31)))
        assertEquals(0, BadgeEngine.score("S08", 2026, h, d(31))) // le 10 reste « pas tout fait »
        assertEquals(1, BadgeEngine.score("S08", 2026, BadgeHistory(t, listOf(normal, caught.copy(caughtUp = false))), d(31)))
        // Elle compte au jour du rattrapage (badges de jour, ex. R12 week-end : le 12 est un samedi).
        val weekend = caught.copy(doneAt = d(12).atTime(10, 0))
        assertEquals(1, BadgeEngine.score("R12", 2026, BadgeHistory(t, listOf(weekend)), d(31)))
    }
}
