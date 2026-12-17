package com.idoz.taskmanager.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Réglages de l'utilisateur : prénom de l'accueil (US-17), légende des absences masquée
 * (incrément 7), variante A/B des absences dans les statistiques (incrément 9).
 */
class UserSettings(private val prefs: SharedPreferences) {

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

    private val _statsAbsencesVisible = MutableStateFlow(prefs.getBoolean(KEY_STATS_ABSENCES, true))

    /**
     * A/B de l'incrément 9 : absences hachurées dans les barres des statistiques (A, par défaut)
     * ou non montrées (B). Réglable seulement depuis les Outils de test (APK debug).
     */
    val statsAbsencesVisible: StateFlow<Boolean> = _statsAbsencesVisible.asStateFlow()

    fun setStatsAbsencesVisible(visible: Boolean) {
        prefs.edit().putBoolean(KEY_STATS_ABSENCES, visible).apply()
        _statsAbsencesVisible.value = visible
    }

    companion object {
        const val NAME = "user_settings"
        private const val KEY_FIRST_NAME = "first_name"
        private const val KEY_LEGEND_HIDDEN = "absence_legend_hidden"
        private const val KEY_STATS_ABSENCES = "stats_absences_visible"
        const val MAX_FIRST_NAME = 30

        /** Espaces superflus retirés, 30 caractères au plus. */
        fun normalizeFirstName(value: String): String =
            value.trim().replace(Regex("\\s+"), " ").take(MAX_FIRST_NAME).trim()
    }
}
