package com.idoz.taskmanager.core

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Formulaire de tâche (incrément 10) : la date fixe ou le créneau se choisit directement sur un
 * calendrier, la répétition se règle en 3 onglets (Aucune / Semaines / Mois).
 *
 * Règles validées le 17 déc. 2026 (maquettes inc.10) :
 * - 1 jour touché = date fixe ; un 2ᵉ jour = créneau (premier et dernier jour, dans n'importe
 *   quel ordre) ; un 3ᵉ toucher recommence la sélection ;
 * - toucher à nouveau la date fixe la désélectionne ;
 * - la 1ʳᵉ date reste choisie quand on change de mois (le créneau peut chevaucher deux mois).
 */
data class DatePick(val start: LocalDate? = null, val end: LocalDate? = null) {

    val isEmpty: Boolean get() = start == null
    val isFixed: Boolean get() = start != null && end == null
    val isSlot: Boolean get() = start != null && end != null

    /** Nombre de jours choisis (1 pour une date fixe, 0 sans date). */
    val length: Long get() = when {
        start == null -> 0
        end == null -> 1
        else -> ChronoUnit.DAYS.between(start, end) + 1
    }

    fun tap(day: LocalDate): DatePick = when {
        start == null || end != null -> DatePick(day)
        day == start -> DatePick()
        day.isBefore(start) -> DatePick(day, start)
        else -> DatePick(start, day)
    }

    /** Planification correspondante, ou null sans date choisie. */
    fun schedule(recurrence: Recurrence): Schedule? = when {
        start == null -> null
        end == null -> Schedule.Fixed(start, recurrence)
        else -> Schedule.Slot(start, end, recurrence)
    }

    fun contains(day: LocalDate): Boolean = when {
        start == null -> false
        end == null -> day == start
        else -> !day.isBefore(start) && !day.isAfter(end)
    }

    companion object {
        fun of(schedule: Schedule): DatePick = when (schedule) {
            is Schedule.Fixed -> DatePick(schedule.start)
            is Schedule.Slot -> DatePick(schedule.start, schedule.end)
        }
    }
}

/** Onglet de répétition (variante A validée). */
enum class Repetition { NONE, WEEKS, MONTH }

/** Répétition mensuelle : même numéro de jour, ou même rang de jour de semaine. */
enum class MonthMode { SAME_DATE, SAME_WEEKDAY }

object TaskForm {

    /** Nombre de prochaines occurrences montrées sous le résumé. */
    const val NEXT_COUNT = 3

    fun recurrence(tab: Repetition, weeks: Int, monthMode: MonthMode): Recurrence = when (tab) {
        Repetition.NONE -> Recurrence.None
        Repetition.WEEKS -> Recurrence.EveryWeeks(weeks)
        Repetition.MONTH -> when (monthMode) {
            MonthMode.SAME_DATE -> Recurrence.MonthlySameDate
            MonthMode.SAME_WEEKDAY -> Recurrence.MonthlySameWeekday
        }
    }

    /** Onglet, nombre de semaines et mode mensuel d'une récurrence existante. */
    fun controlsOf(recurrence: Recurrence): Triple<Repetition, Int, MonthMode> = when (recurrence) {
        Recurrence.None -> Triple(Repetition.NONE, 1, MonthMode.SAME_DATE)
        is Recurrence.EveryWeeks -> Triple(Repetition.WEEKS, recurrence.weeks, MonthMode.SAME_DATE)
        Recurrence.MonthlySameDate -> Triple(Repetition.MONTH, 1, MonthMode.SAME_DATE)
        Recurrence.MonthlySameWeekday -> Triple(Repetition.MONTH, 1, MonthMode.SAME_WEEKDAY)
    }

    /**
     * Nombre minimal de semaines entre deux créneaux de [length] jours (un créneau ne chevauche
     * jamais le suivant) : 1 pour une date fixe ou un créneau de 7 jours au plus.
     */
    fun minWeeks(length: Long): Int = ((length + 6) / 7).toInt().coerceAtLeast(1)

    /** Créneau trop long pour une répétition mensuelle (28 jours au plus, le mois le plus court). */
    fun tooLongForMonth(length: Long): Boolean = length > TaskRules.maxSlotDays(Recurrence.MonthlySameDate)

    /**
     * « Faisable hors domicile » coché d'office (décision du 17 déc.) : la date fixe tombe dans
     * une absence, ou le créneau est entièrement dans des absences. Seule la 1ʳᵉ occurrence
     * compte ; les suivantes suivent les règles d'absence habituelles.
     */
    fun awayForced(pick: DatePick, absences: AbsenceCalendar): Boolean {
        val start = pick.start ?: return false
        val end = pick.end ?: start
        var day = start
        while (!day.isAfter(end)) {
            if (!absences.isBlocked(day)) return false
            day = day.plusDays(1)
        }
        return true
    }

    /**
     * Les [count] prochaines périodes d'une tâche récurrente (dont la 1ʳᵉ, la date choisie),
     * sans tenir compte des absences (décision du 17 déc. pour l'inc.10). Vide sans répétition.
     */
    fun nextSpans(schedule: Schedule?, count: Int = NEXT_COUNT): List<DateSpan> {
        if (schedule == null || !schedule.isRecurring) return emptyList()
        return (0 until count).map { OccurrenceEngine.nthSpan(schedule, it) }
    }

    /**
     * Jour qu'on peut toucher dans le calendrier : à partir du 1er du mois en cours (un jour passé
     * peut commencer un créneau en cours, règle gardée le 17 déc.), ou une date d'origine de la
     * tâche modifiée ([allowedPast]). Une date seule passée reste refusée à l'enregistrement
     * ([TaskRules.validateNotPast]).
     */
    fun selectable(day: LocalDate, today: LocalDate, allowedPast: Set<LocalDate> = emptySet()): Boolean =
        !day.isBefore(today.withDayOfMonth(1)) || day in allowedPast
}
