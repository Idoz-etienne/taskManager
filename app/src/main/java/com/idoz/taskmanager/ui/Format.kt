package com.idoz.taskmanager.ui

import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.core.Recurrence
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.core.StickerOutline
import com.idoz.taskmanager.core.TaskRules
import com.idoz.taskmanager.core.isRecurring
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

val French: Locale = Locale.FRENCH

private val longDate = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", French)

fun LocalDate.longLabel(): String = format(longDate).replaceFirstChar { it.titlecase(French) }

fun LocalDate.dayInitial(): String =
    dayOfWeek.getDisplayName(TextStyle.NARROW, French).uppercase(French)

/** « Décembre 2026 », ou « Décembre 2026 – Janvier 2027 » pour une semaine à cheval. */
fun weekTitle(start: LocalDate): String {
    val end = start.plusDays(6)
    fun month(d: LocalDate) = d.month.getDisplayName(TextStyle.FULL_STANDALONE, French)
        .replaceFirstChar { it.titlecase(French) }
    return when {
        start.month == end.month -> "${month(start)} ${start.year}"
        start.year == end.year -> "${month(start)} – ${month(end)} ${end.year}"
        else -> "${month(start)} ${start.year} – ${month(end)} ${end.year}"
    }
}

/** « Décembre 2026 » (vue mois). */
fun monthTitle(month: java.time.YearMonth): String =
    month.month.getDisplayName(TextStyle.FULL_STANDALONE, French).replaceFirstChar { it.titlecase(French) } + " ${month.year}"

private val shortDate = DateTimeFormatter.ofPattern("EEE d MMM", French)
private val dayMonth = DateTimeFormatter.ofPattern("EEEE d MMMM", French)

private val dayMonthShort = DateTimeFormatter.ofPattern("d MMM", French)

/** « 22 déc. » (rattrapage, incrément 13) */
fun LocalDate.dayMonthShort(): String = format(dayMonthShort)

/** « mar. 15 déc. » */
fun LocalDate.shortLabel(): String = format(shortDate)

/** « Mercredi 16 décembre » */
fun LocalDate.dayMonthLabel(): String = format(dayMonth).replaceFirstChar { it.titlecase(French) }

fun DayOfWeek.label(): String = getDisplayName(TextStyle.FULL, French)

private fun ordinalLabel(ordinal: Int): String = when (ordinal) {
    -1 -> "dernier"
    1 -> "1er"
    else -> "${ordinal}e"
}

/** Libellé d'une récurrence, calculé à partir de la date de début. */
fun Recurrence.label(start: LocalDate): String = when (this) {
    Recurrence.None -> "Aucune (une seule fois)"
    is Recurrence.EveryWeeks -> if (weeks == 1) "Chaque semaine" else "Toutes les $weeks semaines"
    Recurrence.MonthlySameDate ->
        if (start.dayOfMonth >= 29) "Chaque mois, le ${start.dayOfMonth} (ou le dernier jour)"
        else "Chaque mois, le ${if (start.dayOfMonth == 1) "1er" else start.dayOfMonth.toString()}"
    Recurrence.MonthlySameWeekday ->
        "Chaque mois, le ${ordinalLabel(TaskRules.weekdayOrdinal(start))} ${start.dayOfWeek.label()}"
}

/** Résumé d'une planification pour la liste « Mes tâches ». */
fun Schedule.summary(): String {
    val what = when (this) {
        is Schedule.Fixed -> if (isRecurring) "Date fixe dès le ${start.shortLabel()}" else "Le ${start.shortLabel()}"
        is Schedule.Slot -> if (isRecurring) {
            "Créneau ${start.shortLabel()} → ${end.shortLabel()}"
        } else {
            "Créneau du ${start.shortLabel()} au ${end.shortLabel()}"
        }
    }
    return if (isRecurring) "$what · ${recurrence.label(start)}" else what
}

/** Statut d'une gommette en clair (accessibilité, tests système). */
fun stickerState(status: OccurrenceStatus, outline: StickerOutline): String =
    when {
        outline == StickerOutline.GHOST -> "décalée"
        outline == StickerOutline.LATE -> "en retard"
        status == OccurrenceStatus.DONE -> "faite"
        status == OccurrenceStatus.MISSED -> "manquée"
        status == OccurrenceStatus.CANCELLED -> "annulée"
        outline == StickerOutline.PINNED -> "jour fixé"
        else -> "à faire"
    }

/** « 3 juillet 2027 », « 1er mai 2027 » (date de gain d'un badge). */
fun LocalDate.fullDateLabel(): String =
    "${if (dayOfMonth == 1) "1er" else dayOfMonth.toString()} ${month.getDisplayName(TextStyle.FULL_STANDALONE, French).lowercase(French)} $year"
