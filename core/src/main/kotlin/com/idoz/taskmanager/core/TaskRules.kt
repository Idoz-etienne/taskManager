package com.idoz.taskmanager.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

object TaskRules {
    const val MAX_NAME_LENGTH = 60

    /** Intervalle maximal de « toutes les N semaines » (au-delà, l'horizon d'un an ne suffit plus). */
    const val MAX_WEEKS = 52

    /** Durée maximale d'un créneau non récurrent. */
    const val MAX_ONE_OFF_SLOT_DAYS = 366

    enum class NameError { EMPTY, TOO_LONG }

    enum class ScheduleError {
        /** Fin du créneau avant son début. */
        END_BEFORE_START,

        /** Le créneau est plus long que l'intervalle entre deux occurrences. */
        SLOT_TOO_LONG,

        /** Nombre de semaines hors de 1..52. */
        INVALID_INTERVAL,

        /** Date fixe passée, ou créneau déjà terminé. */
        IN_THE_PAST,
    }

    /** Le nom est obligatoire ; sans nom, l'enregistrement est bloqué. */
    fun validateName(raw: String): NameError? {
        val name = raw.trim()
        return when {
            name.isEmpty() -> NameError.EMPTY
            name.length > MAX_NAME_LENGTH -> NameError.TOO_LONG
            else -> null
        }
    }

    fun normalizeName(raw: String): String = raw.trim().replace(Regex("\\s+"), " ")

    fun validateSchedule(schedule: Schedule): ScheduleError? {
        val r = schedule.recurrence
        if (r is Recurrence.EveryWeeks && r.weeks !in 1..MAX_WEEKS) return ScheduleError.INVALID_INTERVAL
        if (schedule !is Schedule.Slot) return null
        if (schedule.end.isBefore(schedule.start)) return ScheduleError.END_BEFORE_START
        val days = ChronoUnit.DAYS.between(schedule.start, schedule.end) + 1
        return if (days > maxSlotDays(r)) ScheduleError.SLOT_TOO_LONG else null
    }

    /**
     * Pas de tâche dans le passé : une date fixe doit être aujourd'hui ou plus tard, un créneau
     * ne doit pas être déjà terminé (le créneau en cours, ex. la semaine commencée lundi, reste
     * permis). En modification, les dates d'origine de la tâche ([original]) restent acceptées
     * telles quelles, même passées : on ne casse pas une tâche ancienne dont on change le nom.
     */
    fun validateNotPast(schedule: Schedule, today: LocalDate, original: Schedule? = null): ScheduleError? {
        if (original != null && sameDates(schedule, original)) return null
        val last = when (schedule) {
            is Schedule.Fixed -> schedule.start
            is Schedule.Slot -> schedule.end
        }
        return if (last.isBefore(today)) ScheduleError.IN_THE_PAST else null
    }

    private fun sameDates(a: Schedule, b: Schedule): Boolean = when (a) {
        is Schedule.Fixed -> b is Schedule.Fixed && a.start == b.start
        is Schedule.Slot -> b is Schedule.Slot && a.start == b.start && a.end == b.end
    }

    /** Validation complète du formulaire : règles de forme, puis pas de date passée. */
    fun validateSchedule(schedule: Schedule, today: LocalDate, original: Schedule? = null): ScheduleError? =
        validateSchedule(schedule) ?: validateNotPast(schedule, today, original)

    /** Un créneau ne doit pas chevaucher le suivant. Mois : 28 jours, le plus court. */
    fun maxSlotDays(recurrence: Recurrence): Long = when (recurrence) {
        Recurrence.None -> MAX_ONE_OFF_SLOT_DAYS.toLong()
        is Recurrence.EveryWeeks -> 7L * recurrence.weeks
        Recurrence.MonthlySameDate, Recurrence.MonthlySameWeekday -> 28L
    }

    /** Rang du jour de semaine de [date] dans son mois : 1 à 4, ou -1 pour « le dernier » (5ᵉ). */
    fun weekdayOrdinal(date: LocalDate): Int {
        val ordinal = (date.dayOfMonth - 1) / 7 + 1
        return if (ordinal >= 5) -1 else ordinal
    }
}

object OccurrenceEngine {

    /** Horizon de matérialisation des occurrences récurrentes. */
    const val HORIZON_DAYS = 365L

    fun horizon(today: LocalDate): LocalDate = today.plusDays(HORIZON_DAYS)

    /** Début de la k-ième occurrence (k = 0 : la date de début saisie). */
    fun nthStart(schedule: Schedule, k: Int): LocalDate {
        val anchor = schedule.start
        return when (val r = schedule.recurrence) {
            Recurrence.None -> anchor
            is Recurrence.EveryWeeks -> anchor.plusWeeks(k.toLong() * r.weeks)
            // Toujours calculé depuis l'ancre : un 31 redevient 31 après un mois de 30 jours.
            Recurrence.MonthlySameDate -> anchor.plusMonths(k.toLong())
            Recurrence.MonthlySameWeekday -> {
                val month = anchor.withDayOfMonth(1).plusMonths(k.toLong())
                nthWeekday(month, anchor.dayOfWeek, TaskRules.weekdayOrdinal(anchor))
            }
        }
    }

    private fun nthWeekday(monthStart: LocalDate, dow: DayOfWeek, ordinal: Int): LocalDate =
        if (ordinal == -1) {
            monthStart.with(TemporalAdjusters.lastInMonth(dow))
        } else {
            monthStart.with(TemporalAdjusters.dayOfWeekInMonth(ordinal, dow))
        }

    /** Période de la k-ième occurrence. */
    fun nthSpan(schedule: Schedule, k: Int): DateSpan {
        val start = nthStart(schedule, k)
        val length = when (schedule) {
            is Schedule.Fixed -> 0L
            is Schedule.Slot -> ChronoUnit.DAYS.between(schedule.start, schedule.end)
        }
        return DateSpan(start, start.plusDays(length))
    }

    /**
     * Périodes dont le début est ≤ [until] et qui satisfont [keep], dans l'ordre.
     * Une tâche ponctuelle n'a qu'une période.
     */
    private fun spans(schedule: Schedule, until: LocalDate, keep: (DateSpan) -> Boolean): List<DateSpan> {
        if (!schedule.isRecurring) return listOf(nthSpan(schedule, 0)).filter(keep)
        val result = mutableListOf<DateSpan>()
        var k = 0
        while (true) {
            val span = nthSpan(schedule, k++)
            if (span.start.isAfter(until)) break
            if (keep(span)) result += span
        }
        return result
    }

    /** Dates de début des occurrences entre [from] et [to] inclus (périodes qui chevauchent). */
    fun plannedDates(schedule: Schedule, from: LocalDate, to: LocalDate): List<LocalDate> =
        spans(schedule, to) { !it.end.isBefore(from) && !it.start.isAfter(to) }.map { it.start }

    /**
     * Occurrences à matérialiser à la création d'une tâche.
     * Ponctuelle : sa seule occurrence, même passée (on peut noter une tâche après coup).
     * Récurrente : les périodes non terminées (fin ≥ aujourd'hui) jusqu'à l'horizon.
     */
    fun initialSpans(schedule: Schedule, today: LocalDate, activity: Activity = Activity.ALWAYS): List<DateSpan> =
        if (!schedule.isRecurring) {
            listOf(nthSpan(schedule, 0))
        } else {
            spans(schedule, horizon(today)) { !it.end.isBefore(today) && activity.allows(it) }
        }

    /**
     * Prolonge une tâche récurrente jusqu'à l'horizon : périodes commençant après
     * [lastStart] (dernière occurrence en base), ou non terminées si aucune.
     */
    fun extensionSpans(
        schedule: Schedule,
        lastStart: LocalDate?,
        today: LocalDate,
        activity: Activity = Activity.ALWAYS,
    ): List<DateSpan> {
        if (!schedule.isRecurring) return emptyList()
        return spans(schedule, horizon(today)) { span ->
            activity.allows(span) && if (lastStart == null) !span.end.isBefore(today) else span.start.isAfter(lastStart)
        }
    }

    /**
     * Début de la première occurrence planifiée après [date] (même au-delà de l'horizon), ou
     * null pour une tâche ponctuelle.
     */
    fun nextStartAfter(schedule: Schedule, date: LocalDate): LocalDate? {
        if (!schedule.isRecurring) return null
        var k = 0
        while (k < 10_000) {
            val start = nthStart(schedule, k++)
            if (start.isAfter(date)) return start
        }
        return null
    }

    /** Résultat d'une modification de tâche : occurrences supprimées et périodes créées. */
    data class Reschedule(val deleteIds: List<Long>, val create: List<DateSpan>)

    /**
     * Modification d'une tâche (US-09) : seules les occurrences à venir changent.
     * - Supprimées : les occurrences à faire non terminées (fin ≥ aujourd'hui). Si l'ancienne
     *   tâche était ponctuelle, son occurrence à faire est remplacée même si elle est passée.
     * - Conservées : tout le reste (faites, manquées, annulées, en retard).
     * - Créées : les périodes de la nouvelle planification non terminées, après la dernière
     *   occurrence conservée (une période déjà faite n'est pas recréée), pendant l'[activity]
     *   (F5 : un créneau en cours qui tombe en pause ou hors saison disparaît, sans être manqué).
     */
    fun reschedule(
        existing: List<Occurrence>,
        oldSchedule: Schedule,
        newSchedule: Schedule,
        today: LocalDate,
        activity: Activity = Activity.ALWAYS,
    ): Reschedule {
        val removable = existing.filter { occ ->
            occ.status == OccurrenceStatus.TODO && (!oldSchedule.isRecurring || !occ.endDate.isBefore(today))
        }
        val kept = existing - removable.toSet()
        val lastKeptEnd = kept.maxOfOrNull { it.endDate }
        val create = when {
            // Ponctuelle déjà traitée (faite, manquée…) : on ne la recrée pas.
            !oldSchedule.isRecurring && kept.isNotEmpty() -> emptyList()
            !newSchedule.isRecurring ->
                listOf(nthSpan(newSchedule, 0)).filter { lastKeptEnd == null || it.start.isAfter(lastKeptEnd) }
            else -> spans(newSchedule, horizon(today)) { span ->
                !span.end.isBefore(today) && (lastKeptEnd == null || span.start.isAfter(lastKeptEnd)) && activity.allows(span)
            }
        }
        return Reschedule(removable.map { it.id }, create)
    }
}
