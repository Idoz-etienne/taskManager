package com.idoz.taskmanager

import android.content.Intent
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.Lifecycle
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

/**
 * Tests système de l'incrément 5 (absences) : application complète sur émulateur, base en
 * mémoire, horloge de test. Aujourd'hui : mardi 15 décembre 2026.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class Increment5ScenarioTest {

    @get:Rule val notifications = NotificationsAllowed()
    @get:Rule val compose = createEmptyComposeRule()

    private val today = LocalDate.of(2026, 12, 15) // mardi
    private val monday = LocalDate.of(2026, 12, 14)
    private val clock = FixedClock(today)
    private lateinit var db: AppDatabase
    private lateinit var repository: TaskRepository
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before fun setUp() {
        val app = ApplicationProvider.getApplicationContext<TaskManagerApp>()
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

    private fun reopenOn(date: LocalDate) {
        clock.date = date
        scenario!!.moveToState(Lifecycle.State.CREATED)
        scenario!!.moveToState(Lifecycle.State.RESUMED)
    }

    private fun waitForText(text: String, substring: Boolean = false) =
        compose.waitUntilAtLeastOneExists(hasText(text, substring = substring), timeoutMillis = 5_000)

    private fun state(value: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value)

    private fun waitForStickers(name: String, status: String, n: Int) = compose.waitUntil(5_000) {
        compose.onAllNodes(hasContentDescription(name) and state(status), useUnmergedTree = true)
            .fetchSemanticsNodes().size == n
    }

    private fun waitForNode(description: String, status: String) = compose.waitUntil(5_000) {
        compose.onAllNodes(hasContentDescription(description) and state(status), useUnmergedTree = true)
            .fetchSemanticsNodes().isNotEmpty()
    }

    private fun click(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    private fun openMenu(item: String) {
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.onNodeWithText(item).performClick()
    }

    /** Sélecteur de plage : touche le premier puis le dernier jour, puis OK. */
    private fun pickRange(first: LocalDate, last: LocalDate) {
        compose.onNodeWithContentDescription(label(first)).performClick()
        compose.onNodeWithContentDescription(label(last)).performClick()
        compose.onNodeWithText("OK").performClick()
    }

    private fun label(d: LocalDate) = com.idoz.taskmanager.ui.components.calendarDayLabel(d)

    @Test
    fun demo_absence_de_10_jours_balai_gris_mensuelle_a_arbitrer() {
        runBlocking {
            repository.createTask("Balai", Schedule.Slot(monday, day(20), Recurrence.EveryWeeks(1)))
            repository.createTask("Loyer", Schedule.Fixed(day(22), Recurrence.MonthlySameDate))
            repository.createTask("Courses", Schedule.Fixed(today, Recurrence.EveryWeeks(1)), awayOk = true)
        }
        launch()
        waitForText("Courses")

        // US-26 : Menu › Absences, nom et dates sur le calendrier (lun. 21 → mer. 30 : 10 jours).
        openMenu("Absences")
        waitForText("Mes absences")
        waitForText("Aucune absence prévue.")
        compose.onNode(hasSetTextAction()).performScrollTo().performTextInput("Vacances")
        click("Le mar. 15 déc.")
        waitForText("Dates de l'absence")
        pickRange(day(21), day(30))
        waitForText("Du lun. 21 déc. au mer. 30 déc.")
        click("Ajouter l'absence")

        // US-31 : la tâche mensuelle est à arbitrer, « Après » (jeu. 31) pré-coché.
        waitForText("Conflits à arbitrer")
        waitForText("Loyer")
        waitForNode("Loyer : Après", "choisi")
        click("Valider tous les choix")

        // Retour aux absences : rappel des hachures.
        waitForText("Mes absences")
        waitForText("lun. 21 déc. – mer. 30 déc. · 10 jours")
        waitForText("hachures /")
        click("‹ Retour")

        // US-27, US-29 : semaine suivante hachurée, balai hebdomadaire annulé (gris).
        compose.onNodeWithContentDescription("Semaine suivante").performClick()
        waitForNode("Mardi 22 décembre", "absence « Vacances »")
        waitForStickers("Balai", "annulée", 1)
        waitForStickers("Loyer", "à faire", 0)
        waitForStickers("Courses", "à faire", 1)
        compose.onNodeWithContentDescription("Semaine suivante").performClick()
        waitForStickers("Loyer", "à faire", 1) // déplacé au jeudi 31

        // US-33 : pendant l'absence, la liste du jour ne garde que les tâches hors domicile.
        compose.onNodeWithText("Aujourd'hui").performClick()
        reopenOn(day(22))
        waitForText("Absence « Vacances »", substring = true)
        waitForText("Courses")
    }

    @Test
    fun creneau_choisi_sur_le_calendrier_et_faisable_hors_domicile() {
        launch()
        // Bouton + › Nouvelle tâche (menu depuis l'incrément 6).
        compose.onNodeWithContentDescription("Ajouter").performClick()
        compose.onNodeWithText("Nouvelle tâche").performClick()
        waitForText("Nouvelle tâche")
        compose.onNode(hasSetTextAction()).performTextInput("Plantes")
        click("Créneau (période libre)")
        waitForText("Période")
        click("Du lun. 14 déc. au dim. 20 déc.")
        waitForText("Période du créneau")
        pickRange(day(18), day(20))
        waitForText("Du ven. 18 déc. au dim. 20 déc.")
        click("Faisable hors domicile")
        waitForText("Restera prévue pendant vos absences.")
        click("Enregistrer")
        waitForStickers("Plantes", "à faire", 3)
        val task = runBlocking { repository.observeTasks().first() }.single()
        assertEquals(Schedule.Slot(day(18), day(20)), task.schedule)
        assertEquals(true, task.awayOk)
    }

    @Test
    fun conflit_date_ferme_option_grisee_expliquee_puis_manquee() {
        runBlocking {
            repository.createTask("Poubelles", Schedule.Fixed(monday, Recurrence.EveryWeeks(1)), firm = true)
            repository.addAbsence("Vacances", day(21), day(27))
        }
        launch()
        // US-31 : bandeau et badge tant qu'il reste un conflit.
        waitForText("1 conflit à arbitrer")
        click("Arbitrer")
        waitForText("Conflits à arbitrer")
        waitForNode("Poubelles : Annulée", "choisi")
        waitForNode("Poubelles : Après", "indisponible")
        compose.onNodeWithContentDescription("Poubelles : Après").performClick()
        waitForText("« Après » indisponible", substring = true)
        compose.onNodeWithContentDescription("Poubelles : Manquée").performClick()
        waitForNode("Poubelles : Manquée", "choisi")
        click("Valider tous les choix")
        compose.waitUntilDoesNotExist(hasText("1 conflit à arbitrer"), 5_000)
        compose.onNodeWithContentDescription("Semaine suivante").performClick()
        waitForStickers("Poubelles", "manquée", 1)
    }

    @Test
    fun supprimer_l_absence_remet_les_taches() {
        runBlocking {
            repository.createTask("Balai", Schedule.Fixed(monday, Recurrence.EveryWeeks(1)))
            repository.addAbsence("Vacances", day(21), day(27))
        }
        launch()
        compose.onNodeWithContentDescription("Semaine suivante").performClick()
        waitForStickers("Balai", "annulée", 1)
        openMenu("Absences")
        waitForText("Vacances")
        compose.onNodeWithContentDescription("Supprimer l'absence Vacances").performClick()
        compose.onNodeWithText("Supprimer").performClick()
        waitForText("Aucune absence prévue.")
        click("‹ Retour")
        compose.onNodeWithContentDescription("Semaine suivante").performClick()
        waitForStickers("Balai", "à faire", 1)
    }

    @Test
    fun la_notification_de_conflits_ouvre_l_ecran_des_conflits() {
        runBlocking {
            repository.createTask("Relevé", Schedule.Fixed(day(22)), firm = true)
            repository.addAbsence("Vacances", day(21), day(27))
        }
        val app = ApplicationProvider.getApplicationContext<TaskManagerApp>()
        val intent = Intent(app, MainActivity::class.java).setAction(MainActivity.ACTION_OPEN_CONFLICTS)
        scenario = ActivityScenario.launch(intent)
        waitForText("Conflits à arbitrer")
        waitForNode("Relevé : Avant", "choisi")
    }
}
