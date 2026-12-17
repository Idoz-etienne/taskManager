package com.idoz.taskmanager

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.net.Uri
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
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.core.FixedClock
import com.idoz.taskmanager.core.Greetings
import com.idoz.taskmanager.core.Recurrence
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.core.Sticker
import com.idoz.taskmanager.core.StickerColor
import com.idoz.taskmanager.core.StickerShape
import com.idoz.taskmanager.data.AppDatabase
import com.idoz.taskmanager.data.TaskRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import kotlin.test.assertEquals

/**
 * Tests système de l'incrément 6 (confort et sauvegarde) : application complète sur émulateur,
 * base en mémoire, horloge de test. Aujourd'hui : mardi 15 décembre 2026.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class Increment6ScenarioTest {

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
        app.settings.setFirstName("") // réglage conservé entre deux tests : on repart de zéro
    }

    @After fun tearDown() {
        scenario?.close()
        db.close()
        app.settings.setFirstName("")
    }

    private fun day(n: Int) = LocalDate.of(2026, 12, n)

    private fun launch() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun waitForText(text: String, substring: Boolean = false) =
        compose.waitUntilAtLeastOneExists(hasText(text, substring = substring), timeoutMillis = 5_000)

    private fun state(value: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value)

    private fun waitForNode(description: String, status: String) = compose.waitUntil(5_000) {
        compose.onAllNodes(hasContentDescription(description) and state(status), useUnmergedTree = true)
            .fetchSemanticsNodes().isNotEmpty()
    }

    private fun countStickers(name: String) =
        compose.onAllNodes(hasContentDescription(name), useUnmergedTree = true).fetchSemanticsNodes().size

    /** Bouton dans un écran qui défile. */
    private fun click(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    /** Bouton d'un écran fixe ou d'une boîte de dialogue. */
    private fun tap(text: String) = compose.onNodeWithText(text).performClick()

    private fun openMenu(item: String) {
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.onNodeWithText(item).performClick()
    }

    private fun add(item: String) {
        compose.onNodeWithContentDescription("Ajouter").performClick()
        compose.onNodeWithText(item).performClick()
    }

    @Test
    fun demo_vue_mois_jours_voisins_estompes_et_navigation() {
        runBlocking {
            repository.createTask("Loyer", Schedule.Fixed(day(18), Recurrence.MonthlySameDate))
            repository.createTask("Vitres", Schedule.Fixed(LocalDate.of(2027, 1, 2)))
            repository.createTask("Balai", Schedule.Slot(day(14), day(20), Recurrence.EveryWeeks(1)))
        }
        launch()
        waitForText("Décembre 2026")
        click("Mois")

        // US-16 : grille du lundi 30 novembre au dimanche 3 janvier, jours voisins estompés.
        waitForNode("Lundi 30 novembre", "autre mois")
        waitForNode("Dimanche 3 janvier", "autre mois")
        // Loyer le 18, vitres le samedi 2 janvier (jour voisin), balai : une gommette par créneau
        // (aujourd'hui, puis le lundi des 2 semaines suivantes, CRE-02).
        compose.waitUntil(5_000) { countStickers("Loyer") == 1 }
        compose.waitUntil(5_000) { countStickers("Vitres") == 1 }
        compose.waitUntil(5_000) { countStickers("Balai") == 3 }

        // Mois suivant : janvier, bouton « Aujourd'hui » pour revenir.
        compose.onNodeWithContentDescription("Mois suivant").performClick()
        waitForText("Janvier 2027")
        waitForNode("Mardi 29 décembre", "autre mois")
        click("Aujourd'hui")
        waitForText("Décembre 2026")

        // Toucher un jour du mois ouvre son détail.
        compose.onNodeWithContentDescription("Vendredi 18 décembre").performClick()
        waitForText("Loyer")
        tap("Fermer")

        // Retour à la semaine du jour.
        click("Semaine")
        compose.onNodeWithContentDescription("Semaine suivante").assertExists()
        // La liste du jour est restée affichée sous le calendrier.
        waitForText("À faire aujourd'hui")
    }

    @Test
    fun bonjour_avec_le_prenom_saisi_dans_les_reglages_et_message_du_jour() {
        launch()
        waitForText("Bonjour,")
        waitForText(Greetings.DEFAULT.messageFor(today))
        openMenu("Réglages")
        waitForText("Votre prénom")
        compose.onNode(hasSetTextAction()).performTextInput("Camille")
        compose.onNodeWithContentDescription("Enregistrer le prénom").performClick() // bouton disquette (inc.13)
        waitForText("Prénom enregistré.")
        tap("‹ Retour")
        waitForText("Bonjour Camille,")
        assertEquals("Camille", app.settings.firstName.value)
    }

    @Test
    fun choisir_sa_gommette_parmi_les_couples_libres() {
        runBlocking { repository.createTask("Balai", Schedule.Fixed(today)) } // rond bleu, 1ʳᵉ gommette
        launch()
        add("Nouvelle tâche")
        waitForText("Gommette attribuée")
        compose.onNode(hasSetTextAction()).performTextInput("Plantes")
        click("Changer")
        waitForText("Choisir la gommette")
        waitForNode("Gommette Rond bleu", "prise")
        waitForNode("Gommette Carré lavande", "choisie") // proposée automatiquement
        compose.onNodeWithContentDescription("Gommette Rond bleu").performClick() // prise : sans effet
        waitForText("Choisir la gommette")
        compose.onNodeWithContentDescription("Gommette Cœur aqua").performClick()
        waitForText("Cœur aqua")
        compose.tapDay(today)
        click("Enregistrer")
        // « Plantes » est aussi le texte du champ : on attend la tâche en base, pas seulement à l'écran.
        compose.waitUntil(5_000) { runBlocking { repository.observeTasks().first() }.any { it.name == "Plantes" } }
        val plantes = runBlocking { repository.observeTasks().first() }.first { it.name == "Plantes" }
        assertEquals(Sticker(StickerShape.HEART, StickerColor.AQUA), plantes.sticker)
    }

    @Test
    fun bouton_plus_pre_rempli_sur_la_semaine_affichee_tache_puis_absence() {
        launch()
        waitForText("À faire aujourd'hui")
        compose.onNodeWithContentDescription("Semaine suivante").performClick()

        // US-18 : nouvelle tâche au 1er jour de la semaine affichée (elle ne contient pas aujourd'hui).
        // Inc.10 : formulaire sans date, calendrier sur le mois de la semaine affichée.
        add("Nouvelle tâche")
        waitForText("Aucune date choisie")
        waitForText("Décembre 2026")
        click("‹ Retour")

        // Nouvelle absence : du lundi au dimanche de la semaine affichée.
        add("Nouvelle absence")
        waitForText("Mes absences")
        waitForText("Du lun. 21 déc. au dim. 27 déc.")
        click("Ajouter l'absence")
        waitForText("lun. 21 déc. – dim. 27 déc. · 7 jours")
        click("‹ Retour")
        waitForNode("Mardi 22 décembre", "absence « Absence »")
    }

    @Test
    fun restaurer_une_sauvegarde_apres_confirmation() {
        // Sauvegarde faite sur « l'ancien téléphone ».
        val source = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        val json = try {
            val old = TaskRepository(source, clock)
            runBlocking {
                old.createTask("Balai", Schedule.Fixed(today, Recurrence.EveryWeeks(1)))
                old.addAbsence("Vacances", day(21), day(27))
                old.exportJson("0.6.0")
            }
        } finally {
            source.close()
        }
        val file = File(app.cacheDir, "import-test.json").apply { writeText(json) }
        runBlocking { repository.createTask("Ancienne tâche", Schedule.Fixed(today)) }

        Intents.init()
        try {
            // Le sélecteur de fichiers Android est simulé : il « choisit » le fichier du cache.
            intending(hasAction(Intent.ACTION_OPEN_DOCUMENT)).respondWith(
                Instrumentation.ActivityResult(Activity.RESULT_OK, Intent().setData(Uri.fromFile(file))),
            )
            launch()
            waitForText("Ancienne tâche")
            openMenu("Réglages") // incrément 12 : Sauvegarde déplacée dans les Réglages
            click("Sauvegarde")
            click("Importer une sauvegarde")
            waitForText("Remplacer vos données ?")
            waitForText("1 tâche et 1 absence", substring = true)
            compose.onNodeWithText("Remplacer").performClick()
            waitForText("Données restaurées : 1 tâche, 1 absence.")
        } finally {
            Intents.release()
        }
        click("‹ Retour")
        click("‹ Retour") // Réglages → accueil
        waitForText("Balai")
        compose.waitUntilDoesNotExist(hasText("Ancienne tâche"), 5_000)
        assertEquals(listOf("Vacances"), runBlocking { repository.observeAbsences().first() }.map { it.name })
    }

    @Test
    fun fichier_invalide_refuse_sans_rien_changer() {
        val file = File(app.cacheDir, "import-invalide.json").apply { writeText("""{"format":"autre"}""") }
        runBlocking { repository.createTask("Balai", Schedule.Fixed(today)) }
        Intents.init()
        try {
            intending(hasAction(Intent.ACTION_OPEN_DOCUMENT)).respondWith(
                Instrumentation.ActivityResult(Activity.RESULT_OK, Intent().setData(Uri.fromFile(file))),
            )
            launch()
            openMenu("Réglages") // incrément 12 : Sauvegarde déplacée dans les Réglages
            click("Sauvegarde")
            click("Importer une sauvegarde")
            waitForText("Fichier refusé", substring = true)
            waitForText("Vos données n'ont pas changé", substring = true)
        } finally {
            Intents.release()
        }
        assertEquals(listOf("Balai"), runBlocking { repository.observeTasks().first() }.map { it.name })
    }
}
