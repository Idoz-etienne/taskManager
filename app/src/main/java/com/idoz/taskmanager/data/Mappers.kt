package com.idoz.taskmanager.data

import com.idoz.taskmanager.core.Absence
import com.idoz.taskmanager.core.Activity
import com.idoz.taskmanager.core.Category
import com.idoz.taskmanager.core.DateSpan
import com.idoz.taskmanager.core.DetailOutcome
import com.idoz.taskmanager.core.Occurrence
import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.core.OccurrenceView
import com.idoz.taskmanager.core.Recurrence
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.core.SettledRecord
import com.idoz.taskmanager.core.Sticker
import com.idoz.taskmanager.core.StickerColor
import com.idoz.taskmanager.core.StickerShape
import com.idoz.taskmanager.core.Task
import java.time.LocalDate

internal const val TYPE_FIXED = "FIXED"
internal const val TYPE_SLOT = "SLOT"

/** Valeurs de `occurrence.away_action`. */
internal const val AWAY_PENDING = "PENDING"
internal const val AWAY_CANCELLED = "CANCELLED"
internal const val AWAY_REDUCED = "REDUCED"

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

internal fun TaskEntity.toTask() = Task(
    id, name, sticker(), schedule(),
    firm = firm && scheduleType != TYPE_SLOT,
    awayOk = awayOk,
    categoryId = categoryId,
    shapeCustom = shapeCustom,
    activity = activity(),
)

/** Saison et pause (F5) ; une tâche ponctuelle est toujours « toute l'année ». */
internal fun TaskEntity.activity(): Activity =
    if (recurrence == "NONE") Activity.ALWAYS else Activity(Activity.seasonOf(seasonMonths), resumeOn?.toDate())

/** Copie de [this] avec les colonnes de saison et de pause de [activity]. */
internal fun TaskEntity.withActivity(activity: Activity): TaskEntity = copy(
    seasonMonths = Activity.seasonMask(activity.seasonMonths),
    resumeOn = activity.resumeOn?.toEpochDay(),
)

internal fun CategoryEntity.toCategory() = Category(id, name, StickerShape.valueOf(shape))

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

internal fun OccurrenceRow.toView(zone: java.time.ZoneId = java.time.ZoneId.systemDefault()) = OccurrenceView(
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
    awayOk = awayOk,
    pendingConflict = awayAction == AWAY_PENDING,
    doneDay = doneAt?.let { com.idoz.taskmanager.core.AppDay.of(java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalDateTime()) },
    missedOn = if (status != OccurrenceStatus.MISSED.name) {
        null
    } else {
        missedOn?.toDate() ?: com.idoz.taskmanager.core.CatchUp.fallbackMissedOn(date.toDate(), (endDate ?: date).toDate())
    },
    caughtUpAt = if (caughtUp) doneAt?.let { java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalDateTime() } else null,
    doneAt = doneAt?.let { java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalDateTime() },
)

internal fun AbsenceEntity.toAbsence() = Absence(id, name, startDate.toDate(), endDate.toDate())

internal fun DateSpan.overlaps(other: DateSpan) = !end.isBefore(other.start) && !start.isAfter(other.end)

/**
 * Occurrence encore adaptable aux absences au jour [today] : à faire (ou en attente d'arbitrage)
 * non terminée, ou déplacée / réduite et encore à venir, ou annulée / manquée à cause d'une
 * absence dont la date d'origine est à venir. Une occurrence déplacée puis manquée (retard)
 * appartient au passé : on n'y touche plus.
 */
internal fun isAdjustable(e: OccurrenceEntity, today: Long): Boolean {
    if (e.status == OccurrenceStatus.DONE.name) return false
    val currentEnd = e.endDate ?: e.date
    return when (e.awayAction) {
        null, AWAY_PENDING -> e.status == OccurrenceStatus.TODO.name && currentEnd >= today
        AWAY_REDUCED, ConflictOptionNames.BEFORE, ConflictOptionNames.AFTER ->
            e.status == OccurrenceStatus.TODO.name && currentEnd >= today
        else -> (e.originEnd ?: e.originDate ?: currentEnd) >= today
    }
}

private object ConflictOptionNames {
    const val BEFORE = "BEFORE"
    const val AFTER = "AFTER"
}

/** État d'origine (avant toute adaptation à une absence). */
internal fun OccurrenceEntity.reverted(): OccurrenceEntity {
    if (awayAction == null) return this
    if (originDate == null) return copy(awayAction = null, conflictSince = null)
    return copy(
        date = originDate,
        endDate = if (endDate == null) null else (originEnd ?: originDate),
        pinnedDate = originPinned,
        shifts = originShifts ?: 0,
        status = OccurrenceStatus.TODO.name,
        doneAt = null,
        awayAction = null,
        conflictSince = null,
        originDate = null,
        originEnd = null,
        originPinned = null,
        originShifts = null,
    )
}

/** [o] appliqué à l'entité d'origine [this], avec mémoire de l'état d'origine pour pouvoir le défaire. */
internal fun OccurrenceEntity.adapted(o: Occurrence, action: String) = copy(
    status = o.status.name,
    date = o.date.toEpochDay(),
    endDate = if (endDate == null) null else o.endDate.toEpochDay(),
    pinnedDate = o.pinnedDate?.toEpochDay(),
    shifts = o.shifts,
    awayAction = action,
    conflictSince = null,
    originDate = date,
    originEnd = endDate,
    originPinned = pinnedDate,
    originShifts = shifts,
)

/** Occurrence faite pour les statistiques ; l'heure de réalisation est relue en heure locale. */
internal fun DoneRow.toDoneRecord(zone: java.time.ZoneId = java.time.ZoneId.systemDefault()) = com.idoz.taskmanager.core.DoneRecord(
    taskId = taskId,
    taskName = name,
    sticker = Sticker(StickerShape.valueOf(shape), StickerColor.valueOf(color)),
    categoryId = categoryId,
    taskActive = active,
    date = date.toDate(),
    doneAt = doneAt?.let { java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalDateTime() },
    endDate = (endDate ?: date).toDate(),
    pinnedDate = pinnedDate?.toDate(),
    caughtUp = caughtUp,
)

/** Occurrence réglée pour l'écran Détail, au jour où elle compte. */
internal fun SettledRow.toSettledRecord(): SettledRecord {
    val record = row.toDoneRecord()
    val outcome = when (OccurrenceStatus.valueOf(status)) {
        OccurrenceStatus.MISSED -> DetailOutcome.MISSED
        OccurrenceStatus.CANCELLED -> DetailOutcome.CANCELLED
        else -> if (record.caughtUp) DetailOutcome.CAUGHT_UP else DetailOutcome.DONE
    }
    return SettledRecord(
        taskId = record.taskId,
        taskName = record.taskName,
        sticker = record.sticker,
        categoryId = record.categoryId,
        outcome = outcome,
        day = SettledRecord.dayOf(outcome, record),
        doneAt = record.doneAt,
    )
}
