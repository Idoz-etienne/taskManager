package com.idoz.taskmanager

import androidx.compose.ui.test.ExperimentalTestApi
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
 * « Modifier la tâche » en blocs repliés (1.2.0, maquette validée le 22 déc.) : tout replié à
 * l'ouverture avec la valeur actuelle, un seul bloc ouvert à la fois ; enregistrement automatique
 * et « Annuler » (1.3.0). Aujourd'hui : mardi 15 déc.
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

    private fun waitForText(text: String, substring: Boolean = false) =
        compose.waitUntilAtLeastOneExists(hasText(text, substring = substring), timeoutMillis = 5_000)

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

        // Même ordre qu'à la création : la catégorie suit le nom.
        val order = listOf("Nom", "Catégorie", "Date", "Répétition")
        assertEquals(order, order.sortedBy { compose.onNodeWithText(it).fetchSemanticsNode().positionInRoot.y })

        // Ouvrir « Répétition », puis « Si elle n'est pas faite » : le premier se referme.
        click("Répétition")
        compose.waitUntilAtLeastOneExists(hasContentDescription("Plus de semaines"), 5_000)
        click("Si elle n'est pas faite")
        waitForText("Date ferme")
        assertEquals(0, count(hasContentDescription("Plus de semaines")))

        // Passer en date ferme : la valeur du bloc suit, c'est enregistré tout de suite (1.3.0).
        click("Date ferme")
        waitForText("Date ferme (manquée le lendemain)")
        waitForText("Date ferme enregistrée")
        compose.waitUntil(5_000) { runBlocking { repository.observeTasks().first() }.single().firm }
        assertEquals(0, count(hasText("Enregistrer")))

        // « Annuler » remet la date flexible, en base aussi.
        compose.onNodeWithText("Annuler").performClick() // barre posée sur l'écran, hors du défilement
        waitForText("Date flexible (décalée au lendemain)")
        compose.waitUntil(5_000) { !runBlocking { repository.observeTasks().first() }.single().firm }

        // Retour : la liste, sans rien d'autre à valider.
        click("‹ Retour")
        waitForText("Rechercher")
    }

    @Test
    fun nom_enregistre_a_la_fermeture_du_clavier_nom_vide_refuse() {
        runBlocking { repository.createTask("Arroser", Schedule.Fixed(today)) }
        openEdit("Arroser")
        click("Nom")
        compose.onNode(hasSetTextAction()).performTextClearance()
        compose.onNode(hasSetTextAction()).performImeAction()
        waitForText("Donnez un nom à la tâche.")
        assertEquals("Arroser", runBlocking { repository.observeTasks().first() }.single().name)

        compose.onNode(hasSetTextAction()).performTextInput("Arroser les plantes")
        compose.onNode(hasSetTextAction()).performImeAction()
        waitForText("Nom enregistré")
        compose.waitUntil(5_000) { runBlocking { repository.observeTasks().first() }.single().name == "Arroser les plantes" }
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

    @Test
    fun activite_saison_d_avril_a_septembre_puis_mes_taches_estompee() {
        runBlocking { repository.createTask("Arroser le balcon", Schedule.Fixed(today, Recurrence.EveryWeeks(1))) }
        openEdit("Arroser le balcon")
        waitForText("Toute l'année") // valeur du bloc « Activité »
        click("Activité")
        click("Saison")
        waitForText("Touchez au moins un mois.")
        listOf("avr.", "mai", "juin", "juil.", "août", "sept.").forEach { click(it) }
        waitForText("D'avril à septembre", substring = true)
        waitForText("Activité enregistrée")
        click("‹ Retour")
        waitForText("Rechercher")
        waitForText("Saison avr.–sept. · reprend le 1er avril")
        assertEquals(0, runBlocking { repository.observeBetween(today, today.plusDays(60)).first() }.size)
    }

    /** 1.18.0 : la date de reprise se choisit sur le calendrier du bloc, sans fenêtre. */
    @Test
    fun pause_calendrier_dans_la_page() {
        runBlocking { repository.createTask("Balai", Schedule.Fixed(today, Recurrence.EveryWeeks(1))) }
        openEdit("Balai")
        click("Activité")
        click("En pause")
        waitForText("Touchez le jour de la reprise.")
        // Aujourd'hui n'est pas possible : rien n'est enregistré.
        compose.tapDay(today)
        assertEquals(null, runBlocking { repository.observeTasks().first() }.single().activity.resumeOn)
        compose.tapDay(today.plusDays(10))
        waitForText("Reprise le ven. 25 déc. 2026")
        waitForText("Activité enregistrée")
        assertEquals(today.plusDays(10), runBlocking { repository.observeTasks().first() }.single().activity.resumeOn)
    }

    /** 1.18.0 : toucher une tâche du jour sur l'accueil l'ouvre ; « Retour » y ramène. */
    @Test
    fun toucher_une_tache_du_jour_ouvre_modifier() {
        runBlocking { repository.createTask("Balai", Schedule.Fixed(today)) }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitForText("Balai")
        compose.onNodeWithText("Balai").performScrollTo().performClick()
        waitForText("Modifier la tâche")
        waitForText("Date fixe : mardi 15 décembre")
        click("‹ Retour")
        waitForText("À faire aujourd'hui")
        waitForText("Balai") // toujours à faire
    }

    /** 1.18.0 : une création commencée n'est pas perdue sans prévenir. */
    @Test
    fun nouvelle_tache_retour_demande_avant_de_perdre_la_saisie() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.onNodeWithContentDescription("Ajouter").performClick()
        compose.onNodeWithText("Nouvelle tâche").performClick()
        waitForText("Nom de la tâche")
        click("‹ Retour") // rien de saisi : pas de question
        waitForText("À faire aujourd'hui")
        compose.onNodeWithContentDescription("Ajouter").performClick()
        compose.onNodeWithText("Nouvelle tâche").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("Vitres")
        click("‹ Retour")
        waitForText("Quitter sans enregistrer ?")
        compose.onNodeWithText("Continuer la saisie").performClick()
        waitForText("Vitres")
        click("‹ Retour")
        compose.onNodeWithText("Quitter").performClick()
        waitForText("À faire aujourd'hui")
        assertEquals(0, runBlocking { repository.observeTasks().first() }.size)
    }
}
