package com.idoz.taskmanager.core

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * Heure d'été et d'hiver (T2) : la journée de l'app (4 h) et le rappel quotidien les nuits du
 * changement d'heure, avec le fuseau Europe/Paris.
 * - 28 mars 2027 : à 2 h, on passe à 3 h (la nuit perd une heure, 2 h–3 h n'existe pas).
 * - 31 octobre 2027 : à 3 h, on revient à 2 h (2 h–3 h se répète).
 * L'app stocke l'heure de réalisation en instant (UTC) et calcule tout en heure locale :
 * ces tests vérifient le passage de l'un à l'autre ces nuits-là.
 */
class DaylightSavingTest {

    private val paris = ZoneId.of("Europe/Paris")
    private val spring = LocalDate.of(2027, 3, 28)
    private val autumn = LocalDate.of(2027, 10, 31)

    /** Heure locale vue par l'app à l'instant UTC [utc] (comme `Mappers` et `SystemClock`). */
    private fun local(utc: String): LocalDateTime = LocalDateTime.ofInstant(Instant.parse(utc), paris)

    /** Instant programmé pour une heure locale (comme `SystemReminderAlarm.scheduleAt`). */
    private fun instant(at: LocalDateTime): Instant = at.atZone(paris).toInstant()

    @Test
    fun `les deux nuits de 2027 sont bien des changements d heure a Paris`() {
        val rules = paris.rules
        assertEquals(ZoneOffset.ofHours(1), rules.getOffset(spring.atTime(1, 59)))
        assertEquals(ZoneOffset.ofHours(2), rules.getOffset(spring.atTime(3, 0)))
        assertEquals(ZoneOffset.ofHours(2), rules.getOffset(Instant.parse("2027-10-31T00:59:00Z")))
        assertEquals(ZoneOffset.ofHours(1), rules.getOffset(Instant.parse("2027-10-31T01:00:00Z")))
    }

    @Test
    fun `printemps - entre minuit et 4 h on est encore la veille, la journee commence a 4 h`() {
        // 1 h 30 (heure d'hiver), puis 3 h 30 (heure d'été, une heure réelle plus tard).
        assertEquals(spring.minusDays(1), AppDay.of(local("2027-03-28T00:30:00Z")))
        assertEquals(spring.minusDays(1), AppDay.of(local("2027-03-28T01:30:00Z")))
        assertEquals(LocalTime.of(3, 30), local("2027-03-28T01:30:00Z").toLocalTime())
        // 4 h heure d'été = 2 h UTC : nouveau jour de l'app.
        assertEquals(spring.minusDays(1), AppDay.of(local("2027-03-28T01:59:59Z")))
        assertEquals(spring, AppDay.of(local("2027-03-28T02:00:00Z")))
    }

    @Test
    fun `automne - l heure 2 h - 3 h vue deux fois reste la veille, la journee commence a 4 h`() {
        // 2 h 30 en heure d'été puis 2 h 30 en heure d'hiver : même heure locale, même jour de l'app.
        val first = local("2027-10-31T00:30:00Z")
        val second = local("2027-10-31T01:30:00Z")
        assertEquals(first, second)
        assertEquals(autumn.minusDays(1), AppDay.of(first))
        // 4 h heure d'hiver = 3 h UTC.
        assertEquals(autumn.minusDays(1), AppDay.of(local("2027-10-31T02:59:59Z")))
        assertEquals(autumn, AppDay.of(local("2027-10-31T03:00:00Z")))
    }

    @Test
    fun `rappel du matin programme la veille au soir - 9 h 30 a l heure locale du jour meme`() {
        for (day in listOf(spring, autumn)) {
            val evening = day.minusDays(1).atTime(21, 0)
            val decision = ReminderPolicy.decide(evening, nextAlarm = null, lastHandledDay = day.minusDays(1), planned = null)
            val at = assertIs<ReminderPolicy.Decision.ScheduleAt>(decision).at
            assertEquals(day.atTime(9, 30), at)
            // L'instant programmé tient compte du décalage du jour même, pas de celui de la veille.
            assertEquals(LocalTime.of(9, 30), LocalDateTime.ofInstant(instant(at), paris).toLocalTime())
        }
    }

    @Test
    fun `reveil a 7 h le jour du changement - rappel a 7 h heure locale`() {
        for (day in listOf(spring, autumn)) {
            val alarm = day.atTime(7, 0)
            val decision = ReminderPolicy.decide(day.minusDays(1).atTime(22, 0), alarm, day.minusDays(1), planned = null)
            assertEquals(ReminderPolicy.Decision.ScheduleAt(alarm), decision)
        }
    }

    @Test
    fun `reveil dans l heure qui n existe pas au printemps - ignore comme tout reveil avant 4 h`() {
        // Une alarme « 2 h 30 » le 28 mars sonne en réalité à 3 h 30 : avant 4 h, donc ignorée (9 h 30).
        val alarm = local("2027-03-28T01:30:00Z")
        assertEquals(LocalTime.of(9, 30), ReminderPolicy.timeFor(spring, alarm))
    }

    @Test
    fun `rappel pas encore parti a 3 h 30 la nuit du printemps - il part encore pour la veille`() {
        // Téléphone éteint toute la journée du 27, rallumé à 3 h 30 (heure d'été) : on est encore le 27.
        val now = local("2027-03-28T01:30:00Z")
        val decision = ReminderPolicy.decide(
            now, nextAlarm = null, lastHandledDay = spring.minusDays(2), planned = spring.minusDays(1).atTime(9, 30),
        )
        assertEquals(ReminderPolicy.Decision.FireNow, decision)
    }

    @Test
    fun `heure repetee en automne - un passage traite a 2 h 30 n est pas renvoye a la 2e 2 h 30`() {
        val now = local("2027-10-31T01:30:00Z") // 2 h 30, 2e fois
        val decision = ReminderPolicy.decide(now, nextAlarm = null, lastHandledDay = autumn.minusDays(1), planned = null)
        assertEquals(ReminderPolicy.Decision.ScheduleAt(autumn.atTime(9, 30)), decision)
    }

    @Test
    fun `moment de la journee pour les statistiques - heure locale, changement d heure compris`() {
        // Cochée à 3 h 30 heure d'été le 28 mars : soir (avant 4 h), comptée la veille.
        val at = local("2027-03-28T01:30:00Z")
        assertEquals(DayMoment.EVENING, DayMoment.of(at.toLocalTime()))
        // Cochée à 4 h 10 heure d'hiver le 31 octobre : matin, comptée le 31.
        val morning = local("2027-10-31T03:10:00Z")
        assertEquals(DayMoment.MORNING, DayMoment.of(morning.toLocalTime()))
        assertEquals(autumn, AppDay.of(morning))
    }
}
