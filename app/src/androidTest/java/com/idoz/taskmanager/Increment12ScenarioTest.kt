package com.idoz.taskmanager

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.core.FixedClock
import com.idoz.taskmanager.core.Sticker
import com.idoz.taskmanager.core.StickerColor
import com.idoz.taskmanager.core.StickerShape
import com.idoz.taskmanager.data.AppDatabase
import com.idoz.taskmanager.data.TaskRepository
import com.idoz.taskmanager.ui.badges.TAG_BADGE_POPIN
import com.idoz.taskmanager.ui.badges.TAG_POPIN_ECLAT
import com.idoz.taskmanager.ui.home.TAG_ECLAT_BANNER
import com.idoz.taskmanager.ui.home.TAG_ECLAT_HEADER
import com.idoz.taskmanager.ui.home.TAG_ECLAT_HILLS
import com.idoz.taskmanager.ui.home.TAG_GREETING_STICKER
import com.idoz.taskmanager.ui.settings.TAG_ECLAT_LEVEL
import com.idoz.taskmanager.ui.settings.TAG_ECLAT_SWITCH
import com.idoz.taskmanager.ui.settings.headerTintTag
import com.idoz.taskmanager.ui.settings.stickerColorTag
import com.idoz.taskmanager.ui.settings.stickerShapeTag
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
 * Tests système de l'incrément 12 : éclat et personnalisations (ECL-01 à ECL-10), Sauvegarde
 * déplacée dans les Réglages. Horloge : mardi 15 déc. 2026. Le palier est forcé (outils de test)
 * ou atteint en débloquant des badges.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class Increment12ScenarioTest {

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
        app.badgePopins = false // activé seulement pour le scénario de la popin
        app.settings.setGreetingSticker(Sticker(StickerShape.CIRCLE, StickerColor.PINK))
        app.settings.setHeaderTint(StickerColor.LAVENDER)
    }

    @After fun tearDown() {
        scenario?.close()
        db.close()
        app.badgePopins = false
        app.settings.resetEclat()
        app.settings.setEclatForced(null)
        app.settings.setEclatEnabled(true, reached = 0)
    }

    private fun launch() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun waitForText(text: String, substring: Boolean = false) =
        compose.waitUntilAtLeastOneExists(hasText(text, substring = substring), timeoutMillis = 5_000)

    private fun waitForTag(tag: String) = compose.waitUntilAtLeastOneExists(hasTestTag(tag), timeoutMillis = 5_000)

    private fun waitGone(tag: String) = compose.waitUntilDoesNotExist(hasTestTag(tag), timeoutMillis = 5_000)

    private fun openSettings() {
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.onNodeWithText("Réglages").performClick()
        waitForText("Votre prénom")
    }

    /** Palier 0 : design d'origine, rien d'ajouté sur l'accueil. */
    @Test
    fun palier_0_design_d_origine() {
        launch()
        waitForText("Rien de prévu aujourd'hui", substring = true)
        compose.onNodeWithTag(TAG_GREETING_STICKER).assertDoesNotExist()
        compose.onNodeWithTag(TAG_ECLAT_HEADER).assertDoesNotExist()
        compose.onNodeWithTag(TAG_ECLAT_HILLS).assertDoesNotExist()
        compose.onNodeWithTag(TAG_ECLAT_BANNER).assertDoesNotExist()
    }

    /**
     * ECL-08 sans popin (mise à jour, palier forcé) : un seul bandeau, avec les personnalisations ;
     * « Choisir » ouvre les Réglages ; ECL-06 la gommette choisie remplace le rond rose.
     */
    @Test
    fun bandeau_puis_choix_de_la_gommette() {
        app.settings.setEclatForced(3)
        launch()
        waitForTag(TAG_ECLAT_BANNER)
        waitForText("Hokori s'illumine un peu.")
        waitForText("Nouveau : vous pouvez choisir la gommette de l'accueil.")
        compose.onNodeWithTag(TAG_GREETING_STICKER).assertExists()
        compose.onNodeWithTag(TAG_ECLAT_HEADER).assertExists()
        compose.onNodeWithTag(TAG_ECLAT_HILLS).assertExists()
        compose.onNodeWithText("Choisir").performClick()
        waitForText("Gommette de l'accueil")
        compose.onNodeWithTag(TAG_ECLAT_LEVEL).assertExists()
        waitForText("Éclat 2 · 0 badge")
        compose.onNodeWithText("Teinte de l'en-tête").assertDoesNotExist() // palier 6 seulement
        compose.onNodeWithTag(stickerShapeTag(StickerShape.HEXAGON)).performScrollTo().performClick()
        compose.onNodeWithTag(stickerColorTag(StickerColor.AQUA)).performScrollTo().performClick()
        assertEquals(Sticker(StickerShape.HEXAGON, StickerColor.AQUA), app.settings.greetingSticker.value)
        compose.onNodeWithText("‹ Retour").performScrollTo().performClick()
        compose.waitUntilAtLeastOneExists(hasContentDescription("Gommette de l'accueil : hexagone aqua"), 5_000)
        // Annonce vue une fois : pas de bandeau au retour.
        compose.onNodeWithTag(TAG_ECLAT_BANNER).assertDoesNotExist()
        assertEquals(3, app.settings.eclatAnnounced.value)
    }

    /** ECL-07 : teinte de l'en-tête au palier 6 ; le bandeau se ferme d'un toucher. */
    @Test
    fun palier_6_teinte_de_l_en_tete() {
        app.settings.setEclatForced(6)
        launch()
        waitForTag(TAG_ECLAT_BANNER)
        waitForText("la gommette de l'accueil, le fond du bas de l'accueil et la teinte de l'en-tête", substring = true)
        compose.onNodeWithContentDescription("Fermer l'annonce").performClick()
        waitGone(TAG_ECLAT_BANNER)
        openSettings()
        waitForText("Éclat 4 · 0 badge")
        compose.onNodeWithTag(headerTintTag(StickerColor.PEACH)).performScrollTo().performClick()
        assertEquals(StickerColor.PEACH, app.settings.headerTint.value)
    }

    /** ECL-09 : éclat éteint = design d'origine, choix gardés ; rallumé sans nouvelle annonce. */
    @Test
    fun interrupteur_eclat() {
        app.settings.setEclatForced(4)
        app.settings.setEclatAnnounced(4)
        app.settings.setEclatAnimated(4)
        launch()
        waitForTag(TAG_GREETING_STICKER)
        openSettings()
        compose.onNodeWithTag(TAG_ECLAT_SWITCH).performScrollTo().assertIsOn().performClick()
        compose.onNodeWithTag(TAG_ECLAT_SWITCH).assertIsOff()
        compose.onNodeWithText("Gommette de l'accueil").assertDoesNotExist()
        compose.onNodeWithText("‹ Retour").performScrollTo().performClick()
        waitForText("Rien de prévu aujourd'hui", substring = true)
        compose.onNodeWithTag(TAG_GREETING_STICKER).assertDoesNotExist()
        compose.onNodeWithTag(TAG_ECLAT_HILLS).assertDoesNotExist()
        openSettings()
        compose.onNodeWithTag(TAG_ECLAT_SWITCH).performScrollTo().performClick()
        compose.onNodeWithText("‹ Retour").performScrollTo().performClick()
        waitForTag(TAG_GREETING_STICKER)
        compose.onNodeWithTag(TAG_ECLAT_BANNER).assertDoesNotExist()
    }

    /** ECL-08 avec popin : le palier franchi s'annonce dans la popin de badge, pas en bandeau. */
    @Test
    fun annonce_dans_la_popin_de_badge() {
        app.badgePopins = true
        runBlocking { repository.badges.unlockAll() } // 24 badges et plus : palier 6 au moins
        launch()
        waitForTag(TAG_BADGE_POPIN)
        waitForTag(TAG_POPIN_ECLAT)
        compose.onNodeWithTag(TAG_ECLAT_BANNER).assertDoesNotExist()
        compose.onNodeWithText("Fermer").performScrollTo().performClick()
        waitGone(TAG_BADGE_POPIN)
        waitForTag(TAG_GREETING_STICKER)
        compose.onNodeWithTag(TAG_ECLAT_BANNER).assertDoesNotExist()
        val reached = app.settings.eclatHighest.value
        assertTrue(reached >= 6, "palier $reached")
        assertEquals(reached, app.settings.eclatAnnounced.value)
        compose.waitUntil(5_000) { app.settings.eclatAnimated.value == reached } // animation jouée une fois
    }

    /** Sauvegarde : retirée du menu, ouverte depuis les Réglages. */
    @Test
    fun sauvegarde_dans_les_reglages() {
        launch()
        waitForText("Rien de prévu aujourd'hui", substring = true)
        compose.onNodeWithContentDescription("Menu").performClick()
        waitForText("Réglages")
        compose.onNodeWithText("Sauvegarde").assertDoesNotExist()
        compose.onNodeWithText("Réglages").performClick()
        compose.onNodeWithText("Sauvegarde").performScrollTo().performClick()
        waitForText("Exporter mes données")
        assertTrue(app.settings.eclatEnabled.value)
    }
}
