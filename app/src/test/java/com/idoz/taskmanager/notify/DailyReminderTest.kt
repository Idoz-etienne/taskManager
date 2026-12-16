package com.idoz.taskmanager.notify

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.DEMO_DAY
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.core.Schedule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Rappel quotidien et notifications de décalage (US-23, US-24, US-25), avec le vrai
 * gestionnaire de notifications et d'alarmes d'Android (simulé par Robolectric).
 */
@RunWith(AndroidJUnit4::class)
class DailyReminderTest {

    private val context: Application = ApplicationProvider.getApplicationContext()
    private var now: LocalDateTime = DEMO_DAY.atTime(6, 0)
    private var nextAlarm: LocalDateTime? = null
    private val scheduled = mutableListOf<LocalDateTime>()
    private val notifier = Notifier(context) { now.toLocalDate() }
    private val env = TestEnv(events = notifier)
    private val store = ReminderStore(context, "reminder-test")
    private val reminder = DailyReminder(
        repository = { env.repository },
        store = store,
        alarms = { nextAlarm },
        scheduler = { scheduled += it },
        notifier = notifier,
        now = { now },
    )
    private val manager = context.getSystemService(NotificationManager::class.java)

    @Before fun setUp() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        notifier.createChannels()
    }

    @After fun tearDown() {
        context.getSharedPreferences("reminder-test", Context.MODE_PRIVATE).edit().clear().commit()
        env.close()
    }

    private fun day(n: Int) = LocalDate.of(2026, 12, n)

    /** Avance l'heure (et la date de l'app) puis traite l'événement, comme au passage de l'alarme. */
    private fun syncAt(at: LocalDateTime) = runBlocking {
        now = at
        env.clock.date = at.toLocalDate()
        reminder.sync()
    }

    private fun reminderNotification() =
        shadowOf(manager).getNotification(Notifier.REMINDER_ID)

    private fun shiftNotifications() =
        shadowOf(manager).allNotifications.filter { it.channelId == Notifier.CHANNEL_SHIFT }

    @Test
    fun `jour avec tache - rappel a 9 h 30 puis passage suivant le lendemain`() = runBlocking {
        env.repository.createTask("Balai", Schedule.Fixed(DEMO_DAY))
        syncAt(DEMO_DAY.atTime(6, 0))
        assertEquals(listOf(DEMO_DAY.atTime(9, 30)), scheduled)
        assertNull(reminderNotification())

        syncAt(DEMO_DAY.atTime(9, 30))
        val n = assertNotNull(reminderNotification())
        assertEquals("1 tâche aujourd'hui", n.extras.getString(NotificationCompat.EXTRA_TITLE))
        assertEquals("Balai", n.extras.getCharSequence(NotificationCompat.EXTRA_TEXT).toString())
        assertNotNull(n.contentIntent)
        assertEquals(day(16).atTime(9, 30), scheduled.last())
        assertEquals(DEMO_DAY, store.lastHandledDay)
    }

    @Test
    fun `jour sans tache - aucun rappel, le rappel de la veille est retire`() = runBlocking {
        env.repository.createTask("Balai", Schedule.Fixed(DEMO_DAY))
        syncAt(DEMO_DAY.atTime(6, 0))
        syncAt(DEMO_DAY.atTime(9, 30))
        assertNotNull(reminderNotification())
        env.repository.markDone(env.repository.todayItems().single().occurrenceId)

        syncAt(day(16).atTime(9, 30))
        assertNull(reminderNotification())
        assertEquals(day(16), store.lastHandledDay)
    }

    @Test
    fun `un seul rappel par jour, meme si l'evenement se repete`() = runBlocking {
        env.repository.createTask("Balai", Schedule.Fixed(DEMO_DAY))
        syncAt(DEMO_DAY.atTime(6, 0))
        syncAt(DEMO_DAY.atTime(9, 30))
        manager.cancelAll()
        syncAt(DEMO_DAY.atTime(9, 31))
        syncAt(DEMO_DAY.atTime(15, 0))
        assertNull(reminderNotification())
    }

    @Test
    fun `alarme du reveil le lendemain - le rappel suivant est cale dessus`() {
        syncAt(DEMO_DAY.atTime(6, 0))
        nextAlarm = day(16).atTime(7, 15)
        syncAt(DEMO_DAY.atTime(9, 30))
        assertEquals(day(16).atTime(7, 15), scheduled.last())
    }

    @Test
    fun `alarme du reveil aujourd'hui - rappel a son heure`() {
        nextAlarm = DEMO_DAY.atTime(7, 0)
        syncAt(DEMO_DAY.atTime(6, 0))
        assertEquals(DEMO_DAY.atTime(7, 0), scheduled.last())
    }

    @Test
    fun `notifications refusees - aucun envoi, le jour est quand meme traite`() = runBlocking {
        shadowOf(context).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        env.repository.createTask("Balai", Schedule.Fixed(DEMO_DAY))
        syncAt(DEMO_DAY.atTime(6, 0))
        syncAt(DEMO_DAY.atTime(9, 30))
        assertNull(reminderNotification())
        assertEquals(DEMO_DAY, store.lastHandledDay)
    }

    @Test
    fun `decalage notifie au passage du rappel, avec le bouton Deja faite`() = runBlocking {
        env.repository.createTask("Arroser", Schedule.Fixed(DEMO_DAY))
        syncAt(DEMO_DAY.atTime(6, 0))
        syncAt(DEMO_DAY.atTime(9, 30))
        syncAt(day(16).atTime(9, 30))

        // Une notification par tâche : celle d'« Arroser » annonce le décalage, avec ses boutons.
        val n = shiftNotifications().single()
        assertEquals("« Arroser » décalée", n.extras.getString(NotificationCompat.EXTRA_TITLE))
        assertTrue(n.extras.getCharSequence(NotificationCompat.EXTRA_TEXT).toString().contains("aujourd'hui"))
        assertEquals(listOf("Fait", "Décaler", "Déjà faite"), n.actions.map { it.title.toString() })
        // Le rappel du jour compte la tâche décalée.
        assertEquals("Arroser", reminderNotification()!!.extras.getCharSequence(NotificationCompat.EXTRA_TEXT).toString())
    }

    @Test
    fun `deja faite - occurrence faite a sa date d'origine, avis retire`() = runBlocking {
        env.repository.createTask("Arroser", Schedule.Fixed(DEMO_DAY))
        syncAt(day(16).atTime(6, 0))
        val id = env.repository.todayItems().single().occurrenceId
        assertEquals(1, shiftNotifications().size)

        env.repository.markDoneAtOrigin(id)
        assertTrue(shiftNotifications().isEmpty())
        val occ = env.repository.observeBetween(DEMO_DAY, DEMO_DAY).first().single()
        assertEquals(OccurrenceStatus.DONE, occ.status)
        assertEquals(DEMO_DAY, occ.date)
    }

    @Test
    fun `passage programme dans AlarmManager, exact, au bon instant`() {
        val at = day(16).atTime(9, 30)
        SystemReminderAlarm(context).scheduleAt(at)
        val alarm = assertNotNull(shadowOf(context.getSystemService(AlarmManager::class.java)).peekNextScheduledAlarm())
        assertEquals(at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), alarm.triggerAtMs)
        assertEquals(AlarmManager.RTC_WAKEUP, alarm.type)
    }

    @Test
    fun `prochaine alarme du reveil lue dans AlarmManager`() {
        val manager = context.getSystemService(AlarmManager::class.java)
        assertNull(SystemNextAlarm(context).nextAlarm())
        val at = day(16).atTime(7, 15)
        val millis = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        manager.setAlarmClock(AlarmManager.AlarmClockInfo(millis, null), SystemReminderAlarm.pendingIntent(context)!!)
        assertEquals(at, SystemNextAlarm(context).nextAlarm())
    }
}
