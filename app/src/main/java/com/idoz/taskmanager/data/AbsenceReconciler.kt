package com.idoz.taskmanager.data

import com.idoz.taskmanager.core.AbsenceCalendar
import com.idoz.taskmanager.core.AbsenceEngine
import com.idoz.taskmanager.core.AbsenceInput
import com.idoz.taskmanager.core.AbsenceOutcome
import com.idoz.taskmanager.core.ConflictOption
import com.idoz.taskmanager.core.DateSpan
import com.idoz.taskmanager.core.OccurrenceEngine
import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.core.isRecurring
import java.time.LocalDate

/**
 * Adaptation des occurrences aux absences (incréments 5 et 7, US-28 à US-32), sortie de
 * [TaskRepository] (lot B2) : retour à l'état d'origine, application des absences actuelles,
 * conflits à arbitrer. Appelée à l'intérieur des transactions de [TaskRepository].
 */
internal class AbsenceReconciler(
    db: AppDatabase,
    private val today: () -> LocalDate,
    private val events: OccurrenceEvents,
) {
    private val taskDao = db.taskDao()
    private val occurrenceDao = db.occurrenceDao()
    private val absenceDao = db.absenceDao()

    suspend fun calendar(): AbsenceCalendar = AbsenceCalendar(absenceDao.all().map { it.toAbsence() })

    /** Défait les adaptations aux absences des occurrences futures d'une tâche (avant de la modifier). */
    suspend fun revertTask(taskId: Long) {
        val today = today().toEpochDay()
        val reverted = occurrenceDao.openFrom(today)
            .filter { it.taskId == taskId && isAdjustable(it, today) && it.awayAction != null }
            .map { it.reverted() }
        if (reverted.isNotEmpty()) occurrenceDao.updateAll(reverted)
    }

    /** Adapte aux absences les occurrences dont la période (actuelle ou d'origine) touche [spans]. */
    suspend fun reconcileSpans(changes: ConflictChanges, spans: List<DateSpan>) =
        reconcile(changes) { e ->
            val current = DateSpan(e.date.toDate(), (e.endDate ?: e.date).toDate())
            val origin = e.originDate?.let { DateSpan(it.toDate(), (e.originEnd ?: it).toDate()) }
            spans.any { s -> s.overlaps(current) || (origin != null && s.overlaps(origin)) }
        }

    /**
     * Cœur de l'adaptation : chaque occurrence retenue par [filter] revient à son état d'origine,
     * puis les absences actuelles lui sont appliquées (annulation, réduction, ou conflit à arbitrer).
     */
    suspend fun reconcile(changes: ConflictChanges, filter: (OccurrenceEntity) -> Boolean) {
        val today = today()
        val todayDay = today.toEpochDay()
        val cal = calendar()
        val candidates = occurrenceDao.openFrom(todayDay).filter { isAdjustable(it, todayDay) && filter(it) }
        if (candidates.isEmpty()) return
        val tasks = taskDao.byIds(candidates.map { it.taskId }.distinct()).filter { it.active }.associateBy { it.id }
        candidates.forEach { entity ->
            val task = tasks[entity.taskId] ?: return@forEach
            val base = entity.reverted()
            val wasPending = entity.awayAction == AWAY_PENDING
            val outcome = AbsenceEngine.evaluate(inputOf(base, task), cal, today)
            val written = write(base, outcome, today, null, original = entity)
            if (written?.awayAction == AWAY_PENDING && !wasPending) changes.created++
        }
    }

    /**
     * Enregistre le résultat de [outcome] pour [base] (occurrence dans son état d'origine).
     * Conflit : [choice] s'il est donné et possible, sinon en attente tant que l'échéance n'est
     * pas atteinte, puis choix par défaut. Renvoie l'entité écrite (null si rien n'a changé).
     */
    suspend fun write(
        base: OccurrenceEntity,
        outcome: AbsenceOutcome,
        today: LocalDate,
        choice: ConflictOption?,
        original: OccurrenceEntity = base,
    ): OccurrenceEntity? {
        val clean = base.copy(awayAction = null, conflictSince = null)
        val occ = clean.toOccurrence()
        val result = when (outcome) {
            AbsenceOutcome.Untouched -> clean
            AbsenceOutcome.Cancelled -> clean.adapted(AbsenceEngine.applyAuto(occ, outcome)!!, AWAY_CANCELLED)
            is AbsenceOutcome.Reduced -> clean.adapted(AbsenceEngine.applyAuto(occ, outcome)!!, AWAY_REDUCED)
            is AbsenceOutcome.Conflict -> {
                val chosen = choice?.let { c -> AbsenceEngine.resolve(occ, outcome, c)?.let { it to c } }
                when {
                    chosen != null -> clean.adapted(chosen.first, chosen.second.name)
                    AbsenceEngine.isDue(outcome, today) ->
                        clean.adapted(AbsenceEngine.resolve(occ, outcome, outcome.default)!!, outcome.default.name)
                    else -> clean.copy(
                        awayAction = AWAY_PENDING,
                        conflictSince = base.conflictSince ?: today.toEpochDay(),
                    )
                }
            }
        }
        if (result == original) return null
        // Choix « Manquée » (M6) : rattrapable 7 jours à partir du choix.
        val missedNow = result.status == OccurrenceStatus.MISSED.name && original.status != OccurrenceStatus.MISSED.name
        val stamped = if (missedNow) result.copy(missedOn = today.toEpochDay()) else result
        occurrenceDao.update(stamped)
        return stamped
    }

    suspend fun inputOf(entity: OccurrenceEntity, task: TaskEntity): AbsenceInput {
        val siblings = occurrenceDao.forTask(task.id).filter { it.id != entity.id }
        val origin = entity.originDate ?: (entity.date - entity.shifts)
        val previous = siblings.filter { (it.originDate ?: (it.date - it.shifts)) < origin }
            .maxOfOrNull { maxOf(it.endDate ?: it.date, it.originEnd ?: it.originDate ?: Long.MIN_VALUE) }
        val schedule = task.schedule()
        // Dernière occurrence matérialisée (horizon d'un an) : la suivante est calculée.
        val next = siblings.map { it.originDate ?: (it.date - it.shifts) }.filter { it > origin }.minOrNull()
            ?: OccurrenceEngine.nextStartAfter(schedule, origin.toDate())?.toEpochDay()
        return AbsenceInput(
            occurrence = entity.toOccurrence(),
            isSlot = task.scheduleType == TYPE_SLOT,
            firm = task.firm && task.scheduleType != TYPE_SLOT,
            recurring = schedule.isRecurring,
            awayOk = task.awayOk,
            previousEnd = previous?.toDate(),
            nextStart = next?.toDate(),
        )
    }

    /** Nouveaux conflits créés pendant une transaction, notifiés après. */
    inner class ConflictChanges {
        var created = 0

        fun reset() {
            created = 0
        }

        suspend fun notify() {
            if (created > 0) events.onConflicts(created, occurrenceDao.pendingCount())
        }
    }
}
