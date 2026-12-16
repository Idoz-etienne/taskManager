package com.idoz.taskmanager.core

import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Temps simulé des outils de test (menu réservé à la variante debug) : la date et l'heure de
 * l'app sont décalées de [offsetMinutes] minutes par rapport au temps réel (et continuent
 * d'avancer avec lui), et l'alarme du réveil peut être remplacée par [alarm]. Calculs purs,
 * sans Android.
 *
 * La variante release n'instancie jamais cette classe.
 */
data class SimulatedTime(val offsetMinutes: Long = 0, val alarm: SimulatedAlarm = SimulatedAlarm.Real) {

    /** Date et heure vues par l'app. */
    fun now(realNow: LocalDateTime): LocalDateTime = realNow.plusMinutes(offsetMinutes)

    /** Instant réel auquel programmer une alarme Android prévue à [simulated] (heure de l'app). */
    fun toReal(simulated: LocalDateTime): LocalDateTime = simulated.minusMinutes(offsetMinutes)

    /**
     * Prochaine alarme du réveil vue par l'app.
     * @param realNow heure réelle.
     * @param realNextAlarm prochaine alarme réelle du téléphone, ou null.
     */
    fun nextAlarm(realNow: LocalDateTime, realNextAlarm: LocalDateTime?): LocalDateTime? = when (alarm) {
        // L'alarme réelle sonne au même instant réel, vu avec le décalage de l'app.
        SimulatedAlarm.Real -> realNextAlarm?.plusMinutes(offsetMinutes)
        SimulatedAlarm.None -> null
        is SimulatedAlarm.At -> {
            val now = now(realNow)
            val today = now.toLocalDate().atTime(alarm.time)
            // Comme un réveil quotidien : aujourd'hui s'il n'a pas encore sonné, sinon demain.
            if (today.isAfter(now)) today else today.plusDays(1)
        }
    }

    fun withOffset(minutes: Long) = copy(offsetMinutes = minutes)

    /**
     * Décalage qui amène l'heure de l'app à la prochaine [time] strictement après l'heure
     * de l'app actuelle (ex. « aller à 3 h 59 » : ce soir/cette nuit, jamais dans le passé).
     */
    fun offsetToNext(realNow: LocalDateTime, time: LocalTime): Long {
        val now = now(realNow).withSecond(0).withNano(0)
        var target = now.toLocalDate().atTime(time.withSecond(0).withNano(0))
        if (!target.isAfter(now)) target = target.plusDays(1)
        return offsetMinutes + java.time.Duration.between(now, target).toMinutes()
    }

    companion object {
        const val MINUTES_PER_DAY = 1440L
    }
}

/** Alarme du réveil telle que l'app doit la voir. */
sealed interface SimulatedAlarm {
    /** L'alarme réelle du téléphone (décalée avec la date simulée). */
    data object Real : SimulatedAlarm

    /** Aucune alarme : rappel à 9 h 30. */
    data object None : SimulatedAlarm

    /** Un réveil quotidien à [time] (secondes ignorées). */
    data class At(val time: LocalTime) : SimulatedAlarm

    /** Texte stocké dans les préférences : `REAL`, `NONE` ou `AT:07:15`. */
    fun encode(): String = when (this) {
        Real -> "REAL"
        None -> "NONE"
        is At -> "AT:" + time.withSecond(0).withNano(0)
    }

    companion object {
        /** Inverse de [encode] ; une valeur illisible revient à l'alarme réelle. */
        fun decode(value: String?): SimulatedAlarm = when {
            value == "NONE" -> None
            value != null && value.startsWith("AT:") ->
                runCatching { At(LocalTime.parse(value.removePrefix("AT:")).withSecond(0).withNano(0)) }.getOrDefault(Real)
            else -> Real
        }

        /** Réveil quotidien qui sonnera dans [minutes] minutes (heure de l'app). */
        fun inMinutes(realNow: LocalDateTime, minutes: Long): At =
            At(realNow.plusMinutes(minutes).toLocalTime().withSecond(0).withNano(0))
    }
}
