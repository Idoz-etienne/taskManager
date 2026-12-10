package com.idoz.taskmanager

import android.app.Application
import androidx.annotation.VisibleForTesting
import com.idoz.taskmanager.core.SystemClock
import com.idoz.taskmanager.data.AppDatabase
import com.idoz.taskmanager.data.TaskRepository
import com.idoz.taskmanager.notify.DailyReminder
import com.idoz.taskmanager.notify.Notifier
import com.idoz.taskmanager.notify.ReminderStore
import com.idoz.taskmanager.notify.SystemNextAlarm
import com.idoz.taskmanager.notify.SystemReminderAlarm

/** Injection manuelle : suffisante pour l'app, sans framework de DI. */
class TaskManagerApp : Application() {

    private val clock = SystemClock()

    /** Notifications (rappel du jour, décalages). */
    val notifier: Notifier by lazy { Notifier(this) { repository.today() } }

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

    private var currentReminder: DailyReminder? = null

    /** Rappel quotidien (US-23, US-24). Remplaçable par les tests (horloge, alarme du réveil simulées). */
    var reminder: DailyReminder
        get() = currentReminder ?: DailyReminder(
            repository = { repository },
            store = ReminderStore(this),
            alarms = SystemNextAlarm(this),
            scheduler = SystemReminderAlarm(this),
            notifier = notifier,
        ).also { currentReminder = it }
        @VisibleForTesting set(value) {
            currentReminder = value
        }

    override fun onCreate() {
        super.onCreate()
        notifier.createChannels()
    }
}
