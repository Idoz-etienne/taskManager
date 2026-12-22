package com.idoz.taskmanager

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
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
 * « Modifier la tâche » en blocs repliés (1.2.0, maquette validée le 22 déc.) : tout replié à
 * l'ouverture avec la valeur actuelle, un seul bloc ouvert à la fois. Aujourd'hui : mardi 15 déc.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class EditBlocksScenarioTest {

    @get:Rule val notifications = NotificationsAllowed()
    @get:Rule val compose = createEmptyComposeRule()

    private val today = LocalDate.of(2026, 12, 15)
    private val clock = FixedClock(today)
    private val app = ApplicationProvider.getApplicationContext<TaskManagerApp>()
    private lateinit var db: AppDatabase
    private lateinit var repository: TaskRepository
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        repository = TaskRepository(db, clock, events = app.notifier)
        app.repository = repository
        app.badgePopins = false
    }

    @After fun tearDown() {
        scenario?.close()
        db.close()
    }

    private fun waitForText(text: String) =
        compose.waitUntilAtLeastOneExists(hasText(text), timeoutMillis = 5_000)

    private fun click(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    private fun count(matcher: androidx.compose.ui.test.SemanticsMatcher) =
        compose.onAllNodes(matcher).fetchSemanticsNodes().size

    private fun openEdit(name: String) {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.onNodeWithText("Tâches").performClick()
        waitForText("Rechercher")
        compose.onNodeWithText(name).performClick()
        waitForText("Modifier la tâche")
    }

    @Test
    fun blocs_replies_avec_leur_valeur_un_seul_ouvert() {
        runBlocking { repository.createTask("Arroser", Schedule.Fixed(today, Recurrence.EveryWeeks(1)), awayOk = true) }
        openEdit("Arroser")

        // Tout replié : valeurs visibles, aucun champ ni calendrier ni bouton de réglage.
        waitForText("Date fixe : mardi 15 décembre")
        waitForText("Chaque semaine")
        waitForText("Date flexible (décalée au lendemain)")
        waitForText("Faisable hors domicile") // interrupteur, toujours visible
        assertEquals(0, count(hasSetTextAction()))
        assertEquals(0, count(hasContentDescription("Plus de semaines")))
        assertEquals(0, count(hasText("Date ferme")))

        // Ouvrir « Répétition », puis « Si elle n'est pas faite » : le premier se referme.
        click("Répétition")
        compose.waitUntilAtLeastOneExists(hasContentDescription("Plus de semaines"), 5_000)
        click("Si elle n'est pas faite")
        waitForText("Date ferme")
        assertEquals(0, count(hasContentDescription("Plus de semaines")))

        // Passer en date ferme : la valeur du bloc suit ; on enregistre comme avant (PR 2 : automatique).
        click("Date ferme")
        waitForText("Date ferme (manquée le lendemain)")
        click("Enregistrer")
        waitForText("Rechercher")
        val task = runBlocking { repository.observeTasks().first() }.single()
        assertTrue(task.firm)
    }

    @Test
    fun creneau_pas_de_bloc_si_pas_faite() {
        runBlocking { repository.createTask("Vitres", Schedule.Slot(today, today.plusDays(6))) }
        openEdit("Vitres")
        waitForText("Créneau : du mardi 15 au lundi 21 déc.")
        assertEquals(0, count(hasText("Si elle n'est pas faite")))
        click("Date")
        waitForText("Effacer")
    }
}
