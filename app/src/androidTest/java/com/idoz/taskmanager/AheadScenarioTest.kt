package com.idoz.taskmanager

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.core.FixedClock
import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.core.Recurrence
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.data.AppDatabase
import com.idoz.taskmanager.data.TaskRepository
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
 * Tests système de la prise d'avance (US-36) : dans la fenêtre d'un jour, marquer faite la
 * prochaine occurrence d'une tâche (7 jours au plus) ; « Annuler » juste après pour une erreur.
 * Aujourd'hui : mardi 15 décembre 2026.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class AheadScenarioTest {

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
        app.badgePopins = false // incrément 11 : pas de popin de badges dans ces scénarios
    }

    @After fun tearDown() {
        scenario?.close()
        db.close()
    }

    private fun day(n: Int) = LocalDate.of(2026, 12, n)

    private fun launch() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun waitForText(text: String, substring: Boolean = false) =
        compose.waitUntilAtLeastOneExists(hasText(text, substring = substring), timeoutMillis = 5_000)

    private fun state(value: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value)

    private fun waitForSticker(description: String, status: String) = compose.waitUntil(5_000) {
        compose.onAllNodes(hasContentDescription(description) and state(status), useUnmergedTree = true)
            .fetchSemanticsNodes().isNotEmpty()
    }

    /**
     * Toucher un jour de la semaine affichée ouvre sa fenêtre. Juste après le lancement, la semaine
     * arrive de la base (Room, hors du fil de Compose) : on attend que le jour existe avant de le
     * toucher. Sans cette attente, le 1er test du run échouait parfois (« Failed to inject touch
     * input … could not find any node ») sur un émulateur lent (T7).
     */
    private fun openDay(label: String) {
        compose.waitUntilAtLeastOneExists(hasContentDescription(label), timeoutMillis = 5_000)
        compose.onNodeWithContentDescription(label).performClick()
    }

    private fun statusOn(name: String, date: LocalDate) = runBlocking {
        repository.observeBetween(date, date).first().single { it.taskName == name && it.date == date }.status
    }

    @Test
    fun prise_d_avance_marquer_faite_depuis_la_fenetre_du_jour_sans_remettre_a_faire() {
        runBlocking { repository.createTask("Balai", Schedule.Fixed(day(18), Recurrence.EveryWeeks(1))) }
        launch()
        waitForSticker("Balai", "à faire")

        // Vendredi 18 (dans 3 jours) : « Marquer faite ».
        openDay("Vendredi 18 décembre")
        compose.onNodeWithContentDescription("Marquer faite").performClick()
        waitForText("« Balai » faite", substring = true)
        waitForSticker("Balai", "faite")
        assertEquals(OccurrenceStatus.DONE, statusOn("Balai", day(18)))
        waitForText("Rien de prévu aujourd'hui", substring = true)

        // Plus tard, la fenêtre du jour ne propose ni de recocher ni de remettre à faire :
        // seule l'annulation juste après avoir coché corrige une erreur (décision du 11 déc.).
        openDay("Vendredi 18 décembre")
        compose.waitUntilAtLeastOneExists(hasContentDescription("Modifier la tâche"), 5_000)
        compose.onNodeWithContentDescription("Marquer faite").assertDoesNotExist()
        compose.onNodeWithText("Remettre à faire").assertDoesNotExist()
        compose.onNodeWithText("Fermer").performClick()
        assertEquals(OccurrenceStatus.DONE, statusOn("Balai", day(18)))
    }

    @Test
    fun prise_d_avance_prochaine_fois_seulement_et_7_jours_au_plus() {
        runBlocking {
            repository.createTask("Balai", Schedule.Fixed(day(18), Recurrence.EveryWeeks(1)))
            repository.createTask("Vitres", Schedule.Fixed(day(23)))
        }
        launch()
        waitForSticker("Balai", "à faire")
        // Mercredi 23 : dans 8 jours, rien à cocher (semaine suivante).
        compose.onNodeWithContentDescription("Semaine suivante").performClick()
        waitForSticker("Vitres", "à faire")
        openDay("Mercredi 23 décembre")
        waitForText("Vitres")
        compose.onNodeWithContentDescription("Marquer faite").assertDoesNotExist()
        compose.onNodeWithText("Fermer").performClick()

        // Vendredi 25 : Balai n'est pas la prochaine fois (celle du 18 reste à faire).
        openDay("Vendredi 25 décembre")
        compose.waitUntilAtLeastOneExists(hasContentDescription("Modifier la tâche"), 5_000)
        compose.onNodeWithContentDescription("Marquer faite").assertDoesNotExist()
        compose.onNodeWithText("Fermer").performClick()
        assertEquals(OccurrenceStatus.TODO, statusOn("Balai", day(25)))
    }

    @Test
    fun prise_d_avance_bandeau_annuler() {
        runBlocking { repository.createTask("Dentiste", Schedule.Fixed(day(17))) }
        launch()
        waitForSticker("Dentiste", "à faire")
        openDay("Jeudi 17 décembre")
        compose.onNodeWithContentDescription("Marquer faite").performClick()
        waitForText("« Dentiste » faite", substring = true)
        compose.onNodeWithText("Annuler").performClick()
        waitForSticker("Dentiste", "à faire")
        assertEquals(OccurrenceStatus.TODO, statusOn("Dentiste", day(17)))
    }

    @Test
    fun prise_d_avance_le_jour_venu_la_tache_n_est_plus_a_faire() {
        runBlocking { repository.createTask("Dentiste", Schedule.Fixed(day(17))) }
        launch()
        openDay("Jeudi 17 décembre")
        compose.onNodeWithContentDescription("Marquer faite").performClick()
        waitForSticker("Dentiste", "faite")
        scenario?.close()

        // Le 17 : pas dans « À faire aujourd'hui » ; le 18 : ni décalée, ni manquée.
        clock.date = day(17)
        launch()
        waitForText("Tout est fait pour aujourd'hui.") // prévue ce jour, faite en avance (1.9.0)
        waitForSticker("Dentiste", "faite")
        scenario?.close()
        clock.date = day(18)
        launch()
        waitForSticker("Dentiste", "faite")
        assertEquals(OccurrenceStatus.DONE, statusOn("Dentiste", day(17)))
    }
}
