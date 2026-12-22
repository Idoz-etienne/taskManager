package com.idoz.taskmanager.notify

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.DEMO_DAY
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.core.DayMoment
import com.idoz.taskmanager.core.ReminderMode
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.data.ReminderWhen
import com.idoz.taskmanager.data.UserSettings
import com.idoz.taskmanager.ui.home.notificationsBannerText
import com.idoz.taskmanager.ui.settings.momentHint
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
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Inc.14 C4 : réglages des notifications (rappel du jour allumé ou éteint, « Quand ? »,
 * « Tâches décalées »), gardés dans les réglages, appliqués au rappel et aux décalages, et règle
 * du bandeau « Notifications coupées » (décidée le 18 déc.).
 */
@RunWith(AndroidJUnit4::class)
class NotificationSettingsTest {

    private val context: Application = ApplicationProvider.getApplicationContext()
    private val prefs = context.getSharedPreferences("settings-test", Context.MODE_PRIVATE)
    private val settings = UserSettings(prefs)
    private var now: LocalDateTime = DEMO_DAY.atTime(6, 0)
    private val scheduled = mutableListOf<LocalDateTime>()
    private val notifier = Notifier(context, shiftNotices = { settings.shiftNotices.value }) { now.toLocalDate() }
    private val env = TestEnv(events = notifier)
    private val store = ReminderStore(context, "reminder-settings-test")
    private var moment: DayMoment? = null
    private val reminder = DailyReminder(
        repository = { env.repository },
        store = store,
        alarms = { null },
        scheduler = { scheduled += it },
        notifier = notifier,
        now = { now },
        enabled = { settings.reminderEnabled.value },
        mode = { settings.reminderMode(moment) },
    )
    private val manager = context.getSystemService(NotificationManager::class.java)

    @Before fun setUp() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        notifier.createChannels()
    }

    @After fun tearDown() {
        prefs.edit().clear().commit()
        context.getSharedPreferences("reminder-settings-test", Context.MODE_PRIVATE).edit().clear().commit()
        env.close()
    }

    private fun syncAt(at: LocalDateTime) = runBlocking {
        now = at
        env.clock.date = at.toLocalDate()
        reminder.sync()
    }

    private fun reminderNotification() = shadowOf(manager).getNotification(Notifier.REMINDER_ID)
    private fun shiftNotifications() = shadowOf(manager).allNotifications.filter { it.channelId == Notifier.CHANNEL_SHIFT }

    @Test
    fun `par defaut - rappel allume, le matin, 9 h 30 en heure fixe, decalages allumes`() {
        assertTrue(settings.reminderEnabled.value)
        assertEquals(ReminderWhen.MORNING, settings.reminderWhen.value)
        assertEquals(LocalTime.of(9, 30), settings.reminderFixed.value)
        assertTrue(settings.shiftNotices.value)
        assertEquals(ReminderMode.Morning, settings.reminderMode(DayMoment.EVENING))
    }

    @Test
    fun `reglages gardes d une ouverture a l autre`() {
        settings.setReminderEnabled(false)
        settings.setReminderWhen(ReminderWhen.FIXED)
        assertTrue(settings.setReminderFixed(LocalTime.of(20, 15)))
        settings.setShiftNotices(false)
        val again = UserSettings(prefs)
        assertFalse(again.reminderEnabled.value)
        assertEquals(ReminderWhen.FIXED, again.reminderWhen.value)
        assertEquals(LocalTime.of(20, 15), again.reminderFixed.value)
        assertFalse(again.shiftNotices.value)
        assertEquals(ReminderMode.Fixed(LocalTime.of(20, 15)), again.reminderMode(null))
    }

    @Test
    fun `heure fixe avant 4 h refusee`() {
        assertFalse(settings.setReminderFixed(LocalTime.of(3, 30)))
        assertEquals(LocalTime.of(9, 30), settings.reminderFixed.value)
        assertTrue(settings.setReminderFixed(LocalTime.of(4, 0)))
    }

    @Test
    fun `a heure fixe - rappel programme a l heure choisie`() = runBlocking<Unit> {
        env.repository.createTask("Balai", Schedule.Fixed(DEMO_DAY))
        settings.setReminderWhen(ReminderWhen.FIXED)
        settings.setReminderFixed(LocalTime.of(20, 15))
        syncAt(DEMO_DAY.atTime(6, 0))
        assertEquals(DEMO_DAY.atTime(20, 15), scheduled.last())
        syncAt(DEMO_DAY.atTime(20, 15))
        assertNotNull(reminderNotification())
    }

    @Test
    fun `avant mon moment habituel - le soir, rappel a 17 h 30`() = runBlocking<Unit> {
        env.repository.createTask("Balai", Schedule.Fixed(DEMO_DAY))
        settings.setReminderWhen(ReminderWhen.MOMENT)
        moment = DayMoment.EVENING
        syncAt(DEMO_DAY.atTime(6, 0))
        assertEquals(DEMO_DAY.atTime(17, 30), scheduled.last())
    }

    @Test
    fun `rappel eteint - jour traite sans notification, prochain passage quand meme programme`() = runBlocking<Unit> {
        env.repository.createTask("Balai", Schedule.Fixed(DEMO_DAY))
        settings.setReminderEnabled(false)
        syncAt(DEMO_DAY.atTime(6, 0))
        syncAt(DEMO_DAY.atTime(9, 30))
        assertNull(reminderNotification())
        assertEquals(DEMO_DAY, store.lastHandledDay)
        assertEquals(DEMO_DAY.plusDays(1).atTime(9, 30), scheduled.last())
    }

    @Test
    fun `taches decalees eteint - pas de notification de decalage`() = runBlocking<Unit> {
        env.repository.createTask("Arroser", Schedule.Fixed(DEMO_DAY))
        settings.setShiftNotices(false)
        syncAt(DEMO_DAY.atTime(6, 0))
        syncAt(DEMO_DAY.atTime(9, 30))
        syncAt(LocalDate.of(2026, 12, 16).atTime(9, 30))
        assertTrue(shiftNotifications().isEmpty())
        // Le rappel du jour cite quand même la tâche, comme une tâche ordinaire (sans « Déjà faite »).
        val all = shadowOf(manager).allNotifications
        assertTrue(all.size >= 2) // résumé + notification de la tâche
        assertFalse(all.any { n -> n.actions.orEmpty().any { it.title.toString() == "Déjà faite" } })
        // Le décalage a bien eu lieu : seule la notification manque.
        assertEquals(LocalDate.of(2026, 12, 16), env.repository.todayItems().single { it.taskName == "Arroser" }.date)
    }

    @Test
    fun `bandeau - seulement si Android bloque alors que Hokori attend une notification`() {
        assertNull(notificationsBannerText(context, systemAllowed = true, reminderOn = true, shiftNoticesOn = true))
        assertEquals("Notifications coupées : pas de rappel du jour.", notificationsBannerText(context, false, reminderOn = true, shiftNoticesOn = true))
        assertEquals("Notifications coupées : pas de rappel du jour.", notificationsBannerText(context, false, reminderOn = true, shiftNoticesOn = false))
        assertEquals("Notifications coupées : pas d'avis de décalage.", notificationsBannerText(context, false, reminderOn = false, shiftNoticesOn = true))
        assertNull(notificationsBannerText(context, false, reminderOn = false, shiftNoticesOn = false))
    }

    @Test
    fun `phrase du moment habituel`() {
        assertEquals("Pas encore assez de tâches pour connaître votre moment : rappel du matin", momentHint(context, null))
        assertEquals("Vous faites surtout vos tâches le soir : rappel à 17 h 30", momentHint(context, DayMoment.EVENING))
        assertEquals("Vous faites surtout vos tâches le midi : rappel à 11 h 30", momentHint(context, DayMoment.NOON))
        assertTrue(momentHint(context, DayMoment.MORNING).contains("réveil"))
    }
}
