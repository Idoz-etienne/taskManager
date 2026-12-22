package com.idoz.taskmanager

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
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
import com.idoz.taskmanager.ui.home.TAG_DONE_TODAY
import com.idoz.taskmanager.ui.home.TAG_HOME_LIST
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalTime

/** « Tout est fait pour aujourd'hui » (1.9.0), pour tous, éclat ou non. Horloge : mardi 15 déc. 2026, 9 h 12. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class AllDoneScenarioTest {

    @get:Rule val notifications = NotificationsAllowed()
    @get:Rule val compose = createEmptyComposeRule()

    private val today = LocalDate.of(2026, 12, 15)
    private val app = ApplicationProvider.getApplicationContext<TaskManagerApp>()
    private lateinit var db: AppDatabase
    private lateinit var repository: TaskRepository
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        repository = TaskRepository(db, FixedClock(today, LocalTime.of(9, 12)), events = app.notifier)
        app.repository = repository
        app.badgePopins = false
    }

    @After fun tearDown() {
        scenario?.close()
        db.close()
    }

    private fun waitForText(text: String) = compose.waitUntilAtLeastOneExists(hasText(text), timeoutMillis = 5_000)

    @Test
    fun derniere_tache_cochee_la_carte_remplace_la_liste() {
        runBlocking {
            repository.createTask("Arroser", Schedule.Fixed(today))
            repository.createTask("Balai", Schedule.Fixed(today))
        }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitForText("Arroser")
        compose.onNodeWithText("Arroser").performTouchInput { swipeRight() }
        compose.waitUntilDoesNotExist(hasText("Arroser"), timeoutMillis = 5_000)
        compose.onNodeWithTag(TAG_ALL_DONE).assertDoesNotExist() // il reste « Balai »
        compose.onNodeWithText("Balai").performTouchInput { swipeRight() }
        compose.waitUntilAtLeastOneExists(hasTestTag(TAG_ALL_DONE), timeoutMillis = 5_000)
        waitForText("Profitez de la suite de votre journée.")
        compose.onNodeWithText("À faire aujourd'hui").assertDoesNotExist()
        // Sous la carte : les tâches faites, avec l'heure.
        compose.onNodeWithTag(TAG_HOME_LIST).performScrollToNode(hasText("Balai"))
        compose.onNodeWithText("Balai").assertIsDisplayed()
        compose.waitUntilAtLeastOneExists(hasTestTag(TAG_DONE_TODAY), timeoutMillis = 5_000)
        waitForText("Faite à 9 h 12")
    }

    /** Un créneau qui a encore du temps ne retient pas le message ; il reste proposé dessous. */
    @Test
    fun creneau_en_cours_reste_propose_sous_la_carte() {
        runBlocking {
            repository.createTask("Arroser", Schedule.Fixed(today))
            repository.createTask("Vitres", Schedule.Slot(today, today.plusDays(4)))
            repository.markDone(repository.todayItems().first { it.taskName == "Arroser" }.occurrenceId)
        }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitUntilAtLeastOneExists(hasTestTag(TAG_ALL_DONE), timeoutMillis = 5_000)
        compose.onNodeWithTag(TAG_HOME_LIST).performScrollToNode(hasText("Vitres"))
        waitForText("Créneaux en cours")
    }
}
