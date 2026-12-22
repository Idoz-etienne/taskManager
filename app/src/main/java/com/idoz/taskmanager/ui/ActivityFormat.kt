package com.idoz.taskmanager.ui

import com.idoz.taskmanager.core.Activity
import java.time.LocalDate
import java.time.Month
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

/** Textes de la saison et de la pause (F5), comme ceux de [summary] : en Kotlin (B10 annulé). */
object ActivityFormat {

    private val resumeDate = DateTimeFormatter.ofPattern("EEE d MMM yyyy", French)

    private fun full(m: Month) = m.getDisplayName(TextStyle.FULL_STANDALONE, French)
    private fun short(m: Month) = m.getDisplayName(TextStyle.SHORT_STANDALONE, French)

    /** Mois consécutifs (en passant éventuellement par décembre → janvier) : premier et dernier. */
    fun range(months: Set<Month>): Pair<Month, Month>? {
        if (months.isEmpty() || months.size == 12) return null
        val first = Month.entries.firstOrNull { it in months && it.minus(1) !in months } ?: return null
        val run = (0 until months.size).map { first.plus(it.toLong()) }
        return if (run.toSet() == months) first to run.last() else null
    }

    /** « D'avril à septembre », « De novembre à février », sinon « janv., mars, juin ». */
    fun season(months: Set<Month>): String {
        val r = range(months) ?: return Month.entries.filter { it in months }.joinToString(", ") { short(it) }
        if (r.first == r.second) return "En ${full(r.first)}"
        val de = if (full(r.first).first() in "aeiou") "D'" else "De "
        return "$de${full(r.first)} à ${full(r.second)}"
    }

    /** « avr.–sept. » pour Mes tâches. */
    private fun seasonShort(months: Set<Month>): String {
        val r = range(months) ?: return Month.entries.filter { it in months }.joinToString(", ") { short(it) }
        return if (r.first == r.second) short(r.first) else "${short(r.first)}–${short(r.second)}"
    }

    private fun dayLabel(day: LocalDate) =
        "${if (day.dayOfMonth == 1) "1er" else day.dayOfMonth.toString()} ${full(day.month)}"

    /** « lun. 4 janv. 2027 » (date de reprise). */
    fun resume(day: LocalDate): String = day.format(resumeDate)

    /** Valeur du bloc « Activité » : « Toute l'année », « D'avril à septembre », « En pause jusqu'au … ». */
    fun block(activity: Activity, today: LocalDate): String = when {
        activity.isPaused(today) -> "En pause · reprise le ${resume(activity.resumeOn!!)}"
        activity.seasonMonths != null -> season(activity.seasonMonths!!)
        else -> "Toute l'année"
    }

    /**
     * Ligne de Mes tâches : « En pause · reprend le 4 janvier », « Saison avr.–sept. · reprend le
     * 1er avril » hors saison, « Saison avr.–sept. » en saison ; null toute l'année.
     */
    fun list(activity: Activity, today: LocalDate): String? {
        val months = activity.seasonMonths
        return when {
            activity.isPaused(today) -> "En pause · reprend le ${dayLabel(Activity.nextActiveDay(activity, today))}"
            months != null && activity.isOffSeason(today) ->
                "Saison ${seasonShort(months)} · reprend le ${dayLabel(Activity.nextActiveDay(activity, today))}"
            months != null -> "Saison ${seasonShort(months)}"
            else -> null
        }
    }

    /** Estompée dans Mes tâches : en pause ou hors saison (décision du 22 déc.). */
    fun dormant(activity: Activity, today: LocalDate): Boolean = activity.isPaused(today) || activity.isOffSeason(today)
}
