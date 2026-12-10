package com.idoz.taskmanager.notify

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.DEMO_DAY
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.core.Recurrence
import com.idoz.taskmanager.core.Schedule
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Notifications et absences (US-33), avec le vrai gestionnaire de notifications simulé par Robolectric. */
@RunWith(AndroidJUnit4::class)
class AbsenceNotificationTest {

    private val context: Application = ApplicationProvider.getApplicationContext()
    private var now: LocalDateTime = DEMO_DAY.atTime(6, 0)
    private val notifier = Notifier(context) { now.toLocalDate() }
    private val env = TestEnv(events = notifier)
    private val store = ReminderStore(context, "absence-test")
    private val reminder = DailyReminder(
        repository = { env.repository },
        store = store,
        alarms = { null },
        scheduler = { },
        notifier = notifier,
        now = { now },
    )
    private val manager = context.getSystemService(NotificationManager::class.java)

    @Before fun setUp() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        notifier.createChannels()
    }

    @After fun tearDown() {
        context.getSharedPreferences("absence-test", Context.MODE_PRIVATE).edit().clear().commit()
        env.close()
    }

    private fun day(n: Int) = LocalDate.of(2026, 12, n)

    private fun fireAt(date: LocalDate) = runBlocking {
        now = date.atTime(9, 30)
        env.clock.date = date
        store.planned = now
        reminder.sync()
    }

    private fun reminderNotification() = shadowOf(manager).getNotification(Notifier.REMINDER_ID)
    private fun conflictNotification() = shadowOf(manager).getNotification(Notifier.CONFLICTS_ID)
    private fun title(n: android.app.Notification) = n.extras.getString(NotificationCompat.EXTRA_TITLE)
    private fun text(n: android.app.Notification) = n.extras.getCharSequence(NotificationCompat.EXTRA_TEXT).toString()

    @Test
    fun `premier jour d absence - une seule notification, meme sans tache`() = runBlocking {
        env.repository.createTask("Balai", Schedule.Fixed(day(14), Recurrence.EveryWeeks(1)))
        env.repository.addAbsence("Vacances", day(21), day(27))
        fireAt(day(21))
        val n = assertNotNull(reminderNotification())
        assertEquals("Bonne absence !", title(n))
        assertTrue(text(n).startsWith("« Vacances » jusqu'au dimanche 27 décembre"), text(n))
    }

    @Test
    fun `pendant l absence - pas de rappel, sauf pour les taches hors domicile`() = runBlocking {
        env.repository.createTask("Balai", Schedule.Fixed(day(14), Recurrence.EveryWeeks(1)))
        env.repository.createTask("Plantes", Schedule.Slot(day(21), day(27)))
        env.repository.addAbsence("Vacances", day(21), day(27))
        fireAt(day(22))
        assertNull(reminderNotification())

        env.repository.createTask("Courses", Schedule.Fixed(day(23)), awayOk = true)
        fireAt(day(23))
        val n = assertNotNull(reminderNotification())
        assertEquals("1 tâche aujourd'hui", title(n))
        assertEquals("Courses", text(n))
    }

    @Test
    fun `conflit cree - notification, retiree quand tout est arbitre`() = runBlocking {
        env.repository.createTask("Relevé", Schedule.Fixed(day(22)), firm = true)
        env.repository.addAbsence("Vacances", day(21), day(27))
        val n = assertNotNull(conflictNotification())
        assertEquals("1 conflit à arbitrer", title(n))
        assertEquals(Notifier.CHANNEL_ABSENCE, n.channelId)
        assertNotNull(n.contentIntent)
        env.repository.resolveConflicts(emptyMap())
        assertNull(conflictNotification())
    }

    @Test
    fun `textes`() {
        assertEquals("2 conflits à arbitrer", NotificationTexts.conflicts(2).title)
        val t = NotificationTexts.absenceStart(com.idoz.taskmanager.core.Absence(1, "Lyon", day(18), day(20)), day(20), emptyList())
        assertEquals("« Lyon » jusqu'au dimanche 20 décembre : les tâches de la maison sont en pause.", t.body)
    }
}
