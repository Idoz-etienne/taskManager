package com.idoz.taskmanager

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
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
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.core.FixedClock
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
 * Tests système : l'application complète (UI Compose + ViewModels + Room) sur émulateur,
 * avec une base en mémoire et une horloge fixée au mardi 15 décembre 2026.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class DemoScenarioTest {

    @get:Rule val notifications = NotificationsAllowed()
    @get:Rule val compose = createEmptyComposeRule()

    private val today = LocalDate.of(2026, 12, 15)
    private lateinit var db: AppDatabase
    private lateinit var repository: TaskRepository
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before fun setUp() {
        val app = ApplicationProvider.getApplicationContext<TaskManagerApp>()
        db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        repository = TaskRepository(db, FixedClock(today))
        app.repository = repository
        app.badgePopins = false // incrément 11 : pas de popin de badges dans ces scénarios
    }

    @After fun tearDown() {
        scenario?.close()
        db.close()
    }

    private fun launch() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun waitForText(text: String, substring: Boolean = false) =
        compose.waitUntilAtLeastOneExists(hasText(text, substring = substring), timeoutMillis = 5_000)

    private fun waitForNoText(text: String) =
        compose.waitUntilDoesNotExist(hasText(text), timeoutMillis = 5_000)

    @Test
    fun accueil_vide_affiche_la_semaine_et_un_message_neutre() {
        launch()
        waitForText("Rien de prévu aujourd'hui", substring = true)
        compose.onNodeWithText("Décembre 2026").assertIsDisplayed()
        compose.onNodeWithText("15").assertIsDisplayed()
    }

    @Test
    fun demo_creer_voir_cocher_annuler() {
        launch()
        waitForText("Rien de prévu aujourd'hui", substring = true)

        // Créer : sans nom, l'enregistrement est bloqué.
        // Bouton + › Nouvelle tâche (menu depuis l'incrément 6).
        compose.onNodeWithContentDescription("Ajouter").performClick()
        compose.onNodeWithText("Nouvelle tâche").performClick()
        waitForText("Nouvelle tâche")
        // Inc.10 : le formulaire s'ouvre sans date, l'enregistrement est bloqué.
        waitForText("Aucune date choisie")
        compose.onNodeWithText("Enregistrer").performScrollTo().assertIsNotEnabled()
        compose.tapDay(today)
        waitForText("Date fixe : mardi 15 décembre")
        compose.onNodeWithText("Enregistrer").performScrollTo().performClick()
        waitForText("Donnez un nom à la tâche.")

        compose.onNode(hasSetTextAction()).performTextInput("Payer le loyer")
        compose.onNodeWithText("Enregistrer").performScrollTo().performClick()

        // Voir : dans la liste du jour et en gommette sous le mardi.
        waitForText("Payer le loyer")
        // Au retour du formulaire, le clavier peut encore se refermer : l'accueil est redimensionné
        // pendant l'animation. On attend que la gommette soit visible au lieu de vérifier tout de suite.
        compose.waitUntil(5_000) {
            runCatching {
                compose.onNodeWithContentDescription("Payer le loyer", useUnmergedTree = true).assertIsDisplayed()
            }.isSuccess
        }

        // Cocher d'un swipe : la ligne quitte la liste, « Annuler » est proposé.
        compose.onNodeWithText("Payer le loyer").performTouchInput { swipeRight() }
        waitForText("« Payer le loyer » faite", substring = true)
        // 1.9.0 : la seule tâche du jour est faite, la carte remplace la liste.
        waitForText("Tout est fait pour aujourd'hui.")
        // La gommette reste dans la semaine (en vert).
        compose.onNodeWithContentDescription("Payer le loyer", useUnmergedTree = true).assertIsDisplayed()

        // Annuler : la tâche revient dans la liste du jour.
        compose.onNodeWithText("Annuler").performClick()
        waitForText("Payer le loyer")
        waitForNoText("Tout est fait pour aujourd'hui.")
    }

    @Test
    fun retour_sans_enregistrer_ne_cree_rien() {
        launch()
        // Bouton + › Nouvelle tâche (menu depuis l'incrément 6).
        compose.onNodeWithContentDescription("Ajouter").performClick()
        compose.onNodeWithText("Nouvelle tâche").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("Brouillon")
        compose.onNodeWithText("‹ Retour").performClick()
        // 1.18.0 : la saisie commencée n'est perdue qu'après confirmation.
        waitForText("Quitter sans enregistrer ?")
        compose.onNodeWithText("Quitter").performClick()
        waitForText("Rien de prévu aujourd'hui", substring = true)
        // Bouton + › Nouvelle tâche (menu depuis l'incrément 6).
        compose.onNodeWithContentDescription("Ajouter").performClick()
        compose.onNodeWithText("Nouvelle tâche").performClick()
        // Formulaire neuf : le brouillon n'a pas été conservé ni enregistré.
        compose.onNodeWithText("Brouillon").assertDoesNotExist()
    }

    @Test
    fun tache_d_un_autre_jour_visible_dans_sa_semaine_seulement() {
        runBlocking { repository.createOneOffTask("Balai", today.plusDays(2)) }
        launch()
        waitForText("Rien de prévu aujourd'hui", substring = true)
        compose.onNodeWithContentDescription("Balai", useUnmergedTree = true).assertIsDisplayed()

        compose.onNodeWithContentDescription("Semaine suivante").performClick()
        compose.waitUntilDoesNotExist(
            androidx.compose.ui.test.hasContentDescription("Balai"),
            timeoutMillis = 5_000,
        )
        compose.onNodeWithText("Aujourd'hui").performClick()
        compose.waitUntilAtLeastOneExists(
            androidx.compose.ui.test.hasContentDescription("Balai"),
            timeoutMillis = 5_000,
        )
    }
}
