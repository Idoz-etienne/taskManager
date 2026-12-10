package com.idoz.taskmanager.core

import java.time.LocalDate

/** Règle de retard applicable à une occurrence, selon sa tâche. */
enum class DelayPolicy {
    /** Date fixe flexible : décalée au lendemain, 2 fois au plus (US-20). */
    FLEXIBLE,

    /** Date ferme : manquée dès le lendemain (US-21). */
    FIRM,

    /** Créneau : en retard après sa période, manqué au début de l'occurrence suivante (US-22). */
    SLOT,
    ;

    companion object {
        fun of(isSlot: Boolean, firm: Boolean): DelayPolicy = when {
            isSlot -> SLOT
            firm -> FIRM
            else -> FLEXIBLE
        }
    }
}

/**
 * Mise à jour quotidienne des statuts (US-19 à US-22). Fonction pure de la date du jour :
 * appliquée après plusieurs jours sans ouvrir l'app, elle donne le même résultat que des
 * passages quotidiens (rattrapage).
 */
object DelayEngine {

    /** Nombre maximal de décalages d'une date flexible. */
    const val MAX_SHIFTS = 2

    /** Créneau ponctuel (sans occurrence suivante) : manqué ce nombre de jours après sa fin. */
    const val ONE_OFF_SLOT_GRACE_DAYS = 7L

    /**
     * Statut de [occurrence] au jour [today].
     * @param nextStart début (d'origine) de l'occurrence suivante de la même tâche, ou null s'il n'y en a pas.
     */
    fun update(occurrence: Occurrence, policy: DelayPolicy, nextStart: LocalDate?, today: LocalDate): Occurrence {
        var current = occurrence
        while (true) {
            val next = step(current, policy, nextStart, today)
            if (next == current) return current
            current = next
        }
    }

    /** Un changement élémentaire (un décalage d'un jour ou le passage en manquée), ou rien. */
    private fun step(o: Occurrence, policy: DelayPolicy, nextStart: LocalDate?, today: LocalDate): Occurrence {
        if (o.status != OccurrenceStatus.TODO) return o
        return when (policy) {
            DelayPolicy.FIRM -> if (o.date.isBefore(today)) o.missed() else o
            DelayPolicy.FLEXIBLE -> {
                if (!o.date.isBefore(today)) return o
                val shifted = o.date.plusDays(1)
                val allowed = o.shifts < MAX_SHIFTS && (nextStart == null || shifted.isBefore(nextStart))
                if (allowed) o.copy(date = shifted, endDate = shifted, shifts = o.shifts + 1) else o.missed()
            }
            DelayPolicy.SLOT -> if (!today.isBefore(missedFrom(o, nextStart))) o.missed() else o
        }
    }

    /** Premier jour où un créneau non fait est manqué. */
    fun missedFrom(slot: Occurrence, nextStart: LocalDate?): LocalDate =
        nextStart ?: slot.endDate.plusDays(ONE_OFF_SLOT_GRACE_DAYS)

    private fun Occurrence.missed() = copy(status = OccurrenceStatus.MISSED)
}
