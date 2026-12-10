package com.idoz.taskmanager.core

import java.time.LocalDate

/** Planification d'une tâche. L'incrément 1 ne gère que la tâche ponctuelle à date fixe. */
sealed interface Schedule {
    data class OneOff(val date: LocalDate) : Schedule
}

data class Task(
    val id: Long,
    val name: String,
    val sticker: Sticker,
    val schedule: Schedule,
)

enum class OccurrenceStatus { TODO, DONE, MISSED, CANCELLED }

/** Une occurrence = une fois où la tâche doit être faite. Elles sont matérialisées en base. */
data class Occurrence(
    val id: Long,
    val taskId: Long,
    val date: LocalDate,
    val status: OccurrenceStatus,
)

/** Occurrence enrichie des informations de sa tâche, pour l'affichage. */
data class OccurrenceView(
    val occurrenceId: Long,
    val taskId: Long,
    val taskName: String,
    val sticker: Sticker,
    val date: LocalDate,
    val status: OccurrenceStatus,
)
