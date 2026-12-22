package com.idoz.taskmanager

import android.content.Intent
import android.provider.Settings
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.data.AppDatabase
import com.idoz.taskmanager.data.TaskRepository
import com.idoz.taskmanager.debugtools.DebugSettings
import com.idoz.taskmanager.debugtools.DebugToolsActivity
import com.idoz.taskmanager.notify.DailyReminder
import com.idoz.taskmanager.notify.ReminderStore
import com.idoz.taskmanager.notify.SystemNextAlarm
import com.idoz.taskmanager.notify.SystemReminderAlarm
import com.idoz.taskmanager.ui.badges.TAG_BADGE_POPIN
import com.idoz.taskmanager.ui.home.TAG_FINALE
import com.idoz.taskmanager.ui.home.TAG_HOME_LIST
import com.idoz.taskmanager.variant.VariantHooks
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.fail

/**
 * Fin de journée (palier 8), parcours exact du retour de test du 22 déc. : dans Hokori-debug, tout
 * cocher, « +1 jour » dans les Outils de test, « Ouvrir Hokori », tout cocher de nouveau. Vraie
 * horloge simulée, vraies popins de badge, animations actives.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class FinaleAfterDebugDayTest {

    @get:Rule val notifications = NotificationsAllowed()
    @get:Rule val compose = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<TaskManagerApp>()
    private val clock = VariantHooks.clock(app)
    private lateinit var db: AppDatabase
    private lateinit var repository: TaskRepository
    private var tools: ActivityScenario<DebugToolsActivity>? = null

    @Before fun setUp() {
        DebugSettings(app).clear()
        db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        repository = TaskRepository(db, clock, events = app.notifier)
        app.repository = repository
        app.badgePopins = true
        // Rappel branché sur cette base : celui laissé par un autre scénario lit la sienne, déjà fermée.
        app.reminder = DailyReminder(
            repository = { repository },
            store = ReminderStore(app),
            alarms = VariantHooks.nextAlarm(app, SystemNextAlarm(app)),
            scheduler = VariantHooks.scheduler(app, SystemReminderAlarm(app)),
            notifier = app.notifier,
            now = VariantHooks.now(app),
        )
        setAnimations(1f)
    }

    @After fun tearDown() {
        setAnimations(0f)
        tools?.close()
        DebugSettings(app).clear()
        app.badgePopins = false
        app.settings.setEclatForced(null)
        db.close()
    }

    private fun setAnimations(scale: Float) {
        val key = Settings.Global.ANIMATOR_DURATION_SCALE
        InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("settings put global $key $scale").close()
        val end = System.currentTimeMillis() + 5_000
        while (Settings.Global.getFloat(app.contentResolver, key, 1f) != scale && System.currentTimeMillis() < end) Thread.sleep(50)
    }

    /** Les Outils de test désactivent leurs boutons le temps de l'action précédente : attendre avant de toucher. */
    private fun tap(label: String) {
        compose.waitUntilAtLeastOneExists(hasText(label) and isEnabled(), 10_000)
        compose.onNodeWithText(label).performScrollTo().performClick()
    }

    private fun shown(tag: String) = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    /** Coche [task], ferme les popins de badge, et attend l'animation, image par image. */
    private fun finishDayWith(task: String, day: Int) {
        // Le bandeau du nouveau palier peut repousser la tâche sous le bas de l'écran : la liste ne la crée qu'en défilant.
        compose.waitUntilAtLeastOneExists(hasTestTag(TAG_HOME_LIST), 10_000)
        compose.waitUntil(10_000) {
            runCatching { compose.onNodeWithTag(TAG_HOME_LIST).performScrollToNode(hasText(task)) }.isSuccess
        }
        compose.onNodeWithText(task).performTouchInput { swipeRight() }
        compose.mainClock.autoAdvance = false
        var seen = false
        var popins = 0
        repeat(1_200) {
            compose.mainClock.advanceTimeByFrame()
            when {
                shown(TAG_BADGE_POPIN) -> {
                    popins++
                    compose.mainClock.autoAdvance = true
                    tap("Fermer")
                    compose.waitUntilDoesNotExist(hasTestTag(TAG_BADGE_POPIN), 5_000)
                    compose.mainClock.autoAdvance = false
                }
                shown(TAG_FINALE) -> seen = true
                seen -> {
                    compose.mainClock.autoAdvance = true
                    return
                }
            }
            Thread.sleep(5)
        }
        compose.mainClock.autoAdvance = true
        val unseen = runBlocking { repository.badges.observeUnseen().first() }
        fail(
            "Jour $day : animation vue = $seen ; jour de l'app ${clock.today()}, vue le ${app.settings.finalePlayedOn.value}, " +
                "badges non vus $unseen, popins fermées $popins, palier animé ${app.settings.eclatAnimated.value}",
        )
    }

    @Test
    fun fin_de_journee_a_chaque_plus_un_jour() {
        tools = ActivityScenario.launch(DebugToolsActivity::class.java)
        compose.waitUntilAtLeastOneExists(hasText("Outils de test"), 5_000)
        tap("Palier 8")
        compose.waitUntilAtLeastOneExists(hasText("Palier forcé : 8"), 5_000)
        val names = listOf("Balai", "Poubelles", "Courses", "Lessive")
        names.forEachIndexed { i, name ->
            runBlocking { repository.createTask(name, Schedule.Fixed(clock.today())) }
            tap("Ouvrir Hokori")
            finishDayWith(name, i + 1)
            // Retour aux Outils de test, comme par l'appui long sur l'icône.
            app.startActivity(Intent(app, DebugToolsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            val tomorrow = clock.today().plusDays(1)
            tap("+1 jour")
            val moved = runCatching {
                compose.waitUntil(10_000) { clock.today() == tomorrow && shown(DebugToolsActivity.TAG_MESSAGE) }
            }.isSuccess
            val message = compose.onAllNodes(hasTestTag(DebugToolsActivity.TAG_MESSAGE)).fetchSemanticsNodes()
                .map { it.config.getOrNull(SemanticsProperties.Text) }
            if (!moved || "Erreur" in "$message") fail("Jour ${i + 1}, « +1 jour » : jour de l'app ${clock.today()}, attendu $tomorrow, message $message")
        }
    }
}
