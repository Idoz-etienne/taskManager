package com.idoz.taskmanager

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.core.FixedClock
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.data.AppDatabase
import com.idoz.taskmanager.data.TaskRepository
import com.idoz.taskmanager.ui.home.TAG_ALL_DONE
import com.idoz.taskmanager.ui.home.TAG_SPARKS
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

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
    private val app = ApplicationProvider.getApplicationContext<TaskManagerApp>()
    private lateinit var db: AppDatabase
    private lateinit var repository: TaskRepository
    private var scenario: ActivityScenario<MainActivity>? = null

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

    /** Palier forcé, déjà annoncé et animé : l'accueil s'ouvre dans son état stable. */
    private fun launchAt(palier: Int) {
        app.settings.setEclatForced(palier)
        app.settings.setEclatAnnounced(palier)
        app.settings.setEclatAnimated(palier)
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun waitForTag(tag: String) = compose.waitUntilAtLeastOneExists(hasTestTag(tag), timeoutMillis = 5_000)

    private fun waitForText(text: String) = compose.waitUntilAtLeastOneExists(hasText(text), timeoutMillis = 5_000)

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
}
