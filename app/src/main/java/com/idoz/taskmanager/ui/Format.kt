package com.idoz.taskmanager.ui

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
