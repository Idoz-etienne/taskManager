package com.idoz.taskmanager

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.core.FixedClock
import com.idoz.taskmanager.core.Recurrence
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.data.AppDatabase
import com.idoz.taskmanager.data.TaskRepository
import com.idoz.taskmanager.ui.history.TAG_HISTORY_BAR
import com.idoz.taskmanager.ui.history.TAG_HISTORY_ENTRY
import com.idoz.taskmanager.ui.history.TAG_HISTORY_TOTAL
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import kotlin.test.assertEquals

/**
 * Historique d'une tâche (F3, 1.6.0) : bouton « Historique » en haut à droite de « Modifier la
 * tâche », écran avec total, barres des 12 derniers mois et « Dernières fois ». Aujourd'hui : mardi 15 déc.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class HistoryScenarioTest {

    @get:Rule val notifications = NotificationsAllowed()
    @get:Rule val compose = createEmptyComposeRule()

    private val today = LocalDate.of(2026, 12, 15)
    private val app = ApplicationProvider.getApplicationContext<TaskManagerApp>()
    private lateinit var db: AppDatabase
    private lateinit var repository: TaskRepository
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        repository = TaskRepository(db, FixedClock(today), events = app.notifier)
        app.repository = repository
        app.badgePopins = false
    }

    @After fun tearDown() {
        scenario?.close()
        db.close()
    }

    private fun waitForText(text: String) =
        compose.waitUntilAtLeastOneExists(hasText(text), timeoutMillis = 5_000)

    @Test
    fun historique_depuis_modifier_la_tache() = runBlocking<Unit> {
        repository.createTask("Plantes", Schedule.Fixed(today, Recurrence.EveryWeeks(1)))
        repository.markDone(repository.observeBetween(today, today).first().single().occurrenceId)

        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.onNodeWithText("Tâches").performClick()
        waitForText("Rechercher")
        compose.onNodeWithText("Plantes").performClick()
        waitForText("Modifier la tâche")

        compose.onNodeWithText("Historique").performClick()
        waitForText("fois en tout")
        compose.onNodeWithTag(TAG_HISTORY_TOTAL).assertTextEquals("1")
        assertEquals(12, compose.onAllNodesWithTag(TAG_HISTORY_BAR).fetchSemanticsNodes().size)
        compose.onNodeWithText("Dernières fois").performScrollTo()
        assertEquals(1, compose.onAllNodesWithTag(TAG_HISTORY_ENTRY).fetchSemanticsNodes().size)
        compose.onNodeWithText("mar. 15 déc.").assertExists()

        compose.onNodeWithText("‹ Retour").performClick()
        waitForText("Modifier la tâche")
    }

    @Test
    fun pas_d_historique_a_la_creation() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.onNodeWithContentDescription("Ajouter").performClick()
        compose.onNodeWithText("Nouvelle tâche").performClick()
        waitForText("Nouvelle tâche")
        compose.onNodeWithText("Historique").assertDoesNotExist()
    }
}
