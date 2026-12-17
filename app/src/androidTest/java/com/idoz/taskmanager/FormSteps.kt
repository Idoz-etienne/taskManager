package com.idoz.taskmanager

import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.idoz.taskmanager.ui.components.calendarDayLabel
import java.time.LocalDate

/**
 * Formulaire de tâche (incrément 10) : la date se choisit en touchant les jours du calendrier
 * intégré (1 jour = date fixe, 2 jours = créneau). Le jour doit être dans le mois affiché.
 */
fun ComposeTestRule.tapDay(day: LocalDate) {
    onNodeWithContentDescription(calendarDayLabel(day)).performScrollTo().performClick()
}

/** Créneau : premier puis dernier jour. */
fun ComposeTestRule.pickSlot(start: LocalDate, end: LocalDate) {
    tapDay(start)
    tapDay(end)
}
