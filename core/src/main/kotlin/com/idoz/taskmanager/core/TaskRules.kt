package com.idoz.taskmanager.core

import java.time.LocalDate

object TaskRules {
    const val MAX_NAME_LENGTH = 60

    enum class NameError { EMPTY, TOO_LONG }

    /** Le nom est obligatoire ; sans nom, l'enregistrement est bloqué. */
    fun validateName(raw: String): NameError? {
        val name = raw.trim()
        return when {
            name.isEmpty() -> NameError.EMPTY
            name.length > MAX_NAME_LENGTH -> NameError.TOO_LONG
            else -> null
        }
    }

    fun normalizeName(raw: String): String = raw.trim().replace(Regex("\\s+"), " ")
}

object OccurrenceEngine {

    /** Dates auxquelles la tâche doit être faite, entre [from] et [to] inclus. */
    fun plannedDates(schedule: Schedule, from: LocalDate, to: LocalDate): List<LocalDate> =
        when (schedule) {
            is Schedule.OneOff -> listOf(schedule.date).filter { it in from..to }
        }

    /**
     * Dates à matérialiser à la création d'une tâche. Une tâche ponctuelle a une seule
     * occurrence, même si sa date est passée (on peut noter une tâche après coup).
     */
    fun initialDates(schedule: Schedule): List<LocalDate> = when (schedule) {
        is Schedule.OneOff -> listOf(schedule.date)
    }
}
