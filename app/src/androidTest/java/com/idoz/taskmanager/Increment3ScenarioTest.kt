package com.idoz.taskmanager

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
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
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
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * Tests système de l'incrément 3 (retard et décalage) : application complète sur émulateur,
 * base en mémoire, horloge de test avancée à la main (démo du découpage). Le statut de
 * chaque gommette est lu via sa description d'état (accessibilité).
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class Increment3ScenarioTest {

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
        repository = TaskRepository(db, clock)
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

    /** Le lendemain (ou plus tard), l'utilisateur revient dans l'app : pause puis reprise. */
    private fun reopenOn(date: LocalDate) {
        clock.date = date
        scenario!!.moveToState(Lifecycle.State.CREATED)
        scenario!!.moveToState(Lifecycle.State.RESUMED)
    }

    private fun waitForText(text: String, substring: Boolean = false) =
        compose.waitUntilAtLeastOneExists(hasText(text, substring = substring), timeoutMillis = 5_000)

    private fun state(value: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value)

    /** Attend exactement [n] gommettes de [name] dans l'état [status] dans la semaine affichée. */
    private fun waitForStickers(name: String, status: String, n: Int) = compose.waitUntil(5_000) {
        compose.onAllNodes(hasContentDescription(name) and state(status), useUnmergedTree = true)
            .fetchSemanticsNodes().size == n
    }

    private fun click(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    private fun createFixedToday(name: String, firm: Boolean) {
        // Bouton + › Nouvelle tâche (menu depuis l'incrément 6).
        compose.onNodeWithContentDescription("Ajouter").performClick()
        compose.onNodeWithText("Nouvelle tâche").performClick()
        waitForText("Nouvelle tâche")
        compose.onNode(hasSetTextAction()).performTextInput(name)
        compose.tapDay(today)
        if (firm) click("Date ferme")
        click("Enregistrer")
        waitForText(name)
    }

    @Test
    fun demo_flexible_decalee_deux_fois_puis_rouge_ferme_rouge_le_lendemain() {
        launch()
        waitForText("Rien de prévu aujourd'hui", substring = true)

        // US-05 : « Arroser » en date flexible (défaut), « Payer le loyer » en date ferme.
        createFixedToday("Arroser", firm = false)
        createFixedToday("Payer le loyer", firm = true)
        waitForStickers("Arroser", "à faire", 1)
        waitForStickers("Payer le loyer", "à faire", 1)

        // Mercredi : la date flexible glisse (fantôme sur mardi), la date ferme est manquée (US-20, US-21).
        reopenOn(day(16))
        waitForStickers("Payer le loyer", "manquée", 1)
        waitForStickers("Arroser", "décalée", 1)
        waitForStickers("Arroser", "à faire", 1)
        waitForText("Décalée du", substring = true)

        // Jeudi : deuxième décalage, deux fantômes, dernier jour.
        reopenOn(day(17))
        waitForStickers("Arroser", "décalée", 2)
        waitForText("dernier jour", substring = true)

        // Vendredi : manquée sur sa 2ᵉ date décalée, la liste du jour est vide.
        reopenOn(day(18))
        waitForStickers("Arroser", "manquée", 1)
        waitForStickers("Arroser", "décalée", 2)
        waitForText("Rien de prévu aujourd'hui", substring = true)
    }

    @Test
    fun date_ferme_proposee_seulement_pour_une_date_fixe() {
        launch()
        // Bouton + › Nouvelle tâche (menu depuis l'incrément 6).
        compose.onNodeWithContentDescription("Ajouter").performClick()
        compose.onNodeWithText("Nouvelle tâche").performClick()
        // Inc.10 : masquée tant qu'aucune date n'est choisie, affichée pour une date fixe, masquée
        // pour un créneau.
        waitForText("Aucune date choisie")
        compose.waitUntilDoesNotExist(hasText("Date ferme"), 5_000)
        compose.tapDay(today)
        waitForText("Date ferme")
        waitForText("Date flexible", substring = true)
        compose.tapDay(day(18))
        compose.waitUntilDoesNotExist(hasText("Date ferme"), 5_000)
    }

    @Test
    fun creneau_en_retard_sur_aujourd_hui_puis_fait_d_un_swipe() {
        clock.date = monday
        runBlocking { repository.createTask("Balai", Schedule.Slot(monday, day(16), Recurrence.EveryWeeks(1))) }
        clock.date = day(17) // jeudi : le créneau lun.–mer. est terminé
        launch()

        // US-22 : une seule gommette, sur aujourd'hui, contour pointillé ; en tête de liste.
        waitForText("En retard", substring = true)
        waitForStickers("Balai", "en retard", 1)
        waitForStickers("Balai", "à faire", 0)

        // US-12 : un swipe rattrape le retard ; une gommette verte revient dans la période, sur son
        // dernier jour (CRE-03, inc.13 : fait après la fin du créneau).
        compose.onNodeWithText("Balai").performTouchInput { swipeRight() }
        waitForText("Rien de prévu aujourd'hui", substring = true)
        waitForStickers("Balai", "faite", 1)
    }

    @Test
    fun creneau_en_retard_manque_au_debut_de_l_occurrence_suivante() {
        clock.date = monday
        runBlocking { repository.createTask("Balai", Schedule.Slot(monday, day(16), Recurrence.EveryWeeks(1))) }
        clock.date = day(20)
        launch()
        waitForStickers("Balai", "en retard", 1)

        // Lundi suivant : nouvelle occurrence à faire, l'ancienne est manquée : une seule gommette
        // rouge, sur son dernier jour (finitions 1.1.0).
        reopenOn(day(21))
        waitForText("Il vous reste 3 j")
        compose.onNodeWithContentDescription("Semaine précédente").performClick()
        waitForStickers("Balai", "manquée", 1)
    }

    @Test
    fun rattrapage_apres_plusieurs_jours_sans_ouvrir_l_app() {
        runBlocking { repository.createTask("Arroser", Schedule.Fixed(today)) }
        clock.date = day(20) // US-19 : l'app n'a pas été ouverte depuis mardi
        launch()
        waitForStickers("Arroser", "manquée", 1)
        waitForStickers("Arroser", "décalée", 2)
        waitForText("Rien de prévu aujourd'hui", substring = true)
    }

    @Test
    fun nouvelle_tache_depuis_mes_taches() {
        launch()
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.onNodeWithText("Tâches").performClick() // entrée du menu (titre de l'écran : « Mes tâches »)
        waitForText("Aucune tâche pour l'instant.")

        // Bouton « + Nouvelle tâche » en haut de « Mes tâches » : création, puis retour à la liste.
        compose.onNodeWithText("+ Nouvelle tâche").performClick()
        waitForText("Nouvelle tâche")
        compose.onNode(hasSetTextAction()).performTextInput("Vitres")
        compose.tapDay(today)
        click("Enregistrer")
        waitForText("Rechercher")
        waitForText("Vitres")
        compose.onNodeWithText("‹ Retour").performClick()
        waitForStickers("Vitres", "à faire", 1)
    }
}
