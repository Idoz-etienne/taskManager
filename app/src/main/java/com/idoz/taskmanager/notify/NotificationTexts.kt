package com.idoz.taskmanager.notify

import com.idoz.taskmanager.core.Absence
import com.idoz.taskmanager.core.OccurrenceView
import com.idoz.taskmanager.core.ShiftNotice
import com.idoz.taskmanager.core.Planner
import com.idoz.taskmanager.ui.dayMonthLabel
import com.idoz.taskmanager.ui.shortLabel
import java.time.LocalDate

/** Textes des notifications, séparés de l'affichage pour être testés sur la JVM. */
object NotificationTexts {

    data class Text(val title: String, val body: String)

    /** Rappel quotidien (US-23) : nombre de tâches et leurs noms, retards compris. */
    fun reminder(items: List<OccurrenceView>): Text {
        val n = items.size
        val title = if (n == 1) "1 tâche aujourd'hui" else "$n tâches aujourd'hui"
        return Text(title, items.joinToString(", ") { it.taskName })
    }

    /** Décalage d'une date flexible (US-25). */
    fun shift(notice: ShiftNotice, today: LocalDate): Text {
        val target = when (notice.newDate) {
            today -> "aujourd'hui"
            today.plusDays(1) -> "demain"
            else -> notice.newDate.dayMonthLabel().replaceFirstChar { it.lowercase() }
        }
        val body = "Pas faite le ${notice.originalDate.dayMonthLabel().replaceFirstChar { it.lowercase() }} : " +
            "reportée à $target (${notice.newDate.dayMonthLabel().replaceFirstChar { it.lowercase() }})." +
            if (notice.isLast) " Dernier report possible." else ""
        return Text("« ${notice.taskName} » décalée", body)
    }

    /**
     * Premier jour d'une absence (US-33) : seule notification envoyée pendant une absence, en
     * plus des tâches faisables hors domicile. Elle remplace le rappel du jour.
     */
    fun absenceStart(absence: Absence, until: LocalDate, awayItems: List<OccurrenceView>): Text {
        val end = until.dayMonthLabel().replaceFirstChar { it.lowercase() }
        val body = "« ${absence.name} » jusqu'au $end : les tâches de la maison sont en pause." +
            if (awayItems.isEmpty()) "" else " Aujourd'hui : ${awayItems.joinToString(", ") { it.taskName }}."
        return Text("Bonne absence !", body)
    }

    /** Notification d'une tâche du rappel (incrément 7) : nom, et où en est l'occurrence. */
    fun task(item: OccurrenceView, today: LocalDate): Text {
        val body = when {
            Planner.isLate(item, today) -> "En retard : créneau terminé le ${item.endDate.shortLabel()}"
            item.isSlot -> when (val left = Planner.daysLeft(item, today)) {
                null -> "À faire aujourd'hui"
                1L -> "Dernier jour du créneau"
                else -> "Il vous reste $left j"
            }
            else -> "À faire aujourd'hui"
        }
        return Text(item.taskName, body)
    }

    /** Autres occurrences de la même tâche dues aujourd'hui (ex. créneau en retard + créneau en cours). */
    fun others(count: Int): String = when {
        count <= 0 -> ""
        count == 1 -> " (et 1 autre occurrence)"
        else -> " (et $count autres occurrences)"
    }
}
