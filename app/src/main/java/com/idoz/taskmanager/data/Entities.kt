package com.idoz.taskmanager.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Tâche. Les énumérations sont stockées par leur nom (lisible dans l'export JSON futur).
 * `scheduleType` vaut "ONE_OFF" en incrément 1 ; les colonnes de récurrence arriveront
 * avec une migration à l'incrément 2.
 */
@Entity(tableName = "task")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val shape: String,
    val color: String,
    @ColumnInfo(name = "schedule_type") val scheduleType: String,
    /** Date de la tâche ponctuelle, en jours depuis le 1970-01-01. */
    @ColumnInfo(name = "fixed_date") val fixedDate: Long?,
    /** Une tâche supprimée reste en base (historique) mais n'est plus active. */
    val active: Boolean = true,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Entity(
    tableName = "occurrence",
    foreignKeys = [
        ForeignKey(entity = TaskEntity::class, parentColumns = ["id"], childColumns = ["task_id"]),
    ],
    indices = [Index("task_id"), Index("date")],
)
data class OccurrenceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "task_id") val taskId: Long,
    /** Jours depuis le 1970-01-01. */
    val date: Long,
    val status: String,
    @ColumnInfo(name = "done_at") val doneAt: Long? = null,
)

/** Ligne de lecture : occurrence + informations de sa tâche. */
data class OccurrenceRow(
    val occurrenceId: Long,
    val taskId: Long,
    val name: String,
    val shape: String,
    val color: String,
    val date: Long,
    val status: String,
)
