package com.idoz.taskmanager.notify

import com.idoz.taskmanager.core.AppDay
import com.idoz.taskmanager.core.ReminderMode
import com.idoz.taskmanager.core.ReminderPolicy
import com.idoz.taskmanager.data.TaskRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDateTime

/** Prochaine alarme du téléphone (réveil), ou null. */
fun interface NextAlarmSource {
    fun nextAlarm(): LocalDateTime?
}

/** Programme un passage du rappel à une date et heure locales. */
fun interface ReminderAlarm {
    fun scheduleAt(at: LocalDateTime)
}

/**
 * Rappel quotidien (US-23, US-24). [sync] est appelé à chaque événement : démarrage de l'app,
 * redémarrage du téléphone, mise à jour de l'app, changement d'heure ou de fuseau, changement
 * de la prochaine alarme du téléphone, et passage du rappel lui-même. Il envoie le rappel du
 * jour s'il est dû, puis programme le suivant.
 */
class DailyReminder(
    private val repository: () -> TaskRepository,
    private val store: ReminderStore,
    private val alarms: NextAlarmSource,
    private val scheduler: ReminderAlarm,
    private val notifier: Notifier,
    private val now: () -> LocalDateTime = LocalDateTime::now,
    /** Rappel du jour allumé dans les Réglages (inc.14 C4) ; éteint, le jour est traité sans notification. */
    private val enabled: () -> Boolean = { true },
    /** Quand envoyer le rappel (inc.14 C4) ; par défaut le matin. */
    private val mode: suspend (TaskRepository) -> ReminderMode = { ReminderMode.Morning },
) {
    private val mutex = Mutex()

    suspend fun sync() = mutex.withLock {
        // Statuts du jour d'abord : les décalages sont faits (et notifiés) avant de compter les tâches.
        val repo = repository()
        repo.refreshDay()
        val reminderMode = mode(repo)
        repeat(2) {
            when (val decision = ReminderPolicy.decide(now(), alarms.nextAlarm(), store.lastHandledDay, store.planned, reminderMode)) {
                ReminderPolicy.Decision.FireNow -> if (!enabled()) {
                    // Rappel éteint par l'utilisateur : rien à envoyer.
                    store.lastHandledDay = AppDay.of(now())
                } else {
                    // Pendant une absence, la liste ne garde que les tâches faisables hors domicile (US-33).
                    // Pas de notification « Bonne absence ! » le premier jour (retirée en 1.1.0, décision
                    // du 21 déc.) : le rappel habituel part comme les autres jours.
                    val items = repo.todayItems()
                    notifier.showReminder(items, repo.postponableIds(items))
                    store.lastHandledDay = AppDay.of(now())
                }
                is ReminderPolicy.Decision.ScheduleAt -> {
                    store.planned = decision.at
                    scheduler.scheduleAt(decision.at)
                    return@withLock
                }
            }
        }
    }
}
