package com.idoz.taskmanager

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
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
import com.idoz.taskmanager.core.FixedClock
import com.idoz.taskmanager.data.AppDatabase
import com.idoz.taskmanager.data.TaskRepository
import com.idoz.taskmanager.ui.badges.TAG_BADGES_COUNT
import com.idoz.taskmanager.ui.badges.TAG_BADGES_HERITAGE
import com.idoz.taskmanager.ui.badges.TAG_BADGE_MORE
import com.idoz.taskmanager.ui.badges.TAG_BADGE_POPIN
import com.idoz.taskmanager.ui.badges.TAG_BADGE_SHEET
import com.idoz.taskmanager.ui.badges.badgeTag
import com.idoz.taskmanager.ui.create.TAG_CALENDAR_NOTE
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * Tests système de l'incrément 11 : badges (galerie, fiche, popin, Héritage) et retours du
 * formulaire (FORM-01 clavier, FORM-02 zone d'aide / d'erreur). Horloge : mardi 15 déc. 2026.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class Increment11ScenarioTest {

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
        app.badgePopins = true
    }

    @After fun tearDown() {
        scenario?.close()
        db.close()
        app.badgePopins = false
    }

    private fun launch() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun waitForText(text: String, substring: Boolean = false) =
        compose.waitUntilAtLeastOneExists(hasText(text, substring = substring), timeoutMillis = 5_000)

    private fun waitForTag(tag: String) = compose.waitUntilAtLeastOneExists(hasTestTag(tag), timeoutMillis = 5_000)

    private fun openBadges() {
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.onNodeWithText("Badges").performClick()
        waitForTag(TAG_BADGES_COUNT)
    }

    /** Une tâche du jour faite avant l'ouverture : badges gagnés « sans action dans l'app ». */
    private fun doneToday(name: String) = runBlocking<Unit> {
        repository.createOneOffTask(name, today)
        val item = repository.todayItems().first { it.taskName == name }
        repository.markDone(item.occurrenceId)
    }

    /** BAD-04 : entrée « Badges » du menu, série de l'année sans Héritage, rien de gagné. */
    @Test
    fun galerie_vide_sans_heritage() {
        launch()
        waitForText("Rien de prévu aujourd'hui", substring = true)
        openBadges()
        waitForText("2026")
        waitForText("0 badge sur", substring = true)
        compose.onNodeWithText("Chaque année").assertExists()
        compose.onNodeWithTag(TAG_BADGES_HERITAGE).assertDoesNotExist()
        compose.onNodeWithText("Premier pas").assertDoesNotExist() // silhouette sans nom
    }

    /** BAD-06 : badge gagné sans action dans l'app (ex. coche depuis la notification) : popin à l'ouverture. */
    @Test
    fun popin_a_l_ouverture_puis_galerie_et_fiche() {
        doneToday("Arroser")
        launch()
        waitForTag(TAG_BADGE_POPIN)
        waitForText("NOUVEAU", substring = true)
        compose.onNodeWithText("Premier pas").assertExists()
        compose.onNodeWithText("Voir mes badges").performClick()
        waitForTag(TAG_BADGES_COUNT)
        compose.onNodeWithTag(TAG_BADGE_POPIN).assertDoesNotExist()

        // BAD-05 : la fiche d'un badge gagné (texte, critère, date de gain, rejouer).
        compose.onNodeWithTag(badgeTag("S01", 2026)).performScrollTo().performClick()
        waitForTag(TAG_BADGE_SHEET)
        waitForText("Chaque année · 2026")
        waitForText("Première tâche de l'année : c'est lancé.")
        waitForText("Votre 1re tâche faite de l'année.", substring = true)
        waitForText("Gagné le 15 décembre 2026")
        compose.onNodeWithText("Rejouer l'animation").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Fermer").performClick()
        compose.waitUntilDoesNotExist(hasTestTag(TAG_BADGE_SHEET), timeoutMillis = 5_000)
    }

    /** BAD-06 : popin fermée, elle ne revient pas à l'ouverture suivante. */
    @Test
    fun popin_fermee_ne_revient_pas() {
        doneToday("Arroser")
        launch()
        waitForTag(TAG_BADGE_POPIN)
        compose.onNodeWithText("Fermer").performClick()
        compose.waitUntilDoesNotExist(hasTestTag(TAG_BADGE_POPIN), timeoutMillis = 5_000)
        scenario?.close()
        launch()
        waitForText("Bonjour", substring = true)
        compose.onNodeWithTag(TAG_BADGE_POPIN).assertDoesNotExist()
    }

    /** BAD-06 / BAD-08 : 5 badges et plus = 3 badges + « +N » vers la galerie ; Héritage visible une fois gagné. */
    @Test
    fun popin_plus_n_puis_heritage_dans_la_galerie() {
        runBlocking { repository.badges.unlockAll() }
        launch()
        waitForTag(TAG_BADGE_POPIN)
        compose.onNodeWithTag(TAG_BADGE_MORE).performScrollTo().performClick()
        waitForTag(TAG_BADGES_COUNT)
        compose.onNodeWithTag(TAG_BADGES_HERITAGE).performScrollTo()
        waitForText("depuis vos débuts")
    }

    /** FORM-02 : astuce sous le calendrier, remplacée par l'erreur en rouge sur une date passée. */
    @Test
    fun formulaire_astuce_puis_erreur_de_date() {
        launch()
        compose.onNodeWithContentDescription("Ajouter").performClick()
        compose.onNodeWithText("Nouvelle tâche").performClick()
        waitForTag(TAG_CALENDAR_NOTE)
        waitForText("Astuce :", substring = true)
        compose.tapDay(today.minusDays(3))
        waitForText(
            "Cette date est passée : choisissez aujourd'hui ou une date à venir, ou touchez un 2e jour pour un créneau en cours.",
        )
        compose.onNodeWithText("Astuce :", substring = true).assertDoesNotExist()
    }

    /** FORM-02 : mois avec une absence, l'astuce explique les hachures. */
    @Test
    fun formulaire_astuce_sur_les_absences() {
        runBlocking { repository.addAbsence("Voyage", LocalDate.of(2026, 12, 26), LocalDate.of(2026, 12, 29)) }
        launch()
        compose.onNodeWithContentDescription("Ajouter").performClick()
        compose.onNodeWithText("Nouvelle tâche").performClick()
        waitForText("Les jours hachurés sont vos absences prévues (26–29 déc.).")
    }

    /** FORM-01 : toucher le calendrier retire le focus du nom (clavier fermé) sans perdre la saisie. */
    @Test
    fun formulaire_toucher_le_calendrier_ferme_le_clavier() {
        launch()
        compose.onNodeWithContentDescription("Ajouter").performClick()
        compose.onNodeWithText("Nouvelle tâche").performClick()
        compose.onNode(hasSetTextAction()).performClick()
        compose.onNode(hasSetTextAction()).performTextInput("Arroser")
        compose.onNode(hasSetTextAction()).assertIsFocused()
        compose.tapDay(today.plusDays(2))
        waitForText("Date fixe : jeudi 17 décembre")
        // Le focus part avec la fermeture du clavier, un peu après le toucher (lent sur API 26).
        compose.waitUntil(5_000) {
            compose.onNode(hasSetTextAction()).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Focused) == false
        }
        compose.onNode(hasSetTextAction()).assertIsNotFocused()
        compose.onNodeWithText("Arroser").assertExists()
    }
}
