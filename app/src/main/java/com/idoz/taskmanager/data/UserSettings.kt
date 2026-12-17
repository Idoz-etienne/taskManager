package com.idoz.taskmanager.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.idoz.taskmanager.core.ReturnGreeting
import java.time.LocalDate

/**
 * Réglages de l'utilisateur : prénom de l'accueil (US-17), légende des absences masquée
 * (incrément 7), dernier retour d'absence salué (incrément 10).
 */
class UserSettings(private val prefs: SharedPreferences) : ReturnGreetingStore {

    constructor(context: Context) : this(context.getSharedPreferences(NAME, Context.MODE_PRIVATE))

    private val _firstName = MutableStateFlow(prefs.getString(KEY_FIRST_NAME, "").orEmpty())

    /** Prénom affiché dans « Bonjour …, » ; vide = « Bonjour, ». */
    val firstName: StateFlow<String> = _firstName.asStateFlow()

    fun setFirstName(value: String) {
        val clean = normalizeFirstName(value)
        prefs.edit().putString(KEY_FIRST_NAME, clean).apply()
        _firstName.value = clean
    }

    private val _absenceLegendHidden = MutableStateFlow(prefs.getBoolean(KEY_LEGEND_HIDDEN, false))

    /** Légende des absences de l'accueil masquée (incrément 7), mémorisé. */
    val absenceLegendHidden: StateFlow<Boolean> = _absenceLegendHidden.asStateFlow()

    fun setAbsenceLegendHidden(hidden: Boolean) {
        prefs.edit().putBoolean(KEY_LEGEND_HIDDEN, hidden).apply()
        _absenceLegendHidden.value = hidden
    }

    override fun read(): ReturnGreeting? {
        if (!prefs.contains(KEY_RETURN_END)) return null
        return ReturnGreeting(
            absenceEnd = LocalDate.ofEpochDay(prefs.getLong(KEY_RETURN_END, 0)),
            on = LocalDate.ofEpochDay(prefs.getLong(KEY_RETURN_ON, 0)),
            greeted = prefs.getBoolean(KEY_RETURN_GREETED, false),
        )
    }

    override fun write(record: ReturnGreeting) {
        prefs.edit()
            .putLong(KEY_RETURN_END, record.absenceEnd.toEpochDay())
            .putLong(KEY_RETURN_ON, record.on.toEpochDay())
            .putBoolean(KEY_RETURN_GREETED, record.greeted)
            .apply()
    }

    companion object {
        const val NAME = "user_settings"
        private const val KEY_FIRST_NAME = "first_name"
        private const val KEY_LEGEND_HIDDEN = "absence_legend_hidden"
        private const val KEY_RETURN_END = "return_absence_end"
        private const val KEY_RETURN_ON = "return_seen_on"
        private const val KEY_RETURN_GREETED = "return_greeted"
        const val MAX_FIRST_NAME = 30

        /** Espaces superflus retirés, 30 caractères au plus. */
        fun normalizeFirstName(value: String): String =
            value.trim().replace(Regex("\\s+"), " ").take(MAX_FIRST_NAME).trim()
    }
}
