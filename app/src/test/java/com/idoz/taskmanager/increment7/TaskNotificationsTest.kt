package com.idoz.taskmanager.increment7

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.DEMO_DAY
import com.idoz.taskmanager.TaskManagerApp
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.notify.DailyReminder
import com.idoz.taskmanager.notify.Notifier
import com.idoz.taskmanager.notify.ReminderStore
import com.idoz.taskmanager.notify.TaskActionReceiver
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Notifications groupées par tâche avec Fait / Décaler (US-44), plus de notification de
 * conflit (US-40), rappel à la frontière de 4 h (US-38). Vrai gestionnaire de notifications
 * (Robolectric) et vrais récepteurs des boutons.
 */
@RunWith(AndroidJUnit4::class)
class TaskNotificationsTest {

    private val app = ApplicationProvider.getApplicationContext<TaskManagerApp>()
    private var now: LocalDateTime = DEMO_DAY.atTime(6, 0)
    private val notifier: Notifier = Notifier(app) { env.repository.today() }
    private val env: TestEnv = TestEnv(events = notifier)
    private val store = ReminderStore(app, "reminder-inc7-test")
    private val scheduled = mutableListOf<LocalDateTime>()
    private val reminder = DailyReminder(
        repository = { env.repository },
        store = store,
        alarms = { null },
        scheduler = { scheduled += it },
        notifier = notifier,
        now = { now },
    )
    private val manager = app.getSystemService(NotificationManager::class.java)

    @Before fun setUp() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        notifier.createChannels()
        app.repository = env.repository // les récepteurs des boutons passent par l'app
    }

    @After fun tearDown() {
        app.getSharedPreferences("reminder-inc7-test", Context.MODE_PRIVATE).edit().clear().commit()
        manager.cancelAll()
        env.close()
    }

    private fun day(n: Int) = LocalDate.of(2026, 12, n)

    private fun syncAt(at: LocalDateTime) = runBlocking {
        now = at
        env.clock.date = at.toLocalDate()
        env.clock.time = at.toLocalTime()
        reminder.sync()
    }

    private fun active(): List<Notification> = shadowOf(manager).allNotifications
    private fun taskNotification(name: String): Notification? = active().firstOrNull { it.title == name || it.title == "« $name » décalée" }
    private val Notification.title get() = extras.getCharSequence(NotificationCompat.EXTRA_TITLE).toString()
    private val Notification.text get() = extras.getCharSequence(NotificationCompat.EXTRA_TEXT).toString()
    private fun Notification.actionTitles() = actions?.map { it.title.toString() }.orEmpty()

    private fun press(n: Notification, label: String) {
        val action = n.actions.single { it.title.toString() == label }
        // Le PendingIntent vise TaskActionReceiver / AlreadyDoneReceiver : on rejoue son intention.
        val intent: Intent = shadowOf(action.actionIntent).savedIntent
        val receiver = Class.forName(intent.component!!.className).getDeclaredConstructor().newInstance() as android.content.BroadcastReceiver
        receiver.onReceive(app, intent)
    }

    private fun waitUntil(condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < end) {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            if (condition()) return
            Thread.sleep(20)
        }
        fail("Condition non atteinte")
    }

    private fun status(name: String) = runBlocking {
        env.repository.observeBetween(day(1), day(31)).first().single { it.taskName == name }
    }

    @Test
    fun `rappel - un resume et une notification par tache, avec leurs boutons`() = runBlocking<Unit> {
        env.repository.createTask("Arroser", Schedule.Fixed(DEMO_DAY))
        env.repository.createTask("Loyer", Schedule.Fixed(DEMO_DAY), firm = true)
        env.repository.createTask("Balai", Schedule.Slot(day(14), day(20)))
        syncAt(DEMO_DAY.atTime(6, 0))
        syncAt(DEMO_DAY.atTime(9, 30))

        val summary = assertNotNull(shadowOf(manager).getNotification(Notifier.REMINDER_ID))
        assertEquals("3 tâches aujourd'hui", summary.title)
        assertEquals(Notifier.GROUP_TODAY, summary.group)
        assertEquals(4, active().size)
        assertEquals(listOf("Fait", "Décaler"), taskNotification("Arroser")!!.actionTitles())
        assertEquals(listOf("Fait"), taskNotification("Loyer")!!.actionTitles()) // date ferme : pas de Décaler
        val balai = taskNotification("Balai")!!
        assertEquals(listOf("Fait"), balai.actionTitles()) // créneau : pas de Décaler
        assertEquals("Il vous reste 6 j", balai.text)
        assertTrue(active().all { it.group == Notifier.GROUP_TODAY })
    }

    @Test
    fun `bouton Fait - tache faite, sa notification disparait`() = runBlocking<Unit> {
        env.repository.createTask("Arroser", Schedule.Fixed(DEMO_DAY))
        env.repository.createTask("Balai", Schedule.Fixed(DEMO_DAY))
        syncAt(DEMO_DAY.atTime(6, 0)) // rappel programmé à 9 h 30
        syncAt(DEMO_DAY.atTime(9, 30))
        press(taskNotification("Arroser")!!, "Fait")
        waitUntil { status("Arroser").status == OccurrenceStatus.DONE }
        waitUntil { taskNotification("Arroser") == null }
        assertNotNull(taskNotification("Balai"))
        assertNotNull(shadowOf(manager).getNotification(Notifier.REMINDER_ID))
    }

    @Test
    fun `bouton Decaler - reportee au lendemain, notification retiree`() = runBlocking<Unit> {
        env.repository.createTask("Arroser", Schedule.Fixed(DEMO_DAY))
        syncAt(DEMO_DAY.atTime(6, 0)) // rappel programmé à 9 h 30
        syncAt(DEMO_DAY.atTime(9, 30))
        press(taskNotification("Arroser")!!, "Décaler")
        waitUntil { status("Arroser").date == day(16) }
        assertEquals(1, status("Arroser").shifts)
        waitUntil { taskNotification("Arroser") == null }
        // Plus aucune tâche notifiée : le résumé part aussi. Le récepteur est asynchrone
        // (goAsync) : le résumé est retiré juste après la notification de la tâche, on l'attend.
        waitUntil { shadowOf(manager).getNotification(Notifier.REMINDER_ID) == null }
    }

    @Test
    fun `bouton Fait a 1 h du matin - compte pour la veille`() = runBlocking<Unit> {
        env.repository.createTask("Vaisselle", Schedule.Fixed(DEMO_DAY))
        syncAt(DEMO_DAY.atTime(6, 0)) // rappel programmé à 9 h 30
        syncAt(DEMO_DAY.atTime(9, 30))
        val n = taskNotification("Vaisselle")!!
        syncAt(day(16).atTime(1, 0)) // toujours mardi pour l'app : rien ne bouge
        assertEquals(0, status("Vaisselle").shifts)
        press(n, "Fait")
        waitUntil { status("Vaisselle").status == OccurrenceStatus.DONE }
        assertEquals(DEMO_DAY, status("Vaisselle").date)
    }

    @Test
    fun `decalage automatique a 4 h - notification de la tache avec Fait, Decaler, Deja faite`() = runBlocking<Unit> {
        env.repository.createTask("Arroser", Schedule.Fixed(DEMO_DAY))
        syncAt(DEMO_DAY.atTime(6, 0)) // rappel programmé à 9 h 30
        syncAt(DEMO_DAY.atTime(9, 30))
        syncAt(day(16).atTime(3, 59))
        assertEquals(0, status("Arroser").shifts)
        syncAt(day(16).atTime(4, 0))
        val n = assertNotNull(taskNotification("Arroser"))
        assertEquals("« Arroser » décalée", n.title)
        assertEquals(Notifier.CHANNEL_SHIFT, n.channelId)
        assertEquals(listOf("Fait", "Décaler", "Déjà faite"), n.actionTitles())
    }

    @Test
    fun `rappel du lendemain programme apres 4 h, pas de second rappel dans la nuit`() {
        syncAt(DEMO_DAY.atTime(6, 0)) // rappel programmé à 9 h 30
        syncAt(DEMO_DAY.atTime(9, 30))
        assertEquals(DEMO_DAY, store.lastHandledDay)
        syncAt(day(16).atTime(1, 0))
        assertEquals(DEMO_DAY, store.lastHandledDay)
        assertEquals(day(16).atTime(9, 30), scheduled.last())
        syncAt(day(16).atTime(9, 30))
        assertEquals(day(16), store.lastHandledDay)
    }

    @Test
    fun `conflit d'absence - aucune notification`() = runBlocking<Unit> {
        env.repository.createTask("Relevé", Schedule.Fixed(day(22)), firm = true)
        env.repository.addAbsence("Vacances", day(21), day(27))
        assertEquals(1, env.repository.observePendingCount().first())
        assertTrue(active().isEmpty())
    }

    @Test
    fun `canal des conflits supprime`() {
        // Le canal « Absences » (conflits) n'existe plus après la 0.7.0.
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            assertNull(manager.getNotificationChannel(Notifier.CHANNEL_ABSENCE))
            assertNotNull(manager.getNotificationChannel(Notifier.CHANNEL_REMINDER))
        }
        assertEquals(LocalTime.of(4, 0), com.idoz.taskmanager.core.AppDay.START)
    }
}
