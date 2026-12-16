package com.idoz.taskmanager.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Rappel quotidien (US-23, US-24) : quand programmer le prochain passage, et quand envoyer
 * tout de suite. Fonction pure, appelée à chaque événement (démarrage de l'app, redémarrage
 * du téléphone, changement d'alarme ou d'heure, déclenchement du rappel lui-même).
 *
 * Au passage du rappel, l'app envoie une notification seulement s'il y a au moins une
 * occurrence à faire ce jour-là ; le jour est alors considéré comme traité, avec ou sans
 * notification (une seule par jour).
 *
 * Les jours sont ceux de l'app ([AppDay], qui commencent à 4 h) : entre minuit et 4 h, on est
 * encore la veille.
 */
object ReminderPolicy {

    /** Heure du rappel les jours sans alarme du téléphone. */
    val DEFAULT_TIME: LocalTime = LocalTime.of(9, 30)

    /**
     * Tolérance : une alarme qui se déclenche un peu en avance (ou un événement reçu juste
     * avant l'heure prévue) envoie quand même le rappel prévu.
     */
    const val TOLERANCE_SECONDS = 60L

    sealed interface Decision {
        /** Envoyer le rappel du jour maintenant, puis redemander une décision. */
        data object FireNow : Decision

        /** Programmer le prochain passage à [at]. */
        data class ScheduleAt(val at: LocalDateTime) : Decision
    }

    /**
     * Heure du rappel le jour [day] : celle de l'alarme du téléphone si la prochaine alarme
     * tombe ce jour-là à partir de 4 h, sinon [DEFAULT_TIME]. Une alarme avant 4 h appartient
     * encore à la veille ([AppDay]) : elle est ignorée. Android n'expose que la prochaine
     * alarme (`AlarmManager.getNextAlarmClock`) : une alarme du lendemain n'est connue qu'une
     * fois celle du jour passée, d'où le recalcul à chaque changement d'alarme.
     */
    fun timeFor(day: LocalDate, nextAlarm: LocalDateTime?): LocalTime =
        if (nextAlarm != null && nextAlarm.toLocalDate() == day && !nextAlarm.toLocalTime().isBefore(AppDay.START)) {
            nextAlarm.toLocalTime().withNano(0)
        } else {
            DEFAULT_TIME
        }

    /**
     * @param now date et heure courantes (heure de l'app).
     * @param nextAlarm prochaine alarme du téléphone, ou null.
     * @param lastHandledDay dernier jour pour lequel le rappel a été traité (envoyé ou non).
     * @param planned passage actuellement programmé, ou null.
     */
    fun decide(
        now: LocalDateTime,
        nextAlarm: LocalDateTime?,
        lastHandledDay: LocalDate?,
        planned: LocalDateTime?,
    ): Decision {
        val today = AppDay.of(now)
        val handledToday = lastHandledDay != null && !lastHandledDay.isBefore(today)
        val plannedToday = planned != null && planned.toLocalDate() == today
        val limit = now.plusSeconds(TOLERANCE_SECONDS)

        if (!handledToday) {
            // Passage du jour atteint (ou manqué : téléphone éteint, alarme reçue en retard…).
            if (plannedToday && !planned!!.isAfter(limit)) return Decision.FireNow
            val at = today.atTime(timeFor(today, nextAlarm))
            if (at.isAfter(now)) return Decision.ScheduleAt(at)
            // L'heure du jour est passée : on rattrape seulement si un passage était prévu aujourd'hui.
            if (plannedToday) return Decision.FireNow
        }
        val tomorrow = today.plusDays(1)
        return Decision.ScheduleAt(tomorrow.atTime(timeFor(tomorrow, nextAlarm)))
    }
}
