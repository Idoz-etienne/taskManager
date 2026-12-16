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
     * @param blocked jours où la tâche ne peut pas être faite (absence, tâche « domicile uniquement ») :
     *   une date flexible n'y est jamais décalée, elle est manquée (comme à la borne de l'occurrence suivante).
     */
    fun update(
        occurrence: Occurrence,
        policy: DelayPolicy,
        nextStart: LocalDate?,
        today: LocalDate,
        blocked: (LocalDate) -> Boolean = { false },
    ): Occurrence {
        var current = occurrence
        while (true) {
            val next = step(current, policy, nextStart, today, blocked)
            if (next == current) return current
            current = next
        }
    }

    /** Un changement élémentaire (un décalage d'un jour ou le passage en manquée), ou rien. */
    private fun step(
        o: Occurrence,
        policy: DelayPolicy,
        nextStart: LocalDate?,
        today: LocalDate,
        blocked: (LocalDate) -> Boolean,
    ): Occurrence {
        if (o.status != OccurrenceStatus.TODO) return o
        return when (policy) {
            DelayPolicy.FIRM -> if (o.date.isBefore(today)) o.missed() else o
            DelayPolicy.FLEXIBLE -> {
                if (!o.date.isBefore(today)) return o
                val shifted = o.date.plusDays(1)
                val allowed = o.shifts < MAX_SHIFTS && (nextStart == null || shifted.isBefore(nextStart)) && !blocked(shifted)
                if (allowed) o.copy(date = shifted, endDate = shifted, shifts = o.shifts + 1) else o.missed()
            }
            DelayPolicy.SLOT -> if (!today.isBefore(missedFrom(o, nextStart))) o.missed() else o
        }
    }

    /**
     * Bouton « Décaler » des notifications (incrément 7) : une date flexible à faire aujourd'hui
     * est reportée d'un jour, aux mêmes conditions qu'un décalage automatique (2 au plus, avant
     * l'occurrence suivante, jamais sur un jour bloqué). Le décalage compte dans la limite.
     * Renvoie null si ce n'est pas permis (date ferme, créneau, autre jour, limite atteinte…).
     */
    fun postpone(
        o: Occurrence,
        policy: DelayPolicy,
        nextStart: LocalDate?,
        today: LocalDate,
        blocked: (LocalDate) -> Boolean = { false },
    ): Occurrence? {
        if (policy != DelayPolicy.FLEXIBLE || o.status != OccurrenceStatus.TODO || o.date != today) return null
        val shifted = o.date.plusDays(1)
        val allowed = o.shifts < MAX_SHIFTS && (nextStart == null || shifted.isBefore(nextStart)) && !blocked(shifted)
        return if (allowed) o.copy(date = shifted, endDate = shifted, shifts = o.shifts + 1) else null
    }

    /** Premier jour où un créneau non fait est manqué. */
    fun missedFrom(slot: Occurrence, nextStart: LocalDate?): LocalDate =
        nextStart ?: slot.endDate.plusDays(ONE_OFF_SLOT_GRACE_DAYS)

    private fun Occurrence.missed() = copy(status = OccurrenceStatus.MISSED)

    /**
     * Bouton « Déjà faite » de la notification de décalage (US-25) : le décalage est annulé et
     * l'occurrence est faite à sa date d'origine (le fantôme redevient une gommette verte).
     * Valable pour une date décalée encore à faire, ou manquée après ses décalages (notification
     * restée sans réponse). Renvoie null si rien ne change (pas décalée, déjà faite, annulée).
     */
    fun doneAtOrigin(o: Occurrence): Occurrence? {
        if (o.shifts == 0 || o.status == OccurrenceStatus.DONE || o.status == OccurrenceStatus.CANCELLED) return null
        val origin = o.originalDate
        return o.copy(date = origin, endDate = origin, shifts = 0, status = OccurrenceStatus.DONE)
    }

    /**
     * Décalage à notifier (US-25) entre l'état [before] et l'état [after] d'une même mise à jour :
     * l'occurrence a glissé et reste à faire. Un rattrapage qui la fait glisser puis la rend
     * manquée ne notifie rien (le décalage n'est plus d'actualité).
     */
    fun shiftToNotify(before: Occurrence, after: Occurrence): Boolean =
        after.status == OccurrenceStatus.TODO && after.shifts > before.shifts
}

/** Décalage d'une date flexible, à notifier (US-25). */
data class ShiftNotice(
    val occurrenceId: Long,
    val taskId: Long,
    val taskName: String,
    /** Date d'origine de l'occurrence. */
    val originalDate: LocalDate,
    /** Nouvelle date. */
    val newDate: LocalDate,
    val shifts: Int,
    /** « Décaler » encore permis depuis la notification (incrément 7). */
    val postponable: Boolean = false,
) {
    /** Dernier décalage possible : non faite à cette date, l'occurrence sera manquée. */
    val isLast: Boolean get() = shifts >= DelayEngine.MAX_SHIFTS
}
