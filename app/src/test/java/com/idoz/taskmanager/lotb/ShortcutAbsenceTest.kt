package com.idoz.taskmanager.lotb

import com.idoz.taskmanager.core.DateSpan
import com.idoz.taskmanager.ui.absences.shortcutAbsenceSpan
import org.junit.Test
import java.time.LocalDate
import kotlin.test.assertEquals

/** Raccourci « Nouvelle absence » (B12) : d'aujourd'hui au dimanche, comme le bouton + en semaine. */
class ShortcutAbsenceTest {
    private fun d(n: Int) = LocalDate.of(2026, 12, n)

    @Test
    fun `du jour au dimanche`() {
        assertEquals(DateSpan(d(15), d(20)), shortcutAbsenceSpan(d(15))) // mardi
        assertEquals(DateSpan(d(14), d(20)), shortcutAbsenceSpan(d(14))) // lundi
        assertEquals(DateSpan(d(20), d(20)), shortcutAbsenceSpan(d(20))) // dimanche
    }
}
