package com.idoz.taskmanager.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.idoz.taskmanager.MainActivity
import com.idoz.taskmanager.R
import com.idoz.taskmanager.core.Absence
import com.idoz.taskmanager.core.OccurrenceView
import com.idoz.taskmanager.core.ShiftNotice
import com.idoz.taskmanager.data.OccurrenceEvents
import java.time.LocalDate

/**
 * Notifications de l'app : rappel quotidien (US-23) et décalages (US-25), une notification
 * par tâche avec ses boutons Fait / Décaler / Déjà faite (incrément 7).
 * [today] donne la date utilisée dans les textes (horloge de l'app).
 */
class Notifier(
    private val context: Context,
    /** Interrupteur « Tâches décalées » des Réglages (inc.14 C4) ; allumé par défaut. */
    private val shiftNotices: () -> Boolean = { true },
    private val today: () -> LocalDate,
) : OccurrenceEvents {

    private val manager = NotificationManagerCompat.from(context)

    /** Notifications autorisées (permission Android 13+ et réglage de l'app). */
    fun enabled(): Boolean {
        if (!manager.areNotificationsEnabled()) return false
        return Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun createChannels() {
        if (Build.VERSION.SDK_INT < 26) return
        val system = context.getSystemService(NotificationManager::class.java)
        system.createNotificationChannel(
            NotificationChannel(CHANNEL_REMINDER, "Rappel du jour", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Un rappel par jour, les jours où une tâche est prévue, une notification par tâche."
            },
        )
        system.createNotificationChannel(
            NotificationChannel(CHANNEL_SHIFT, "Décalages", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Une date flexible non faite a glissé au lendemain."
            },
        )
        // Incrément 7 : plus de notification de conflit (on est dans l'app quand un conflit naît).
        system.deleteNotificationChannel(CHANNEL_ABSENCE)
    }

    /**
     * Rappel du jour (US-23), groupé par tâche (incrément 7) : un résumé (« 2 tâches
     * aujourd'hui ») et une notification par tâche, avec ses boutons Fait / Décaler / Déjà
     * faite. Les notifications de la veille sont retirées dans tous les cas ; rien n'est
     * envoyé si la liste est vide. [postponable] : occurrences que « Décaler » peut reporter.
     */
    fun showReminder(items: List<OccurrenceView>, postponable: Set<Long> = emptySet()) {
        manager.cancel(REMINDER_ID)
        cancelTaskNotifications()
        if (items.isEmpty() || !enabled()) return
        val text = NotificationTexts.reminder(items)
        val summary = NotificationCompat.Builder(context, CHANNEL_REMINDER)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(text.title)
            .setContentText(text.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text.body))
            .setContentIntent(openToday(REMINDER_ID))
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setGroup(GROUP_TODAY)
            .setGroupSummary(true)
            .build()
        items.groupBy { it.taskId }.forEach { (_, own) -> showTask(own, postponable, alert = false) }
        post(REMINDER_ID, summary)
    }

    /**
     * Notification d'une tâche (incrément 7) : sa première occurrence à faire aujourd'hui
     * ([items], retards en tête), avec ses boutons. Liste vide : notification retirée.
     */
    fun showTask(items: List<OccurrenceView>, postponable: Set<Long>, alert: Boolean = false) {
        val first = items.firstOrNull() ?: return
        if (!enabled()) return
        val id = taskNotificationId(first.taskId)
        // « Tâches décalées » éteint : la tâche décalée apparaît comme une tâche ordinaire du rappel.
        val shifted = first.shifts > 0 && !first.isSlot && shiftNotices()
        val text = if (shifted) {
            NotificationTexts.shift(
                ShiftNotice(first.occurrenceId, first.taskId, first.taskName, first.originalDate, first.date, first.shifts),
                today(),
            )
        } else {
            NotificationTexts.task(first, today())
        }
        val body = text.body + NotificationTexts.others(items.size - 1)
        val builder = NotificationCompat.Builder(context, if (shifted) CHANNEL_SHIFT else CHANNEL_REMINDER)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(text.title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openToday(id))
            .setAutoCancel(true)
            .setOnlyAlertOnce(!alert)
            .setGroup(GROUP_TODAY)
        addActions(builder, id, first.occurrenceId, done = true, postpone = first.occurrenceId in postponable, alreadyDone = shifted)
        post(id, builder.build())
    }

    /** Premier jour d'une absence (US-33) : remplace le rappel du jour, envoyée même sans tâche. */
    fun showAbsenceStart(absence: Absence, until: LocalDate, awayItems: List<OccurrenceView>) {
        manager.cancel(REMINDER_ID)
        cancelTaskNotifications()
        if (!enabled()) return
        val text = NotificationTexts.absenceStart(absence, until, awayItems)
        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDER)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(text.title)
            .setContentText(text.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text.body))
            .setContentIntent(openToday(REMINDER_ID))
            .setAutoCancel(true)
            .build()
        post(REMINDER_ID, notification)
    }

    /**
     * Incrément 7 : plus de notification de conflit ; on retire seulement celle qu'une version
     * précédente aurait laissée.
     */
    override fun onConflicts(created: Int, pending: Int) = manager.cancel(CONFLICTS_ID)

    /** Décalages (US-25) : la notification de la tâche annonce le décalage, avec ses boutons. */
    override fun onShifted(notices: List<ShiftNotice>) {
        if (!enabled() || !shiftNotices()) return
        notices.forEach { notice ->
            val text = NotificationTexts.shift(notice, today())
            val id = taskNotificationId(notice.taskId)
            val builder = NotificationCompat.Builder(context, CHANNEL_SHIFT)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(text.title)
                .setContentText(text.body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text.body))
                .setContentIntent(openToday(id))
                .setAutoCancel(true)
                .setGroup(GROUP_TODAY)
            addActions(builder, id, notice.occurrenceId, done = true, postpone = notice.postponable, alreadyDone = true)
            post(id, builder.build())
        }
    }

    override fun onSettled(occurrenceId: Long, taskId: Long) {
        if (taskId >= 0) manager.cancel(taskNotificationId(taskId))
        dropEmptySummary()
    }

    /** Boutons d'une notification de tâche : Fait, Décaler (si permis), Déjà faite (si décalée). */
    private fun addActions(
        builder: NotificationCompat.Builder,
        id: Int,
        occurrenceId: Long,
        done: Boolean,
        postpone: Boolean,
        alreadyDone: Boolean,
    ) {
        if (done) builder.addAction(0, DONE_LABEL, action(id, 0, TaskActionReceiver.ACTION_DONE, occurrenceId))
        if (postpone) builder.addAction(0, POSTPONE_LABEL, action(id, 1, TaskActionReceiver.ACTION_POSTPONE, occurrenceId))
        if (alreadyDone) {
            builder.addAction(0, ALREADY_DONE_LABEL, action(id, 2, AlreadyDoneReceiver.ACTION, occurrenceId, AlreadyDoneReceiver::class.java))
        }
    }

    private fun action(
        id: Int,
        slot: Int,
        name: String,
        occurrenceId: Long,
        receiver: Class<*> = TaskActionReceiver::class.java,
    ): PendingIntent = PendingIntent.getBroadcast(
        context,
        id * 4 + slot,
        Intent(context, receiver).setAction(name).putExtra(EXTRA_OCCURRENCE, occurrenceId),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun activeIds(): List<Int> = try {
        context.getSystemService(NotificationManager::class.java).activeNotifications.map { it.id }
    } catch (_: Exception) {
        emptyList()
    }

    /** Retire les notifications de tâche (rappel de la veille, décalages). */
    private fun cancelTaskNotifications() {
        activeIds().filter { it >= TASK_BASE }.forEach(manager::cancel)
    }

    /** Plus aucune notification de tâche : le résumé du rappel n'a plus lieu d'être. */
    fun dropEmptySummary() {
        val ids = activeIds()
        if (ids.none { it >= TASK_BASE }) manager.cancel(REMINDER_ID)
    }

    private fun post(id: Int, notification: android.app.Notification) {
        if (!enabled()) return
        try {
            manager.notify(id, notification)
        } catch (_: SecurityException) {
            // Permission retirée entre la vérification et l'envoi : rien à faire.
        }
    }

    /** Ouvre l'app sur l'accueil et sa liste « À faire aujourd'hui ». */
    private fun openToday(requestCode: Int): PendingIntent = PendingIntent.getActivity(
        context,
        requestCode,
        Intent(context, MainActivity::class.java)
            .setAction(MainActivity.ACTION_OPEN_TODAY)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        const val CHANNEL_REMINDER = "rappel_du_jour"
        const val CHANNEL_SHIFT = "decalages"
        const val CHANNEL_ABSENCE = "absences"
        const val REMINDER_ID = 1
        const val CONFLICTS_ID = 2
        const val ALREADY_DONE_LABEL = "Déjà faite"
        const val DONE_LABEL = "Fait"
        const val POSTPONE_LABEL = "Décaler"
        const val GROUP_TODAY = "hokori_aujourdhui"
        const val EXTRA_OCCURRENCE = "occurrence_id"

        /** Identifiant de la notification d'une tâche (une par tâche, incrément 7). */
        fun taskNotificationId(taskId: Long): Int = (TASK_BASE + taskId % 100_000_000L).toInt()
        private const val TASK_BASE = 1_000
    }
}
