package com.idoz.taskmanager

import android.app.NotificationManager
import android.content.Intent
import android.content.pm.ShortcutManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.core.FixedClock
import com.idoz.taskmanager.data.AppDatabase
import com.idoz.taskmanager.data.TaskRepository
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Raccourcis du lanceur (lot B, B12, validés le 22 déc.) : appui long sur l'icône › Mes tâches,
 * Nouvelle tâche, Nouvelle absence. Aujourd'hui : mardi 15 décembre 2026.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class ShortcutsSystemTest {

    @get:Rule val notifications = NotificationsAllowed()
    @get:Rule val compose = createEmptyComposeRule()

    private val today = LocalDate.of(2026, 12, 15)
    private val app = ApplicationProvider.getApplicationContext<TaskManagerApp>()
    private lateinit var db: AppDatabase
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        app.repository = TaskRepository(db, FixedClock(today), events = app.notifier)
        app.badgePopins = false
        app.getSystemService(NotificationManager::class.java).cancelAll()
    }

    @After fun tearDown() {
        scenario?.close()
        db.close()
    }

    private fun launch(action: String) {
        val intent = Intent(app, MainActivity::class.java).setAction(action)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        scenario = ActivityScenario.launch(intent)
    }

    private fun waitForText(text: String) = compose.waitUntilAtLeastOneExists(hasText(text), timeoutMillis = 5_000)

    @Test
    fun les_trois_raccourcis_sont_declares_dans_l_ordre() {
        val shortcuts = app.getSystemService(ShortcutManager::class.java)
        // Raccourcis du manifeste lus par Android à l'installation, de façon asynchrone.
        waitUntil { shortcuts.manifestShortcuts.any { it.id == "new_absence" } }
        val declared = shortcuts.manifestShortcuts.filter { it.id != "debug_tools" }.sortedBy { it.rank }
        assertEquals(listOf("tasks", "new_task", "new_absence"), declared.map { it.id })
        assertEquals(listOf("Mes tâches", "Nouvelle tâche", "Nouvelle absence"), declared.map { it.shortLabel.toString() })
        declared.forEach {
            assertEquals(MainActivity::class.java.name, it.intent!!.component!!.className)
            assertEquals(app.packageName, it.intent!!.component!!.packageName)
        }
    }

    @Test
    fun raccourci_mes_taches_ouvre_la_liste() {
        launch(MainActivity.ACTION_OPEN_TASKS)
        waitForText("Mes tâches")
        waitForText("Aucune tâche pour l'instant.")
    }

    @Test
    fun raccourci_nouvelle_tache_ouvre_le_formulaire() {
        launch(MainActivity.ACTION_NEW_TASK)
        waitForText("Nom de la tâche")
        waitForText("Nouvelle tâche")
    }

    @Test
    fun raccourci_nouvelle_absence_ouvre_la_saisie() {
        launch(MainActivity.ACTION_NEW_ABSENCE)
        waitForText("Nouvelle absence")
        waitForText("Nom (facultatif)")
    }

    private fun waitUntil(condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (!condition()) {
            assertTrue(System.currentTimeMillis() < end, "condition non remplie en 10 s")
            Thread.sleep(200)
        }
    }
}
