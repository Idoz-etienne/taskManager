package com.idoz.taskmanager.data

import androidx.room.withTransaction
import com.idoz.taskmanager.core.Clock
import com.idoz.taskmanager.core.OccurrenceEngine
import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.core.OccurrenceView
import com.idoz.taskmanager.core.Planner
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.core.Sticker
import com.idoz.taskmanager.core.StickerAllocation
import com.idoz.taskmanager.core.StickerAllocator
import com.idoz.taskmanager.core.StickerColor
import com.idoz.taskmanager.core.StickerShape
import com.idoz.taskmanager.core.TaskRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

class TaskRepository(
    private val db: AppDatabase,
    private val clock: Clock,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val taskDao = db.taskDao()
    private val occurrenceDao = db.occurrenceDao()

    /** Gommette qui serait attribuée à la prochaine tâche créée. */
    fun observeNextSticker(): Flow<StickerAllocation> =
        taskDao.observeActiveStickers().map { rows -> StickerAllocator.allocate(rows.map { it.toSticker() }) }

    /** Crée une tâche ponctuelle et matérialise son occurrence. Renvoie la gommette attribuée. */
    suspend fun createOneOffTask(rawName: String, date: LocalDate): StickerAllocation {
        require(TaskRules.validateName(rawName) == null) { "Nom invalide" }
        val schedule = Schedule.OneOff(date)
        return db.withTransaction {
            val allocation = StickerAllocator.allocate(taskDao.activeStickers().map { it.toSticker() })
            val taskId = taskDao.insert(
                TaskEntity(
                    name = TaskRules.normalizeName(rawName),
                    shape = allocation.sticker.shape.name,
                    color = allocation.sticker.color.name,
                    scheduleType = "ONE_OFF",
                    fixedDate = date.toEpochDay(),
                    createdAt = now(),
                ),
            )
            occurrenceDao.insertAll(
                OccurrenceEngine.initialDates(schedule).map {
                    OccurrenceEntity(taskId = taskId, date = it.toEpochDay(), status = OccurrenceStatus.TODO.name)
                },
            )
            allocation
        }
    }

    fun observeBetween(from: LocalDate, to: LocalDate): Flow<List<OccurrenceView>> =
        occurrenceDao.observeBetween(from.toEpochDay(), to.toEpochDay()).map { rows -> rows.map { it.toView() } }

    fun today(): LocalDate = clock.today()

    suspend fun markDone(occurrenceId: Long) {
        val current = occurrenceDao.status(occurrenceId)?.let(OccurrenceStatus::valueOf) ?: return
        val next = Planner.markDone(current) ?: return
        occurrenceDao.updateStatus(occurrenceId, next.name, now())
    }

    suspend fun undoDone(occurrenceId: Long) {
        val current = occurrenceDao.status(occurrenceId)?.let(OccurrenceStatus::valueOf) ?: return
        val next = Planner.undoDone(current) ?: return
        occurrenceDao.updateStatus(occurrenceId, next.name, null)
    }
}

private fun StickerRow.toSticker() = Sticker(StickerShape.valueOf(shape), StickerColor.valueOf(color))

private fun OccurrenceRow.toView() = OccurrenceView(
    occurrenceId = occurrenceId,
    taskId = taskId,
    taskName = name,
    sticker = Sticker(StickerShape.valueOf(shape), StickerColor.valueOf(color)),
    date = LocalDate.ofEpochDay(date),
    status = OccurrenceStatus.valueOf(status),
)
