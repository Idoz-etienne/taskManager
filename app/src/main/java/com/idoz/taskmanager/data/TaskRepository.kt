package com.idoz.taskmanager.data

import androidx.room.withTransaction
import com.idoz.taskmanager.core.Clock
import com.idoz.taskmanager.core.DelayEngine
import com.idoz.taskmanager.core.DelayPolicy
import com.idoz.taskmanager.core.OccurrenceEngine
import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.core.OccurrenceView
import com.idoz.taskmanager.core.Planner
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.core.ShiftNotice
import com.idoz.taskmanager.core.StickerAllocation
import com.idoz.taskmanager.core.StickerAllocator
import com.idoz.taskmanager.core.Task
import com.idoz.taskmanager.core.TaskRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate

/**
 * Événements d'occurrences utiles aux notifications (US-25), appelés hors transaction.
 * Le dépôt ne connaît pas Android : l'app branche ici ses notifications.
 */
interface OccurrenceEvents {
    /** Des dates flexibles viennent d'être décalées et restent à faire. */
    fun onShifted(notices: List<ShiftNotice>) {}

    /** Une occurrence est réglée (faite) : son éventuelle notification de décalage n'a plus lieu d'être. */
    fun onSettled(occurrenceId: Long) {}

    companion object {
        val NONE = object : OccurrenceEvents {}
    }
}

class TaskRepository(
    private val db: AppDatabase,
    private val clock: Clock,
    private val now: () -> Long = System::currentTimeMillis,
    private val events: OccurrenceEvents = OccurrenceEvents.NONE,
) {
    private val taskDao = db.taskDao()
    private val occurrenceDao = db.occurrenceDao()

    fun today(): LocalDate = clock.today()

    /** Gommette qui serait attribuée à la prochaine tâche créée. */
    fun observeNextSticker(): Flow<StickerAllocation> =
        taskDao.observeActiveStickers().map { rows -> StickerAllocator.allocate(rows.map { it.toSticker() }) }

    private fun validate(rawName: String, schedule: Schedule) {
        require(TaskRules.validateName(rawName) == null) { "Nom invalide" }
        require(TaskRules.validateSchedule(schedule) == null) { "Planification invalide" }
    }

    /**
     * Crée une tâche et matérialise ses occurrences (US-01, US-03, US-04). [firm] : date ferme
     * (US-05), ignoré pour un créneau. Renvoie la gommette attribuée.
     */
    suspend fun createTask(rawName: String, schedule: Schedule, firm: Boolean = false): StickerAllocation {
        validate(rawName, schedule)
        return db.withTransaction {
            val allocation = StickerAllocator.allocate(taskDao.activeStickers().map { it.toSticker() })
            val taskId = taskDao.insert(
                TaskEntity(
                    name = TaskRules.normalizeName(rawName),
                    shape = allocation.sticker.shape.name,
                    color = allocation.sticker.color.name,
                    scheduleType = TYPE_FIXED,
                    startDate = null,
                    firm = firm && schedule is Schedule.Fixed,
                    createdAt = now(),
                ).withSchedule(schedule),
            )
            occurrenceDao.insertAll(
                OccurrenceEngine.initialSpans(schedule, today()).map { it.toEntity(taskId, schedule) },
            )
            allocation
        }
    }

    /** Raccourci de l'incrément 1. */
    suspend fun createOneOffTask(rawName: String, date: LocalDate): StickerAllocation =
        createTask(rawName, Schedule.Fixed(date))

    suspend fun task(id: Long): Task? = taskDao.byId(id)?.takeIf { it.active }?.toTask()

    /** Tâches actives, triées par nom (US-08). */
    fun observeTasks(): Flow<List<Task>> = taskDao.observeActive().map { list -> list.map { it.toTask() } }

    /**
     * Modifie une tâche (US-09) : le nom change partout, la planification seulement pour
     * les occurrences à venir ; l'historique (faites, manquées) est conservé.
     */
    suspend fun updateTask(id: Long, rawName: String, schedule: Schedule, firm: Boolean = false) {
        validate(rawName, schedule)
        db.withTransaction {
            val entity = taskDao.byId(id)?.takeIf { it.active } ?: return@withTransaction
            val oldSchedule = entity.schedule()
            taskDao.update(
                entity.copy(name = TaskRules.normalizeName(rawName), firm = firm && schedule is Schedule.Fixed)
                    .withSchedule(schedule),
            )
            if (oldSchedule == schedule) return@withTransaction
            val existing = occurrenceDao.forTask(id).map { it.toOccurrence() }
            val plan = OccurrenceEngine.reschedule(existing, oldSchedule, schedule, today())
            if (plan.deleteIds.isNotEmpty()) occurrenceDao.deleteAll(plan.deleteIds)
            occurrenceDao.insertAll(plan.create.map { it.toEntity(id, schedule) })
        }
    }

    /**
     * Supprime une tâche (US-10) : ses occurrences non faites (à venir, ou en retard depuis
     * l'incrément 3) disparaissent, l'historique reste, sa gommette redevient disponible.
     */
    suspend fun deleteTask(id: Long) {
        db.withTransaction {
            val entity = taskDao.byId(id)?.takeIf { it.active } ?: return@withTransaction
            val pending = occurrenceDao.forTask(id).filter { it.status == OccurrenceStatus.TODO.name }
            if (pending.isNotEmpty()) occurrenceDao.deleteAll(pending.map { it.id })
            taskDao.update(entity.copy(active = false))
        }
    }

    /** Prolonge les tâches récurrentes jusqu'à l'horizon d'un an (à chaque ouverture de l'app). */
    suspend fun extendHorizon() {
        db.withTransaction {
            val today = today()
            taskDao.activeRecurring().forEach { task ->
                val schedule = task.schedule()
                val last = occurrenceDao.lastStart(task.id)?.toDate()
                val spans = OccurrenceEngine.extensionSpans(schedule, last, today)
                if (spans.isNotEmpty()) occurrenceDao.insertAll(spans.map { it.toEntity(task.id, schedule) })
            }
        }
    }

    /**
     * Mise à jour des statuts au jour courant (US-19 à US-22) : décalage des dates flexibles,
     * dates fermes et créneaux manqués. Rattrape les jours où l'app n'a pas été ouverte.
     * Une occurrence en suspens d'une tâche supprimée est marquée manquée.
     */
    suspend fun refreshStatuses() {
        val notices = mutableListOf<ShiftNotice>()
        db.withTransaction {
            notices.clear() // transaction rejouée : on repart de zéro
            val today = today()
            val overdue = occurrenceDao.overdue(today.toEpochDay())
            if (overdue.isEmpty()) return@withTransaction
            val tasks = taskDao.byIds(overdue.map { it.taskId }.distinct()).associateBy { it.id }
            overdue.forEach { entity ->
                val task = tasks[entity.taskId] ?: return@forEach
                val occ = entity.toOccurrence()
                val updated = if (!task.active) {
                    occ.copy(status = OccurrenceStatus.MISSED)
                } else {
                    val next = occurrenceDao.nextStart(task.id, occ.originalDate.toEpochDay())?.toDate()
                    val policy = DelayPolicy.of(isSlot = task.scheduleType == TYPE_SLOT, firm = task.firm)
                    DelayEngine.update(occ, policy, next, today)
                }
                if (updated != occ) occurrenceDao.update(entity.withDelay(updated))
                if (DelayEngine.shiftToNotify(occ, updated)) {
                    notices += ShiftNotice(updated.id, task.name, updated.originalDate, updated.date, updated.shifts)
                }
            }
        }
        if (notices.isNotEmpty()) events.onShifted(notices.toList())
    }

    /** À chaque ouverture de l'app et à chaque changement de jour : horizon prolongé, puis statuts. */
    suspend fun refreshDay() {
        extendHorizon()
        refreshStatuses()
    }

    fun observeBetween(from: LocalDate, to: LocalDate): Flow<List<OccurrenceView>> =
        occurrenceDao.observeBetween(from.toEpochDay(), to.toEpochDay()).map { rows -> rows.map { it.toView() } }

    /** Créneaux en retard au jour [today], quelle que soit la semaine affichée (US-22). */
    fun observeOverdue(today: LocalDate): Flow<List<OccurrenceView>> =
        occurrenceDao.observeOverdue(today.toEpochDay()).map { rows -> rows.map { it.toView() } }

    /** Fixe un jour dans un créneau (US-15) ; [day] = null retire le jour fixé. */
    suspend fun pinDay(occurrenceId: Long, day: LocalDate?) {
        db.withTransaction {
            val occ = occurrenceDao.byId(occurrenceId) ?: return@withTransaction
            val task = taskDao.byId(occ.taskId) ?: return@withTransaction
            if (task.scheduleType != TYPE_SLOT) return@withTransaction
            if (day != null) {
                val view = OccurrenceView(
                    occ.id, occ.taskId, task.name, task.sticker(), occ.date.toDate(),
                    OccurrenceStatus.valueOf(occ.status), (occ.endDate ?: occ.date).toDate(), isSlot = true,
                )
                if (!Planner.canPin(view, day, today())) return@withTransaction
            }
            occurrenceDao.updatePinned(occurrenceId, day?.toEpochDay())
        }
    }

    suspend fun markDone(occurrenceId: Long) {
        val current = occurrenceDao.status(occurrenceId)?.let(OccurrenceStatus::valueOf) ?: return
        val next = Planner.markDone(current) ?: return
        occurrenceDao.updateStatus(occurrenceId, next.name, now())
        events.onSettled(occurrenceId)
    }

    /**
     * « Déjà faite » depuis la notification de décalage (US-25) : décalage annulé, occurrence
     * faite à sa date d'origine. Renvoie vrai si l'occurrence a changé.
     */
    suspend fun markDoneAtOrigin(occurrenceId: Long): Boolean {
        val changed = db.withTransaction {
            val entity = occurrenceDao.byId(occurrenceId) ?: return@withTransaction false
            val done = DelayEngine.doneAtOrigin(entity.toOccurrence()) ?: return@withTransaction false
            occurrenceDao.update(entity.withDelay(done).copy(doneAt = now()))
            true
        }
        events.onSettled(occurrenceId)
        return changed
    }

    /** Occurrences de « À faire aujourd'hui » (US-11), pour le rappel quotidien (US-23). */
    suspend fun todayItems(): List<OccurrenceView> {
        val today = today()
        val occurrences = observeBetween(today, today).first() + observeOverdue(today).first()
        return Planner.todayList(today, occurrences.distinctBy { it.occurrenceId })
    }

    suspend fun undoDone(occurrenceId: Long) {
        val current = occurrenceDao.status(occurrenceId)?.let(OccurrenceStatus::valueOf) ?: return
        val next = Planner.undoDone(current) ?: return
        occurrenceDao.updateStatus(occurrenceId, next.name, null)
    }

    /** Export complet (US-34), lu dans une seule transaction pour rester cohérent. */
    suspend fun exportJson(appVersion: String): String = db.withTransaction {
        BackupFormat.export(taskDao.all(), occurrenceDao.all(), exportedAt = now(), appVersion = appVersion)
    }
}
