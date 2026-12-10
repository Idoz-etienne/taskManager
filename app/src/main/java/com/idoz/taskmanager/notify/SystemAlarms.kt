package com.idoz.taskmanager.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** Lecture de la prochaine alarme du réveil (`AlarmManager.getNextAlarmClock`). */
class SystemNextAlarm(context: Context) : NextAlarmSource {
    private val manager = context.getSystemService(AlarmManager::class.java)

    override fun nextAlarm(): LocalDateTime? = manager.nextAlarmClock?.triggerTime?.let {
        LocalDateTime.ofInstant(Instant.ofEpochMilli(it), ZoneId.systemDefault())
    }
}

/**
 * Passage du rappel via `AlarmManager`, exact et autorisé en veille (Doze) quand Android le
 * permet, sinon inexact. Pas de `setAlarmClock` : il deviendrait lui-même « la prochaine
 * alarme » et fausserait US-24.
 */
class SystemReminderAlarm(private val context: Context) : ReminderAlarm {
    private val manager = context.getSystemService(AlarmManager::class.java)

    override fun scheduleAt(at: LocalDateTime) {
        val trigger = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val intent = checkNotNull(pendingIntent(context))
        val exact = Build.VERSION.SDK_INT < 31 || manager.canScheduleExactAlarms()
        if (exact) {
            manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, intent)
        } else {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, intent)
        }
    }

    companion object {
        fun pendingIntent(context: Context, flags: Int = PendingIntent.FLAG_UPDATE_CURRENT): PendingIntent? =
            PendingIntent.getBroadcast(
                context,
                0,
                Intent(context, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_FIRE),
                flags or PendingIntent.FLAG_IMMUTABLE,
            )
    }
}
