package com.idoz.taskmanager.notify

import com.idoz.taskmanager.core.OccurrenceView
import com.idoz.taskmanager.core.ShiftNotice
import com.idoz.taskmanager.ui.dayMonthLabel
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
}
