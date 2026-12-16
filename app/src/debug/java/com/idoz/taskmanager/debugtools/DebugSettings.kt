package com.idoz.taskmanager.debugtools

import android.content.Context
import com.idoz.taskmanager.core.SimulatedAlarm
import com.idoz.taskmanager.core.SimulatedTime

/**
 * Réglages du menu de test (variante debug uniquement), conservés dans les préférences :
 * ils survivent à la fermeture de l'app et s'appliquent aussi aux alarmes et notifications
 * reçues app fermée.
 */
class DebugSettings(context: Context, name: String = NAME) {
    private val prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE)

    var time: SimulatedTime
        get() = SimulatedTime(
            // Avant la 0.7.0, le décalage était en jours (clé « offset_days ») : repris en minutes.
            offsetMinutes = if (prefs.contains(KEY_OFFSET_MINUTES)) {
                prefs.getLong(KEY_OFFSET_MINUTES, 0)
            } else {
                prefs.getLong(KEY_OFFSET_DAYS, 0) * SimulatedTime.MINUTES_PER_DAY
            },
            alarm = SimulatedAlarm.decode(prefs.getString(KEY_ALARM, null)),
        )
        set(value) {
            prefs.edit()
                .remove(KEY_OFFSET_DAYS)
                .putLong(KEY_OFFSET_MINUTES, value.offsetMinutes)
                .putString(KEY_ALARM, value.alarm.encode())
                .commit()
        }

    fun clear() {
        prefs.edit().clear().commit()
    }

    companion object {
        const val NAME = "debug_tools"
        private const val KEY_OFFSET_DAYS = "offset_days"
        private const val KEY_OFFSET_MINUTES = "offset_minutes"
        private const val KEY_ALARM = "alarm"
    }
}
