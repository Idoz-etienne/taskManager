package com.idoz.taskmanager.debugtools

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.DEMO_DAY
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.core.Clock
import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.core.SimulatedAlarm
import com.idoz.taskmanager.core.SimulatedTime
import com.idoz.taskmanager.data.TaskRepository
import com.idoz.taskmanager.notify.DailyReminder
import com.idoz.taskmanager.notify.Notifier
import com.idoz.taskmanager.notify.ReminderStore
import com.idoz.taskmanager.variant.VariantHooks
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
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Menu « Outils de test » (variante debug) : date simulée, réveil simulé, rappel et
 * notification de décalage déclenchés à la demande. Vrai gestionnaire de notifications
 * (Robolectric), alarme Android remplacée par un relevé des instants réels programmés.
 */
@RunWith(AndroidJUnit4::class)
class DebugToolsTest {

    private val context: Application = ApplicationProvider.getApplicationContext()
    private val realNow: LocalDateTime = DEMO_DAY.atTime(10, 0) // mardi 15 déc., 10 h (heure réelle)
    private val settings = DebugSettings(context) // mêmes réglages que VariantHooks
    private val clock = Clock { settings.time.now(realNow) }
    private val notifier = Notifier(context) { clock.today() }
    private val env = TestEnv()
    private val repository = TaskRepository(env.db, clock, now = { 1_000L }, events = notifier)
    private val store = ReminderStore(context, "reminder-debug-test")
    /** Instants RÉELS auxquels une alarme Android a été demandée. */
    private val realAlarms = mutableListOf<LocalDateTime>()
    private val reminder = DailyReminder(
        repository = { repository },
        store = store,
        alarms = { settings.time.nextAlarm(realNow, null) },
        scheduler = VariantHooks.scheduler(context) { realAlarms += it },
        notifier = notifier,
        now = { settings.time.now(realNow) },
    )
    private val tools = DebugTools(settings, { repository }, { reminder }, store, notifier, realNow = { realNow })
    private val manager = context.getSystemService(NotificationManager::class.java)

    @Before fun setUp() {
        settings.clear()
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        notifier.createChannels()
    }

    @After fun tearDown() {
        settings.clear()
        context.getSharedPreferences("reminder-debug-test", Context.MODE_PRIVATE).edit().clear().commit()
        env.close()
    }

    private fun day(n: Int) = LocalDate.of(2026, 12, n)
    private fun notifications(channel: String) = shadowOf(manager).allNotifications.filter { it.channelId == channel }
    private fun occurrencesOf(name: String) = runBlocking {
        repository.observeBetween(day(1), day(31)).first().filter { it.taskName == name }
    }

    @Test
    fun `par defaut temps reel et alarme reelle`() {
        val s = tools.state()
        assertEquals(DEMO_DAY, s.realDate)
        assertEquals(realNow, s.simulatedNow)
        assertEquals(0L, s.offsetMinutes)
        assertEquals(DEMO_DAY, s.appDay)
        assertEquals(SimulatedAlarm.Real, s.alarm)
    }

    @Test
    fun `plus un jour - date flexible decalee et notifiee avec Deja faite`() = runBlocking {
        repository.createTask("Arroser", Schedule.Fixed(DEMO_DAY))

        tools.moveDays(1)

        assertEquals(day(16), tools.state().simulatedNow.toLocalDate())
        assertEquals(SimulatedTime.MINUTES_PER_DAY, tools.state().offsetMinutes)
        val occ = occurrencesOf("Arroser").single()
        assertEquals(day(16), occ.date)
        assertEquals(1, occ.shifts)
        val n = notifications(Notifier.CHANNEL_SHIFT).single()
        assertEquals("« Arroser » décalée", n.extras.getString(NotificationCompat.EXTRA_TITLE))
        assertEquals(listOf("Fait", "Décaler", "Déjà faite"), n.actions.map { it.title.toString() })
    }

    @Test
    fun `date ferme non faite manquee apres plus un jour`() = runBlocking {
        repository.createTask("Loyer", Schedule.Fixed(DEMO_DAY), firm = true)
        tools.moveDays(1)
        assertEquals(OccurrenceStatus.MISSED, occurrencesOf("Loyer").single().status)
        assertTrue(notifications(Notifier.CHANNEL_SHIFT).isEmpty())
    }

    @Test
    fun `retour a la date reelle - les decalages appliques restent`() = runBlocking {
        repository.createTask("Arroser", Schedule.Fixed(DEMO_DAY))
        tools.moveDays(7)
        assertEquals(day(22), tools.state().simulatedNow.toLocalDate())
        tools.backToRealDate()
        assertEquals(DEMO_DAY, tools.state().simulatedNow.toLocalDate())
        assertEquals(0L, tools.state().offsetMinutes)
        // Décalée deux fois puis manquée pendant la semaine simulée : rien n'est défait.
        assertEquals(OccurrenceStatus.MISSED, occurrencesOf("Arroser").single().status)
    }

    @Test
    fun `envoyer le rappel maintenant`() = runBlocking {
        assertEquals(0, tools.sendReminderNow())
        assertNull(shadowOf(manager).getNotification(Notifier.REMINDER_ID))

        repository.createTask("Balai", Schedule.Fixed(DEMO_DAY))
        assertEquals(1, tools.sendReminderNow())
        val n = shadowOf(manager).getNotification(Notifier.REMINDER_ID)
        assertEquals("1 tâche aujourd'hui", n.extras.getString(NotificationCompat.EXTRA_TITLE))
        // L'envoi à la demande ne touche pas à la programmation du vrai rappel.
        assertNull(store.lastHandledDay)
    }

    @Test
    fun `reveil dans 2 min - rappel du jour reprogramme a cette heure`() = runBlocking {
        store.lastHandledDay = DEMO_DAY // rappel du jour déjà passé
        tools.alarmIn(2)
        assertEquals(SimulatedAlarm.At(LocalTime.of(10, 2)), tools.state().alarm)
        assertEquals(DEMO_DAY.atTime(10, 2), store.planned)
        assertEquals(DEMO_DAY.atTime(10, 2), realAlarms.last())
        assertEquals(DEMO_DAY.atTime(10, 2), tools.state().seenAlarm)
    }

    @Test
    fun `avec une date simulee l alarme Android est posee a l instant reel correspondant`() = runBlocking {
        tools.moveDays(3) // le 18 en heure de l'app
        tools.setAlarm(SimulatedAlarm.At(LocalTime.of(11, 0)))
        assertEquals(day(18).atTime(11, 0), store.planned)
        assertEquals(DEMO_DAY.atTime(11, 0), realAlarms.last())
    }

    @Test
    fun `aucune alarme - rappel a 9 h 30 le lendemain si l heure est passee`() = runBlocking {
        tools.setAlarm(SimulatedAlarm.None)
        assertNull(tools.state().seenAlarm)
        assertEquals(day(16).atTime(9, 30), store.planned)
    }

    @Test
    fun `renvoyer les notifications de decalage`() = runBlocking {
        assertEquals(0, tools.resendShiftNotices())

        repository.createTask("Arroser", Schedule.Fixed(DEMO_DAY))
        repository.createTask("Ménage", Schedule.Fixed(DEMO_DAY), firm = true)
        tools.moveDays(1)
        manager.cancelAll()

        assertEquals(1, tools.resendShiftNotices())
        val n = notifications(Notifier.CHANNEL_SHIFT).single()
        assertEquals("« Arroser » décalée", n.extras.getString(NotificationCompat.EXTRA_TITLE))

        // Une fois faite, plus rien à renvoyer.
        repository.markDone(occurrencesOf("Arroser").single().occurrenceId)
        assertEquals(0, tools.resendShiftNotices())
    }

    @Test
    fun `tout remettre au reel`() = runBlocking {
        tools.moveDays(2)
        tools.setAlarm(SimulatedAlarm.None)
        tools.resetAll()
        assertEquals(0L, tools.state().offsetMinutes)
        assertEquals(SimulatedAlarm.Real, tools.state().alarm)
    }

    @Test
    fun `reglages conserves entre deux lectures`() {
        settings.time = settings.time.copy(offsetMinutes = 4 * SimulatedTime.MINUTES_PER_DAY + 90, alarm = SimulatedAlarm.At(LocalTime.of(6, 45)))
        val again = DebugSettings(context).time
        assertEquals(4 * SimulatedTime.MINUTES_PER_DAY + 90, again.offsetMinutes)
        assertEquals(SimulatedAlarm.At(LocalTime.of(6, 45)), again.alarm)
    }

    @Test
    fun `l horloge de l app suit la date simulee`() {
        val appClock = VariantHooks.clock(context)
        val before = appClock.today()
        settings.time = settings.time.withOffset(5 * SimulatedTime.MINUTES_PER_DAY)
        assertEquals(before.plusDays(5), appClock.today())
        settings.time = settings.time.copy(alarm = SimulatedAlarm.None)
        assertNull(VariantHooks.nextAlarm(context) { LocalDateTime.now().plusHours(1) }.nextAlarm())
    }
}
