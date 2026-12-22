package com.idoz.taskmanager.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Tâche. Les énumérations sont stockées par leur nom (lisibles dans l'export JSON).
 * Dates en jours depuis le 1970-01-01.
 */
@Entity(tableName = "task")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val shape: String,
    val color: String,
    /** "FIXED" (date fixe) ou "SLOT" (créneau). Valait "ONE_OFF" en v1. */
    @ColumnInfo(name = "schedule_type") val scheduleType: String,
    /**
     * Date de début : la date (date fixe) ou le premier jour du créneau, première occurrence
     * de la récurrence. Colonne nommée « fixed_date » depuis la v1 (pas de renommage
     * possible en SQLite avant Android 11).
     */
    @ColumnInfo(name = "fixed_date") val startDate: Long?,
    /** Dernier jour du premier créneau ; null pour une date fixe. */
    @ColumnInfo(name = "end_date") val endDate: Long? = null,
    /** "NONE", "WEEKS", "MONTHLY_DATE" ou "MONTHLY_WEEKDAY". */
    @ColumnInfo(name = "recurrence", defaultValue = "'NONE'") val recurrence: String = "NONE",
    /** Intervalle de « toutes les N semaines ». */
    @ColumnInfo(name = "interval_weeks", defaultValue = "1") val intervalWeeks: Int = 1,
    /** Date ferme (US-05) ; faux = date flexible. Toujours faux pour un créneau. */
    @ColumnInfo(name = "firm", defaultValue = "0") val firm: Boolean = false,
    /** Faisable hors domicile (US-06) : jamais touchée par les absences. */
    @ColumnInfo(name = "away_ok", defaultValue = "0") val awayOk: Boolean = false,
    /** Une tâche supprimée reste en base (historique) mais n'est plus active. */
    val active: Boolean = true,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    /** Catégorie (incrément 8) ; null = « Sans catégorie ». */
    @ColumnInfo(name = "category_id") val categoryId: Long? = null,
    /** Forme changée à la main : ne suit plus la forme de sa catégorie (incrément 8). */
    @ColumnInfo(name = "shape_custom", defaultValue = "0") val shapeCustom: Boolean = false,
    /** Saison (F5) : mois actifs, bit 0 = janvier ; 0 = toute l'année. */
    @ColumnInfo(name = "season_months", defaultValue = "0") val seasonMonths: Int = 0,
    /** Pause (F5) : jour de reprise (jour epoch) ; null = pas de pause. */
    @ColumnInfo(name = "resume_on") val resumeOn: Long? = null,
)

/** Catégorie de tâches (incrément 8). [shape] : nom d'une StickerShape. */
@Entity(tableName = "category")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val shape: String,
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
    /** Date (date fixe) ou premier jour de la période (créneau). */
    val date: Long,
    val status: String,
    @ColumnInfo(name = "done_at") val doneAt: Long? = null,
    /** Dernier jour de la période d'un créneau ; null pour une date fixe. */
    @ColumnInfo(name = "end_date") val endDate: Long? = null,
    /** Jour fixé dans le créneau (US-15), valable pour cette occurrence seulement. */
    @ColumnInfo(name = "pinned_date") val pinnedDate: Long? = null,
    /** Nombre de décalages d'un jour subis par une date flexible (US-20) ; origine = date - shifts. */
    @ColumnInfo(name = "shifts", defaultValue = "0") val shifts: Int = 0,
    /**
     * Adaptation à une absence (incrément 5) : null (aucune), "PENDING" (conflit à arbitrer),
     * "CANCELLED" / "REDUCED" (appliquées seules), ou le choix appliqué ("BEFORE", "AFTER",
     * "CANCEL", "MISS").
     */
    @ColumnInfo(name = "away_action") val awayAction: String? = null,
    /** Jour où le conflit en attente est apparu (rattrapage du choix par défaut, US-32). */
    @ColumnInfo(name = "conflict_since") val conflictSince: Long? = null,
    /** État d'origine avant l'adaptation à une absence, pour la défaire si l'absence change. */
    @ColumnInfo(name = "origin_date") val originDate: Long? = null,
    @ColumnInfo(name = "origin_end") val originEnd: Long? = null,
    @ColumnInfo(name = "origin_pinned") val originPinned: Long? = null,
    @ColumnInfo(name = "origin_shifts") val originShifts: Int? = null,
    /** Faite par « Déjà faite » depuis la notification de décalage (badge R05, incrément 11). */
    @ColumnInfo(name = "already_done", defaultValue = "0") val alreadyDone: Boolean = false,
    /** Jour où elle est devenue manquée (incrément 13, RAT-02) ; null avant la 0.13.2. */
    @ColumnInfo(name = "missed_on") val missedOn: Long? = null,
    /** Manquée puis rattrapée (incrément 13, RAT-01) ; [doneAt] = heure du rattrapage. */
    @ColumnInfo(name = "caught_up", defaultValue = "0") val caughtUp: Boolean = false,
)

/** Absence (US-26). Dates en jours depuis le 1970-01-01, bornes incluses. */
@Entity(tableName = "absence")
data class AbsenceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "start_date") val startDate: Long,
    @ColumnInfo(name = "end_date") val endDate: Long,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

/** Ligne de lecture : occurrence + informations de sa tâche. */
data class OccurrenceRow(
    val occurrenceId: Long,
    val taskId: Long,
    val name: String,
    val shape: String,
    val color: String,
    val date: Long,
    val endDate: Long?,
    val pinnedDate: Long?,
    val scheduleType: String,
    val status: String,
    val shifts: Int,
    val firm: Boolean,
    val awayOk: Boolean,
    val awayAction: String?,
    /** Heure de réalisation (incrément 13 : jour de la gommette d'un créneau fait). */
    val doneAt: Long? = null,
    /** Rattrapage (incrément 13, RAT-01, RAT-02). */
    val missedOn: Long? = null,
    val caughtUp: Boolean = false,
)

/**
 * Badge gagné (incrément 11). [year] : année de la série (0 pour l'Héritage) ; [earnedOn] : jour
 * du gain (jours depuis le 1970-01-01) ; [seen] : déjà montré dans la popin.
 */
@Entity(tableName = "badge", primaryKeys = ["code", "year"])
data class BadgeEntity(
    val code: String,
    val year: Int,
    @ColumnInfo(name = "earned_on") val earnedOn: Long,
    val seen: Boolean,
)

/**
 * Surprise tirée pour une année (incrément 11). [active] faux : remplacée en silence (gardée
 * pour ne jamais la retirer la même année).
 */
@Entity(tableName = "badge_draw", primaryKeys = ["year", "code"])
data class BadgeDrawEntity(
    val year: Int,
    val code: String,
    val position: Int,
    val active: Boolean,
)
