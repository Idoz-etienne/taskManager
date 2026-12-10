package com.idoz.taskmanager.data

import com.idoz.taskmanager.core.DateSpan
import com.idoz.taskmanager.core.Occurrence
import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.core.OccurrenceView
import com.idoz.taskmanager.core.Recurrence
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.core.Sticker
import com.idoz.taskmanager.core.StickerColor
import com.idoz.taskmanager.core.StickerShape
import com.idoz.taskmanager.core.Task
import java.time.LocalDate

internal const val TYPE_FIXED = "FIXED"
internal const val TYPE_SLOT = "SLOT"

internal fun Long.toDate(): LocalDate = LocalDate.ofEpochDay(this)

internal fun Recurrence.code(): String = when (this) {
    Recurrence.None -> "NONE"
    is Recurrence.EveryWeeks -> "WEEKS"
    Recurrence.MonthlySameDate -> "MONTHLY_DATE"
    Recurrence.MonthlySameWeekday -> "MONTHLY_WEEKDAY"
}

internal fun recurrenceOf(code: String, weeks: Int): Recurrence = when (code) {
    "WEEKS" -> Recurrence.EveryWeeks(weeks)
    "MONTHLY_DATE" -> Recurrence.MonthlySameDate
    "MONTHLY_WEEKDAY" -> Recurrence.MonthlySameWeekday
    else -> Recurrence.None
}

internal fun TaskEntity.schedule(): Schedule {
    val start = requireNotNull(startDate) { "tâche $id sans date" }.toDate()
    val recurrence = recurrenceOf(recurrence, intervalWeeks)
    return if (scheduleType == TYPE_SLOT) {
        Schedule.Slot(start, (endDate ?: startDate).toDate(), recurrence)
    } else {
        Schedule.Fixed(start, recurrence)
    }
}

/** Copie de [this] avec les colonnes de planification de [schedule]. */
internal fun TaskEntity.withSchedule(schedule: Schedule): TaskEntity = copy(
    scheduleType = if (schedule is Schedule.Slot) TYPE_SLOT else TYPE_FIXED,
    startDate = schedule.start.toEpochDay(),
    endDate = (schedule as? Schedule.Slot)?.end?.toEpochDay(),
    recurrence = schedule.recurrence.code(),
    intervalWeeks = (schedule.recurrence as? Recurrence.EveryWeeks)?.weeks ?: 1,
)

internal fun TaskEntity.sticker() = Sticker(StickerShape.valueOf(shape), StickerColor.valueOf(color))

internal fun TaskEntity.toTask() = Task(id, name, sticker(), schedule(), firm = firm && scheduleType != TYPE_SLOT)

internal fun StickerRow.toSticker() = Sticker(StickerShape.valueOf(shape), StickerColor.valueOf(color))

internal fun OccurrenceEntity.toOccurrence() = Occurrence(
    id = id,
    taskId = taskId,
    date = date.toDate(),
    status = OccurrenceStatus.valueOf(status),
    endDate = (endDate ?: date).toDate(),
    pinnedDate = pinnedDate?.toDate(),
    shifts = shifts,
)

/** Report dans l'entité des champs modifiables par les règles de retard (statut, date, décalages). */
internal fun OccurrenceEntity.withDelay(o: Occurrence) = copy(
    status = o.status.name,
    date = o.date.toEpochDay(),
    endDate = if (endDate == null) null else o.endDate.toEpochDay(),
    shifts = o.shifts,
)

internal fun DateSpan.toEntity(taskId: Long, schedule: Schedule) = OccurrenceEntity(
    taskId = taskId,
    date = start.toEpochDay(),
    status = OccurrenceStatus.TODO.name,
    endDate = if (schedule is Schedule.Slot) end.toEpochDay() else null,
)

internal fun OccurrenceRow.toView() = OccurrenceView(
    occurrenceId = occurrenceId,
    taskId = taskId,
    taskName = name,
    sticker = Sticker(StickerShape.valueOf(shape), StickerColor.valueOf(color)),
    date = date.toDate(),
    status = OccurrenceStatus.valueOf(status),
    endDate = (endDate ?: date).toDate(),
    pinnedDate = pinnedDate?.toDate(),
    isSlot = scheduleType == TYPE_SLOT,
    shifts = shifts,
    isFirm = firm && scheduleType != TYPE_SLOT,
)
