package com.idoz.taskmanager

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.core.EclatFinale
import com.idoz.taskmanager.core.FixedClock
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.core.SparkChoice
import com.idoz.taskmanager.core.SparkColor
import com.idoz.taskmanager.core.SparkShape
import com.idoz.taskmanager.core.StickerShape
import com.idoz.taskmanager.data.AppDatabase
import com.idoz.taskmanager.data.TaskRepository
import com.idoz.taskmanager.ui.badges.TAG_BADGE_POPIN
import com.idoz.taskmanager.ui.home.TAG_ALL_DONE
import com.idoz.taskmanager.ui.home.TAG_CALENDAR
import com.idoz.taskmanager.ui.home.TAG_CALENDAR_GRADIENT
import com.idoz.taskmanager.ui.home.TAG_ECLAT_DECOR
import com.idoz.taskmanager.ui.home.TAG_FINALE
import com.idoz.taskmanager.ui.home.TAG_SPARKS
import com.idoz.taskmanager.ui.settings.TAG_ECLAT_LEVEL
import com.idoz.taskmanager.ui.settings.TAG_ECLAT_SWITCH
import com.idoz.taskmanager.ui.settings.finaleTag
import com.idoz.taskmanager.ui.settings.sparkColorTag
import com.idoz.taskmanager.ui.settings.sparkShapeTag
import com.idoz.taskmanager.ui.settings.sparkStickerTag
import com.idoz.taskmanager.ui.stats.TAG_DETAIL_PERIOD
import com.idoz.taskmanager.ui.stats.TAG_STATS_TOTAL
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Éclat, paliers 7 et suivants : le palier est forcé, comme dans les Outils de test. Les animations
 * de l'émulateur sont coupées : ces scénarios vérifient l'état final et l'absence d'animation.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class EclatPaliersScenarioTest {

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
        app.badgePopins = false
        app.settings.setEclatForced(null)
    }

    /** Palier forcé, déjà annoncé et animé : l'accueil s'ouvre dans son état stable. */
    private fun launchAt(palier: Int, announced: Int = palier) {
        app.settings.setEclatForced(palier)
        app.settings.setEclatAnnounced(announced)
        app.settings.setEclatAnimated(palier)
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun waitForTag(tag: String) = compose.waitUntilAtLeastOneExists(hasTestTag(tag), timeoutMillis = 5_000)

    private fun waitForText(text: String, substring: Boolean = false) =
        compose.waitUntilAtLeastOneExists(hasText(text, substring = substring), timeoutMillis = 5_000)

    /** Palier 7 : la coche marche comme avant ; animations coupées = aucune étincelle. */
    @Test
    fun palier_7_coche_sans_etincelles_si_animations_coupees() {
        runBlocking { repository.createTask("Balai", Schedule.Fixed(today)) }
        launchAt(7)
        waitForText("Balai")
        compose.onNodeWithText("Balai").performTouchInput { swipeRight() }
        waitForTag(TAG_ALL_DONE)
        compose.onNodeWithTag(TAG_SPARKS).assertDoesNotExist()
    }

    private fun openStats() {
        waitForText("Bonjour", substring = true)
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.onNodeWithText("Statistiques").performClick()
        waitForTag(TAG_STATS_TOTAL)
    }

    /** Palier 7 : le Détail s'ouvre du bas des Statistiques et montre faites et manquées, sans %. */
    @Test
    fun palier_7_detail_depuis_les_statistiques() {
        runBlocking {
            clock.date = today.minusDays(3)
            repository.createTask("Balai", Schedule.Fixed(today.minusDays(3)))
            repository.createTask("Poubelles", Schedule.Fixed(today.minusDays(3)), firm = true)
            val balai = repository.observeBetween(clock.date, clock.date).first().first { it.taskName == "Balai" }
            repository.markDone(balai.occurrenceId)
            clock.date = today
            repository.refreshDay()
        }
        launchAt(7)
        openStats()
        compose.onNodeWithText("Voir le détail").performScrollTo().performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag(TAG_DETAIL_PERIOD) and hasText("Décembre 2026"), 5_000)
        compose.waitUntilAtLeastOneExists(hasContentDescription("1 faite"), 5_000)
        compose.onNodeWithContentDescription("1 manquée").assertExists()
        compose.onNodeWithContentDescription("0 rattrapée").assertExists()
        waitForText("Poubelles")
        // Vue Année : le graphique mois par mois.
        compose.onNodeWithText("Année").performClick()
        waitForText("Mois par mois")
        compose.onNodeWithContentDescription("décembre : 1 faite, 1 manquée").assertExists()
        assertTrue(compose.onAllNodes(hasText("%", substring = true)).fetchSemanticsNodes().isEmpty())
        // Une semaine vide : rien à montrer, et retour aux Statistiques.
        compose.onNodeWithText("Semaine").performClick()
        waitForText("Semaine du", substring = true)
        compose.onNodeWithText("‹ Statistiques").performScrollTo().performClick()
        waitForTag(TAG_STATS_TOTAL)
    }

    /** Avant le palier 7, rien n'annonce l'écran Détail. */
    @Test
    fun palier_6_pas_de_lien_vers_le_detail() {
        launchAt(6)
        openStats()
        compose.onNodeWithText("Voir le détail").assertDoesNotExist()
    }

    private fun openSettings() {
        waitForText("Bonjour", substring = true)
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.onNodeWithText("Réglages").performClick()
        waitForTag(TAG_ECLAT_SWITCH)
    }

    /**
     * Palier 8 : l'animation de fin de journée compte pour le jour après la dernière coche, une fois.
     * La 1re tâche de l'année donne aussi un badge : l'animation attend que sa popin soit fermée.
     */
    @Test
    fun palier_8_fin_de_journee_une_fois_par_jour_puis_autre_choix() {
        app.badgePopins = true
        runBlocking { repository.createTask("Balai", Schedule.Fixed(today)) }
        launchAt(8)
        waitForText("Balai")
        assertNull(app.settings.finalePlayedOn.value)
        compose.onNodeWithText("Balai").performTouchInput { swipeRight() }
        waitForTag(TAG_ALL_DONE)
        waitForTag(TAG_BADGE_POPIN)
        compose.onNodeWithText("Fermer").performScrollTo().performClick()
        compose.waitUntilDoesNotExist(hasTestTag(TAG_BADGE_POPIN), timeoutMillis = 5_000)
        compose.waitUntil(5_000) { app.settings.finalePlayedOn.value == today }
        compose.onNodeWithTag(TAG_FINALE).assertDoesNotExist() // animations coupées sur l'émulateur
        openSettings()
        compose.onNodeWithTag(finaleTag(EclatFinale.SUN)).performScrollTo().performClick()
        compose.waitUntil(5_000) { app.settings.finale.value == EclatFinale.SUN }
        assertNull(app.settings.finalePlayedOn.value, "le nouveau choix se voit au retour sur l'accueil")
    }

    /** Avant le palier 8, pas de choix dans Réglages. */
    @Test
    fun palier_7_pas_de_choix_de_fin_de_journee() {
        launchAt(7)
        openSettings()
        compose.onNodeWithTag(finaleTag(EclatFinale.NONE)).assertDoesNotExist()
    }

    /** Paliers 9 à 12 : l'accueil s'ouvre et se coche ; étincelles réglables dès le palier 11. */
    @Test
    fun palier_12_accueil_et_choix_des_etincelles() {
        runBlocking { repository.createTask("Balai", Schedule.Fixed(today)) }
        launchAt(12)
        waitForText("Balai")
        openSettings()
        compose.onNodeWithTag(TAG_ECLAT_LEVEL).assertTextContains("Éclat 8", substring = true)
        compose.onNodeWithTag(sparkStickerTag(StickerShape.HEART)).performScrollTo().performClick()
        compose.waitUntil(5_000) { app.settings.sparks.value.shape == SparkShape.STICKER }
        compose.onNodeWithTag(sparkColorTag(SparkColor.TASK)).performScrollTo().performClick()
        compose.waitUntil(5_000) { app.settings.sparks.value == SparkChoice(SparkShape.STICKER, StickerShape.HEART, SparkColor.TASK) }
        compose.onNodeWithTag(sparkShapeTag(SparkShape.TASK)).performScrollTo().performClick()
        compose.waitUntil(5_000) { app.settings.sparks.value.shape == SparkShape.TASK }
        compose.onNodeWithText("‹ Retour").performScrollTo().performClick()
        waitForText("Balai")
        compose.onNodeWithText("Balai").performTouchInput { swipeRight() }
        waitForTag(TAG_ALL_DONE)
    }

    @Test
    fun palier_10_pas_de_choix_des_etincelles() {
        launchAt(10)
        openSettings()
        compose.onNodeWithTag(sparkColorTag(SparkColor.TASK)).assertDoesNotExist()
    }

    /** Palier 14 : calendrier sur son dégradé, en semaine et en mois ; les autres écrans sans décor. */
    @Test
    fun palier_14_degrade_du_calendrier() {
        launchAt(14)
        waitForTag(TAG_CALENDAR_GRADIENT)
        compose.onNodeWithText("Mois").performClick()
        waitForText("Décembre 2026")
        compose.onNodeWithTag(TAG_CALENDAR_GRADIENT).assertExists()
        openSettings()
        compose.onNodeWithTag(TAG_ECLAT_DECOR).assertDoesNotExist()
    }

    /** Palier 15 : décor sur les autres écrans, pas sur le formulaire ; annonce du dernier niveau. */
    @Test
    fun palier_15_eclat_partout_et_annonce() {
        launchAt(15, announced = 14)
        waitForText("Hokori a trouvé tout son éclat.")
        compose.onNodeWithTag(TAG_ECLAT_DECOR).assertDoesNotExist()
        openSettings()
        waitForTag(TAG_ECLAT_DECOR)
        compose.onNodeWithTag(TAG_ECLAT_LEVEL).assertTextContains("Éclat 10", substring = true)
        compose.onNodeWithText("‹ Retour").performScrollTo().performClick()
        openStats()
        compose.onNodeWithTag(TAG_ECLAT_DECOR).assertExists()
        compose.onNodeWithText("‹ Retour").performScrollTo().performClick()
        waitForText("Bonjour", substring = true)
        compose.onNodeWithContentDescription("Ajouter").performClick()
        compose.onNodeWithText("Nouvelle tâche").performClick()
        compose.waitUntilDoesNotExist(hasTestTag(TAG_CALENDAR), 5_000)
        waitForText("Nouvelle tâche")
        compose.onNodeWithTag(TAG_ECLAT_DECOR).assertDoesNotExist()
    }
}
