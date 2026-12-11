package com.idoz.taskmanager.core

import java.time.LocalDate

/**
 * Prise d'avance d'une tâche (US-36). [next] : prochaine occurrence à faire ; [doneAhead] :
 * dernière occurrence cochée en avance (annulable), ou null.
 */
data class TaskAhead(val next: Occurrence?, val doneAhead: Occurrence?)

/**
 * Règles de la prise d'avance (US-36), depuis la fenêtre d'un jour du calendrier.
 * - Au plus [MAX_DAYS_AHEAD] jours à l'avance (début de l'occurrence).
 * - Seule la prochaine occurrence à faire d'une tâche se coche (la plus ancienne à faire : un
 *   créneau en retard passe avant). Les occurrences annulées ou manquées ne comptent pas.
 * - Une occurrence est « faite en avance » si elle est faite et commence après aujourd'hui.
 *   Seule la dernière d'entre elles s'annule, pour garder les occurrences faites d'un seul tenant.
 * - Cochée, elle sort du « à faire » et du rappel du jour, n'est plus décalée ni touchée par
 *   les absences ; son conflit d'absence en attente disparaît.
 */
object AheadRules {

    /** Une occurrence se coche au plus 7 jours avant son début (demande du 11 déc.). */
    const val MAX_DAYS_AHEAD = 7L

    private val chronological = compareBy<Occurrence>({ it.date }, { it.id })

    /** Prochaine occurrence à faire parmi les occurrences d'une même tâche. */
    fun nextTodo(occurrences: List<Occurrence>): Occurrence? =
        occurrences.filter { it.status == OccurrenceStatus.TODO }.minWithOrNull(chronological)

    /** Dernière occurrence faite en avance (début après [today]) d'une même tâche. */
    fun lastDoneAhead(occurrences: List<Occurrence>, today: LocalDate): Occurrence? =
        occurrences.filter { it.status == OccurrenceStatus.DONE && it.date.isAfter(today) }.maxWithOrNull(chronological)

    /** Résumé par tâche, pour toutes les tâches présentes dans [occurrences]. */
    fun summarize(occurrences: List<Occurrence>, today: LocalDate): Map<Long, TaskAhead> =
        occurrences.groupBy { it.taskId }.mapValues { (_, list) -> TaskAhead(nextTodo(list), lastDoneAhead(list, today)) }

    /**
     * [occurrence] peut passer à « faite » : à faire, et soit déjà due (début ≤ aujourd'hui,
     * cas du swipe de l'accueil), soit la prochaine à faire de sa tâche ([siblings]) et
     * commençant dans [MAX_DAYS_AHEAD] jours au plus.
     */
    fun canMarkDone(occurrence: Occurrence, siblings: List<Occurrence>, today: LocalDate): Boolean =
        canMarkDone(occurrence.id, occurrence.date, occurrence.status, nextTodo(siblings)?.id, today)

    /** Même règle, à partir de l'identifiant de la prochaine occurrence à faire de la tâche (affichage). */
    fun canMarkDone(id: Long, start: LocalDate, status: OccurrenceStatus, nextTodoId: Long?, today: LocalDate): Boolean =
        status == OccurrenceStatus.TODO &&
            (!start.isAfter(today) || (nextTodoId == id && !start.isAfter(today.plusDays(MAX_DAYS_AHEAD))))

    /** [occurrence] faite en avance peut revenir « à faire » : c'est la dernière cochée en avance. */
    fun canUndoAhead(occurrence: Occurrence, siblings: List<Occurrence>, today: LocalDate): Boolean =
        lastDoneAhead(siblings, today)?.id == occurrence.id
}
