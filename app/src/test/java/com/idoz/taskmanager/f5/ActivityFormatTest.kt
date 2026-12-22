package com.idoz.taskmanager.f5

import com.idoz.taskmanager.core.Activity
import com.idoz.taskmanager.ui.ActivityFormat
import org.junit.Test
import java.time.LocalDate
import java.time.Month
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** F5 : textes de la saison et de la pause (bloc « Activité », Mes tâches). */
class ActivityFormatTest {

    private val today = LocalDate.of(2026, 12, 15)
    private fun months(vararg m: Int) = m.map { Month.of(it) }.toSet()

    @Test
    fun saison_en_clair() {
        assertEquals("D'avril à septembre", ActivityFormat.season(months(4, 5, 6, 7, 8, 9)))
        assertEquals("De novembre à février", ActivityFormat.season(months(11, 12, 1, 2)))
        assertEquals("En juillet", ActivityFormat.season(months(7)))
        assertEquals("janv., mars", ActivityFormat.season(months(1, 3)))
    }

    @Test
    fun bloc_activite() {
        assertEquals("Toute l'année", ActivityFormat.block(Activity.ALWAYS, today))
        assertEquals("D'avril à septembre", ActivityFormat.block(Activity(seasonMonths = months(4, 5, 6, 7, 8, 9)), today))
        assertTrue(ActivityFormat.block(Activity(resumeOn = LocalDate.of(2027, 1, 4)), today).startsWith("En pause · reprise le lun. 4 janv"))
    }

    @Test
    fun mes_taches_ligne_et_estompage() {
        val season = Activity(seasonMonths = months(4, 5, 6, 7, 8, 9))
        assertEquals("Saison avr.–sept. · reprend le 1er avril", ActivityFormat.list(season, today))
        assertTrue(ActivityFormat.dormant(season, today))
        assertEquals("Saison avr.–sept.", ActivityFormat.list(season, LocalDate.of(2027, 5, 2)))
        assertFalse(ActivityFormat.dormant(season, LocalDate.of(2027, 5, 2)))
        val paused = Activity(resumeOn = LocalDate.of(2027, 1, 4))
        assertEquals("En pause · reprend le 4 janvier", ActivityFormat.list(paused, today))
        assertTrue(ActivityFormat.dormant(paused, today))
        // Pause finie : plus rien à dire.
        assertNull(ActivityFormat.list(paused, LocalDate.of(2027, 1, 4)))
        assertNull(ActivityFormat.list(Activity.ALWAYS, today))
    }
}
