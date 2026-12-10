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
 * Notifications de l'app : rappel quotidien (US-23) et décalages (US-25).
 * [today] donne la date utilisée dans les textes (horloge de l'app).
 */
class Notifier(private val context: Context, private val today: () -> LocalDate) : OccurrenceEvents {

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
                description = "Un rappel par jour, les jours où une tâche est prévue."
            },
        )
        system.createNotificationChannel(
            NotificationChannel(CHANNEL_ABSENCE, "Absences", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Conflits entre une absence et des tâches, à arbitrer."
            },
        )
        system.createNotificationChannel(
            NotificationChannel(CHANNEL_SHIFT, "Décalages", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Une date flexible non faite a glissé au lendemain."
            },
        )
    }

    /** Rappel du jour ; rien si la liste est vide (le rappel de la veille est retiré dans tous les cas). */
    fun showReminder(items: List<OccurrenceView>) {
        manager.cancel(REMINDER_ID)
        if (items.isEmpty() || !enabled()) return
        val text = NotificationTexts.reminder(items)
        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDER)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(text.title)
            .setContentText(text.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text.body))
            .setContentIntent(openToday(REMINDER_ID))
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .build()
        post(REMINDER_ID, notification)
    }

    /** Premier jour d'une absence (US-33) : remplace le rappel du jour, envoyée même sans tâche. */
    fun showAbsenceStart(absence: Absence, until: LocalDate, awayItems: List<OccurrenceView>) {
        manager.cancel(REMINDER_ID)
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

    /** Conflits d'absence (US-33) : une notification tant qu'il en reste, retirée quand tout est arbitré. */
    override fun onConflicts(created: Int, pending: Int) {
        if (pending == 0) {
            manager.cancel(CONFLICTS_ID)
            return
        }
        if (created == 0 || !enabled()) return
        val text = NotificationTexts.conflicts(pending)
        val intent = PendingIntent.getActivity(
            context,
            CONFLICTS_ID,
            Intent(context, MainActivity::class.java)
                .setAction(MainActivity.ACTION_OPEN_CONFLICTS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ABSENCE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(text.title)
            .setContentText(text.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text.body))
            .setContentIntent(intent)
            .setAutoCancel(true)
            .build()
        post(CONFLICTS_ID, notification)
    }

    override fun onShifted(notices: List<ShiftNotice>) {
        if (!enabled()) return
        notices.forEach { notice ->
            val text = NotificationTexts.shift(notice, today())
            val id = shiftId(notice.occurrenceId)
            val alreadyDone = PendingIntent.getBroadcast(
                context,
                id,
                Intent(context, AlreadyDoneReceiver::class.java)
                    .setAction(AlreadyDoneReceiver.ACTION)
                    .putExtra(AlreadyDoneReceiver.EXTRA_OCCURRENCE, notice.occurrenceId),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notification = NotificationCompat.Builder(context, CHANNEL_SHIFT)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(text.title)
                .setContentText(text.body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text.body))
                .setContentIntent(openToday(id))
                .setAutoCancel(true)
                .addAction(0, ALREADY_DONE_LABEL, alreadyDone)
                .build()
            post(id, notification)
        }
    }

    override fun onSettled(occurrenceId: Long) = manager.cancel(shiftId(occurrenceId))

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

        /** Identifiant de la notification de décalage d'une occurrence (une par occurrence). */
        fun shiftId(occurrenceId: Long): Int = (SHIFT_BASE + occurrenceId % 1_000_000_000L).toInt()
        private const val SHIFT_BASE = 1_000L
    }
}
