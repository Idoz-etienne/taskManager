package com.idoz.taskmanager

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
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
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.core.FixedClock
import com.idoz.taskmanager.core.Recurrence
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.data.AppDatabase
import com.idoz.taskmanager.data.TaskRepository
import com.idoz.taskmanager.ui.home.TAG_SLOT_BADGE
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import kotlin.test.assertEquals

/**
 * Tests système de l'incrément 2 (récurrence et créneaux) : application complète sur émulateur,
 * base en mémoire, horloge fixée au mardi 15 décembre 2026.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class Increment2ScenarioTest {

    @get:Rule val notifications = NotificationsAllowed()
    @get:Rule val compose = createEmptyComposeRule()

    private val today = LocalDate.of(2026, 12, 15)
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

    private fun launch() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun waitForText(text: String, substring: Boolean = false) =
        compose.waitUntilAtLeastOneExists(hasText(text, substring = substring), timeoutMillis = 5_000)

    /** Attend exactement [n] gommettes de la tâche [name] dans la semaine affichée. */
    private fun waitForStickers(name: String, n: Int) = compose.waitUntil(5_000) {
        compose.onAllNodes(hasContentDescription(name), useUnmergedTree = true)
            .fetchSemanticsNodes().size == n
    }

    /** Attend exactement [n] badges « Xj » de créneau dans la semaine affichée (incrément 13). */
    private fun waitForSlotBadges(n: Int) = compose.waitUntil(5_000) {
        compose.onAllNodes(hasTestTag(TAG_SLOT_BADGE), useUnmergedTree = true).fetchSemanticsNodes().size == n
    }

    private fun click(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    /** Tâche « Balai » (créneau lun.–dim. chaque semaine) créée la semaine précédente et faite. */
    private fun balaiWithHistory() = runBlocking {
        clock.date = LocalDate.of(2026, 12, 8)
        repository.createTask(
            "Balai",
            Schedule.Slot(monday.minusWeeks(1), monday.minusDays(1), Recurrence.EveryWeeks(1)),
        )
        val past = repository.observeBetween(monday.minusWeeks(1), monday.minusDays(1)).first().single()
        repository.markDone(past.occurrenceId)
        clock.date = today
    }

    private fun openMyTasks() {
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.onNodeWithText("Tâches").performClick() // entrée du menu (titre de l'écran : « Mes tâches »)
        waitForText("Rechercher")
    }

    @Test
    fun demo_creneau_hebdomadaire_puis_jour_fixe() {
        launch()
        waitForText("Rien de prévu aujourd'hui", substring = true)

        // US-03, US-04 : « Balai, chaque semaine, mar.–dim. » (inc.10 : 2 jours touchés au calendrier,
        // le lundi 14 étant passé).
        // Bouton + › Nouvelle tâche (menu depuis l'incrément 6).
        compose.onNodeWithContentDescription("Ajouter").performClick()
        compose.onNodeWithText("Nouvelle tâche").performClick()
        waitForText("Nouvelle tâche")
        compose.onNode(hasSetTextAction()).performTextInput("Balai")
        compose.pickSlot(today, today.plusDays(5))
        waitForText("Créneau : du mardi 15 au dimanche 20 déc.")
        click("Semaines")
        waitForText("Chaque semaine")
        click("Enregistrer")

        // US-14 (CRE-01 depuis l'inc.13) : une gommette sur aujourd'hui avec « 6j », temps restant dans la liste du jour.
        waitForText("Il vous reste 6 j")
        waitForStickers("Balai", 1)
        waitForSlotBadges(1)

        // US-15 : fixer mercredi → une seule gommette, plus dans la liste d'aujourd'hui.
        compose.onNodeWithContentDescription("Mercredi 16 décembre").performClick()
        compose.onNodeWithContentDescription("Fixer ce jour").performClick()
        waitForStickers("Balai", 1)
        waitForSlotBadges(0) // jour fixé : contour noir, pas de badge
        waitForText("Rien de prévu aujourd'hui", substring = true)

        // Le choix ne vaut que pour la période en cours (semaine suivante : gommette sur le lundi, « 7j », CRE-04).
        compose.onNodeWithContentDescription("Semaine suivante").performClick()
        waitForStickers("Balai", 1)
        waitForSlotBadges(1)

        // Retirer le jour fixé.
        compose.onNodeWithText("Aujourd'hui").performClick()
        waitForStickers("Balai", 1)
        waitForSlotBadges(0)
        compose.onNodeWithContentDescription("Mercredi 16 décembre").performClick()
        compose.onNodeWithContentDescription("Retirer le jour fixé").performClick()
        waitForStickers("Balai", 1)
        waitForSlotBadges(1)
        waitForText("Il vous reste 6 j")
    }

    @Test
    fun date_fixe_mensuelle_visible_le_mois_suivant() {
        launch()
        // Bouton + › Nouvelle tâche (menu depuis l'incrément 6).
        compose.onNodeWithContentDescription("Ajouter").performClick()
        compose.onNodeWithText("Nouvelle tâche").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("Payer le loyer")
        compose.tapDay(today)
        click("Mois")
        click("Le 3e mardi")
        click("Afficher les 3 prochaines occurrences")
        waitForText("mar. 15 déc. · mar. 19 janv. · mar. 16 févr.")
        click("Enregistrer")
        waitForText("Payer le loyer")
        // 3ᵉ mardi de janvier 2027 = le 19 : 5 semaines plus loin.
        repeat(5) { compose.onNodeWithContentDescription("Semaine suivante").performClick() }
        waitForText("Janvier 2027")
        compose.onNodeWithContentDescription("Mardi 19 janvier", useUnmergedTree = true).assertIsDisplayed()
        waitForStickers("Payer le loyer", 1)
    }

    @Test
    fun modifier_une_tache_sans_toucher_au_passe() {
        balaiWithHistory()
        launch()
        waitForStickers("Balai", 1) // une gommette par créneau (inc.13)

        // US-08 → US-09 : depuis « Mes tâches », passer à « toutes les 2 semaines » et renommer.
        openMyTasks()
        compose.onNodeWithText("Balai").performClick()
        waitForText("Modifier la tâche") // titre du formulaire
        click("Nom") // blocs repliés (1.2.0) : ouvrir le bloc « Nom »
        compose.onNode(hasSetTextAction()).performTextClearance()
        compose.onNode(hasSetTextAction()).performTextInput("Balai cuisine")
        waitForText("Chaque semaine") // valeur du bloc « Répétition » replié
        click("Répétition")
        compose.onNodeWithContentDescription("Plus de semaines").performScrollTo().performClick()
        waitForText("Toutes les 2 semaines")
        // 1.3.0 : enregistré tout de suite (plus de bouton « Enregistrer » en modification).
        waitForText("Répétition enregistrée")
        click("‹ Retour") // le formulaire a défilé : remonter jusqu'au bouton

        // Retour à la liste, renommée (attendre la liste : le champ du formulaire contient aussi le nom).
        waitForText("Rechercher")
        waitForText("Balai cuisine")
        compose.onNodeWithText("‹ Retour").performClick()
        compose.waitUntilAtLeastOneExists(hasContentDescription("Semaine précédente"), timeoutMillis = 5_000)

        // Semaine en cours : plus de créneau ; semaine passée : l'occurrence faite reste ; suivante : créneau.
        waitForStickers("Balai cuisine", 0)
        waitForStickers("Balai", 0)
        compose.onNodeWithContentDescription("Semaine précédente").performClick()
        waitForStickers("Balai cuisine", 1) // faite : une gommette, le jour fait (CRE-03)
        compose.onNodeWithText("Aujourd'hui").performClick()
        compose.onNodeWithContentDescription("Semaine suivante").performClick()
        waitForStickers("Balai cuisine", 1)
    }

    @Test
    fun supprimer_une_tache_garde_l_historique() {
        balaiWithHistory()
        launch()
        openMyTasks()
        compose.onNodeWithText("Balai").performClick()
        waitForText("Modifier la tâche") // titre du formulaire
        click("Supprimer la tâche")
        compose.onNodeWithText("Supprimer").performClick()

        // US-10 : plus dans la liste ni dans la semaine en cours ; la semaine passée garde la gommette.
        waitForText("Aucune tâche pour l'instant.")
        compose.onNodeWithText("‹ Retour").performClick()
        waitForText("Rien de prévu aujourd'hui", substring = true)
        waitForStickers("Balai", 0)
        compose.onNodeWithContentDescription("Semaine précédente").performClick()
        waitForStickers("Balai", 1)
    }

    @Test
    fun mes_taches_recherche_et_filtres() {
        runBlocking {
            repository.createTask("Ménage salon", Schedule.Slot(monday, monday.plusDays(6), Recurrence.EveryWeeks(1)))
            repository.createTask("Payer le loyer", Schedule.Fixed(today, Recurrence.MonthlySameDate))
            repository.createTask("Dentiste", Schedule.Fixed(today.plusDays(3)))
        }
        launch()
        openMyTasks()
        waitForText("Dentiste")
        compose.onNodeWithText("Chaque semaine", substring = true).assertIsDisplayed()

        compose.onNodeWithText("Créneaux").performClick()
        compose.waitUntilDoesNotExist(hasText("Dentiste"), 5_000)
        compose.onNodeWithText("Ménage salon").assertIsDisplayed()

        compose.onNodeWithText("Toutes").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("menage")
        compose.waitUntilDoesNotExist(hasText("Payer le loyer"), 5_000)
        compose.onNodeWithText("Ménage salon").assertIsDisplayed()

        compose.onNode(hasSetTextAction()).performTextClearance()
        compose.onNode(hasSetTextAction()).performTextInput("zzz")
        waitForText("Aucune tâche ne correspond.")
    }

    @Test
    fun exporter_mes_donnees_en_json() {
        runBlocking { repository.createTask("Payer le loyer", Schedule.Fixed(today, Recurrence.MonthlySameDate)) }
        val context = ApplicationProvider.getApplicationContext<TaskManagerApp>()
        val file = File(context.cacheDir, "export-test.json").apply { delete() }
        Intents.init()
        try {
            // Le sélecteur de fichiers Android est simulé : il « choisit » un fichier du cache.
            intending(hasAction(Intent.ACTION_CREATE_DOCUMENT)).respondWith(
                Instrumentation.ActivityResult(Activity.RESULT_OK, Intent().setData(Uri.fromFile(file))),
            )
            launch()
            compose.onNodeWithContentDescription("Menu").performClick()
            // Incrément 12 : Sauvegarde déplacée dans les Réglages.
            compose.onNodeWithText("Réglages").performClick()
            compose.onNodeWithText("Sauvegarde").performScrollTo().performClick()
            compose.onNodeWithText("Exporter mes données").performClick()
            waitForText("Export enregistré.")
        } finally {
            Intents.release()
        }
        val json = JSONObject(file.readText())
        assertEquals("hokori-export", json.getString("format"))
        assertEquals(com.idoz.taskmanager.data.BackupFormat.FORMAT_VERSION, json.getInt("formatVersion"))
        assertEquals("Payer le loyer", json.getJSONArray("tasks").getJSONObject(0).getString("name"))
        assertEquals(13, json.getJSONArray("occurrences").length())
    }
}
