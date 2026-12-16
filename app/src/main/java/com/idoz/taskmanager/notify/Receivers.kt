package com.idoz.taskmanager.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.idoz.taskmanager.TaskManagerApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Travail asynchrone court dans un récepteur (`goAsync`, ~10 s autorisées). */
private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

private fun BroadcastReceiver.runAsync(block: suspend () -> Unit) {
    // Null si le récepteur est appelé directement (hors diffusion système).
    val pending: BroadcastReceiver.PendingResult? = goAsync()
    receiverScope.launch {
        try {
            block()
        } finally {
            pending?.finish()
        }
    }
}

/**
 * Passage du rappel, et tous les événements qui obligent à le reprogrammer : redémarrage du
 * téléphone (les alarmes sont effacées), mise à jour de l'app, changement d'heure ou de fuseau,
 * nouvelle alarme du réveil, autorisation des alarmes exactes.
 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as TaskManagerApp
        runAsync { app.reminder.sync() }
    }

    companion object {
        const val ACTION_FIRE = "com.idoz.taskmanager.action.DAILY_REMINDER"
    }
}

/**
 * Après un bouton de notification : la notification de la tâche est remise à jour (autre
 * occurrence encore due aujourd'hui) ou retirée.
 */
internal suspend fun TaskManagerApp.refreshTaskNotification(occurrenceId: Long, taskId: Long?) {
    val id = taskId ?: return
    val repo = repository
    // Une action refusée (plus permise) laisse l'occurrence due : sa notification revient.
    val remaining = repo.todayItems().filter { it.taskId == id }
    if (remaining.isEmpty()) {
        notifier.onSettled(occurrenceId, id)
    } else {
        notifier.showTask(remaining, repo.postponableIds(remaining))
    }
}

/** Bouton « Déjà faite » de la notification de décalage (US-25). */
class AlreadyDoneReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_OCCURRENCE, -1L)
        if (id < 0) return
        val app = context.applicationContext as TaskManagerApp
        runAsync {
            val taskId = app.repository.taskIdOfOccurrence(id)
            app.repository.markDoneAtOrigin(id)
            app.refreshTaskNotification(id, taskId)
        }
    }

    companion object {
        const val ACTION = "com.idoz.taskmanager.action.ALREADY_DONE"
        const val EXTRA_OCCURRENCE = Notifier.EXTRA_OCCURRENCE
    }
}

/** Boutons « Fait » et « Décaler » des notifications de tâche (incrément 7). */
class TaskActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(Notifier.EXTRA_OCCURRENCE, -1L)
        if (id < 0) return
        val app = context.applicationContext as TaskManagerApp
        val action = intent.action
        runAsync {
            val repo = app.repository
            val taskId = repo.taskIdOfOccurrence(id)
            // Statuts au jour de l'app d'abord : à 4 h passées, la veille est réglée avant d'agir.
            repo.refreshDay()
            when (action) {
                ACTION_DONE -> repo.markDone(id)
                ACTION_POSTPONE -> repo.postpone(id)
            }
            app.refreshTaskNotification(id, taskId)
        }
    }

    companion object {
        const val ACTION_DONE = "com.idoz.taskmanager.action.DONE"
        const val ACTION_POSTPONE = "com.idoz.taskmanager.action.POSTPONE"
    }
}
