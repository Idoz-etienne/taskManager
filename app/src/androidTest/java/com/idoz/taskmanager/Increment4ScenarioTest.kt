package com.idoz.taskmanager

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.service.notification.StatusBarNotification
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.core.FixedClock
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.data.AppDatabase
import com.idoz.taskmanager.data.TaskRepository
import com.idoz.taskmanager.notify.DailyReminder
import com.idoz.taskmanager.notify.Notifier
import com.idoz.taskmanager.notify.ReminderReceiver
import com.idoz.taskmanager.notify.ReminderStore
import com.idoz.taskmanager.notify.SystemReminderAlarm
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Tests système de l'incrément 4 (notifications) : application complète sur émulateur, vrais
 * gestionnaires de notifications et d'alarmes d'Android. L'heure du rappel et l'alarme du
 * réveil sont simulées (horloge de test) ; un test laisse une vraie alarme se déclencher.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class Increment4ScenarioTest {

    @get:Rule val notifications = NotificationsAllowed()
    @get:Rule val compose = createEmptyComposeRule()

    private val today = LocalDate.of(2026, 12, 15) // mardi
    private val clock = FixedClock(today)
    private val app = ApplicationProvider.getApplicationContext<TaskManagerApp>()
    private val manager = app.getSystemService(NotificationManager::class.java)
    private lateinit var db: AppDatabase
    private lateinit var repository: TaskRepository
    private lateinit var store: ReminderStore
    private var now: LocalDateTime = today.atTime(6, 0)
    private var nextAlarm: LocalDateTime? = null
    private val scheduled = mutableListOf<LocalDateTime>()
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before fun setUp() {
        manager.cancelAll()
        waitUntil { manager.activeNotifications.isEmpty() } // retrait asynchrone
        app.getSharedPreferences(STORE, Context.MODE_PRIVATE).edit().clear().commit()
        db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        repository = TaskRepository(db, clock, events = app.notifier)
        app.repository = repository
        store = ReminderStore(app, STORE)
        app.reminder = DailyReminder(
            repository = { repository },
            store = store,
            alarms = { nextAlarm },
            scheduler = { at ->
                scheduled += at
                SystemReminderAlarm(app).scheduleAt(at) // vraie alarme Android (lointaine : 2026)
            },
            notifier = app.notifier,
            now = { now },
        )
    }

    @After fun tearDown() {
        scenario?.close()
        SystemReminderAlarm.pendingIntent(app, PendingIntent.FLAG_NO_CREATE)?.cancel()
        manager.cancelAll()
        db.close()
    }

    private fun day(n: Int) = LocalDate.of(2026, 12, n)

    private fun launch() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun syncAt(at: LocalDateTime) = runBlocking {
        now = at
        clock.date = at.toLocalDate()
        app.reminder.sync()
    }

    private fun reopenOn(date: LocalDate) {
        clock.date = date
        now = date.atTime(8, 0)
        scenario!!.moveToState(Lifecycle.State.CREATED)
        scenario!!.moveToState(Lifecycle.State.RESUMED)
    }

    private fun active(channel: String): List<StatusBarNotification> =
        manager.activeNotifications.filter { it.notification.channelId == channel }

    /**
     * Première notification du canal qui vérifie [matching]. Depuis la 0.7.0, le rappel publie un
     * résumé puis une notification par tâche, dans un ordre que le système ne garantit pas.
     */
    private fun waitForNotification(
        channel: String,
        timeoutMs: Long = 10_000,
        matching: (Notification) -> Boolean = { true },
    ): Notification {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            active(channel).map { it.notification }.firstOrNull(matching)?.let { return it }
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
    private val Notification.text get() = extras.getCharSequence(Notification.EXTRA_TEXT).toString()

    private fun waitForText(text: String, substring: Boolean = false) =
        compose.waitUntilAtLeastOneExists(hasText(text, substring = substring), timeoutMillis = 5_000)

    private fun state(value: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value)

    private fun waitForStickers(name: String, status: String, n: Int) = compose.waitUntil(5_000) {
        compose.onAllNodes(hasContentDescription(name) and state(status), useUnmergedTree = true)
            .fetchSemanticsNodes().size == n
    }

    @Test
    fun demo_rappel_un_jour_avec_tache_aucun_un_jour_sans() {
        runBlocking { repository.createTask("Payer le loyer", Schedule.Fixed(today), firm = true) }

        // 6 h : rien encore, passage programmé à 9 h 30 (pas d'alarme du réveil).
        syncAt(today.atTime(6, 0))
        assertEquals(today.atTime(9, 30), scheduled.last())
        waitUntil { active(Notifier.CHANNEL_REMINDER).isEmpty() }

        // 9 h 30 : rappel avec la tâche du jour (US-23), prochain passage demain 9 h 30.
        syncAt(today.atTime(9, 30))
        val reminder = waitForNotification(Notifier.CHANNEL_REMINDER)
        assertEquals("1 tâche aujourd'hui", reminder.title)
        assertEquals("Payer le loyer", reminder.text)
        assertEquals(day(16).atTime(9, 30), scheduled.last())
        assertNotNull(SystemReminderAlarm.pendingIntent(app, PendingIntent.FLAG_NO_CREATE))

        // Mercredi, aucune tâche (le loyer, date ferme, est manqué) : aucun rappel.
        syncAt(day(16).atTime(9, 30))
        // Android applique les retraits de notification de façon asynchrone (visible sur API 30).
        waitUntil { active(Notifier.CHANNEL_REMINDER).isEmpty() }
        assertEquals(day(16), store.lastHandledDay)
    }

    @Test
    fun rappel_a_l_heure_de_l_alarme_du_reveil() {
        runBlocking { repository.createTask("Balai", Schedule.Fixed(day(16))) }
        // Mardi 10 h, le jour est passé ; le réveil sonne demain à 7 h 15 (US-24).
        nextAlarm = day(16).atTime(7, 15)
        syncAt(today.atTime(10, 0))
        assertEquals(day(16).atTime(7, 15), scheduled.last())
        assertEquals(day(16).atTime(7, 15), store.planned)

        // Le réveil sonne : la prochaine alarme devient celle de jeudi ; le rappel part.
        nextAlarm = day(17).atTime(7, 15)
        syncAt(day(16).atTime(7, 15))
        assertEquals("Balai", waitForNotification(Notifier.CHANNEL_REMINDER).text)
        assertEquals(day(17).atTime(7, 15), scheduled.last())
    }

    @Test
    fun une_vraie_alarme_declenche_le_rappel() {
        runBlocking { repository.createTask("Balai", Schedule.Fixed(today)) }
        // Le passage de 9 h 30 était prévu ; l'alarme Android se déclenche (dans 2 s, heure réelle).
        now = today.atTime(9, 30)
        store.planned = today.atTime(9, 30)
        SystemReminderAlarm(app).scheduleAt(LocalDateTime.now().plusSeconds(2))
        // Notification de la tâche (le résumé « À faire aujourd'hui » peut arriver avant ou après).
        waitForNotification(Notifier.CHANNEL_REMINDER, timeoutMs = 30_000) { it.text == "Balai" }
        waitUntil { store.lastHandledDay == today }
    }

    @Test
    fun le_rappel_est_reprogramme_au_redemarrage_et_aux_changements_d_alarme() {
        // Le récepteur est déclaré pour le redémarrage, la mise à jour de l'app, l'heure et le réveil.
        val pm = app.packageManager
        listOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            "android.app.action.NEXT_ALARM_CLOCK_CHANGED",
        ).forEach { action ->
            val receivers = pm.queryBroadcastReceivers(Intent(action).setPackage(app.packageName), 0)
            assertTrue(
                receivers.any { it.activityInfo.name == ReminderReceiver::class.java.name },
                "Récepteur absent pour $action",
            )
        }
        // Un événement reçu par le récepteur (même traitement pour tous) reprogramme le rappel.
        // Les diffusions système sont protégées : on passe par l'action interne du récepteur.
        SystemReminderAlarm.pendingIntent(app, PendingIntent.FLAG_NO_CREATE)?.cancel()
        now = today.atTime(6, 0)
        app.sendBroadcast(Intent(app, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_FIRE))
        waitUntil { store.planned == today.atTime(9, 30) }
        assertNotNull(SystemReminderAlarm.pendingIntent(app, PendingIntent.FLAG_NO_CREATE))
    }

    @Test
    fun demo_decalage_notifie_puis_deja_faite() {
        runBlocking { repository.createTask("Arroser", Schedule.Fixed(today)) }
        launch()
        waitForStickers("Arroser", "à faire", 1)

        // Mercredi : la date flexible glisse ; une notification l'annonce (US-25).
        reopenOn(day(16))
        val shift = waitForNotification(Notifier.CHANNEL_SHIFT)
        assertEquals("« Arroser » décalée", shift.title)
        assertTrue(shift.text.contains("reportée à aujourd'hui"), shift.text)
        waitForStickers("Arroser", "décalée", 1)

        // « Déjà faite » : faite mardi, le fantôme redevient une gommette verte.
        val action = shift.actions.single { it.title.toString() == "Déjà faite" }
        assertEquals("Déjà faite", action.title.toString())
        action.actionIntent.send()
        waitForStickers("Arroser", "faite", 1)
        waitForStickers("Arroser", "décalée", 0)
        waitForText("Rien de prévu aujourd'hui", substring = true)
        waitUntil { active(Notifier.CHANNEL_SHIFT).isEmpty() }
    }

    @Test
    fun cocher_dans_l_app_retire_la_notification_de_decalage() {
        runBlocking { repository.createTask("Arroser", Schedule.Fixed(today)) }
        clock.date = day(16)
        now = day(16).atTime(8, 0)
        launch()
        waitForNotification(Notifier.CHANNEL_SHIFT)
        waitForText("Décalée du", substring = true)
        runBlocking { repository.markDone(repository.todayItems().single().occurrenceId) }
        waitUntil { active(Notifier.CHANNEL_SHIFT).isEmpty() }
    }

    @Test
    fun appui_sur_le_rappel_ouvre_la_liste_du_jour() {
        runBlocking { repository.createTask("Balai", Schedule.Fixed(today)) }
        launch()
        // L'utilisateur est ailleurs dans l'app : Mes tâches.
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.onNodeWithText("Tâches").performClick() // entrée du menu (titre de l'écran : « Mes tâches »)
        waitForText("Rechercher")

        syncAt(today.atTime(9, 30))
        waitForNotification(Notifier.CHANNEL_REMINDER).contentIntent.send()

        // Accueil, semaine du jour, liste « À faire aujourd'hui » avec la tâche.
        waitForText("À faire aujourd'hui")
        compose.waitUntilDoesNotExist(hasText("Rechercher"), 5_000)
        waitForStickers("Balai", "à faire", 1)
    }

    private companion object {
        const val STORE = "reminder-systeme"
    }
}
