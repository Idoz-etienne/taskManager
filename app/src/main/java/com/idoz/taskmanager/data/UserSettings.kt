package com.idoz.taskmanager.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Réglages de l'utilisateur (écran Réglages) : pour l'instant, le prénom de l'accueil (US-17). */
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

    companion object {
        const val NAME = "user_settings"
        private const val KEY_FIRST_NAME = "first_name"
        const val MAX_FIRST_NAME = 30

        /** Espaces superflus retirés, 30 caractères au plus. */
        fun normalizeFirstName(value: String): String =
            value.trim().replace(Regex("\\s+"), " ").take(MAX_FIRST_NAME).trim()
    }
}
