package com.idoz.taskmanager

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.core.FixedClock
import com.idoz.taskmanager.core.Recurrence
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.core.StickerShape
import com.idoz.taskmanager.data.AppDatabase
import com.idoz.taskmanager.data.TaskRepository
import com.idoz.taskmanager.ui.components.TAG_SCREEN_BACK
import com.idoz.taskmanager.ui.components.TAG_SCREEN_CONTENT
import com.idoz.taskmanager.ui.components.TAG_SCREEN_TITLE
import com.idoz.taskmanager.ui.home.TAG_ECLAT_DECOR_BAND
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * En-tête commun (1.15.2, retour du 23 déc.) : « Retour », le titre et le contenu sont à la même
 * hauteur sur tous les écrans, et la couleur du palier 15 s'arrête entre le titre et le contenu.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class ScreenHeaderScenarioTest {

    @get:Rule val notifications = NotificationsAllowed()
    @get:Rule val compose = createEmptyComposeRule()

    private val today = LocalDate.of(2026, 12, 15)
    private val app = ApplicationProvider.getApplicationContext<TaskManagerApp>()
    private lateinit var db: AppDatabase
    private lateinit var repository: TaskRepository
    private var scenario: ActivityScenario<MainActivity>? = null

    private data class Header(val back: Dp, val title: Dp, val titleLeft: Dp, val content: Dp)

    private val headers = linkedMapOf<String, Header>()

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        repository = TaskRepository(db, FixedClock(today), events = app.notifier)
        app.repository = repository
        app.badgePopins = false
    }

    @After fun tearDown() {
        scenario?.close()
        db.close()
        app.settings.setEclatForced(null)
    }

    private fun launchAt(palier: Int) {
        app.settings.setEclatForced(palier)
        app.settings.setEclatAnnounced(palier)
        app.settings.setEclatAnimated(palier)
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitForText("Bonjour", substring = true)
    }

    private fun waitForText(text: String, substring: Boolean = false) =
        compose.waitUntilAtLeastOneExists(hasText(text, substring = substring), timeoutMillis = 5_000)

    private fun bounds(tag: String) = compose.onNodeWithTag(tag).getUnclippedBoundsInRoot()

    private fun assertClose(expected: Dp, actual: Dp, what: String) =
        assertTrue(abs(expected.value - actual.value) < 1f, "$what : $actual au lieu de $expected")

    /** Note la place des éléments de l'écran [title], juste ouvert. */
    private fun record(title: String, decorated: Boolean) {
        compose.waitUntilExactlyOneExists(hasTestTag(TAG_SCREEN_TITLE) and hasText(title), timeoutMillis = 5_000)
        compose.waitForIdle()
        val back = bounds(TAG_SCREEN_BACK)
        val t = bounds(TAG_SCREEN_TITLE)
        val content = bounds(TAG_SCREEN_CONTENT).top
        headers[title] = Header(back.top + back.height / 2, t.top + t.height / 2, t.left, content)
        if (decorated) {
            val band = bounds(TAG_ECLAT_DECOR_BAND).bottom
            assertTrue(t.bottom < band, "$title : le titre tient dans la couleur")
            assertClose(16.dp, content - band, "$title : du bas de la couleur au contenu")
        }
    }

    private fun back() {
        compose.onNodeWithTag(TAG_SCREEN_BACK).performScrollTo().performClick()
    }

    private fun fromMenu(item: String, title: String, decorated: Boolean) {
        waitForText("Bonjour", substring = true)
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.waitUntilExactlyOneExists(hasText(item, substring = item.endsWith("(")), timeoutMillis = 5_000)
        compose.onNodeWithText(item, substring = item.endsWith("(")).performClick()
        record(title, decorated)
    }

    private fun visitAll(decorated: Boolean) {
        runBlocking {
            repository.createTask("Balai", Schedule.Fixed(today, Recurrence.EveryWeeks(1)))
            repository.createCategory("Cuisine", StickerShape.HEART)
            // Date ferme pendant une absence : un conflit à arbitrer.
            repository.createTask("Poubelles", Schedule.Fixed(LocalDate.of(2026, 12, 21)), firm = true)
            repository.addAbsence("Vacances", LocalDate.of(2026, 12, 21), LocalDate.of(2026, 12, 27))
        }
        fromMenu("Conflits à arbitrer (", "Conflits à arbitrer", decorated)
        back()
        fromMenu("Absences", "Mes absences", decorated)
        compose.onNodeWithText("+ Nouvelle absence").performClick()
        record("Nouvelle absence", decorated)
        back()
        compose.onNodeWithText("Vacances").performScrollTo().performClick()
        record("Modifier l'absence", decorated)
        back()
        waitForText("Mes absences")
        back()
        fromMenu("Catégories", "Mes catégories", decorated)
        compose.onNodeWithText("+ Nouvelle catégorie").performClick()
        record("Nouvelle catégorie", decorated)
        back()
        compose.onNodeWithText("Cuisine").performScrollTo().performClick()
        record("Modifier la catégorie", decorated)
        back()
        waitForText("Mes catégories")
        back()
        fromMenu("Badges", "Badges", decorated)
        back()
        fromMenu("Réglages", "Réglages", decorated)
        compose.onNodeWithText("Sauvegarde").performScrollTo().performClick()
        record("Sauvegarde", decorated)
        back()
        back()
        // La recherche de Mes tâches ne défile pas : son « Retour » est toujours visible.
        fromMenu("Tâches", "Mes tâches", decorated)
        compose.onNodeWithText("Balai").performClick()
        record("Modifier la tâche", decorated)
        compose.onNodeWithText("Historique").performClick()
        record("Historique", decorated)
        waitForText("Balai")
        back()
        back()
        compose.onNodeWithTag(TAG_SCREEN_BACK).performClick()
        waitForText("Bonjour", substring = true)
        compose.onNodeWithContentDescription("Ajouter").performClick()
        compose.onNodeWithText("Nouvelle tâche").performClick()
        record("Nouvelle tâche", decorated)
        back()
        fromMenu("Statistiques", "Statistiques", decorated)
        if (decorated) {
            compose.onNodeWithText("Voir le détail").performScrollTo().performClick()
            record("Détail", decorated)
        }
        val expected = headers.values.first()
        headers.forEach { (screen, h) ->
            assertClose(expected.back, h.back, "$screen, « Retour »")
            assertClose(expected.title, h.title, "$screen, titre")
            assertClose(expected.titleLeft, h.titleLeft, "$screen, bord gauche du titre")
            assertClose(expected.content, h.content, "$screen, début du contenu")
        }
        assertEquals(if (decorated) 16 else 15, headers.size)
    }

    @Test
    fun meme_en_tete_partout_avec_la_couleur() {
        launchAt(15)
        visitAll(decorated = true)
    }

    @Test
    fun meme_en_tete_partout_avant_le_palier_15() {
        launchAt(6)
        visitAll(decorated = false)
    }

    /** Catégories défile en entier, comme les autres écrans : la couleur et le titre partent avec la liste. */
    @Test
    fun categories_defile_avec_son_titre() {
        runBlocking { repeat(20) { repository.createCategory("Catégorie $it", StickerShape.HEART) } }
        launchAt(15)
        fromMenu("Catégories", "Mes catégories", decorated = true)
        val title = bounds(TAG_SCREEN_TITLE).top
        val band = bounds(TAG_ECLAT_DECOR_BAND).top
        compose.onNodeWithText("Catégorie 19").performScrollTo()
        compose.waitForIdle()
        val moved = title - bounds(TAG_SCREEN_TITLE).top
        assertTrue(moved > 100.dp, "le titre a défilé")
        assertClose(moved, band - bounds(TAG_ECLAT_DECOR_BAND).top, "la couleur suit le titre")
    }
}
