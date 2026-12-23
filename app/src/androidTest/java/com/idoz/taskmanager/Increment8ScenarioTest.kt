package com.idoz.taskmanager

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.core.FixedClock
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.core.Sticker
import com.idoz.taskmanager.core.StickerColor
import com.idoz.taskmanager.core.StickerShape
import com.idoz.taskmanager.core.Task
import com.idoz.taskmanager.data.AppDatabase
import com.idoz.taskmanager.data.CategoryResult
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
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Tests système de l'incrément 8 (catégories) : application complète sur émulateur, base en
 * mémoire, horloge de test. Aujourd'hui : mardi 15 décembre 2026.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class Increment8ScenarioTest {

    @get:Rule val notifications = NotificationsAllowed()
    @get:Rule val compose = createEmptyComposeRule()

    private val today = LocalDate.of(2026, 12, 15)
    private val app = ApplicationProvider.getApplicationContext<TaskManagerApp>()
    private lateinit var db: AppDatabase
    private lateinit var repository: TaskRepository
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        repository = TaskRepository(db, FixedClock(today), events = app.notifier)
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

    private fun waitForText(text: String) =
        compose.waitUntilAtLeastOneExists(hasText(text), timeoutMillis = 5_000)

    private fun openMenu(item: String) {
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.onNodeWithText(item).performClick()
    }

    private fun add(item: String) {
        compose.onNodeWithContentDescription("Ajouter").performClick()
        compose.onNodeWithText(item).performClick()
    }

    private fun click(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    private fun openCategories() {
        openMenu("Catégories")
        waitForText("Mes catégories")
    }

    private fun typeCategoryName(name: String) =
        compose.onNode(hasSetTextAction() and hasText("Nom de la catégorie")).performTextInput(name)

    private fun category(name: String, shape: StickerShape) = runBlocking {
        (repository.createCategory(name, shape) as CategoryResult.Saved).category.id
    }

    private fun tasks(): Map<String, Task> = runBlocking { repository.observeTasks().first().associateBy { it.name } }

    private fun waitForTask(predicate: (Map<String, Task>) -> Boolean) = compose.waitUntil(5_000) { predicate(tasks()) }

    @Test
    fun demo_creer_des_categories_les_affecter_puis_verifier_mes_taches() {
        runBlocking { repository.createTask("Loyer", Schedule.Fixed(today.plusDays(7))) }
        launch()
        waitForText("Décembre 2026")

        // US-46, US-47 : menu « Catégories », création avec la forme proposée puis changée.
        openCategories()
        waitForText("Aucune catégorie pour l'instant.")
        compose.onNodeWithText("+ Nouvelle catégorie").performClick()
        waitForText("Nom de la catégorie")
        typeCategoryName("Cuisine")
        compose.onNodeWithContentDescription("Forme cœur").performScrollTo().performClick()
        click("Enregistrer")
        compose.waitUntil(5_000) { runBlocking { repository.categories() }.singleOrNull()?.shape == StickerShape.HEART }
        waitForText("Aucune tâche")
        click("‹ Retour")

        // US-48, US-49 : tâche dans une catégorie existante, elle en prend la forme.
        add("Nouvelle tâche")
        compose.onNode(hasSetTextAction() and hasText("Nom de la tâche")).performTextInput("Vaisselle")
        click("Cuisine")
        compose.tapDay(today)
        click("Enregistrer")
        waitForTask { it["Vaisselle"]?.sticker?.shape == StickerShape.HEART }

        // US-48 : catégorie créée depuis le formulaire (sa page depuis la 1.17.0), aussitôt choisie.
        add("Nouvelle tâche")
        compose.onNode(hasSetTextAction() and hasText("Nom de la tâche")).performTextInput("Balai")
        // Bouton « + » au début des puces (0.8.1).
        compose.onNodeWithContentDescription("Nouvelle catégorie").performScrollTo().performClick()
        waitForText("Nom de la catégorie")
        typeCategoryName("Salon")
        click("Enregistrer")
        compose.waitUntil(5_000) { runBlocking { repository.categories() }.size == 2 }
        // Retour au formulaire, la saisie est gardée.
        waitForText("Nom de la tâche")
        waitForText("Balai")
        compose.tapDay(today)
        click("Enregistrer")
        waitForTask { it["Balai"]?.categoryId != null }
        val salon = runBlocking { repository.categories() }.single { it.name == "Salon" }
        assertEquals(salon.id, tasks().getValue("Balai").categoryId)
        assertEquals(salon.shape, tasks().getValue("Balai").sticker.shape)

        // US-50 : Mes tâches groupé par catégorie puis « Sans catégorie », et filtre.
        openMenu("Tâches")
        waitForText("Cuisine (1)")
        waitForText("Salon (1)")
        waitForText("Sans catégorie (1)")
        // Puce au bout d'une ligne qui défile horizontalement : la faire venir à l'écran.
        click("Salon")
        compose.waitUntilDoesNotExist(hasText("Vaisselle"), 5_000)
        waitForText("Balai")
        // Puce au bout d'une ligne qui défile horizontalement : la faire venir à l'écran.
        click("Sans catégorie")
        waitForText("Loyer")
        compose.waitUntilDoesNotExist(hasText("Balai"), 5_000)
    }

    @Test
    fun changer_la_forme_d_une_categorie_sauf_taches_changees_a_la_main() {
        val cuisine = category("Cuisine", StickerShape.HEART)
        runBlocking {
            repository.createTask("Vaisselle", Schedule.Fixed(today), categoryId = cuisine)
            repository.createTask("Four", Schedule.Fixed(today), sticker = Sticker(StickerShape.SQUARE, StickerColor.AQUA), categoryId = cuisine)
        }
        launch()
        waitForText("Décembre 2026")
        openCategories()
        waitForText("2 tâches")
        compose.onNodeWithText("Cuisine").performClick()
        waitForText("Modifier la catégorie")
        val before = tasks().getValue("Vaisselle").sticker
        assertEquals(0, compose.onAllNodes(hasText("Enregistrer")).fetchSemanticsNodes().size)
        compose.onNodeWithContentDescription("Forme goutte").performScrollTo().performClick()
        // Enregistré tout de suite (1.17.0), annulable.
        waitForTask { it["Vaisselle"]?.sticker?.shape == StickerShape.DROP }
        assertEquals(Sticker(StickerShape.SQUARE, StickerColor.AQUA), tasks().getValue("Four").sticker)
        waitForText("Forme enregistrée")
        compose.onNodeWithText("Annuler").performClick()
        waitForTask { it["Vaisselle"]?.sticker == before }
        // Un nom encore en cours de saisie est enregistré par « Retour ».
        compose.onNode(hasSetTextAction()).performScrollTo().performTextReplacement("Coin cuisine")
        click("‹ Retour")
        waitForText("Mes catégories")
        waitForText("Coin cuisine")
        assertEquals("Coin cuisine", runBlocking { repository.categories() }.single().name)
    }

    @Test
    fun nom_en_double_refuse() {
        category("Cuisine", StickerShape.HEART)
        launch()
        waitForText("Décembre 2026")
        openCategories()
        waitForText("Cuisine")
        compose.onNodeWithText("+ Nouvelle catégorie").performClick()
        waitForText("Nom de la catégorie")
        typeCategoryName("cuisine")
        waitForText("Une catégorie porte déjà ce nom.")
        click("Enregistrer")
        waitForText("Une catégorie porte déjà ce nom.")
        assertEquals(1, runBlocking { repository.categories() }.size)
        // « Retour » demande avant de perdre la saisie.
        click("‹ Retour")
        waitForText("Quitter sans enregistrer ?")
        compose.onNodeWithText("Quitter").performClick()
        waitForText("Mes catégories")
    }

    @Test
    fun supprimer_une_categorie_ses_taches_passent_sans_categorie() {
        val cuisine = category("Cuisine", StickerShape.HEART)
        runBlocking { repository.createTask("Vaisselle", Schedule.Fixed(today), categoryId = cuisine) }
        val sticker = tasks().getValue("Vaisselle").sticker
        launch()
        waitForText("Décembre 2026")
        openCategories()
        compose.onNodeWithText("Cuisine").performClick()
        waitForText("Modifier la catégorie")
        click("Supprimer la catégorie")
        waitForText("Sa tâche passera dans « Sans catégorie » et gardera sa gommette.")
        compose.onNodeWithText("Supprimer").performClick()
        waitForText("Aucune catégorie pour l'instant.")
        waitForTask { it["Vaisselle"]?.categoryId == null }
        assertEquals(sticker, tasks().getValue("Vaisselle").sticker)
        assertNull(tasks().getValue("Vaisselle").categoryId)
    }

    @Test
    fun formulaire_bouton_plus_au_debut_et_puces_sur_deux_lignes() {
        listOf("Cuisine", "Salon", "Bureau", "Entrée", "Garage").forEach { category(it, StickerShape.STAR) }
        launch()
        waitForText("Décembre 2026")
        add("Nouvelle tâche")
        waitForText("Garage")
        // Ordre alphabétique : [Aucune, Bureau, Cuisine] puis [Entrée, Garage, Salon].
        // Inc.10 : « Aucune » est aussi l'onglet de répétition, plus bas : on prend le premier (la puce).
        fun node(text: String) = compose.onAllNodesWithText(text)[0].fetchSemanticsNode().boundsInRoot
        fun top(text: String) = node(text).top
        fun left(text: String) = node(text).left
        assertEquals(top("Aucune"), top("Cuisine"))
        assertEquals(top("Entrée"), top("Salon"))
        assertTrue(top("Entrée") > top("Aucune"))
        // Le « + » est avant les puces.
        val plus = compose.onNodeWithContentDescription("Nouvelle catégorie").fetchSemanticsNode().boundsInRoot
        assertTrue(plus.left < left("Aucune") && plus.left < left("Entrée"))
        assertEquals(0, compose.onAllNodes(hasText("+ Nouvelle catégorie")).fetchSemanticsNodes().size)
        compose.onNodeWithContentDescription("Nouvelle catégorie").performClick()
        waitForText("Nom de la catégorie")
        // Clavier fermé à l'ouverture, comme les autres formulaires (choix du 23 déc.).
        compose.waitForIdle()
        assertEquals(0, compose.onAllNodes(hasSetTextAction() and isFocused()).fetchSemanticsNodes().size)
    }
}
