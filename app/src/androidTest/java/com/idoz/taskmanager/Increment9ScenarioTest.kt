package com.idoz.taskmanager

import androidx.compose.ui.test.ExperimentalTestApi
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
import com.idoz.taskmanager.core.Encouragements
import com.idoz.taskmanager.core.FixedClock
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.data.AppDatabase
import com.idoz.taskmanager.data.TaskRepository
import com.idoz.taskmanager.ui.stats.TAG_STATS_ABSENCE
import com.idoz.taskmanager.ui.stats.TAG_STATS_MOMENT
import com.idoz.taskmanager.ui.stats.TAG_STATS_TOTAL
import com.idoz.taskmanager.ui.stats.TAG_STATS_WEEK
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import kotlin.test.assertTrue

/**
 * Tests système de l'incrément 9 (Motivation A) : écran Statistiques, A/B des absences,
 * messages bienveillants. Application complète sur émulateur, base en mémoire, horloge de
 * test. Aujourd'hui : mardi 15 décembre 2026.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class Increment9ScenarioTest {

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
        app.settings.setStatsAbsencesVisible(true)
    }

    @After fun tearDown() {
        scenario?.close()
        db.close()
        app.settings.setStatsAbsencesVisible(true)
    }

    private fun launch() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun waitForText(text: String, substring: Boolean = false) =
        compose.waitUntilAtLeastOneExists(hasText(text, substring = substring), timeoutMillis = 5_000)

    private fun waitForAny(texts: List<String>) = compose.waitUntil(5_000) {
        texts.any { compose.onAllNodes(hasText(it, substring = true)).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun openStats() {
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.onNodeWithText("Statistiques").performClick()
        waitForText("Statistiques")
    }

    private fun done(name: String) = runBlocking {
        repository.createTask(name, Schedule.Fixed(today))
        val occ = repository.observeBetween(today, today).first().first { it.taskName == name }
        assertTrue(repository.markDone(occ.occurrenceId))
    }

    @Test
    fun statistiques_compteurs_top_et_moment_a_venir() {
        done("Balai")
        done("Vaisselle")
        launch()
        openStats()
        compose.waitUntilAtLeastOneExists(hasTestTag(TAG_STATS_TOTAL) and hasText("2"), 5_000)
        waitForText("tâches faites depuis le début")
        compose.onNodeWithTag(TAG_STATS_WEEK).assertExists()
        compose.onNodeWithContentDescription("Cette semaine : 2").assertExists()
        compose.onNodeWithText("Vos tâches les plus faites").performScrollTo()
        waitForText("Balai")
        waitForText("Vaisselle")
        compose.onNodeWithTag(TAG_STATS_MOMENT).performScrollTo()
        waitForText("Encore 18 tâches faites", substring = true)
        // Rien de négatif : ni manquée, ni pourcentage.
        assertTrue(compose.onAllNodes(hasText("manqu", substring = true)).fetchSemanticsNodes().isEmpty())
        assertTrue(compose.onAllNodes(hasText("%", substring = true)).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun statistiques_vides_sans_reproche() {
        launch()
        openStats()
        waitForText("Vos statistiques se rempliront au fil des tâches faites.")
    }

    @Test
    fun ab_absences_hachurees_puis_masquees() {
        runBlocking { repository.addAbsence("Lyon", today.minusDays(1), today) }
        launch()
        openStats()
        compose.waitUntilAtLeastOneExists(hasTestTag(TAG_STATS_ABSENCE), 5_000)
        waitForText("Jours d'absence")
        app.settings.setStatsAbsencesVisible(false)
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasTestTag(TAG_STATS_ABSENCE)).fetchSemanticsNodes().isEmpty()
        }
        assertTrue(compose.onAllNodes(hasText("Jours d'absence")).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun accueil_en_retard_puis_message_apres_une_tache_faite() {
        // Date flexible d'hier non faite : décalée à aujourd'hui (retard).
        runBlocking {
            clock.date = today.minusDays(1)
            repository.createTask("Balai", Schedule.Fixed(today.minusDays(1)))
            clock.date = today
            repository.refreshDay()
        }
        launch()
        waitForText("Bonjour", substring = true)
        waitForAny(Encouragements.LATE.messages)
        compose.onNodeWithText("Balai").performTouchInput { swipeRight() }
        waitForText("« Balai » faite.", substring = true)
        waitForAny(Encouragements.DONE)
    }
}
