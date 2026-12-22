package com.idoz.taskmanager.data

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Insert
    suspend fun insert(task: TaskEntity): Long

    @Update
    suspend fun update(task: TaskEntity)

    @Query("SELECT * FROM task WHERE id = :id")
    suspend fun byId(id: Long): TaskEntity?

    @Query("SELECT * FROM task WHERE active = 1 ORDER BY name COLLATE NOCASE, id")
    fun observeActive(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM task WHERE active = 1 AND recurrence != 'NONE'")
    suspend fun activeRecurring(): List<TaskEntity>

    @Query("SELECT * FROM task WHERE id IN (:ids)")
    suspend fun byIds(ids: List<Long>): List<TaskEntity>

    @Query("SELECT * FROM task ORDER BY id")
    suspend fun all(): List<TaskEntity>

    @Query("SELECT shape, color FROM task WHERE active = 1")
    suspend fun activeStickers(): List<StickerRow>

    @Query("SELECT shape, color FROM task WHERE active = 1")
    fun observeActiveStickers(): Flow<List<StickerRow>>

    /** Import (US-35) : tâches restaurées avec leurs identifiants. */
    @Insert
    suspend fun insertAll(tasks: List<TaskEntity>)

    /** Tâches actives d'une catégorie (propagation d'un changement de forme). */
    @Query("SELECT * FROM task WHERE active = 1 AND category_id = :categoryId ORDER BY id")
    suspend fun activeInCategory(categoryId: Long): List<TaskEntity>

    /** Catégorie supprimée : ses tâches (actives ou non) passent « Sans catégorie ». */
    @Query("UPDATE task SET category_id = NULL, shape_custom = 0 WHERE category_id = :categoryId")
    suspend fun clearCategory(categoryId: Long)

    @Query("DELETE FROM task")
    suspend fun clear()
}

data class StickerRow(val shape: String, val color: String)

/** Ligne des statistiques (incrément 9) : une occurrence faite et sa tâche. */
data class DoneRow(
    val taskId: Long,
    val name: String,
    val shape: String,
    val color: String,
    val categoryId: Long?,
    val active: Boolean,
    val date: Long,
    val doneAt: Long?,
    val endDate: Long? = null,
    val pinnedDate: Long? = null,
    val caughtUp: Boolean = false,
)

/** Occurrence faite, manquée ou annulée, avec sa tâche (écran Détail). */
data class SettledRow(
    @Embedded val row: DoneRow,
    val status: String,
)

@Dao
interface CategoryDao {
    @Insert
    suspend fun insert(category: CategoryEntity): Long

    @Update
    suspend fun update(category: CategoryEntity)

    @Query("DELETE FROM category WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM category WHERE id = :id")
    suspend fun byId(id: Long): CategoryEntity?

    @Query("SELECT * FROM category ORDER BY id")
    suspend fun all(): List<CategoryEntity>

    @Query("SELECT * FROM category ORDER BY id")
    fun observeAll(): Flow<List<CategoryEntity>>

    /** Import (US-35) : catégories restaurées avec leurs identifiants. */
    @Insert
    suspend fun insertAll(categories: List<CategoryEntity>)

    @Query("DELETE FROM category")
    suspend fun clear()
}

/** Colonnes d'une [OccurrenceRow]. */
private const val ROW_COLUMNS = """o.id AS occurrenceId, o.task_id AS taskId, t.name AS name, t.shape AS shape,
               t.color AS color, o.date AS date, o.end_date AS endDate, o.pinned_date AS pinnedDate,
               t.schedule_type AS scheduleType, o.status AS status, o.shifts AS shifts, t.firm AS firm,
               t.away_ok AS awayOk, o.away_action AS awayAction, o.done_at AS doneAt, o.missed_on AS missedOn, o.caught_up AS caughtUp"""

@Dao
interface OccurrenceDao {
    @Insert
    suspend fun insertAll(occurrences: List<OccurrenceEntity>)

    /**
     * Occurrences dont la période chevauche [fromDay, toDay], jours quittés par un décalage
     * compris (gommettes fantômes).
     */
    @Query(
        """
        SELECT $ROW_COLUMNS
        FROM occurrence o INNER JOIN task t ON t.id = o.task_id
        WHERE o.date - o.shifts <= :toDay AND COALESCE(o.end_date, o.date) >= :fromDay
        ORDER BY o.date, o.task_id, o.id
        """
    )
    fun observeBetween(fromDay: Long, toDay: Long): Flow<List<OccurrenceRow>>

    /** Créneaux en retard au jour [today] : à faire, période terminée (US-22). */
    @Query(
        """
        SELECT $ROW_COLUMNS
        FROM occurrence o INNER JOIN task t ON t.id = o.task_id
        WHERE o.status = 'TODO' AND t.active = 1 AND COALESCE(o.end_date, o.date) < :today
        ORDER BY o.date, o.task_id, o.id
        """
    )
    fun observeOverdue(today: Long): Flow<List<OccurrenceRow>>

    /** Occurrences faites entre deux instants, dans l'ordre où elles l'ont été (« Fait aujourd'hui »). */
    @Query(
        """
        SELECT $ROW_COLUMNS
        FROM occurrence o INNER JOIN task t ON t.id = o.task_id
        WHERE o.status = 'DONE' AND o.done_at >= :fromMillis AND o.done_at < :toMillis
        ORDER BY o.done_at, o.id
        """
    )
    fun observeDoneBetween(fromMillis: Long, toMillis: Long): Flow<List<OccurrenceRow>>

    /** Occurrences à faire dont la date (ou la fin du créneau) est passée : à mettre à jour (US-19). */
    @Query("SELECT * FROM occurrence WHERE status = 'TODO' AND COALESCE(end_date, date) < :today ORDER BY date, id")
    suspend fun overdue(today: Long): List<OccurrenceEntity>

    /**
     * Début d'origine de l'occurrence suivante de la tâche, après le début d'origine [originDay]
     * (avant décalage et avant toute adaptation à une absence).
     */
    @Query(
        "SELECT MIN(COALESCE(origin_date, date - shifts)) FROM occurrence " +
            "WHERE task_id = :taskId AND COALESCE(origin_date, date - shifts) > :originDay",
    )
    suspend fun nextStart(taskId: Long, originDay: Long): Long?

    /** Occurrences non faites encore en jeu au jour [today] : candidates à l'adaptation aux absences. */
    @Query(
        "SELECT * FROM occurrence WHERE status != 'DONE' AND " +
            "(COALESCE(end_date, date) >= :today OR COALESCE(origin_end, origin_date, -1) >= :today) ORDER BY date, id",
    )
    suspend fun openFrom(today: Long): List<OccurrenceEntity>

    /** Conflits d'absence en attente (US-31). */
    @Query("SELECT * FROM occurrence WHERE away_action = 'PENDING' ORDER BY date, id")
    suspend fun pending(): List<OccurrenceEntity>

    @Query(
        """
        SELECT $ROW_COLUMNS
        FROM occurrence o INNER JOIN task t ON t.id = o.task_id
        WHERE o.away_action = 'PENDING'
        ORDER BY o.date, o.task_id, o.id
        """
    )
    fun observePending(): Flow<List<OccurrenceRow>>

    @Query("SELECT COUNT(*) FROM occurrence WHERE away_action = 'PENDING'")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM occurrence WHERE away_action = 'PENDING'")
    suspend fun pendingCount(): Int

    @Update
    suspend fun update(occurrence: OccurrenceEntity)

    /**
     * Prise d'avance (US-36) : pour chaque tâche, sa prochaine occurrence à faire, et les
     * occurrences faites qui commencent après [today]. Le choix final est fait par AheadRules.
     */
    @Query(
        """
        SELECT * FROM occurrence o
        WHERE (o.status = 'TODO' AND NOT EXISTS (
                  SELECT 1 FROM occurrence p WHERE p.task_id = o.task_id AND p.status = 'TODO'
                  AND (p.date < o.date OR (p.date = o.date AND p.id < o.id))))
           OR (o.status = 'DONE' AND o.date > :today)
        ORDER BY o.task_id, o.date, o.id
        """
    )
    fun observeAheadCandidates(today: Long): Flow<List<OccurrenceEntity>>

    @Query("SELECT * FROM occurrence WHERE id = :id")
    suspend fun byId(id: Long): OccurrenceEntity?

    /** Statistiques (incrément 9) : toutes les occurrences faites, avec leur tâche (active ou non). */
    @Query(
        """
        SELECT o.task_id AS taskId, t.name AS name, t.shape AS shape, t.color AS color,
               t.category_id AS categoryId, t.active AS active, o.date AS date, o.done_at AS doneAt,
               o.end_date AS endDate, o.pinned_date AS pinnedDate, o.caught_up AS caughtUp
        FROM occurrence o INNER JOIN task t ON t.id = o.task_id
        WHERE o.status = 'DONE'
        ORDER BY o.id
        """
    )
    fun observeDone(): Flow<List<DoneRow>>

    /** Écran Détail (palier 7) : toutes les occurrences réglées, faites ou non. */
    @Query(
        """
        SELECT o.task_id AS taskId, t.name AS name, t.shape AS shape, t.color AS color,
               t.category_id AS categoryId, t.active AS active, o.date AS date, o.done_at AS doneAt,
               o.end_date AS endDate, o.pinned_date AS pinnedDate, o.caught_up AS caughtUp, o.status AS status
        FROM occurrence o INNER JOIN task t ON t.id = o.task_id
        WHERE o.status != 'TODO'
        ORDER BY o.id
        """
    )
    fun observeSettled(): Flow<List<SettledRow>>

    @Query("SELECT * FROM occurrence WHERE task_id = :taskId ORDER BY date, id")
    suspend fun forTask(taskId: Long): List<OccurrenceEntity>

    @Query("SELECT * FROM occurrence ORDER BY id")
    suspend fun all(): List<OccurrenceEntity>

    @Query("SELECT MAX(date) FROM occurrence WHERE task_id = :taskId")
    suspend fun lastStart(taskId: Long): Long?

    @Query("SELECT status FROM occurrence WHERE id = :id")
    suspend fun status(id: Long): String?

    @Query(
        "UPDATE occurrence SET status = :status, done_at = :doneAt, " +
            "already_done = CASE WHEN :status = 'DONE' THEN already_done ELSE 0 END, " +
            "caught_up = CASE WHEN :status = 'DONE' THEN caught_up ELSE 0 END WHERE id = :id",
    )
    suspend fun updateStatus(id: Long, status: String, doneAt: Long?)

    /** Jour fixé ; sur une occurrence adaptée à une absence, il devient aussi le jour fixé d'origine. */
    @Query(
        "UPDATE occurrence SET pinned_date = :day, origin_pinned = CASE WHEN origin_date IS NULL " +
            "THEN origin_pinned ELSE :day END WHERE id = :id",
    )
    suspend fun updatePinned(id: Long, day: Long?)

    @Update
    suspend fun updateAll(occurrences: List<OccurrenceEntity>)

    @Query("DELETE FROM occurrence WHERE id IN (:ids)")
    suspend fun deleteAll(ids: List<Long>)

    @Query("DELETE FROM occurrence")
    suspend fun clear()
}

@Dao
interface AbsenceDao {
    @Insert
    suspend fun insert(absence: AbsenceEntity): Long

    @Update
    suspend fun update(absence: AbsenceEntity)

    @Query("DELETE FROM absence WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM absence WHERE id = :id")
    suspend fun byId(id: Long): AbsenceEntity?

    @Query("SELECT * FROM absence ORDER BY start_date, id")
    suspend fun all(): List<AbsenceEntity>

    @Query("SELECT * FROM absence ORDER BY start_date, id")
    fun observeAll(): Flow<List<AbsenceEntity>>

    @Insert
    suspend fun insertAll(absences: List<AbsenceEntity>)

    @Query("DELETE FROM absence")
    suspend fun clear()
}

/** Badges gagnés et tirages des surprises (incrément 11). */
@Dao
interface BadgeDao {
    @Query("SELECT * FROM badge ORDER BY earned_on, code")
    suspend fun all(): List<BadgeEntity>

    @Query("SELECT * FROM badge ORDER BY earned_on, code")
    fun observeAll(): Flow<List<BadgeEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(badges: List<BadgeEntity>)

    @Query("UPDATE badge SET seen = 1 WHERE seen = 0")
    suspend fun markAllSeen()

    @Query("UPDATE badge SET seen = 1 WHERE code = :code AND year = :year")
    suspend fun markSeen(code: String, year: Int)

    @Query("DELETE FROM badge")
    suspend fun clear()

    @Query("SELECT * FROM badge_draw ORDER BY year, position, active, code")
    suspend fun draws(): List<BadgeDrawEntity>

    @Query("SELECT * FROM badge_draw ORDER BY year, position, active, code")
    fun observeDraws(): Flow<List<BadgeDrawEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDraws(draws: List<BadgeDrawEntity>)

    @Query("DELETE FROM badge_draw")
    suspend fun clearDraws()

    @Query("DELETE FROM badge_draw WHERE year = :year")
    suspend fun clearDraws(year: Int)
}
