package com.idoz.taskmanager.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Journée de l'app : elle commence à [START] (4 h) et non à minuit. Avant 4 h, on est encore
 * la veille : cocher, retards, décalages, manquées et rappel suivent ce jour-là (incrément 7).
 */
object AppDay {
    /** Début de la journée de l'app. */
    val START: LocalTime = LocalTime.of(4, 0)

    private val startSeconds = START.toSecondOfDay().toLong()

    /** Jour de l'app à l'instant [at] (heure locale). */
    fun of(at: LocalDateTime): LocalDate = at.minusSeconds(startSeconds).toLocalDate()

    /** Premier instant du jour de l'app [day]. */
    fun startOf(day: LocalDate): LocalDateTime = day.atTime(START)
}

/**
 * Source de l'heure de l'app, injectable pour tester les règles sans attendre les vrais jours.
 * [today] est le jour de l'app ([AppDay]), pas la date du calendrier.
 */
interface Clock {
    fun now(): LocalDateTime

    fun today(): LocalDate = AppDay.of(now())

    companion object {
        /** Horloge lisant [now] à chaque appel. */
        operator fun invoke(now: () -> LocalDateTime): Clock = object : Clock {
            override fun now(): LocalDateTime = now()
        }
    }
}

class SystemClock(private val zone: () -> ZoneId = { ZoneId.systemDefault() }) : Clock {
    override fun now(): LocalDateTime = LocalDateTime.now(zone())
}

/** Horloge arrêtée sur [date] à [time] (midi par défaut : le jour de l'app est alors [date]). */
class FixedClock(var date: LocalDate, var time: LocalTime = LocalTime.NOON) : Clock {
    override fun now(): LocalDateTime = date.atTime(time)
}
