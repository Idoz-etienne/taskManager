package com.idoz.taskmanager.data

import androidx.room.withTransaction
import com.idoz.taskmanager.core.AheadRules
import com.idoz.taskmanager.core.Clock
import com.idoz.taskmanager.core.TaskAhead
import com.idoz.taskmanager.core.CatchUp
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
import com.idoz.taskmanager.core.StickerPicker
import com.idoz.taskmanager.core.Task
import com.idoz.taskmanager.core.TaskRules
import com.idoz.taskmanager.core.Absence
import com.idoz.taskmanager.core.Category
import com.idoz.taskmanager.core.CategoryRules
import com.idoz.taskmanager.core.StickerShape
import com.idoz.taskmanager.core.AbsenceCalendar
import com.idoz.taskmanager.core.AbsenceEngine
import com.idoz.taskmanager.core.AbsenceInput
import com.idoz.taskmanager.core.AbsenceOutcome
import com.idoz.taskmanager.core.AbsenceRules
import com.idoz.taskmanager.core.ConflictOption
import com.idoz.taskmanager.core.DateSpan
import com.idoz.taskmanager.core.Occurrence
import com.idoz.taskmanager.core.isRecurring
import com.idoz.taskmanager.core.Stats
import com.idoz.taskmanager.core.StatsSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.ZoneId

/**
 * Événements d'occurrences utiles aux notifications (US-25), appelés hors transaction.
 * Le dépôt ne connaît pas Android : l'app branche ici ses notifications.
 */
interface OccurrenceEvents {
    /** Des dates flexibles viennent d'être décalées et restent à faire. */
    fun onShifted(notices: List<ShiftNotice>) {}

    /**
     * Une occurrence de la tâche [taskId] est réglée (faite ou décalée depuis une notification) :
     * sa notification n'a plus lieu d'être.
     */
    fun onSettled(occurrenceId: Long, taskId: Long) {}

    /**
     * Le nombre de conflits d'absence à arbitrer a changé (US-33) : [created] nouveaux conflits,
     * [pending] en attente au total (0 : plus rien à arbitrer).
     */
    fun onConflicts(created: Int, pending: Int) {}

    companion object {
        val NONE = object : OccurrenceEvents {}
    }
}

/** Résultat de l'enregistrement d'une catégorie (incrément 8). */
sealed interface CategoryResult {
    data class Saved(val category: Category) : CategoryResult
    data class Invalid(val error: CategoryRules.NameError) : CategoryResult
}

/** Valeur de `updateTask(categoryId = …)` qui laisse la catégorie inchangée. */
const val KEEP_CATEGORY = -1L

class TaskRepository(
    private val db: AppDatabase,
    private val clock: Clock,
    /**
     * Instant courant en millisecondes (heure de réalisation, dates de création, export). Par
     * défaut l'heure de l'app, pour rester cohérent avec le temps simulé des outils de test.
     */
    private val now: () -> Long = { clock.now().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() },
    private val events: OccurrenceEvents = OccurrenceEvents.NONE,
    /** Hasard du tirage des surprises (incrément 11), injectable pour les tests. */
    badgeRandom: kotlin.random.Random = kotlin.random.Random.Default,
) {
    /** Badges (incrément 11) : recalculés après chaque coche, jour choisi, import, et chaque jour. */
    val badges = BadgeRepository(db, clock, badgeRandom)

    private val taskDao = db.taskDao()
    private val occurrenceDao = db.occurrenceDao()
    private val absenceDao = db.absenceDao()
    private val categoryDao = db.categoryDao()

    fun today(): LocalDate = clock.today()

    /** Heure de l'app (simulée dans les Outils de test). */
    fun appNow(): java.time.LocalDateTime = clock.now()

    /** Gommettes des tâches actives (choix de gommette, US-07). */
    fun observeUsedStickers(): Flow<List<com.idoz.taskmanager.core.Sticker>> =
        taskDao.observeActiveStickers().map { rows -> rows.map { it.toSticker() } }

    /** Gommette qui serait attribuée à la prochaine tâche créée. */
    fun observeNextSticker(): Flow<StickerAllocation> =
        taskDao.observeActiveStickers().map { rows -> StickerAllocator.allocate(rows.map { it.toSticker() }) }

    private fun validate(rawName: String, schedule: Schedule) {
        require(TaskRules.validateName(rawName) == null) { "Nom invalide" }
        require(TaskRules.validateSchedule(schedule) == null) { "Planification invalide" }
    }

    /**
     * Crée une tâche et matérialise ses occurrences (US-01, US-03, US-04). [firm] : date ferme
     * (US-05), ignoré pour un créneau. [sticker] : gommette choisie (US-07), retenue si elle est
     * libre (ou si les 64 sont prises) ; sinon, ou si null, attribution automatique, à la forme
     * de la catégorie [categoryId] s'il y en a une (incrément 8). Renvoie la gommette attribuée.
     */
    suspend fun createTask(
        rawName: String,
        schedule: Schedule,
        firm: Boolean = false,
        awayOk: Boolean = false,
        sticker: com.idoz.taskmanager.core.Sticker? = null,
        categoryId: Long? = null,
    ): StickerAllocation {
        validate(rawName, schedule)
        val changes = ConflictChanges()
        val result = db.withTransaction {
            changes.reset()
            val used = taskDao.activeStickers().map { it.toSticker() }
            val category = categoryId?.let { categoryDao.byId(it) }?.toCategory()
            val allocation = sticker?.takeIf { StickerPicker.canChoose(it, used) }
                ?.let { StickerAllocation(it, isDuplicate = it in used) }
                ?: category?.let { CategoryRules.stickerFor(it.shape, null, used) }
                ?: StickerAllocator.allocate(used)
            val taskId = taskDao.insert(
                TaskEntity(
                    name = TaskRules.normalizeName(rawName),
                    shape = allocation.sticker.shape.name,
                    color = allocation.sticker.color.name,
                    scheduleType = TYPE_FIXED,
                    startDate = null,
                    firm = firm && schedule is Schedule.Fixed,
                    awayOk = awayOk,
                    createdAt = now(),
                    categoryId = category?.id,
                    shapeCustom = category != null && allocation.sticker.shape != category.shape,
                ).withSchedule(schedule),
            )
            occurrenceDao.insertAll(
                OccurrenceEngine.initialSpans(schedule, today()).map { it.toEntity(taskId, schedule) },
            )
            reconcile(changes) { it.taskId == taskId } // conflits détectés à la création (US-31)
            allocation
        }
        changes.notify()
        return result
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
     * [categoryId] : nouvelle catégorie (null = aucune), ou [KEEP_CATEGORY] pour ne pas y toucher.
     * Sans gommette choisie, une tâche qui change de catégorie en prend la forme. La forme est
     * « changée à la main » si elle diffère de celle de la catégorie.
     */
    suspend fun updateTask(
        id: Long,
        rawName: String,
        schedule: Schedule,
        firm: Boolean = false,
        awayOk: Boolean? = null,
        sticker: com.idoz.taskmanager.core.Sticker? = null,
        categoryId: Long? = KEEP_CATEGORY,
    ) {
        validate(rawName, schedule)
        val changes = ConflictChanges()
        db.withTransaction {
            changes.reset()
            val entity = taskDao.byId(id)?.takeIf { it.active } ?: return@withTransaction
            val oldSchedule = entity.schedule()
            val newFirm = firm && schedule is Schedule.Fixed
            val newAwayOk = awayOk ?: entity.awayOk
            // Nouvelle gommette (US-07) seulement si elle est libre ; sinon la gommette actuelle reste.
            val own = entity.sticker()
            val used = taskDao.activeStickers().map { r -> r.toSticker() }
            val newCategoryId = if (categoryId == KEEP_CATEGORY) entity.categoryId else categoryId
            val category = newCategoryId?.let { categoryDao.byId(it) }?.toCategory()
            // Gommette inchangée et nouvelle catégorie : la tâche en prend la forme.
            val newSticker = sticker?.takeIf { it != own && StickerPicker.canChoose(it, used, own) }
                ?: if (category != null && category.id != entity.categoryId) {
                    CategoryRules.stickerFor(category.shape, own.color, used.toMutableList().apply { remove(own) }).sticker
                } else {
                    own
                }
            taskDao.update(
                entity.copy(
                    name = TaskRules.normalizeName(rawName),
                    firm = newFirm,
                    awayOk = newAwayOk,
                    shape = newSticker.shape.name,
                    color = newSticker.color.name,
                    categoryId = category?.id,
                    shapeCustom = category != null && newSticker.shape != category.shape,
                ).withSchedule(schedule),
            )
            val rulesChanged = newFirm != entity.firm || newAwayOk != entity.awayOk
            if (oldSchedule == schedule && !rulesChanged) return@withTransaction
            // Les adaptations aux absences sont défaites puis recalculées avec la nouvelle tâche.
            revertTask(id)
            if (oldSchedule != schedule) {
                val existing = occurrenceDao.forTask(id).map { it.toOccurrence() }
                val plan = OccurrenceEngine.reschedule(existing, oldSchedule, schedule, today())
                if (plan.deleteIds.isNotEmpty()) occurrenceDao.deleteAll(plan.deleteIds)
                occurrenceDao.insertAll(plan.create.map { it.toEntity(id, schedule) })
            }
            reconcile(changes) { it.taskId == id }
        }
        changes.notify()
    }

    /**
     * Supprime une tâche (US-10) : ses occurrences non faites (à venir, ou en retard depuis
     * l'incrément 3) disparaissent, l'historique reste, sa gommette redevient disponible.
     */
    suspend fun deleteTask(id: Long) {
        db.withTransaction {
            val entity = taskDao.byId(id)?.takeIf { it.active } ?: return@withTransaction
            val today = today().toEpochDay()
            // À faire, ou annulées / manquées à venir à cause d'une absence : elles disparaissent aussi.
            val pending = occurrenceDao.forTask(id).filter {
                it.status == OccurrenceStatus.TODO.name ||
                    (it.awayAction != null && it.status != OccurrenceStatus.DONE.name && (it.originDate ?: it.date) >= today)
            }
            if (pending.isNotEmpty()) occurrenceDao.deleteAll(pending.map { it.id })
            taskDao.update(entity.copy(active = false))
        }
        events.onConflicts(0, occurrenceDao.pendingCount())
    }

    /** Prolonge les tâches récurrentes jusqu'à l'horizon d'un an (à chaque ouverture de l'app). */
    suspend fun extendHorizon() {
        val changes = ConflictChanges()
        db.withTransaction {
            changes.reset()
            val today = today()
            val extended = mutableSetOf<Long>()
            taskDao.activeRecurring().forEach { task ->
                val schedule = task.schedule()
                val last = occurrenceDao.lastStart(task.id)?.toDate()
                val spans = OccurrenceEngine.extensionSpans(schedule, last, today)
                if (spans.isNotEmpty()) {
                    occurrenceDao.insertAll(spans.map { it.toEntity(task.id, schedule) })
                    extended += task.id
                }
            }
            // Nouvelles occurrences : on leur applique les absences déjà saisies.
            if (extended.isNotEmpty()) reconcile(changes) { it.taskId in extended && it.awayAction == null }
        }
        changes.notify()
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
            val calendar = calendar()
            val tasks = taskDao.byIds(overdue.map { it.taskId }.distinct()).associateBy { it.id }
            overdue.forEach { entity ->
                val task = tasks[entity.taskId] ?: return@forEach
                val occ = entity.toOccurrence()
                var missedOn = today // tâche supprimée : manquée le jour du constat
                val updated = if (!task.active) {
                    occ.copy(status = OccurrenceStatus.MISSED)
                } else {
                    val origin = entity.originDate ?: occ.originalDate.toEpochDay()
                    val next = occurrenceDao.nextStart(task.id, origin)?.toDate()
                    val policy = DelayPolicy.of(isSlot = task.scheduleType == TYPE_SLOT, firm = task.firm)
                    // Une tâche « domicile uniquement » n'est jamais décalée dans une absence.
                    val blocked: (LocalDate) -> Boolean = if (task.awayOk) { _ -> false } else calendar::isBlocked
                    DelayEngine.update(occ, policy, next, today, blocked).also {
                        missedOn = minOf(CatchUp.missedOn(it, policy, next), today)
                    }
                }
                if (updated != occ) {
                    val missed = updated.status == OccurrenceStatus.MISSED && occ.status != OccurrenceStatus.MISSED
                    // RAT-02 : jour où elle est devenue manquée, même constaté plus tard (app non ouverte).
                    occurrenceDao.update(entity.withDelay(updated).copy(missedOn = if (missed) missedOn.toEpochDay() else entity.missedOn))
                }
                if (DelayEngine.shiftToNotify(occ, updated)) {
                    val origin = entity.originDate ?: occ.originalDate.toEpochDay()
                    val next = occurrenceDao.nextStart(task.id, origin)?.toDate()
                    val blocked: (LocalDate) -> Boolean = if (task.awayOk) { _ -> false } else calendar::isBlocked
                    val postponable = DelayEngine.postpone(updated, DelayPolicy.FLEXIBLE, next, today, blocked) != null
                    notices += ShiftNotice(updated.id, task.id, task.name, updated.originalDate, updated.date, updated.shifts, postponable)
                }
            }
        }
        if (notices.isNotEmpty()) events.onShifted(notices.toList())
    }

    /**
     * À chaque ouverture de l'app et à chaque changement de jour : horizon prolongé, conflits
     * échus réglés par leur choix par défaut (US-32), puis statuts.
     */
    suspend fun refreshDay() {
        extendHorizon()
        applyDueConflicts()
        refreshStatuses()
        badges.evaluate() // tirage du 1er janvier, anniversaires, badges déjà mérités à la mise à jour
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
                if (!task.awayOk && calendar().isBlocked(day)) return@withTransaction // jour d'absence
            }
            occurrenceDao.updatePinned(occurrenceId, day?.toEpochDay())
        }
        if (day != null) badges.evaluate() // badge « Planificateur » (R04)
    }

    /**
     * Marque une occurrence faite : swipe de l'accueil (occurrence due), ou prise d'avance
     * (US-36) si c'est la prochaine à faire de sa tâche. Un conflit d'absence en attente
     * n'a plus lieu d'être : il disparaît. Renvoie vrai si l'occurrence a changé.
     */
    suspend fun markDone(occurrenceId: Long): Boolean {
        var conflictCleared = false
        val changed = db.withTransaction {
            conflictCleared = false
            val entity = occurrenceDao.byId(occurrenceId) ?: return@withTransaction false
            val siblings = occurrenceDao.forTask(entity.taskId).map { it.toOccurrence() }
            if (!AheadRules.canMarkDone(entity.toOccurrence(), siblings, today())) return@withTransaction false
            conflictCleared = entity.awayAction == AWAY_PENDING
            occurrenceDao.update(
                entity.copy(
                    status = OccurrenceStatus.DONE.name,
                    doneAt = now(),
                    awayAction = if (conflictCleared) null else entity.awayAction,
                    conflictSince = if (conflictCleared) null else entity.conflictSince,
                ),
            )
            true
        }
        if (changed) events.onSettled(occurrenceId, taskIdOf(occurrenceId))
        if (conflictCleared) events.onConflicts(0, occurrenceDao.pendingCount())
        if (changed) badges.evaluate()
        return changed
    }

    /**
     * Rattraper une manquée (incrément 13, RAT-01, RAT-02) : faite maintenant, marquée
     * « rattrapée », tant que le délai de 7 jours court. Badges évalués comme après une coche.
     * Renvoie vrai si l'occurrence a changé.
     */
    suspend fun catchUp(occurrenceId: Long): Boolean {
        val changed = db.withTransaction {
            val row = occurrenceDao.byId(occurrenceId) ?: return@withTransaction false
            if (row.status != OccurrenceStatus.MISSED.name) return@withTransaction false
            val missedOn = row.missedOn?.toDate() ?: CatchUp.fallbackMissedOn(row.date.toDate(), (row.endDate ?: row.date).toDate())
            if (today().isAfter(CatchUp.until(missedOn))) return@withTransaction false
            occurrenceDao.update(row.copy(status = OccurrenceStatus.DONE.name, doneAt = now(), caughtUp = true))
            true
        }
        if (changed) events.onSettled(occurrenceId, taskIdOf(occurrenceId))
        if (changed) badges.evaluate()
        return changed
    }

    /** « Annuler » juste après un rattrapage : l'occurrence redevient manquée, avec son jour de manque. */
    suspend fun undoCatchUp(occurrenceId: Long) {
        db.withTransaction {
            val row = occurrenceDao.byId(occurrenceId) ?: return@withTransaction
            if (!row.caughtUp || row.status != OccurrenceStatus.DONE.name) return@withTransaction
            occurrenceDao.update(row.copy(status = OccurrenceStatus.MISSED.name, doneAt = null, caughtUp = false))
        }
    }

    /**
     * « Déjà faite » depuis la notification de décalage (US-25) : décalage annulé, occurrence
     * faite à sa date d'origine. Renvoie vrai si l'occurrence a changé.
     */
    suspend fun markDoneAtOrigin(occurrenceId: Long): Boolean {
        val changed = db.withTransaction {
            val entity = occurrenceDao.byId(occurrenceId) ?: return@withTransaction false
            val done = DelayEngine.doneAtOrigin(entity.toOccurrence()) ?: return@withTransaction false
            occurrenceDao.update(entity.withDelay(done).copy(doneAt = now(), alreadyDone = true))
            true
        }
        events.onSettled(occurrenceId, taskIdOf(occurrenceId))
        if (changed) badges.evaluate()
        return changed
    }

    private suspend fun taskIdOf(occurrenceId: Long): Long = taskIdOfOccurrence(occurrenceId) ?: -1L

    /** Tâche d'une occurrence, ou null si elle n'existe plus. */
    suspend fun taskIdOfOccurrence(occurrenceId: Long): Long? = occurrenceDao.byId(occurrenceId)?.taskId

    /** Règle de décalage d'une occurrence : décalage manuel possible, ou null (incrément 7). */
    private suspend fun postponed(entity: OccurrenceEntity, task: TaskEntity, calendar: AbsenceCalendar): Occurrence? {
        if (!task.active || task.scheduleType == TYPE_SLOT || task.firm) return null
        val occ = entity.toOccurrence()
        val origin = entity.originDate ?: occ.originalDate.toEpochDay()
        val next = occurrenceDao.nextStart(task.id, origin)?.toDate()
        val blocked: (LocalDate) -> Boolean = if (task.awayOk) { _ -> false } else calendar::isBlocked
        return DelayEngine.postpone(occ, DelayPolicy.FLEXIBLE, next, today(), blocked)
    }

    /**
     * Bouton « Décaler » d'une notification (incrément 7) : la date flexible du jour passe au
     * lendemain, comme un décalage automatique (compté dans la limite de 2). Renvoie vrai si
     * l'occurrence a changé ; faux si ce n'est pas (ou plus) permis.
     */
    suspend fun postpone(occurrenceId: Long): Boolean {
        val changed = db.withTransaction {
            val entity = occurrenceDao.byId(occurrenceId) ?: return@withTransaction false
            val task = taskDao.byId(entity.taskId) ?: return@withTransaction false
            val after = postponed(entity, task, calendar()) ?: return@withTransaction false
            occurrenceDao.update(entity.withDelay(after))
            true
        }
        if (changed) events.onSettled(occurrenceId, taskIdOf(occurrenceId))
        return changed
    }

    /** Occurrences de [items] que « Décaler » peut reporter au lendemain (incrément 7). */
    suspend fun postponableIds(items: List<OccurrenceView>): Set<Long> {
        val calendar = calendar()
        return items.filter { !it.isSlot && !it.isFirm }.mapNotNull { item ->
            val entity = occurrenceDao.byId(item.occurrenceId) ?: return@mapNotNull null
            val task = taskDao.byId(entity.taskId) ?: return@mapNotNull null
            item.occurrenceId.takeIf { postponed(entity, task, calendar) != null }
        }.toSet()
    }

    /** Occurrences de « À faire aujourd'hui » (US-11), pour le rappel quotidien (US-23). */
    suspend fun todayItems(): List<OccurrenceView> {
        val today = today()
        val occurrences = observeBetween(today, today).first() + observeOverdue(today).first()
        return Planner.todayList(today, occurrences.distinctBy { it.occurrenceId }, calendar())
    }

    /**
     * Annule « faite » : bouton « Annuler » proposé juste après avoir coché (swipe de l'accueil
     * ou fenêtre du jour, US-36). Une occurrence cochée en avance revient à faire si c'est la
     * dernière cochée en avance de sa tâche, et les absences lui sont de nouveau appliquées.
     */
    suspend fun undoDone(occurrenceId: Long) {
        val changes = ConflictChanges()
        db.withTransaction {
            changes.reset()
            val entity = occurrenceDao.byId(occurrenceId) ?: return@withTransaction
            val current = OccurrenceStatus.valueOf(entity.status)
            val next = Planner.undoDone(current) ?: return@withTransaction
            val today = today()
            val ahead = entity.date.toDate().isAfter(today)
            if (ahead) {
                val siblings = occurrenceDao.forTask(entity.taskId).map { it.toOccurrence() }
                if (!AheadRules.canUndoAhead(entity.toOccurrence(), siblings, today)) return@withTransaction
            }
            occurrenceDao.updateStatus(occurrenceId, next.name, null)
            if (ahead) reconcile(changes) { it.id == occurrenceId }
        }
        changes.notify()
    }

    /** Prise d'avance (US-36) : prochaine occurrence à faire et dernière faite en avance, par tâche. */
    fun observeAhead(today: LocalDate): Flow<Map<Long, TaskAhead>> =
        occurrenceDao.observeAheadCandidates(today.toEpochDay())
            .map { rows -> AheadRules.summarize(rows.map { it.toOccurrence() }, today) }

    /** Export complet (US-34), lu dans une seule transaction pour rester cohérent. */
    suspend fun exportJson(appVersion: String, preferences: PreferencesBackup? = null): String = db.withTransaction {
        BackupFormat.export(
            taskDao.all(),
            occurrenceDao.all(),
            absenceDao.all(),
            categories = categoryDao.all(),
            badges = BadgeBackup(badges.earnedEntities(), badges.drawEntities(), badges.history().startedOn),
            preferences = preferences,
            exportedAt = now(),
            appVersion = appVersion,
        )
    }

    /**
     * Import (US-35) : remplace toutes les données par celles de [data], dans une seule
     * transaction (en cas d'erreur, rien ne change). Les statuts, l'horizon et les conflits sont
     * ensuite remis au jour courant, comme à l'ouverture de l'app.
     */
    suspend fun importBackup(data: BackupData) {
        db.withTransaction {
            occurrenceDao.clear()
            absenceDao.clear()
            taskDao.clear()
            categoryDao.clear()
            categoryDao.insertAll(data.categories)
            taskDao.insertAll(data.tasks)
            occurrenceDao.insertAll(data.occurrences)
            absenceDao.insertAll(data.absences)
            // Sauvegarde avec badges : on les reprend ; sans badges (ancienne) : recalcul ci-dessous.
            badges.replaceAll(data.badges?.earned.orEmpty(), data.badges?.draws.orEmpty())
        }
        refreshDay()
        events.onConflicts(0, occurrenceDao.pendingCount())
    }

    // -------------------------------------------------------------- Catégories (incrément 8)

    /** Catégories, dans l'ordre des noms (US-46). */
    fun observeCategories(): Flow<List<Category>> =
        categoryDao.observeAll().map { list -> CategoryRules.sorted(list.map { it.toCategory() }) }

    suspend fun categories(): List<Category> = CategoryRules.sorted(categoryDao.all().map { it.toCategory() })

    /** Crée une catégorie (US-46, US-47). Nom vide, trop long ou déjà pris : refusé. */
    suspend fun createCategory(rawName: String, shape: StickerShape): CategoryResult = db.withTransaction {
        val error = CategoryRules.validateName(rawName, categoryDao.all().map { it.toCategory() })
        if (error != null) return@withTransaction CategoryResult.Invalid(error)
        val name = CategoryRules.normalizeName(rawName)
        val id = categoryDao.insert(CategoryEntity(name = name, shape = shape.name, createdAt = now()))
        CategoryResult.Saved(Category(id, name, shape))
    }

    /**
     * Renomme une catégorie ou change sa forme (US-46). Une nouvelle forme s'applique à ses
     * tâches actives, sauf à celles dont la forme a été changée à la main (US-49) ; chacune garde
     * sa couleur si le couple est libre, sinon prend une couleur libre de la nouvelle forme.
     */
    suspend fun updateCategory(id: Long, rawName: String, shape: StickerShape): CategoryResult = db.withTransaction {
        val entity = categoryDao.byId(id) ?: return@withTransaction CategoryResult.Invalid(CategoryRules.NameError.EMPTY)
        val error = CategoryRules.validateName(rawName, categoryDao.all().map { it.toCategory() }, ownId = id)
        if (error != null) return@withTransaction CategoryResult.Invalid(error)
        val name = CategoryRules.normalizeName(rawName)
        categoryDao.update(entity.copy(name = name, shape = shape.name))
        if (shape.name != entity.shape) {
            val used = taskDao.activeStickers().map { it.toSticker() }.toMutableList()
            taskDao.activeInCategory(id).filter { !it.shapeCustom }.forEach { task ->
                val own = task.sticker()
                used.remove(own)
                val sticker = CategoryRules.stickerFor(shape, own.color, used).sticker
                used.add(sticker)
                taskDao.update(task.copy(shape = sticker.shape.name, color = sticker.color.name))
            }
        }
        CategoryResult.Saved(Category(id, name, shape))
    }

    /** Supprime une catégorie (US-51) : ses tâches passent « Sans catégorie » et gardent leur gommette. */
    suspend fun deleteCategory(id: Long) {
        db.withTransaction {
            taskDao.clearCategory(id)
            categoryDao.delete(id)
        }
    }

    // ---------------------------------------------------------------- Absences (incrément 5)

    private suspend fun calendar(): AbsenceCalendar = AbsenceCalendar(absenceDao.all().map { it.toAbsence() })

    fun observeAbsences(): Flow<List<Absence>> = absenceDao.observeAll().map { list -> list.map { it.toAbsence() } }

    fun observeCalendar(): Flow<AbsenceCalendar> = observeAbsences().map(::AbsenceCalendar)

    fun observePendingCount(): Flow<Int> = occurrenceDao.observePendingCount()

    /**
     * Outils de test : ajoute une tâche « historique » (date fixe, une occurrence par entrée)
     * avec ses occurrences faites, manquées ou en retard (décalées) telles quelles, sans
     * matérialiser de récurrence (inc.10 : historique à 100 tâches).
     */
    suspend fun addHistory(rawName: String, categoryId: Long?, entries: List<com.idoz.taskmanager.core.HistorySample.Entry>) {
        if (entries.isEmpty()) return
        val zone = ZoneId.systemDefault()
        db.withTransaction {
            val used = taskDao.activeStickers().map { it.toSticker() }
            val category = categoryId?.let { categoryDao.byId(it) }?.toCategory()
            val sticker = category?.let { CategoryRules.stickerFor(it.shape, null, used) } ?: StickerAllocator.allocate(used)
            val first = entries.minOf { it.date.minusDays(it.shifts.toLong()) }
            val taskId = taskDao.insert(
                TaskEntity(
                    name = TaskRules.normalizeName(rawName),
                    shape = sticker.sticker.shape.name,
                    color = sticker.sticker.color.name,
                    scheduleType = TYPE_FIXED,
                    startDate = first.toEpochDay(),
                    createdAt = now(),
                    categoryId = category?.id,
                ),
            )
            occurrenceDao.insertAll(
                entries.map {
                    OccurrenceEntity(
                        taskId = taskId,
                        date = it.date.toEpochDay(),
                        status = it.status.name,
                        doneAt = it.at?.atZone(zone)?.toInstant()?.toEpochMilli(),
                        shifts = it.shifts,
                    )
                },
            )
        }
    }

    /** Statistiques (incrément 9) : occurrences faites, catégories et absences, tenues à jour. */
    fun observeStats(today: LocalDate): Flow<StatsSummary> =
        combine(occurrenceDao.observeDone(), observeCategories(), observeCalendar()) { done, categories, calendar ->
            Stats.summarize(done.map { it.toDoneRecord() }, today, categories, calendar)
        }

    /** Moment habituel des 8 dernières semaines, pour le rappel « avant mon moment habituel » (inc.14 C4). */
    suspend fun recentMoment(): com.idoz.taskmanager.core.DayMoment? =
        Stats.recentMoment(occurrenceDao.observeDone().first().map { it.toDoneRecord() }, today())

    /** Absence dont le bloc commence aujourd'hui (notification du premier jour, US-33), et la fin du bloc. */
    suspend fun absenceStartingToday(): Pair<Absence, LocalDate>? {
        val cal = calendar()
        val today = today()
        val absence = cal.startingOn(today) ?: return null
        return absence to (cal.blockEnd(today) ?: absence.end)
    }

    /** Déclare une absence (US-26) et adapte les occurrences touchées (US-28 à US-31). Renvoie son identifiant. */
    suspend fun addAbsence(rawName: String, start: LocalDate, end: LocalDate): Long {
        require(AbsenceRules.validate(rawName, start, end, today()) == null) { "Absence invalide" }
        val changes = ConflictChanges()
        val id = db.withTransaction {
            changes.reset()
            val id = absenceDao.insert(
                AbsenceEntity(name = AbsenceRules.normalizeName(rawName), startDate = start.toEpochDay(), endDate = end.toEpochDay(), createdAt = now()),
            )
            reconcileSpans(changes, listOf(DateSpan(start, end)))
            id
        }
        changes.notify()
        return id
    }

    /** Modifie une absence : les occurrences touchées par l'ancienne ou la nouvelle période sont recalculées. */
    suspend fun updateAbsence(id: Long, rawName: String, start: LocalDate, end: LocalDate) {
        require(AbsenceRules.validate(rawName, start, end, today()) == null) { "Absence invalide" }
        val changes = ConflictChanges()
        db.withTransaction {
            changes.reset()
            val old = absenceDao.byId(id) ?: return@withTransaction
            absenceDao.update(
                old.copy(name = AbsenceRules.normalizeName(rawName), startDate = start.toEpochDay(), endDate = end.toEpochDay()),
            )
            reconcileSpans(changes, listOf(old.toAbsence().span, DateSpan(start, end)))
        }
        changes.notify()
    }

    /**
     * Supprime une absence : les occurrences futures non faites qu'elle touchait reviennent à leur
     * état d'origine, puis les autres absences leur sont réappliquées (conflits reproposés).
     */
    suspend fun deleteAbsence(id: Long) {
        val changes = ConflictChanges()
        db.withTransaction {
            changes.reset()
            val old = absenceDao.byId(id) ?: return@withTransaction
            absenceDao.delete(id)
            reconcileSpans(changes, listOf(old.toAbsence().span))
        }
        changes.notify()
    }

    /** Conflit à arbitrer, avec ce qu'il faut pour l'afficher (US-31). */
    data class ConflictItem(
        val occurrence: OccurrenceView,
        val conflict: AbsenceOutcome.Conflict,
        val task: Task,
        /** Absences en cause. */
        val absences: List<Absence>,
    )

    /** Conflits en attente, recalculés au jour courant (options et choix par défaut). */
    fun observeConflicts(): Flow<List<ConflictItem>> =
        combine(occurrenceDao.observePending(), observeCalendar()) { rows, cal -> rows to cal }
            .map { (rows, cal) ->
                val today = today()
                rows.mapNotNull { row ->
                    val entity = occurrenceDao.byId(row.occurrenceId) ?: return@mapNotNull null
                    val taskEntity = taskDao.byId(row.taskId) ?: return@mapNotNull null
                    val outcome = AbsenceEngine.evaluate(inputOf(entity, taskEntity), cal, today)
                    val conflict = outcome as? AbsenceOutcome.Conflict ?: return@mapNotNull null
                    val absences = cal.absences.filter { !it.end.isBefore(conflict.block.start) && !it.start.isAfter(conflict.block.end) }
                    ConflictItem(row.toView(), conflict, taskEntity.toTask(), absences.sortedBy { it.start })
                }
            }

    /**
     * Arbitrage (US-31) : applique le choix de chaque conflit ([choices] : occurrence → option) ;
     * un conflit absent de [choices] reçoit son choix par défaut.
     */
    suspend fun resolveConflicts(choices: Map<Long, ConflictOption>) {
        db.withTransaction {
            val cal = calendar()
            val today = today()
            occurrenceDao.pending().forEach { entity ->
                val task = taskDao.byId(entity.taskId) ?: return@forEach
                val outcome = AbsenceEngine.evaluate(inputOf(entity, task), cal, today)
                val conflict = outcome as? AbsenceOutcome.Conflict
                // Choix absent ou grisé entre-temps : le choix par défaut du jour s'applique.
                val choice = choices[entity.id]?.takeIf { conflict?.choice(it)?.available == true } ?: conflict?.default
                write(entity, outcome, today, choice)
            }
        }
        events.onConflicts(0, occurrenceDao.pendingCount())
    }

    /** US-32 : un conflit non tranché à son échéance reçoit son choix par défaut. */
    suspend fun applyDueConflicts() {
        val changed = db.withTransaction {
            val pending = occurrenceDao.pending()
            if (pending.isEmpty()) return@withTransaction false
            val cal = calendar()
            val today = today()
            var changed = false
            pending.forEach { entity ->
                val task = taskDao.byId(entity.taskId) ?: return@forEach
                val input = inputOf(entity, task)
                // Jour par jour depuis l'apparition du conflit : le choix par défaut est celui du jour de l'échéance.
                var day = maxOf(entity.conflictSince?.toDate() ?: today, today.minusDays(MAX_CATCH_UP_DAYS))
                if (day.isAfter(today)) day = today
                while (!day.isAfter(today)) {
                    val outcome = AbsenceEngine.evaluate(input, cal, day)
                    if (outcome !is AbsenceOutcome.Conflict || AbsenceEngine.isDue(outcome, day)) {
                        write(entity, outcome, day, null)
                        changed = true
                        break
                    }
                    day = day.plusDays(1)
                }
            }
            changed
        }
        if (changed) events.onConflicts(0, occurrenceDao.pendingCount())
    }

    /** Défait les adaptations aux absences des occurrences futures d'une tâche (avant de la modifier). */
    private suspend fun revertTask(taskId: Long) {
        val today = today().toEpochDay()
        val reverted = occurrenceDao.openFrom(today)
            .filter { it.taskId == taskId && isAdjustable(it, today) && it.awayAction != null }
            .map { it.reverted() }
        if (reverted.isNotEmpty()) occurrenceDao.updateAll(reverted)
    }

    /** Adapte aux absences les occurrences dont la période (actuelle ou d'origine) touche [spans]. */
    private suspend fun reconcileSpans(changes: ConflictChanges, spans: List<DateSpan>) =
        reconcile(changes) { e ->
            val current = DateSpan(e.date.toDate(), (e.endDate ?: e.date).toDate())
            val origin = e.originDate?.let { DateSpan(it.toDate(), (e.originEnd ?: it).toDate()) }
            spans.any { s -> s.overlaps(current) || (origin != null && s.overlaps(origin)) }
        }

    /**
     * Cœur de l'adaptation : chaque occurrence retenue par [filter] revient à son état d'origine,
     * puis les absences actuelles lui sont appliquées (annulation, réduction, ou conflit à arbitrer).
     */
    private suspend fun reconcile(changes: ConflictChanges, filter: (OccurrenceEntity) -> Boolean) {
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
    private suspend fun write(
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

    private suspend fun inputOf(entity: OccurrenceEntity, task: TaskEntity): AbsenceInput {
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
    private inner class ConflictChanges {
        var created = 0

        fun reset() {
            created = 0
        }

        suspend fun notify() {
            if (created > 0) events.onConflicts(created, occurrenceDao.pendingCount())
        }
    }

    private companion object {
        /** Rattrapage maximal des conflits échus (app non ouverte pendant longtemps). */
        const val MAX_CATCH_UP_DAYS = 400L
    }
}
