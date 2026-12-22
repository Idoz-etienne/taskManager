package com.idoz.taskmanager.core

import java.time.LocalDate
import java.time.Month

/**
 * Activité d'une tâche récurrente (F5, maquette validée le 22 déc.) : saison en mois entiers qui
 * revient chaque année, et/ou pause jusqu'à une date de reprise (obligatoire). Une occurrence
 * n'existe que si sa période commence pendant un mois de la saison et à partir de la reprise :
 * hors saison ou en pause, rien sur l'accueil, pas de rappel, rien de manqué. À la reprise, les
 * occurrences suivent la règle de « Répétition ».
 */
data class Activity(
    /** Mois de la saison ; null = toute l'année. Jamais vide ni complet (12 mois = null). */
    val seasonMonths: Set<Month>? = null,
    /** Pause : premier jour où la tâche revit ; null = pas de pause. */
    val resumeOn: LocalDate? = null,
) {
    /** Une période qui commence le [start] donne une occurrence. */
    fun allows(start: LocalDate): Boolean =
        (seasonMonths == null || start.month in seasonMonths) && (resumeOn == null || !start.isBefore(resumeOn))

    fun allows(span: DateSpan): Boolean = allows(span.start)

    /** En pause au jour [today] (la date de reprise n'est pas encore arrivée). */
    fun isPaused(today: LocalDate): Boolean = resumeOn != null && today.isBefore(resumeOn)

    /** Hors saison au jour [today]. */
    fun isOffSeason(today: LocalDate): Boolean = seasonMonths != null && today.month !in seasonMonths

    /** Ni pause ni saison. */
    val isAlways: Boolean get() = seasonMonths == null && resumeOn == null

    companion object {
        val ALWAYS = Activity()

        /** Saison normalisée : vide ou 12 mois = toute l'année. */
        fun season(months: Set<Month>): Set<Month>? = months.takeIf { it.isNotEmpty() && it.size < 12 }

        /** Masque de bits (bit 0 = janvier) pour la base et la sauvegarde ; 0 = toute l'année. */
        fun seasonMask(months: Set<Month>?): Int = months?.fold(0) { acc, m -> acc or (1 shl (m.value - 1)) } ?: 0

        fun seasonOf(mask: Int): Set<Month>? =
            season(Month.entries.filter { mask and (1 shl (it.value - 1)) != 0 }.toSet())

        /** Date de reprise valable : après aujourd'hui (une pause « sans date » n'existe pas, décision du 22 déc.). */
        fun validResume(resumeOn: LocalDate, today: LocalDate): Boolean = resumeOn.isAfter(today)

        /** Prochain jour actif à partir de [from] (inclus) : reprise, puis 1er jour du prochain mois de saison. */
        fun nextActiveDay(activity: Activity, from: LocalDate): LocalDate {
            var day = maxOf(from, activity.resumeOn ?: from)
            val months = activity.seasonMonths ?: return day
            repeat(13) {
                if (day.month in months) return day
                day = day.withDayOfMonth(1).plusMonths(1)
            }
            return day
        }
    }
}
