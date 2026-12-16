package com.idoz.taskmanager.core

import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals

/** Journée de l'app qui commence à 4 h (incrément 7). */
class AppDayTest {

    private val tue = LocalDate.of(2026, 12, 15)
    private val wed = tue.plusDays(1)

    @Test
    fun `avant 4 h on est encore la veille`() {
        assertEquals(tue, AppDay.of(wed.atTime(0, 0)))
        assertEquals(tue, AppDay.of(wed.atTime(1, 0)))
        assertEquals(tue, AppDay.of(wed.atTime(3, 59, 59)))
    }

    @Test
    fun `a partir de 4 h c'est le nouveau jour`() {
        assertEquals(wed, AppDay.of(wed.atTime(4, 0)))
        assertEquals(wed, AppDay.of(wed.atTime(23, 59)))
        assertEquals(wed, AppDay.startOf(wed).let(AppDay::of))
    }

    @Test
    fun `changement de semaine, de mois et d'annee a 4 h`() {
        // Lundi 21 déc. 2 h : encore dimanche 20 (semaine précédente).
        assertEquals(LocalDate.of(2026, 12, 20), AppDay.of(LocalDate.of(2026, 12, 21).atTime(2, 0)))
        // 1er janv. 2027 3 h : encore le 31 déc. 2026.
        assertEquals(LocalDate.of(2026, 12, 31), AppDay.of(LocalDate.of(2027, 1, 1).atTime(3, 0)))
        assertEquals(LocalDate.of(2027, 1, 1), AppDay.of(LocalDate.of(2027, 1, 1).atTime(4, 0)))
    }

    @Test
    fun `horloge fixe a 1 h donne la veille`() {
        val clock = FixedClock(wed, LocalTime.of(1, 0))
        assertEquals(tue, clock.today())
        clock.time = LocalTime.of(4, 0)
        assertEquals(wed, clock.today())
        assertEquals(wed, FixedClock(wed).today())
    }
}
