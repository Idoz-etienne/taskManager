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

/** Bouton « Déjà faite » de la notification de décalage (US-25). */
class AlreadyDoneReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_OCCURRENCE, -1L)
        if (id < 0) return
        val app = context.applicationContext as TaskManagerApp
        runAsync { app.repository.markDoneAtOrigin(id) }
    }

    companion object {
        const val ACTION = "com.idoz.taskmanager.action.ALREADY_DONE"
        const val EXTRA_OCCURRENCE = "occurrence_id"
    }
}
