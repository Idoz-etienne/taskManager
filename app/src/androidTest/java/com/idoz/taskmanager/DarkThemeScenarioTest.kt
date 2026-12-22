package com.idoz.taskmanager

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.core.FixedClock
import com.idoz.taskmanager.data.AppDatabase
import com.idoz.taskmanager.data.Appearance
import com.idoz.taskmanager.data.TaskRepository
import com.idoz.taskmanager.ui.settings.TAG_DARK_MODE_SWITCH
import com.idoz.taskmanager.ui.settings.TAG_DARK_MODE_SYSTEM
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Thème sombre (F8, 1.7.0) : Réglages › Mode sombre, l'accueil passe en sombre. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class DarkThemeScenarioTest {

    @get:Rule val notifications = NotificationsAllowed()
    @get:Rule val compose = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<TaskManagerApp>()
    private lateinit var db: AppDatabase
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        app.repository = TaskRepository(db, FixedClock(LocalDate.of(2026, 12, 15)), events = app.notifier)
        app.badgePopins = false
    }

    @After fun tearDown() {
        scenario?.close()
        db.close()
    }

    /** Luminance du fond, sur le bord gauche de l'écran (hors marges de contenu). */
    private fun backgroundLuminance(): Float {
        val pixels = compose.onRoot().captureToImage().toPixelMap()
        return pixels[4, pixels.height / 2].luminance()
    }

    @Test
    fun apparence_sombre_puis_accueil_sombre() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitUntilAtLeastOneExists(hasText("Semaine"), timeoutMillis = 5_000)
        assertTrue(backgroundLuminance() > 0.8f, "accueil clair au départ")

        compose.onNodeWithContentDescription("Menu").performClick()
        compose.onNodeWithText("Réglages").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Mode sombre"), timeoutMillis = 5_000)
        compose.onNodeWithTag(TAG_DARK_MODE_SWITCH).performScrollTo().assertIsOff().performClick().assertIsOn()
        assertEquals(Appearance.DARK, app.settings.appearance.value)

        // Réglé à la main : le lien rend la main au téléphone, puis disparaît.
        compose.onNodeWithTag(TAG_DARK_MODE_SYSTEM).performScrollTo().performClick()
        compose.waitUntil(5_000) { app.settings.appearance.value == Appearance.SYSTEM }
        compose.waitUntilDoesNotExist(hasTestTag(TAG_DARK_MODE_SYSTEM), timeoutMillis = 5_000)
        app.settings.setAppearance(Appearance.LIGHT)
        compose.waitForIdle()
        compose.onNodeWithTag(TAG_DARK_MODE_SWITCH).performScrollTo().performClick().assertIsOn()

        compose.onNodeWithText("‹ Retour").performScrollTo().performClick()
        compose.waitUntilAtLeastOneExists(hasText("Semaine"), timeoutMillis = 5_000)
        compose.waitForIdle()
        assertTrue(backgroundLuminance() < 0.1f, "accueil sombre")
    }
}
