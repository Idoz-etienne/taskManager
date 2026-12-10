package com.idoz.taskmanager.data

import androidx.room.Dao
import androidx.room.Insert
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
}

data class StickerRow(val shape: String, val color: String)

/** Colonnes d'une [OccurrenceRow]. */
private const val ROW_COLUMNS = """o.id AS occurrenceId, o.task_id AS taskId, t.name AS name, t.shape AS shape,
               t.color AS color, o.date AS date, o.end_date AS endDate, o.pinned_date AS pinnedDate,
               t.schedule_type AS scheduleType, o.status AS status, o.shifts AS shifts, t.firm AS firm"""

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

    /** Occurrences à faire dont la date (ou la fin du créneau) est passée : à mettre à jour (US-19). */
    @Query("SELECT * FROM occurrence WHERE status = 'TODO' AND COALESCE(end_date, date) < :today ORDER BY date, id")
    suspend fun overdue(today: Long): List<OccurrenceEntity>

    /** Début d'origine de l'occurrence suivante de la tâche, après le début d'origine [originDay]. */
    @Query("SELECT MIN(date - shifts) FROM occurrence WHERE task_id = :taskId AND date - shifts > :originDay")
    suspend fun nextStart(taskId: Long, originDay: Long): Long?

    @Update
    suspend fun update(occurrence: OccurrenceEntity)

    @Query("SELECT * FROM occurrence WHERE id = :id")
    suspend fun byId(id: Long): OccurrenceEntity?

    @Query("SELECT * FROM occurrence WHERE task_id = :taskId ORDER BY date, id")
    suspend fun forTask(taskId: Long): List<OccurrenceEntity>

    @Query("SELECT * FROM occurrence ORDER BY id")
    suspend fun all(): List<OccurrenceEntity>

    @Query("SELECT MAX(date) FROM occurrence WHERE task_id = :taskId")
    suspend fun lastStart(taskId: Long): Long?

    @Query("SELECT status FROM occurrence WHERE id = :id")
    suspend fun status(id: Long): String?

    @Query("UPDATE occurrence SET status = :status, done_at = :doneAt WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, doneAt: Long?)

    @Query("UPDATE occurrence SET pinned_date = :day WHERE id = :id")
    suspend fun updatePinned(id: Long, day: Long?)

    @Query("DELETE FROM occurrence WHERE id IN (:ids)")
    suspend fun deleteAll(ids: List<Long>)
}
