package com.idoz.taskmanager

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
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

    private fun waitForText(text: String) =
        compose.waitUntilAtLeastOneExists(hasText(text), timeoutMillis = 5_000)

    private fun click(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    private fun newTaskForm() {
        compose.onNodeWithContentDescription("Ajouter").performClick()
        compose.onNodeWithText("Nouvelle tâche").performClick()
        waitForText("Nouvelle tâche")
    }

    private fun state(value: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value)

    /**
     * Inc.10 : calendrier intégré au formulaire. Les jours passés du mois restent touchables (début
     * d'un créneau en cours) mais une date seule passée est refusée ; mois précédents fermés.
     */
    @Test
    fun date_seule_passee_refusee_creneau_en_cours_permis() {
        launch()
        newTaskForm()
        waitForText("Aucune date choisie")
        compose.onNode(hasContentDescription(calendarDayLabel(day(14))) and state("passé"), useUnmergedTree = true)
            .assertIsEnabled()
        compose.onNodeWithContentDescription("Mois précédent").assertIsNotEnabled()
        compose.onNode(hasSetTextAction()).performTextInput("Balai")
        compose.tapDay(day(14))
        waitForText("Cette date est passée : choisissez aujourd'hui ou une date à venir, ou touchez un 2e jour pour un créneau en cours.")
        compose.onNodeWithText("Enregistrer").performScrollTo().assertIsNotEnabled()
        compose.tapDay(day(18)) // créneau commencé hier
        waitForText("Créneau : du lundi 14 au vendredi 18 déc.")
        click("Enregistrer")
        compose.waitUntil(5_000) { runBlocking { repository.observeTasks().first() }.isNotEmpty() }
        assertEquals(Schedule.Slot(day(14), day(18)), runBlocking { repository.observeTasks().first() }.single().schedule)
    }

    @Test
    fun creneau_choisi_sur_le_calendrier_puis_enregistre() {
        launch()
        newTaskForm()
        compose.onNode(hasSetTextAction()).performTextInput("Balai")
        compose.pickSlot(day(16), day(18))
        waitForText("Créneau : du mercredi 16 au vendredi 18 déc.")
        click("Enregistrer")
        compose.waitUntil(5_000) { runBlocking { repository.observeTasks().first() }.isNotEmpty() }
        assertEquals(Schedule.Slot(day(16), day(18)), runBlocking { repository.observeTasks().first() }.single().schedule)
    }

    @Test
    fun bouton_plus_depuis_une_semaine_passee_ouvre_le_mois_du_jour_sans_date() {
        launch()
        waitForText("À faire aujourd'hui")
        compose.onNodeWithContentDescription("Semaine précédente").performClick()
        newTaskForm()
        waitForText("Aucune date choisie")
        waitForText("Décembre 2026")
    }

    @Test
    fun modifier_une_tache_ancienne_sans_changer_sa_date() {
        runBlocking { repository.createTask("Poubelles", Schedule.Fixed(day(1), Recurrence.EveryWeeks(1))) }
        launch()
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.onNodeWithText("Tâches").performClick() // entrée du menu (titre de l'écran : « Mes tâches »)
        waitForText("Rechercher")
        compose.onNodeWithText("Poubelles").performClick()
        waitForText("Modifier la tâche") // titre du formulaire
        waitForText("Date fixe : mardi 1 décembre") // date d'origine passée, conservée (bloc « Date » replié)
        click("Nom") // blocs repliés (1.2.0) : ouvrir le bloc « Nom »
        compose.onNode(hasSetTextAction()).performTextClearance()
        compose.onNode(hasSetTextAction()).performTextInput("Sortir les poubelles")
        // 1.3.0 : le nom est enregistré quand le clavier se ferme, puis on revient à la liste.
        compose.onNode(hasSetTextAction()).performImeAction()
        waitForText("Nom enregistré")
        compose.onNodeWithText("‹ Retour").performClick()
        waitForText("Rechercher")
        waitForText("Sortir les poubelles")
        with(runBlocking { repository.observeTasks().first() }.single()) {
            assertEquals("Sortir les poubelles", name)
            assertEquals(Schedule.Fixed(day(1), Recurrence.EveryWeeks(1)), schedule)
        }
    }
}
