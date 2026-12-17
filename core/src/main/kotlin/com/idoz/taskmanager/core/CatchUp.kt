package com.idoz.taskmanager.core

import java.time.LocalDate

/**
 * Rattraper une tâche manquée (incrément 13, RAT-01 à RAT-04) : une occurrence manquée peut être
 * déclarée faite après coup, du jour où elle est devenue manquée jusqu'au 7e jour suivant inclus
 * (journées de l'app, début à 4 h). Elle compte alors au jour du rattrapage.
 */
object CatchUp {

    /** Jours de rattrapage après le jour où l'occurrence est devenue manquée. */
    const val DAYS = 7L

    /**
     * Jour où une occurrence est devenue manquée, selon la règle de retard : date fixe (ferme ou
     * flexible après ses décalages) le lendemain de sa date ; créneau au début de l'occurrence
     * suivante ([DelayEngine.missedFrom]).
     */
    fun missedOn(o: Occurrence, policy: DelayPolicy, nextStart: LocalDate?): LocalDate =
        if (policy == DelayPolicy.SLOT) DelayEngine.missedFrom(o, nextStart) else o.date.plusDays(1)

    /** Jour connu à défaut (occurrence manquée avant la 0.13.2, ou par une absence) : lendemain de sa fin. */
    fun fallbackMissedOn(date: LocalDate, endDate: LocalDate): LocalDate = endDate.plusDays(1)

    /** Dernier jour où l'on peut rattraper une occurrence devenue manquée le jour [missedOn]. */
    fun until(missedOn: LocalDate): LocalDate = missedOn.plusDays(DAYS)

    /** Vrai si [o] est manquée et encore rattrapable au jour [today]. */
    fun canCatchUp(o: OccurrenceView, today: LocalDate): Boolean {
        val last = o.catchUpUntil ?: return false
        return o.status == OccurrenceStatus.MISSED && !today.isAfter(last)
    }
}
