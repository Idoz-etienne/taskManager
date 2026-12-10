package com.idoz.taskmanager.notify

import android.content.Context
import java.time.LocalDate
import java.time.LocalDateTime

/** État du rappel quotidien : dernier jour traité et passage programmé (survit au redémarrage de l'app). */
class ReminderStore(context: Context, name: String = "reminder") {
    private val prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE)

    var lastHandledDay: LocalDate?
        get() = prefs.getString(KEY_LAST, null)?.let(LocalDate::parse)
        set(value) = prefs.edit().putString(KEY_LAST, value?.toString()).apply()

    var planned: LocalDateTime?
        get() = prefs.getString(KEY_PLANNED, null)?.let(LocalDateTime::parse)
        set(value) = prefs.edit().putString(KEY_PLANNED, value?.toString()).apply()

    private companion object {
        const val KEY_LAST = "last_handled_day"
        const val KEY_PLANNED = "planned_at"
    }
}
