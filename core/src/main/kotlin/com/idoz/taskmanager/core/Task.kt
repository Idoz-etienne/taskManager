package com.idoz.taskmanager.core

import java.time.LocalDate

/**
 * Récurrence d'une tâche, appliquée à sa date (date fixe) ou à sa période (créneau).
 * Le point de départ est toujours la date de début saisie à la création.
 */
sealed interface Recurrence {
    /** Tâche ponctuelle : une seule occurrence. */
    data object None : Recurrence

    /** Toutes les [weeks] semaines (1 = chaque semaine). */
    data class EveryWeeks(val weeks: Int) : Recurrence

    /** Chaque mois, même numéro de jour ; le 31 devient le dernier jour des mois plus courts. */
    data object MonthlySameDate : Recurrence

    /** Chaque mois, même rang de jour de semaine (ex. 1er samedi) ; un 5ᵉ devient « le dernier ». */
    data object MonthlySameWeekday : Recurrence
}

/** Intervalle de dates inclusif. */
data class DateSpan(val start: LocalDate, val end: LocalDate) {
    init {
        require(!end.isBefore(start)) { "fin avant début" }
    }

    operator fun contains(day: LocalDate): Boolean = !day.isBefore(start) && !day.isAfter(end)
}

/** Planification d'une tâche. */
sealed interface Schedule {
    val start: LocalDate
    val recurrence: Recurrence

    /** Date fixe : une date (première occurrence), éventuellement répétée. */
    data class Fixed(override val start: LocalDate, override val recurrence: Recurrence = Recurrence.None) : Schedule

    /** Créneau : période [start, end] où la tâche peut être faite, éventuellement répétée. */
    data class Slot(
        override val start: LocalDate,
        val end: LocalDate,
        override val recurrence: Recurrence = Recurrence.None,
    ) : Schedule

}

val Schedule.isRecurring: Boolean get() = recurrence != Recurrence.None
val Schedule.isSlot: Boolean get() = this is Schedule.Slot

data class Task(
    val id: Long,
    val name: String,
    val sticker: Sticker,
    val schedule: Schedule,
    /**
     * Date ferme (US-05) : non faite à sa date, elle est manquée dès le lendemain.
     * Sinon (défaut) date flexible : décalée au lendemain, 2 fois au plus (US-20).
     * Toujours faux pour un créneau.
     */
    val firm: Boolean = false,
    /** Faisable hors domicile (US-06) : jamais touchée par les absences. */
    val awayOk: Boolean = false,
    /** Catégorie (incrément 8), facultative. */
    val categoryId: Long? = null,
    /**
     * Forme changée à la main pour cette tâche : elle ne suit plus la forme de sa catégorie
     * quand celle-ci change.
     */
    val shapeCustom: Boolean = false,
    /** Saison et pause (F5) ; seulement pour une tâche récurrente. */
    val activity: Activity = Activity.ALWAYS,
)

/**
 * Statuts stockés. « En retard » n'est pas stocké : c'est un créneau à faire dont la
 * période est terminée (voir [Planner.isLate]).
 */
enum class OccurrenceStatus { TODO, DONE, MISSED, CANCELLED }

/**
 * Une occurrence = une fois où la tâche doit être faite. Elles sont matérialisées en base.
 * Pour un créneau, [date] est le premier jour de la période et [endDate] le dernier ;
 * [pinnedDate] est le jour fixé par l'utilisateur dans la période (US-15).
 * Pour une date flexible décalée (US-20), [date] est la date actuelle et [shifts] le nombre
 * de décalages d'un jour : la date d'origine est `date - shifts`.
 */
data class Occurrence(
    val id: Long,
    val taskId: Long,
    val date: LocalDate,
    val status: OccurrenceStatus,
    val endDate: LocalDate = date,
    val pinnedDate: LocalDate? = null,
    val shifts: Int = 0,
) {
    val originalDate: LocalDate get() = date.minusDays(shifts.toLong())
}

/** Occurrence enrichie des informations de sa tâche, pour l'affichage. */
data class OccurrenceView(
    val occurrenceId: Long,
    val taskId: Long,
    val taskName: String,
    val sticker: Sticker,
    val date: LocalDate,
    val status: OccurrenceStatus,
    val endDate: LocalDate = date,
    val pinnedDate: LocalDate? = null,
    val isSlot: Boolean = false,
    /** Nombre de décalages subis (date flexible, US-20). */
    val shifts: Int = 0,
    /** Date ferme (US-05). */
    val isFirm: Boolean = false,
    /** Faisable hors domicile (US-06). */
    val awayOk: Boolean = false,
    /** Conflit avec une absence en attente d'arbitrage (US-31). */
    val pendingConflict: Boolean = false,
    /** Jour de l'app où l'occurrence a été faite (incrément 13 : gommette d'un créneau fait). */
    val doneDay: LocalDate? = null,
    /** Jour où elle est devenue manquée (incrément 13, RAT-02) ; null si elle ne l'est pas. */
    val missedOn: LocalDate? = null,
    /** Heure du rattrapage d'une manquée (RAT-01) ; null si elle n'a pas été rattrapée. */
    val caughtUpAt: java.time.LocalDateTime? = null,
    /** Heure de réalisation (« Fait aujourd'hui ») ; null si elle n'est pas faite. */
    val doneAt: java.time.LocalDateTime? = null,
) {
    /** Dernier jour de rattrapage d'une manquée (RAT-02). */
    val catchUpUntil: LocalDate?
        get() = if (status == OccurrenceStatus.MISSED) missedOn?.let(CatchUp::until) else null

    val originalDate: LocalDate get() = date.minusDays(shifts.toLong())

    /** Jours quittés par les décalages : une gommette fantôme sur chacun. */
    val ghostDates: List<LocalDate> get() = (shifts downTo 1).map { date.minusDays(it.toLong()) }
}
