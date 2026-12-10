package com.idoz.taskmanager.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Insert
    suspend fun insert(task: TaskEntity): Long

    @Query("SELECT shape, color FROM task WHERE active = 1")
    suspend fun activeStickers(): List<StickerRow>

    @Query("SELECT shape, color FROM task WHERE active = 1")
    fun observeActiveStickers(): Flow<List<StickerRow>>
}

data class StickerRow(val shape: String, val color: String)

@Dao
interface OccurrenceDao {
    @Insert
    suspend fun insertAll(occurrences: List<OccurrenceEntity>)

    @Query(
        """
        SELECT o.id AS occurrenceId, o.task_id AS taskId, t.name AS name, t.shape AS shape,
               t.color AS color, o.date AS date, o.status AS status
        FROM occurrence o INNER JOIN task t ON t.id = o.task_id
        WHERE o.date BETWEEN :fromDay AND :toDay
        ORDER BY o.date, o.task_id, o.id
        """
    )
    fun observeBetween(fromDay: Long, toDay: Long): Flow<List<OccurrenceRow>>

    @Query("SELECT status FROM occurrence WHERE id = :id")
    suspend fun status(id: Long): String?

    @Query("UPDATE occurrence SET status = :status, done_at = :doneAt WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, doneAt: Long?)
}
