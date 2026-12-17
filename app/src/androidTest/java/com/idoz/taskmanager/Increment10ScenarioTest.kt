package com.idoz.taskmanager

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.core.Encouragements
import com.idoz.taskmanager.core.FixedClock
import com.idoz.taskmanager.core.Recurrence
import com.idoz.taskmanager.core.ReturnGreeting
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
 * Tests système de l'incrément 10 : formulaire date/créneau (US-61 à US-64) et accueil au
 * retour d'absence. Aujourd'hui : mardi 15 décembre 2026.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class Increment10ScenarioTest {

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

    private fun click(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    private fun newTaskForm() {
        compose.onNodeWithContentDescription("Ajouter").performClick()
        compose.onNodeWithText("Nouvelle tâche").performClick()
        waitForText("Nouvelle tâche")
    }

    private fun tasks() = runBlocking { repository.observeTasks().first() }

    /** US-61, US-62, US-63 : sans date tout est grisé ; créneau de 10 jours, rythme bloqué puis corrigé. */
    @Test
    fun sans_date_grise_puis_creneau_de_10_jours_toutes_les_2_semaines() {
        launch()
        newTaskForm()
        waitForText("Aucune date choisie")
        waitForText("Choisissez d'abord une date", substring = true)
        compose.onNodeWithText("Faisable hors domicile").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Enregistrer").performScrollTo().assertIsNotEnabled()

        compose.onNode(hasSetTextAction()).performTextInput("Grand ménage")
        compose.pickSlot(day(16), day(25))
        waitForText("Créneau : du mercredi 16 au vendredi 25 déc.")
        waitForText("10 jours · un nouveau toucher recommence la sélection.")
        click("Semaines")
        waitForText("Créneau de 10 jours : il faut au moins 2 semaines entre deux créneaux.")
        compose.onNodeWithText("Enregistrer").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithContentDescription("Moins de semaines").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Plus de semaines").performScrollTo().performClick()
        waitForText("Toutes les 2 semaines")
        compose.waitUntilDoesNotExist(hasText("il faut au moins", substring = true), 5_000)
        compose.onNodeWithContentDescription("Moins de semaines").assertIsNotEnabled()

        click("Afficher les 3 prochaines occurrences")
        waitForText("du mer. 16 déc. au ven. 25 déc. · du mer. 30 déc. au ven. 8 janv.", substring = true)
        compose.onNodeWithText("Enregistrer").performScrollTo().assertIsEnabled()
        click("Enregistrer")
        compose.waitUntil(5_000) { tasks().isNotEmpty() }
        assertEquals(Schedule.Slot(day(16), day(25), Recurrence.EveryWeeks(2)), tasks().single().schedule)
    }

    /** US-61 : retoucher la date la désélectionne, « Effacer », créneau sur deux mois. */
    @Test
    fun retoucher_effacer_et_creneau_sur_deux_mois() {
        launch()
        newTaskForm()
        compose.tapDay(day(17))
        waitForText("Date fixe : jeudi 17 décembre")
        compose.tapDay(day(17))
        waitForText("Aucune date choisie")
        compose.tapDay(day(17))
        click("Effacer")
        waitForText("Aucune date choisie")

        compose.tapDay(day(30))
        compose.onNodeWithContentDescription("Mois suivant").performClick()
        waitForText("Janvier 2027")
        compose.tapDay(LocalDate.of(2027, 1, 2))
        waitForText("Créneau : du mercredi 30 déc. 2026 au samedi 2 janv. 2027")
    }

    /** US-64 : jour d'absence choisi, « Faisable hors domicile » coché d'office et verrouillé. */
    @Test
    fun jour_d_absence_hors_domicile_coche_d_office_et_verrouille() {
        runBlocking { repository.addAbsence("Voyage", day(26), day(29)) }
        launch()
        newTaskForm()
        waitForText("Les jours hachurés sont vos absences prévues (26–29 déc.).")
        compose.onNode(hasSetTextAction()).performTextInput("Arroser")
        compose.tapDay(day(27))
        waitForText("Cochée d'office : cette date tombe pendant une absence.")
        click("Faisable hors domicile")
        waitForText("Impossible de décocher", substring = true)
        click("Enregistrer")
        compose.waitUntil(5_000) { tasks().isNotEmpty() }
        assertTrue(tasks().single().awayOk)
    }

    /** Choix PR 20 n° 5 : « Bon retour » à la 1re ouverture après l'absence, même 6 jours après. */
    @Test
    fun accueil_bon_retour_a_la_premiere_ouverture_apres_l_absence() {
        // Absence déclarée le 1er décembre (une absence passée ne peut plus être créée).
        runBlocking { TaskRepository(db, FixedClock(day(1))).addAbsence("Lyon", day(2), day(9)) }
        // Dernière ouverture notée le 1er décembre, avant l'absence.
        app.settings.write(ReturnGreeting(ReturnGreeting.NONE, day(1), false))
        launch()
        compose.waitUntil(5_000) {
            Encouragements.ABSENCE_RETURN.messages.any {
                compose.onAllNodes(hasText(it)).fetchSemanticsNodes().isNotEmpty()
            }
        }
    }
}
