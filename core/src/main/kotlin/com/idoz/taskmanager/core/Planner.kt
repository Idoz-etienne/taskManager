package com.idoz.taskmanager.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * Un jour de la semaine : ses gommettes ([entries]) et les gommettes fantômes ([ghosts]) des
 * dates flexibles décalées qui ont quitté ce jour (US-20).
 */
data class DayPlan(
    val date: LocalDate,
    val isToday: Boolean,
    val entries: List<OccurrenceView>,
    val ghosts: List<OccurrenceView> = emptyList(),
    /** Absences couvrant ce jour (hachures, US-27). */
    val absences: List<Absence> = emptyList(),
    /**
     * Gommettes dessinées dans la semaine et le mois (incrément 13, CRE-01 à CRE-05) : un créneau
     * n'en a qu'une. [entries] garde toutes les occurrences du jour pour le dialogue du jour.
     */
    val stickers: List<OccurrenceView> = entries,
)

/** Contour d'une gommette. */
enum class StickerOutline {
    /** Contour discret de la couleur. */
    PLAIN,

    /** Jour fixé dans un créneau : contour noir plein (US-15). */
    PINNED,

    /** Créneau en retard : gommette pleine + contour pointillé (US-22). */
    LATE,

    /** Jour quitté par un décalage : contour pointillé sans remplissage (US-20). */
    GHOST,
}

object Planner {

    /** Lundi de la semaine contenant [date]. */
    fun weekStart(date: LocalDate): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun weekDays(weekStart: LocalDate): List<LocalDate> = (0L until 7L).map { weekStart.plusDays(it) }

    /** Créneau à faire dont la période est terminée (US-22). */
    fun isLate(occurrence: OccurrenceView, today: LocalDate): Boolean =
        occurrence.isSlot && occurrence.status == OccurrenceStatus.TODO && occurrence.endDate.isBefore(today)

    /**
     * Jour(s) où la gommette d'une occurrence s'affiche :
     * date fixe → sa date (actuelle, après décalage) ; créneau à faire → chaque jour de la période,
     * ou seulement le jour fixé (US-14, US-15) ; fait → le jour fait ; manqué → son dernier jour ;
     * créneau en retard → aujourd'hui seulement (US-22).
     * Un créneau « domicile uniquement » ne s'affiche pas sur les jours d'absence (US-28).
     */
    fun appearsOn(
        occurrence: OccurrenceView,
        day: LocalDate,
        today: LocalDate,
        absences: AbsenceCalendar = AbsenceCalendar.EMPTY,
    ): Boolean = when {
        isLate(occurrence, today) -> day == today
        !occurrence.isSlot -> occurrence.date == day
        // Créneau annulé (absence) : une seule gommette grise, sur son premier jour.
        occurrence.status == OccurrenceStatus.CANCELLED -> occurrence.date == day
        occurrence.pinnedDate != null -> occurrence.pinnedDate == day
        // Créneau fait : seulement le jour où il a été fait, ramené dans le créneau (coché en
        // avance : 1er jour) ; manqué : seulement son dernier jour (finitions 1.1.0, maquette 22 déc.).
        occurrence.status == OccurrenceStatus.DONE -> doneDayInSlot(occurrence) == day
        occurrence.status == OccurrenceStatus.MISSED -> occurrence.endDate == day
        !occurrence.awayOk && absences.isBlocked(day) -> false
        else -> !day.isBefore(occurrence.date) && !day.isAfter(occurrence.endDate)
    }

    /**
     * Jour où un créneau dessine son unique gommette (incrément 13) ; null = règle de [appearsOn].
     * À faire sans jour fixé : aujourd'hui pendant le créneau, son 1er jour s'il est à venir, et le
     * premier jour libre à partir de là pour un créneau « domicile uniquement » (CRE-01, 04, 05).
     * Fait : le jour où il a été fait (CRE-03), ramené dans le créneau (fait en avance : 1er jour ;
     * fait en retard : dernier jour, pour rester dans la période chargée par l'accueil).
     * Manqué : une seule gommette rouge, sur son dernier jour (finitions 1.1.0).
     */
    fun slotStickerDay(
        occurrence: OccurrenceView,
        today: LocalDate,
        absences: AbsenceCalendar = AbsenceCalendar.EMPTY,
    ): LocalDate? {
        if (!occurrence.isSlot || occurrence.pinnedDate != null || isLate(occurrence, today)) return null
        return when (occurrence.status) {
            OccurrenceStatus.TODO -> {
                var day = maxOf(today, occurrence.date)
                while (!day.isAfter(occurrence.endDate)) {
                    if (occurrence.awayOk || !absences.isBlocked(day)) return day
                    day = day.plusDays(1)
                }
                occurrence.endDate.plusDays(1) // tout le créneau est absent : aucune gommette
            }
            OccurrenceStatus.DONE -> doneDayInSlot(occurrence)
            OccurrenceStatus.MISSED -> occurrence.endDate
            else -> null
        }
    }

    private fun doneDayInSlot(occurrence: OccurrenceView): LocalDate =
        (occurrence.doneDay ?: occurrence.date).coerceIn(occurrence.date, occurrence.endDate)

    /** Vrai si la gommette de [occurrence] est dessinée le jour [day] dans la semaine ou le mois. */
    fun stickerOn(
        occurrence: OccurrenceView,
        day: LocalDate,
        today: LocalDate,
        absences: AbsenceCalendar = AbsenceCalendar.EMPTY,
    ): Boolean = slotStickerDay(occurrence, today, absences)?.let { it == day }
        ?: appearsOn(occurrence, day, today, absences)

    /**
     * Badge « Xj » d'un créneau à faire sans jour fixé, sur sa gommette en vue semaine : jours
     * restants, aujourd'hui compris (absences comprises), ou toute sa durée s'il est à venir.
     */
    fun slotBadgeDays(occurrence: OccurrenceView, today: LocalDate): Long? {
        if (!occurrence.isSlot || occurrence.status != OccurrenceStatus.TODO || occurrence.pinnedDate != null) return null
        if (isLate(occurrence, today)) return null
        return ChronoUnit.DAYS.between(maxOf(today, occurrence.date), occurrence.endDate) + 1
    }

    /** Vrai si la gommette de ce jour est celle d'un jour fixé (contour noir plein). */
    fun isPinnedOn(occurrence: OccurrenceView, day: LocalDate): Boolean =
        occurrence.isSlot && occurrence.pinnedDate == day

    /** Contour de la gommette de [occurrence] affichée le jour [day]. Le retard l'emporte sur le jour fixé. */
    fun outlineOn(occurrence: OccurrenceView, day: LocalDate, today: LocalDate): StickerOutline = when {
        isLate(occurrence, today) -> StickerOutline.LATE
        isPinnedOn(occurrence, day) -> StickerOutline.PINNED
        else -> StickerOutline.PLAIN
    }

    /** Les 7 jours (lundi → dimanche) avec leurs gommettes, dans l'ordre de création des tâches. */
    fun week(
        weekStart: LocalDate,
        today: LocalDate,
        occurrences: List<OccurrenceView>,
        absences: AbsenceCalendar = AbsenceCalendar.EMPTY,
    ): List<DayPlan> = days(weekDays(weekStart), today, occurrences, absences)

    /**
     * Ordre d'affichage d'un jour (incrément 7) : en retard (créneau en retard, date décalée),
     * puis à faire, puis faites, puis le reste (manquées, annulées) ; à rang égal, ordre de
     * création des tâches.
     */
    fun displayRank(occurrence: OccurrenceView, today: LocalDate): Int = when {
        occurrence.status != OccurrenceStatus.TODO -> if (occurrence.status == OccurrenceStatus.DONE) 2 else 3
        isLate(occurrence, today) || occurrence.shifts > 0 -> 0
        else -> 1
    }

    /** Jours [dates] avec leurs gommettes (semaine, grille du mois), triées par [displayRank]. */
    fun days(
        dates: List<LocalDate>,
        today: LocalDate,
        occurrences: List<OccurrenceView>,
        absences: AbsenceCalendar = AbsenceCalendar.EMPTY,
    ): List<DayPlan> {
        val sorted = occurrences.sortedWith(compareBy({ displayRank(it, today) }, { it.taskId }, { it.occurrenceId }))
        val ghostOrder = occurrences.sortedWith(compareBy({ it.taskId }, { it.occurrenceId }))
        val stickerDays = occurrences.associate { it.occurrenceId to slotStickerDay(it, today, absences) }
        return dates.map { day ->
            DayPlan(
                date = day,
                isToday = day == today,
                entries = sorted.filter { appearsOn(it, day, today, absences) },
                ghosts = ghostOrder.filter { day in it.ghostDates },
                absences = absences.absencesOn(day),
                stickers = sorted.filter { o ->
                    stickerDays[o.occurrenceId]?.let { it == day } ?: appearsOn(o, day, today, absences)
                },
            )
        }
    }

    /**
     * « À faire aujourd'hui » : occurrences encore à faire prévues aujourd'hui. Un créneau y
     * figure chaque jour de sa période, sauf avant le jour fixé s'il y en a un ; un créneau en
     * retard et une date décalée à aujourd'hui y figurent aussi (US-11, US-20, US-22).
     * Les retards viennent en tête. Un jour d'absence, seules les tâches faisables hors domicile
     * restent (US-33).
     */
    fun todayList(
        today: LocalDate,
        occurrences: List<OccurrenceView>,
        absences: AbsenceCalendar = AbsenceCalendar.EMPTY,
    ): List<OccurrenceView> =
        occurrences
            .filter { it.status == OccurrenceStatus.TODO && (isDueToday(it, today) || isLate(it, today)) }
            .filter { it.awayOk || !absences.isBlocked(today) }
            .distinctBy { it.occurrenceId }
            .sortedWith(compareBy({ displayRank(it, today) }, { it.taskId }, { it.occurrenceId }))

    private fun isDueToday(o: OccurrenceView, today: LocalDate): Boolean = when {
        !o.isSlot -> o.date == today
        today.isBefore(o.date) || today.isAfter(o.endDate) -> false
        else -> o.pinnedDate == null || !today.isBefore(o.pinnedDate)
    }

    /** « Il vous reste X j » : jours restants du créneau, aujourd'hui compris ; null hors créneau. */
    fun daysLeft(occurrence: OccurrenceView, today: LocalDate): Long? {
        if (!occurrence.isSlot || today.isAfter(occurrence.endDate) || today.isBefore(occurrence.date)) return null
        return ChronoUnit.DAYS.between(today, occurrence.endDate) + 1
    }

    /** Un jour peut être fixé s'il est dans le créneau, pas encore passé, et le créneau à faire. */
    fun canPin(occurrence: OccurrenceView, day: LocalDate, today: LocalDate): Boolean =
        occurrence.isSlot &&
            occurrence.status == OccurrenceStatus.TODO &&
            !day.isBefore(today) &&
            !day.isBefore(occurrence.date) &&
            !day.isAfter(occurrence.endDate)

    /** Transition déclenchée par le swipe : seule une occurrence à faire peut passer à « faite ». */
    fun markDone(status: OccurrenceStatus): OccurrenceStatus? =
        if (status == OccurrenceStatus.TODO) OccurrenceStatus.DONE else null

    /** Annulation d'un swipe accidentel. */
    fun undoDone(status: OccurrenceStatus): OccurrenceStatus? =
        if (status == OccurrenceStatus.DONE) OccurrenceStatus.TODO else null
}
