package com.idoz.taskmanager.core

import com.idoz.taskmanager.core.OccurrenceStatus.DONE
import com.idoz.taskmanager.core.OccurrenceStatus.MISSED
import com.idoz.taskmanager.core.OccurrenceStatus.TODO
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

/** Règles de retard : US-05 (ferme / flexible), US-19 (rattrapage), US-20, US-21, US-22. */
class DelayEngineTest {

    private val d15 = LocalDate.of(2026, 12, 15) // mardi

    private fun day(n: Int) = LocalDate.of(2026, 12, n)

    private fun fixed(date: LocalDate = d15, status: OccurrenceStatus = TODO, shifts: Int = 0) =
        Occurrence(1, 1, date, status, shifts = shifts)

    private fun slot(start: LocalDate, end: LocalDate, status: OccurrenceStatus = TODO) =
        Occurrence(1, 1, start, status, endDate = end)

    private fun flexible(o: Occurrence, today: LocalDate, next: LocalDate? = null) =
        DelayEngine.update(o, DelayPolicy.FLEXIBLE, next, today)

    // --- US-05 ---

    @Test
    fun `politique selon le type de tache - flexible par defaut, ferme sur demande, creneau`() {
        assertEquals(DelayPolicy.FLEXIBLE, DelayPolicy.of(isSlot = false, firm = false))
        assertEquals(DelayPolicy.FIRM, DelayPolicy.of(isSlot = false, firm = true))
        assertEquals(DelayPolicy.SLOT, DelayPolicy.of(isSlot = true, firm = true))
    }

    // --- US-20 : date flexible ---

    @Test
    fun `flexible - rien ne change le jour meme`() {
        assertEquals(fixed(), flexible(fixed(), d15))
    }

    @Test
    fun `flexible - decalee au lendemain, puis encore une fois`() {
        val first = flexible(fixed(), day(16))
        assertEquals(fixed(day(16), shifts = 1), first)
        assertEquals(d15, first.originalDate)
        assertEquals(fixed(day(17), shifts = 2), flexible(first, day(17)))
    }

    @Test
    fun `flexible - non faite a la 2e date decalee, manquee le lendemain`() {
        val twice = fixed(day(17), shifts = 2)
        assertEquals(twice, flexible(twice, day(17)))
        assertEquals(fixed(day(17), MISSED, shifts = 2), flexible(twice, day(18)))
    }

    @Test
    fun `flexible - un decalage qui atteindrait l'occurrence suivante n'a pas lieu`() {
        // Occurrence suivante le 16 : pas de décalage possible.
        assertEquals(fixed(status = MISSED), flexible(fixed(), day(16), next = day(16)))
        // Occurrence suivante le 17 : un seul décalage, puis manquée.
        assertEquals(fixed(day(16), shifts = 1), flexible(fixed(), day(16), next = day(17)))
        assertEquals(fixed(day(16), MISSED, shifts = 1), flexible(fixed(), day(17), next = day(17)))
    }

    @Test
    fun `flexible hebdomadaire - deux decalages possibles avant l'occurrence suivante`() {
        assertEquals(fixed(day(17), shifts = 2), flexible(fixed(), day(17), next = day(22)))
    }

    @Test
    fun `occurrence faite ou deja manquee - jamais touchee`() {
        listOf(DONE, MISSED, OccurrenceStatus.CANCELLED).forEach { status ->
            val o = fixed(status = status)
            DelayPolicy.entries.forEach { policy -> assertEquals(o, DelayEngine.update(o, policy, null, day(30))) }
        }
    }

    // --- US-21 : date ferme ---

    @Test
    fun `ferme - manquee des le lendemain, sans decalage`() {
        assertEquals(fixed(), DelayEngine.update(fixed(), DelayPolicy.FIRM, null, d15))
        assertEquals(fixed(status = MISSED), DelayEngine.update(fixed(), DelayPolicy.FIRM, null, day(16)))
    }

    // --- US-22 : créneau ---

    @Test
    fun `creneau - en retard apres sa periode (statut a faire), manque au debut de l'occurrence suivante`() {
        val s = slot(day(14), day(16)) // lun.–mer., chaque semaine
        val next = day(21)
        assertEquals(s, DelayEngine.update(s, DelayPolicy.SLOT, next, day(17)))
        assertEquals(s, DelayEngine.update(s, DelayPolicy.SLOT, next, day(20)))
        assertEquals(s.copy(status = MISSED), DelayEngine.update(s, DelayPolicy.SLOT, next, day(21)))
    }

    @Test
    fun `creneau lundi-dimanche hebdomadaire - manque des le lundi suivant`() {
        val s = slot(day(14), day(20))
        assertEquals(s.copy(status = MISSED), DelayEngine.update(s, DelayPolicy.SLOT, day(21), day(21)))
    }

    @Test
    fun `creneau ponctuel - manque 7 jours apres sa fin`() {
        val s = slot(day(14), day(16))
        assertEquals(day(23), DelayEngine.missedFrom(s, null))
        assertEquals(s, DelayEngine.update(s, DelayPolicy.SLOT, null, day(22)))
        assertEquals(s.copy(status = MISSED), DelayEngine.update(s, DelayPolicy.SLOT, null, day(23)))
    }

    @Test
    fun `creneau - jamais decale`() {
        val s = slot(day(14), day(16))
        val after = DelayEngine.update(s, DelayPolicy.SLOT, null, day(18))
        assertEquals(s.date, after.date)
        assertEquals(0, after.shifts)
    }

    // --- US-19 : rattrapage ---

    /** Passages quotidiens du lendemain de [from] jusqu'à [to] inclus. */
    private fun daily(o: Occurrence, policy: DelayPolicy, next: LocalDate?, from: LocalDate, to: LocalDate): Occurrence {
        var current = o
        var d = from.plusDays(1)
        while (!d.isAfter(to)) {
            current = DelayEngine.update(current, policy, next, d)
            d = d.plusDays(1)
        }
        return current
    }

    @Test
    fun `rattrapage de 5 jours = 5 passages quotidiens, pour chaque politique et chaque jour`() {
        val cases = listOf(
            Triple(fixed(), DelayPolicy.FLEXIBLE, null),
            Triple(fixed(), DelayPolicy.FLEXIBLE, day(17)),
            Triple(fixed(), DelayPolicy.FIRM, null),
            Triple(slot(day(14), day(16)), DelayPolicy.SLOT, day(21)),
            Triple(slot(day(14), day(16)), DelayPolicy.SLOT, null),
        )
        for ((o, policy, next) in cases) {
            for (gap in 1..10) {
                val target = d15.plusDays(gap.toLong())
                assertEquals(
                    daily(o, policy, next, d15, target),
                    DelayEngine.update(o, policy, next, target),
                    "$policy, $gap jours",
                )
            }
        }
    }

    @Test
    fun `rattrapage - flexible ouverte 5 jours plus tard est manquee sur sa 2e date decalee`() {
        assertEquals(fixed(day(17), MISSED, shifts = 2), flexible(fixed(), day(20)))
    }

    @Test
    fun `mise a jour idempotente`() {
        val once = flexible(fixed(), day(16))
        assertEquals(once, flexible(once, day(16)))
    }
}
