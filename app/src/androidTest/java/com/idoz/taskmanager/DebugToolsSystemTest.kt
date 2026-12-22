package com.idoz.taskmanager

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.data.AppDatabase
import com.idoz.taskmanager.data.TaskRepository
import com.idoz.taskmanager.debugtools.DebugSettings
import com.idoz.taskmanager.debugtools.DebugToolsActivity
import com.idoz.taskmanager.notify.DailyReminder
import com.idoz.taskmanager.notify.Notifier
import com.idoz.taskmanager.notify.ReminderStore
import com.idoz.taskmanager.notify.SystemNextAlarm
import com.idoz.taskmanager.notify.SystemReminderAlarm
import com.idoz.taskmanager.ui.longLabel
import com.idoz.taskmanager.variant.VariantHooks
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Menu « Outils de test » (variante debug) sur émulateur : branchement réel de la variante
 * debug (horloge, alarme et rappel passent par `VariantHooks`), vraies notifications et
 * vraies alarmes Android. La date de départ est la vraie date du jour.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class DebugToolsSystemTest {

    @get:Rule val notifications = NotificationsAllowed()
    @get:Rule val compose = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<TaskManagerApp>()
    private val manager = app.getSystemService(NotificationManager::class.java)
    private val settings = DebugSettings(app)
    private val clock = VariantHooks.clock(app)
    private lateinit var db: AppDatabase
    private lateinit var repository: TaskRepository
    private var scenario: ActivityScenario<DebugToolsActivity>? = null

    @Before fun setUp() {
        settings.clear()
        manager.cancelAll()
        waitUntil { manager.activeNotifications.isEmpty() }
        app.getSharedPreferences(REMINDER_PREFS, Context.MODE_PRIVATE).edit().clear().commit()
        db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        repository = TaskRepository(db, clock, events = app.notifier)
        app.repository = repository
        app.badgePopins = false // incrément 11 : pas de popin de badges dans ces scénarios
        // Branchement identique à celui de l'APK debug (voir TaskManagerApp), base en mémoire.
        app.reminder = DailyReminder(
            repository = { repository },
            store = ReminderStore(app),
            alarms = VariantHooks.nextAlarm(app, SystemNextAlarm(app)),
            scheduler = VariantHooks.scheduler(app, SystemReminderAlarm(app)),
            notifier = app.notifier,
            now = VariantHooks.now(app),
        )
    }

    @After fun tearDown() {
        scenario?.close()
        settings.clear()
        SystemReminderAlarm.pendingIntent(app, PendingIntent.FLAG_NO_CREATE)?.cancel()
        app.getSharedPreferences(REMINDER_PREFS, Context.MODE_PRIVATE).edit().clear().commit()
        manager.cancelAll()
        db.close()
    }

    private fun launch() {
        scenario = ActivityScenario.launch(DebugToolsActivity::class.java)
        compose.waitUntilAtLeastOneExists(hasText("Outils de test"), timeoutMillis = 5_000)
    }

    private fun click(label: String) {
        compose.onNodeWithText(label).performScrollTo().performClick()
    }

    private fun waitForMessage(text: String) {
        compose.waitUntil(5_000) {
            runCatching { compose.onNodeWithTag(DebugToolsActivity.TAG_MESSAGE).assertTextEquals(text) }.isSuccess
        }
    }

    private fun waitForNotification(channel: String, timeoutMs: Long = 10_000): Notification {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
        // Depuis 0.7.0, le canal du rappel porte le résumé ET une notification par tâche :
        // on attend le résumé (REMINDER_ID), sinon le résultat dépend de l'ordre d'affichage.
            manager.activeNotifications.firstOrNull {
                it.notification.channelId == channel && (channel != Notifier.CHANNEL_REMINDER || it.id == Notifier.REMINDER_ID)
            }?.let { return it.notification }
            Thread.sleep(100)
        }
        fail("Aucune notification sur le canal $channel")
    }

    private fun waitUntil(timeoutMs: Long = 10_000, condition: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            if (condition()) return
            Thread.sleep(100)
        }
        fail("Condition non atteinte")
    }

    private val Notification.title get() = extras.getCharSequence(Notification.EXTRA_TITLE).toString()

    private fun occurrence(name: String) = runBlocking {
        val today = clock.today()
        repository.observeBetween(today.minusDays(30), today.plusDays(30)).first().single { it.taskName == name }
    }

    @Test
    fun demo_plus_un_jour_decalage_notifie_puis_deja_faite() {
        val start = clock.today()
        runBlocking { repository.createTask("Arroser", Schedule.Fixed(start)) }
        app.settings.setFinalePlayedOn(start.plusDays(1)) // ce jour a déjà été simulé et fêté
        launch()

        click("+1 jour")
        waitForMessage("Date de l'app avancée d'un jour.")
        assertEquals(null, app.settings.finalePlayedOn.value) // la fin de journée peut être rejouée
        // Journée de l'app (et non date du calendrier) : entre 0 h et 4 h réels, elles diffèrent.
        compose.onNodeWithTag(DebugToolsActivity.TAG_APP_DAY).assertTextContains(start.plusDays(1).longLabel(), substring = true)
        compose.onNodeWithTag(DebugToolsActivity.TAG_DATE).assertTextContains("J+1", substring = true)
        assertEquals(start.plusDays(1), clock.today())

        // Vraie notification de décalage, vrai bouton « Déjà faite ».
        val shift = waitForNotification(Notifier.CHANNEL_SHIFT)
        assertEquals("« Arroser » décalée", shift.title)
        val action = shift.actions.single { it.title.toString() == "Déjà faite" }
        assertEquals("Déjà faite", action.title.toString())
        action.actionIntent.send()
        waitUntil { occurrence("Arroser").status == OccurrenceStatus.DONE }
        assertEquals(start, occurrence("Arroser").date) // faite à sa date d'origine

        click("Date réelle")
        waitForMessage("Retour à la date réelle.")
        assertEquals(start, clock.today())
    }

    @Test
    fun envoyer_le_rappel_maintenant() {
        launch()
        click("Envoyer le rappel maintenant")
        waitForMessage("Aucune tâche aujourd'hui : pas de rappel (comportement normal).")

        runBlocking { repository.createTask("Balai", Schedule.Fixed(clock.today())) }
        click("Envoyer le rappel maintenant")
        waitForMessage("Rappel envoyé (1 tâche).")
        assertEquals("1 tâche aujourd'hui", waitForNotification(Notifier.CHANNEL_REMINDER).title)
    }

    @Test
    fun renvoyer_la_notification_de_decalage() {
        runBlocking { repository.createTask("Arroser", Schedule.Fixed(clock.today())) }
        launch()
        click("Renvoyer les notifications de décalage")
        waitForMessage(
            "Aucune date flexible décalée à faire aujourd'hui. Créez une date flexible " +
                "pour aujourd'hui sans la faire, puis « +1 jour ».",
        )
        click("+1 jour")
        waitForNotification(Notifier.CHANNEL_SHIFT)
        manager.cancelAll()
        waitUntil { manager.activeNotifications.isEmpty() }

        click("Renvoyer les notifications de décalage")
        waitForMessage("1 notification de décalage envoyée.")
        assertEquals("« Arroser » décalée", waitForNotification(Notifier.CHANNEL_SHIFT).title)
    }

    @Test
    fun reveil_dans_2_min_programme_une_vraie_alarme() {
        launch()
        // Un réveil avant 4 h est ignoré (0.7.0) : lancé la nuit en heure réelle, le test échouait.
        // On place d'abord l'app à 9 h 29.
        click("9 h 29")
        click("Réveil dans 2 min")
        waitForMessage(
            "Réveil simulé dans 2 min environ, rappel du jour réarmé : il part à cette heure " +
                "si une tâche est à faire (ne fermez pas l'app de force).",
        )
        val planned = assertNotNull(ReminderStore(app).planned)
        val now = VariantHooks.now(app)()
        assertTrue(planned.isAfter(now) && !planned.isAfter(now.plusMinutes(2)), "passage prévu : $planned")
        assertNotNull(SystemReminderAlarm.pendingIntent(app, PendingIntent.FLAG_NO_CREATE), "alarme Android posée")
        compose.onNodeWithTag(DebugToolsActivity.TAG_PLANNED).assertTextContains("à", substring = true)
    }

    @Test
    fun le_menu_s_ouvre_par_un_raccourci_et_n_ajoute_pas_d_icone() {
        val shortcuts = app.getSystemService(ShortcutManager::class.java)
        // Raccourcis du manifeste lus par Android à l'installation, de façon asynchrone.
        waitUntil { shortcuts.manifestShortcuts.any { it.id == "debug_tools" } }
        val shortcut = shortcuts.manifestShortcuts.single { it.id == "debug_tools" }
        assertEquals("Outils de test", shortcut.shortLabel.toString())
        assertEquals(DebugToolsActivity::class.java.name, shortcut.intent!!.component!!.className)
        // Paquet .debug depuis la 1.0.0 : un raccourci vers l'ancien paquet n'ouvrait plus rien.
        assertEquals(app.packageName, shortcut.intent!!.component!!.packageName)
        assertNotNull(app.packageManager.resolveActivity(shortcut.intent!!, 0), "raccourci ouvrable")
        // Une seule icône Hokori dans le lanceur.
        val launchers = app.packageManager.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(app.packageName),
            0,
        )
        assertEquals(listOf(MainActivity::class.java.name), launchers.map { it.activityInfo.name })
    }

    private companion object {
        const val REMINDER_PREFS = "reminder" // préférences de ReminderStore(app)
    }
}
