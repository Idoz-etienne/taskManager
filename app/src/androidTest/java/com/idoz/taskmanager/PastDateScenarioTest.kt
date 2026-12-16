package com.idoz.taskmanager

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.core.FixedClock
import com.idoz.taskmanager.core.Recurrence
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.data.AppDatabase
import com.idoz.taskmanager.data.TaskRepository
import com.idoz.taskmanager.ui.components.calendarDayLabel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Tests système du correctif « pas de tâche dans le passé » : sélecteurs de date, bouton +
 * et modification d'une tâche ancienne. Aujourd'hui : mardi 15 décembre 2026.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class PastDateScenarioTest {

    @get:Rule val notifications = NotificationsAllowed()
    @get:Rule val compose = createEmptyComposeRule()

    private val today = LocalDate.of(2026, 12, 15) // mardi
    private val clock = FixedClock(today)
    private val app = ApplicationProvider.getApplicationContext<TaskManagerApp>()
    private lateinit var db: AppDatabase
    private lateinit var repository: TaskRepository
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        repository = TaskRepository(db, clock, events = app.notifier)
        app.repository = repository
    }

    @After fun tearDown() {
        scenario?.close()
        db.close()
    }

    private fun day(n: Int) = LocalDate.of(2026, 12, n)

    private fun launch() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun waitForText(text: String) =
        compose.waitUntilAtLeastOneExists(hasText(text), timeoutMillis = 5_000)

    private fun click(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    private fun newTaskForm() {
        compose.onNodeWithContentDescription("Ajouter").performClick()
        compose.onNodeWithText("Nouvelle tâche").performClick()
        waitForText("Nouvelle tâche")
    }

    private fun state(value: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value)

    @Test
    fun date_fixe_les_jours_passes_sont_grises_dans_le_selecteur() {
        launch()
        newTaskForm()
        click("Mardi 15 décembre 2026")
        // Sélecteur Android : les jours du 1er au 14 décembre sont inactifs (les libellés des jours
        // dépendent de la langue de l'émulateur, on compte donc les jours inactifs).
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasClickAction() and isNotEnabled()).fetchSemanticsNodes().size >= 14
        }
        compose.onNodeWithText("Annuler").performClick()
        waitForText("Mardi 15 décembre 2026")
    }

    @Test
    fun creneau_les_jours_passes_sont_indisponibles_sur_le_calendrier() {
        launch()
        newTaskForm()
        compose.onNode(hasSetTextAction()).performTextInput("Balai")
        click("Créneau (période libre)")
        // Semaine en cours proposée (lundi passé, mais le créneau n'est pas terminé).
        click("Du lun. 14 déc. au dim. 20 déc.")
        waitForText("Période du créneau")
        compose.onNode(hasContentDescription(calendarDayLabel(day(13))) and state("indisponible"), useUnmergedTree = true)
            .assertIsNotEnabled()
        compose.onNodeWithContentDescription(calendarDayLabel(day(16))).assertIsEnabled()
        compose.onNodeWithContentDescription(calendarDayLabel(day(16))).performClick()
        compose.onNodeWithContentDescription(calendarDayLabel(day(18))).performClick()
        compose.onNodeWithText("OK").performClick()
        waitForText("Du mer. 16 déc. au ven. 18 déc.")
        click("Enregistrer")
        compose.waitUntil(5_000) { runBlocking { repository.observeTasks().first() }.isNotEmpty() }
        assertEquals(Schedule.Slot(day(16), day(18)), runBlocking { repository.observeTasks().first() }.single().schedule)
    }

    @Test
    fun bouton_plus_depuis_une_semaine_passee_propose_aujourd_hui() {
        launch()
        waitForText("À faire aujourd'hui")
        compose.onNodeWithContentDescription("Semaine précédente").performClick()
        newTaskForm()
        waitForText("Mardi 15 décembre 2026")
        assertTrue(compose.onAllNodes(hasText("Lundi 7 décembre 2026")).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun modifier_une_tache_ancienne_sans_changer_sa_date() {
        runBlocking { repository.createTask("Poubelles", Schedule.Fixed(day(1), Recurrence.EveryWeeks(1))) }
        launch()
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.onNodeWithText("Tâches").performClick() // entrée du menu (titre de l'écran : « Mes tâches »)
        waitForText("Rechercher")
        compose.onNodeWithText("Poubelles").performClick()
        waitForText("Modifier la tâche")
        waitForText("Mardi 1 décembre 2026") // date d'origine passée, conservée
        compose.onNode(hasSetTextAction()).performTextClearance()
        compose.onNode(hasSetTextAction()).performTextInput("Sortir les poubelles")
        click("Enregistrer")
        waitForText("Rechercher")
        waitForText("Sortir les poubelles")
        with(runBlocking { repository.observeTasks().first() }.single()) {
            assertEquals("Sortir les poubelles", name)
            assertEquals(Schedule.Fixed(day(1), Recurrence.EveryWeeks(1)), schedule)
        }
    }
}
