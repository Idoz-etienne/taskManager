package com.idoz.taskmanager

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.core.EclatBackground
import com.idoz.taskmanager.core.FixedClock
import com.idoz.taskmanager.core.Recurrence
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.data.AppDatabase
import com.idoz.taskmanager.data.TaskRepository
import com.idoz.taskmanager.ui.home.TAG_ECLAT_CONFETTI
import com.idoz.taskmanager.ui.home.TAG_ECLAT_HILLS
import com.idoz.taskmanager.ui.home.TAG_SLOT_BADGE
import com.idoz.taskmanager.ui.settings.TAG_NAME_COUNTER
import com.idoz.taskmanager.ui.settings.TAG_NAME_SAVED
import com.idoz.taskmanager.ui.settings.backgroundTag
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import kotlin.test.assertEquals

/**
 * Tests système de l'incrément 13 (PR 1) : prénom 20 caractères + bouton disquette (FIN-03),
 * fond du bas de l'accueil au palier 5 (ECL-11) ; PR 2 (0.13.1) : créneaux en une gommette (CRE) ;
 * PR 3 (0.13.2) : rattraper une manquée (RAT). L'animation n'est pas vérifiée ici : la CI coupe
 * les animations de l'émulateur.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class Increment13ScenarioTest {

    @get:Rule val notifications = NotificationsAllowed()
    @get:Rule val compose = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<TaskManagerApp>()
    private lateinit var db: AppDatabase
    private lateinit var repository: TaskRepository
    private val today = LocalDate.of(2026, 12, 15) // mardi
    private val clock = FixedClock(today)
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        repository = TaskRepository(db, clock, events = app.notifier)
        app.repository = repository
        app.badgePopins = false
        app.settings.setFirstName("")
        app.settings.setBackground(EclatBackground.HILLS)
    }

    @After fun tearDown() {
        scenario?.close()
        db.close()
        app.settings.setFirstName("")
        app.settings.setBackground(EclatBackground.HILLS)
        app.settings.resetEclat()
        app.settings.setEclatForced(null)
    }

    private fun waitForText(text: String, substring: Boolean = false) =
        compose.waitUntilAtLeastOneExists(hasText(text, substring = substring), timeoutMillis = 5_000)

    private fun waitForTag(tag: String) = compose.waitUntilAtLeastOneExists(hasTestTag(tag), timeoutMillis = 5_000)

    private fun openSettings() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.onNodeWithText("Réglages").performClick()
        waitForText("Votre prénom")
    }

    /** Texte d'aide du champ (dans l'arbre non fusionné), avec un texte attendu facultatif. */
    private fun field(tag: String, text: String? = null): Boolean =
        compose.onAllNodes(if (text == null) hasTestTag(tag) else hasTestTag(tag) and hasText(text), useUnmergedTree = true)
            .fetchSemanticsNodes().isNotEmpty()

    /** FIN-03 : 20 caractères au plus, compteur, « Prénom enregistré. » à la place de l'aide. */
    @Test
    fun prenom_20_caracteres_et_bouton_disquette() {
        openSettings()
        compose.onNode(hasSetTextAction()).performTextInput("Marie-Charlotte-Eugénie")
        compose.waitUntil(5_000) { field(TAG_NAME_COUNTER, "20/20") }
        assertEquals(false, field(TAG_NAME_SAVED))
        compose.onNodeWithContentDescription("Enregistrer le prénom").performClick()
        compose.waitUntil(5_000) { field(TAG_NAME_SAVED) }
        assertEquals("Marie-Charlotte-Eugé", app.settings.firstName.value)
        compose.onNode(hasSetTextAction()).performTextInput("x") // déjà 20 : refusé, mais l'aide revient
        compose.waitUntil(5_000) { !field(TAG_NAME_SAVED) }
    }

    /** ECL-11 : pas de choix avant le palier 5. */
    @Test
    fun palier_4_pas_de_choix_du_fond() {
        app.settings.setEclatForced(4)
        app.settings.setEclatAnnounced(4)
        app.settings.setEclatAnimated(4)
        openSettings()
        waitForText("Gommette de l'accueil")
        compose.onNodeWithText("Fond du bas de l'accueil").assertDoesNotExist()
    }

    /** ECL-11 : au palier 5, « Gommettes » remplace les collines sur l'accueil. */
    @Test
    fun palier_5_fond_gommettes() {
        app.settings.setEclatForced(5)
        app.settings.setEclatAnnounced(5)
        app.settings.setEclatAnimated(5)
        openSettings()
        compose.onNodeWithTag(backgroundTag(EclatBackground.STICKERS)).performScrollTo().performClick()
        assertEquals(EclatBackground.STICKERS, app.settings.background.value)
        compose.onNodeWithText("‹ Retour").performScrollTo().performClick()
        waitForTag(TAG_ECLAT_CONFETTI)
        compose.onNodeWithTag(TAG_ECLAT_HILLS).assertDoesNotExist()
    }

    private fun count(matcher: androidx.compose.ui.test.SemanticsMatcher) =
        compose.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().size

    /**
     * CRE-05, CRE-01, CRE-02 : créneau lun.–dim. « domicile uniquement », absence mar.–mer. : une
     * seule gommette, le jeudi (1er jour libre), badge « 6 jours restants » (absence comprise) ;
     * vue mois : la gommette seule, sans badge. Le dialogue d'un jour du créneau le montre encore.
     */
    @Test
    fun creneau_une_gommette_badge_et_absence() {
        runBlocking {
            TaskRepository(db, FixedClock(today.minusDays(1))).addAbsence("Vacances", today, today.plusDays(1))
            repository.createTask("Balai", Schedule.Slot(today.minusDays(1), today.plusDays(5), Recurrence.EveryWeeks(1)))
        }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitUntil(5_000) { count(hasContentDescription("Balai")) == 1 }
        compose.waitUntil(5_000) { count(hasTestTag(TAG_SLOT_BADGE) and hasContentDescription("6 jours restants")) == 1 }
        compose.onNodeWithContentDescription("Samedi 19 décembre").performClick()
        compose.waitUntilAtLeastOneExists(hasContentDescription("Fixer ce jour"), 5_000)
        compose.onNodeWithText("Fermer").performClick()
        compose.onNodeWithText("Mois").performClick()
        compose.waitUntil(5_000) { count(hasTestTag(TAG_SLOT_BADGE)) == 0 }
        compose.waitUntil(5_000) { count(hasContentDescription("Balai")) == 3 } // 3 semaines dans la grille
    }

    private fun stateIs(value: String) =
        androidx.compose.ui.test.SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.StateDescription, value)

    /** Date ferme du lundi 14, manquée le 15 (jour où elle est devenue manquée). */
    private fun missedOnMonday() = runBlocking {
        clock.date = today.minusDays(1)
        repository.createTask("Vitres", Schedule.Fixed(today.minusDays(1)), firm = true)
        clock.date = today
        repository.refreshStatuses()
    }

    /** RAT-01 : rattraper depuis le dialogue du jour, puis « Annuler ». */
    @Test
    fun rattraper_une_manquee_puis_annuler() {
        missedOnMonday()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitUntil(5_000) { count(hasContentDescription("Vitres") and stateIs("manquée")) == 1 }
        compose.onNodeWithContentDescription("Lundi 14 décembre").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Rattrapable jusqu'au 22 déc."), 5_000)
        compose.onNodeWithContentDescription("Je l'ai faite").performClick()
        compose.waitUntilAtLeastOneExists(hasText(app.getString(R.string.home_catch_up_message)), 5_000)
        compose.waitUntil(5_000) { count(hasContentDescription("Vitres") and stateIs("faite")) == 1 }
        compose.onNodeWithText("Annuler").performClick()
        compose.waitUntil(5_000) { count(hasContentDescription("Vitres") and stateIs("manquée")) == 1 }

        // Rattrapée pour de bon : le dialogue dit quand.
        compose.onNodeWithContentDescription("Lundi 14 décembre").performClick()
        compose.onNodeWithContentDescription("Je l'ai faite").performClick()
        compose.waitUntil(5_000) { count(hasContentDescription("Vitres") and stateIs("faite")) == 1 }
        compose.waitUntilDoesNotExist(hasText(app.getString(R.string.home_catch_up_message)), 10_000)
        compose.onNodeWithContentDescription("Lundi 14 décembre").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Rattrapée le 15 déc. à 12 h 00"), 5_000)
        compose.onNodeWithContentDescription("Je l'ai faite").assertDoesNotExist()
    }

    /** RAT-02 : au-delà du 7e jour, plus de bouton, sans message. */
    @Test
    fun plus_de_rattrapage_apres_7_jours() {
        missedOnMonday()
        clock.date = today.plusDays(8) // mercredi 23 : le délai finissait le 22
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.onNodeWithContentDescription("Semaine précédente").performClick()
        compose.waitUntil(5_000) { count(hasContentDescription("Vitres") and stateIs("manquée")) == 1 }
        compose.onNodeWithContentDescription("Lundi 14 décembre").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Date ferme"), 5_000)
        compose.onNodeWithContentDescription("Je l'ai faite").assertDoesNotExist()
        compose.onNodeWithText("Rattrapable", substring = true).assertDoesNotExist()
    }
}
