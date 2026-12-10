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
            offsetDays = prefs.getLong(KEY_OFFSET, 0),
            alarm = SimulatedAlarm.decode(prefs.getString(KEY_ALARM, null)),
        )
        set(value) {
            prefs.edit().putLong(KEY_OFFSET, value.offsetDays).putString(KEY_ALARM, value.alarm.encode()).commit()
        }

    fun clear() {
        prefs.edit().clear().commit()
    }

    companion object {
        const val NAME = "debug_tools"
        private const val KEY_OFFSET = "offset_days"
        private const val KEY_ALARM = "alarm"
    }
}
