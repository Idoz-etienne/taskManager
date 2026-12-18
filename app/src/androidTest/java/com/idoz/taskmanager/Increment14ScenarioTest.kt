package com.idoz.taskmanager

import android.app.NotificationManager
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithTag
import com.idoz.taskmanager.data.ReminderWhen
import com.idoz.taskmanager.ui.settings.TAG_OPEN_BACKUP
import com.idoz.taskmanager.ui.settings.TAG_REMINDER_SWITCH
import com.idoz.taskmanager.ui.settings.TAG_SHIFT_SWITCH
import com.idoz.taskmanager.ui.settings.reminderWhenTag
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.core.FixedClock
import com.idoz.taskmanager.core.Recurrence
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.data.AppDatabase
import com.idoz.taskmanager.data.TaskRepository
import com.idoz.taskmanager.ui.components.TAG_MONTH_CALENDAR
import com.idoz.taskmanager.ui.components.calendarDayLabel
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
 * Tests système de l'incrément 14 (lot C, maquettes validées le 18 déc.) : application complète
 * sur émulateur, base en mémoire, horloge de test. Aujourd'hui : mardi 15 décembre 2026.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class Increment14ScenarioTest {

    @get:Rule val notifications = NotificationsAllowed()
    @get:Rule val compose = createEmptyComposeRule()

    private val today = LocalDate.of(2026, 12, 15) // mardi
    private val clock = FixedClock(today)
    private val app = ApplicationProvider.getApplicationContext<TaskManagerApp>()
    private val manager = app.getSystemService(NotificationManager::class.java)
    private lateinit var db: AppDatabase
    private lateinit var repository: TaskRepository
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        repository = TaskRepository(db, clock, events = app.notifier)
        app.repository = repository
        app.badgePopins = false
        manager.cancelAll()
    }

    @After fun tearDown() {
        scenario?.close()
        db.close()
        manager.cancelAll()
    }

    private fun day(n: Int) = LocalDate.of(2026, 12, n)

    private fun launch() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun waitForText(text: String) =
        compose.waitUntilAtLeastOneExists(hasText(text), timeoutMillis = 5_000)

    /** Titre du mois affiché par le calendrier commun. */
    private fun waitForCalendarMonth(title: String) = compose.waitUntilAtLeastOneExists(
        hasText(title) and hasAnyAncestor(hasTestTag(TAG_MONTH_CALENDAR)),
        timeoutMillis = 5_000,
    )

    private fun calendar() = compose.onNode(hasTestTag(TAG_MONTH_CALENDAR))

    private fun state(value: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value)

    @Test
    fun formulaire_tache_glisser_change_de_mois_sans_revenir_avant_le_mois_en_cours() {
        launch()
        compose.onNodeWithContentDescription("Ajouter").performClick()
        compose.onNodeWithText("Nouvelle tâche").performClick()
        waitForCalendarMonth("Décembre 2026")
        calendar().performScrollTo().performTouchInput { swipeLeft() }
        waitForCalendarMonth("Janvier 2027")
        calendar().performTouchInput { swipeRight() }
        waitForCalendarMonth("Décembre 2026")
        // Pas de mois passé à choisir : glisser vers la droite ne fait rien.
        calendar().performTouchInput { swipeRight() }
        compose.waitForIdle()
        waitForCalendarMonth("Décembre 2026")
        assertNoCalendarMonth("Novembre 2026")
    }

    @Test
    fun absence_le_calendrier_montre_les_absences_deja_prevues_et_se_glisse() {
        runBlocking { repository.addAbsence("Noël", day(23), day(27)) }
        launch()
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.onNodeWithText("Absences").performClick()
        waitForText("Mes absences")
        compose.onNodeWithText("Nouvelle absence").performScrollTo().performClick()
        compose.onNode(hasSetTextAction()).performScrollTo().performTextInput("Montagne")
        compose.onNodeWithText("Le mar. 15 déc.").performScrollTo().performClick()
        waitForText("Dates de l'absence")
        // « Noël » (23–27) est hachurée dans le calendrier de la nouvelle absence.
        compose.waitUntilAtLeastOneExists(
            hasContentDescription(calendarDayLabel(day(24))) and state("absence"),
            timeoutMillis = 5_000,
        )
        // Le 22, hors absence, n'est pas marqué.
        compose.onNode(hasContentDescription(calendarDayLabel(day(22))) and state("")).assertExists()
        calendar().performTouchInput { swipeLeft() }
        waitForCalendarMonth("Janvier 2027")
    }

    @Test
    fun dialogue_du_jour_actions_en_colonnes_modifier_au_milieu_faite_a_droite() {
        runBlocking {
            repository.createTask("Balai", Schedule.Slot(day(14), day(20), Recurrence.EveryWeeks(1)))
            repository.createTask("Courses marché + huîtres", Schedule.Fixed(today))
        }
        launch()
        compose.waitUntilAtLeastOneExists(hasContentDescription("Mardi 15 décembre"), timeoutMillis = 5_000)
        compose.onNodeWithContentDescription("Mardi 15 décembre").performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasContentDescription("Modifier la tâche")).fetchSemanticsNodes().size == 2
        }
        val edits = compose.onAllNodes(hasContentDescription("Modifier la tâche")).fetchSemanticsNodes().map { it.boundsInRoot }
        val dones = compose.onAllNodes(hasContentDescription("Marquer faite")).fetchSemanticsNodes().map { it.boundsInRoot }
        val pins = compose.onAllNodes(hasContentDescription("Fixer ce jour")).fetchSemanticsNodes().map { it.boundsInRoot }
        // « Fixer » n'existe que pour le créneau ; « Modifier » reste au même endroit sur les deux lignes.
        assertEquals(1, pins.size)
        assertEquals(2, dones.size)
        assertEquals(edits[0].left, edits[1].left, 0.5f)
        assertTrue(pins.single().right <= edits.minOf { it.left }, "Fixer à gauche de Modifier")
        assertTrue(dones.all { done -> done.left >= edits.maxOf { it.right } }, "Faite à droite de Modifier")
        // 0.14.4 : le nom prend toute la largeur du dialogue et les boutons sont dessous (noms longs).
        val dialog = compose.onNode(isDialog()).fetchSemanticsNode().boundsInRoot
        val name = compose.onNode(hasText("Courses marché + huîtres") and hasAnyAncestor(isDialog()), useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        assertTrue(name.width > dialog.width / 2, "nom sur toute la largeur, pas coupé lettre par lettre")
        assertTrue(dones.all { done -> edits.any { kotlin.math.abs(it.center.y - done.center.y) < 1f } }, "Modifier et Faite alignés")
        assertTrue(edits.none { it.top < name.bottom && it.bottom > name.top }, "aucun bouton sur la ligne du nom")
        assertTrue(edits.any { it.top >= name.bottom }, "boutons sous le nom")
        assertTrue(dones.all { it.left > dialog.center.x && it.right <= dialog.right }, "boutons alignés à droite")
    }

    @Test
    fun reglages_rappel_du_jour_eteint_grise_quand_puis_moment_habituel() {
        launch()
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.onNodeWithText("Réglages").performClick()
        waitForText("Rappel du jour")
        // Au-dessus de Sauvegarde, comme sur la maquette (positions non rognées : Sauvegarde est sous le pli).
        val reminderTop = compose.onNodeWithText("Rappel du jour").fetchSemanticsNode().positionInRoot.y
        val backupTop = compose.onNodeWithTag(TAG_OPEN_BACKUP).fetchSemanticsNode().positionInRoot.y
        assertTrue(reminderTop < backupTop, "Rappel du jour au-dessus de Sauvegarde")
        compose.onNodeWithTag(reminderWhenTag(ReminderWhen.MORNING)).assertIsSelected()

        compose.onNodeWithTag(TAG_REMINDER_SWITCH).performScrollTo().performClick()
        compose.waitUntil(5_000) { !app.settings.reminderEnabled.value }
        compose.onNodeWithTag(reminderWhenTag(ReminderWhen.MOMENT)).assertIsNotEnabled()

        compose.onNodeWithTag(TAG_REMINDER_SWITCH).performClick()
        compose.waitUntil(5_000) { app.settings.reminderEnabled.value }
        compose.onNodeWithTag(reminderWhenTag(ReminderWhen.MOMENT)).performScrollTo().performClick()
        compose.waitUntil(5_000) { app.settings.reminderWhen.value == ReminderWhen.MOMENT }
        compose.onNodeWithTag(reminderWhenTag(ReminderWhen.MOMENT)).assertIsSelected()
        // Base vide : pas encore de moment habituel.
        waitForText("Pas encore assez de tâches pour connaître votre moment : rappel du matin")

        compose.onNodeWithTag(TAG_SHIFT_SWITCH).performScrollTo().performClick()
        compose.waitUntil(5_000) { !app.settings.shiftNotices.value }
    }

    private fun assertNoCalendarMonth(title: String) {
        val nodes = compose.onAllNodes(hasText(title) and hasAnyAncestor(hasTestTag(TAG_MONTH_CALENDAR)))
            .fetchSemanticsNodes()
        assertTrue(nodes.isEmpty(), "le calendrier ne doit pas afficher $title")
    }
}
