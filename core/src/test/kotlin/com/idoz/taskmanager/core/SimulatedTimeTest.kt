package com.idoz.taskmanager.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Temps simulé du menu de test (variante debug). */
class SimulatedTimeTest {

    private val realNow = LocalDateTime.of(2026, 12, 15, 10, 0) // mardi 10 h
    private fun day(n: Int) = LocalDate.of(2026, 12, n)

    @Test
    fun `sans reglage le temps simule est le temps reel`() {
        val t = SimulatedTime()
        assertEquals(realNow, t.now(realNow))
        assertEquals(realNow, t.toReal(realNow))
        assertEquals(day(16).atTime(7, 0), t.nextAlarm(realNow, day(16).atTime(7, 0)))
        assertNull(t.nextAlarm(realNow, null))
    }

    @Test
    fun `le decalage avance la date mais garde l heure`() {
        val t = SimulatedTime(offsetDays = 3)
        assertEquals(day(18).atTime(10, 0), t.now(realNow))
    }

    @Test
    fun `un decalage negatif recule la date`() {
        assertEquals(day(14).atTime(10, 0), SimulatedTime(offsetDays = -1).now(realNow))
    }

    @Test
    fun `une alarme prevue en heure simulee est programmee a l instant reel correspondant`() {
        val t = SimulatedTime(offsetDays = 3)
        assertEquals(day(16).atTime(9, 30), t.toReal(day(19).atTime(9, 30)))
        // Aller-retour : la date simulée de l'instant réel est bien celle prévue.
        assertEquals(day(19).atTime(9, 30), t.now(t.toReal(day(19).atTime(9, 30))))
    }

    @Test
    fun `alarme reelle decalee avec la date simulee`() {
        val t = SimulatedTime(offsetDays = 2, alarm = SimulatedAlarm.Real)
        assertEquals(day(18).atTime(7, 0), t.nextAlarm(realNow, day(16).atTime(7, 0)))
    }

    @Test
    fun `aucune alarme masque l alarme reelle`() {
        assertNull(SimulatedTime(alarm = SimulatedAlarm.None).nextAlarm(realNow, day(16).atTime(7, 0)))
    }

    @Test
    fun `reveil simule aujourd hui s il n a pas encore sonne sinon demain`() {
        val later = SimulatedTime(offsetDays = 1, alarm = SimulatedAlarm.At(LocalTime.of(11, 15)))
        assertEquals(day(16).atTime(11, 15), later.nextAlarm(realNow, null))
        val earlier = SimulatedTime(offsetDays = 1, alarm = SimulatedAlarm.At(LocalTime.of(7, 0)))
        assertEquals(day(17).atTime(7, 0), earlier.nextAlarm(realNow, day(16).atTime(6, 0)))
        // À l'heure pile : déjà sonné, donc demain.
        val now = SimulatedTime(alarm = SimulatedAlarm.At(LocalTime.of(10, 0)))
        assertEquals(day(16).atTime(10, 0), now.nextAlarm(realNow, null))
    }

    @Test
    fun `reveil simule dans quelques minutes`() {
        val at = SimulatedAlarm.inMinutes(realNow.plusSeconds(40), 2)
        assertEquals(LocalTime.of(10, 2), at.time)
        // Juste avant minuit : le réveil tombe le lendemain.
        val t = SimulatedTime(alarm = SimulatedAlarm.inMinutes(day(15).atTime(23, 59), 2))
        assertEquals(day(16).atTime(0, 1), t.nextAlarm(day(15).atTime(23, 59), null))
    }

    @Test
    fun `alarme simulee enregistree puis relue`() {
        listOf(SimulatedAlarm.Real, SimulatedAlarm.None, SimulatedAlarm.At(LocalTime.of(7, 15))).forEach {
            assertEquals(it, SimulatedAlarm.decode(it.encode()))
        }
        assertEquals("AT:07:15", SimulatedAlarm.At(LocalTime.of(7, 15, 42)).encode())
        assertEquals(SimulatedAlarm.Real, SimulatedAlarm.decode(null))
        assertEquals(SimulatedAlarm.Real, SimulatedAlarm.decode("AT:bof"))
        assertEquals(SimulatedAlarm.Real, SimulatedAlarm.decode("???"))
    }
}
