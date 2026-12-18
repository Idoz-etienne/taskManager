package com.idoz.taskmanager

import android.app.Application
import androidx.annotation.VisibleForTesting
import com.idoz.taskmanager.data.AppDatabase
import com.idoz.taskmanager.data.ReminderWhen
import com.idoz.taskmanager.data.TaskRepository
import com.idoz.taskmanager.data.UserSettings
import com.idoz.taskmanager.notify.DailyReminder
import com.idoz.taskmanager.notify.Notifier
import com.idoz.taskmanager.notify.ReminderStore
import com.idoz.taskmanager.notify.SystemNextAlarm
import com.idoz.taskmanager.notify.SystemReminderAlarm
import com.idoz.taskmanager.variant.VariantHooks

/** Injection manuelle : suffisante pour l'app, sans framework de DI. */
class TaskManagerApp : Application() {

    /** Horloge réelle ; en variante debug, décalable depuis le menu de test (voir `VariantHooks`). */
    private val clock by lazy { VariantHooks.clock(this) }

    /** Réglages (prénom de l'accueil). */
    val settings: UserSettings by lazy { UserSettings(this) }

    /** Notifications (rappel du jour, décalages). */
    val notifier: Notifier by lazy { Notifier(this, shiftNotices = { settings.shiftNotices.value }) { repository.today() } }

    private var current: TaskRepository? = null

    /**
     * Dépôt de l'application, créé au premier accès. Les tests système le remplacent
     * (base en mémoire + horloge fixe) avant de lancer l'activité.
     */
    var repository: TaskRepository
        get() = current ?: TaskRepository(AppDatabase.create(this), clock, events = notifier).also { current = it }
        @VisibleForTesting set(value) {
            current = value
        }

    /**
     * Popin des nouveaux badges (incrément 11). Les scénarios des incréments précédents la
     * coupent pour ne pas être gênés par les badges gagnés en cours de test.
     */
    @VisibleForTesting
    var badgePopins: Boolean = true

    private var currentReminder: DailyReminder? = null

    /** Rappel quotidien (US-23, US-24). Remplaçable par les tests (horloge, alarme du réveil simulées). */
    var reminder: DailyReminder
        get() = currentReminder ?: DailyReminder(
            repository = { repository },
            store = ReminderStore(this),
            alarms = VariantHooks.nextAlarm(this, SystemNextAlarm(this)),
            scheduler = VariantHooks.scheduler(this, SystemReminderAlarm(this)),
            notifier = notifier,
            now = VariantHooks.now(this),
            enabled = { settings.reminderEnabled.value },
            mode = { repo -> settings.reminderMode(if (settings.reminderWhen.value == ReminderWhen.MOMENT) repo.recentMoment() else null) },
        ).also { currentReminder = it }
        @VisibleForTesting set(value) {
            currentReminder = value
        }

    override fun onCreate() {
        super.onCreate()
        notifier.createChannels()
    }
}
