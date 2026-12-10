package com.idoz.taskmanager.core

import com.idoz.taskmanager.core.ReminderPolicy.Decision.FireNow
import com.idoz.taskmanager.core.ReminderPolicy.Decision.ScheduleAt
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals

/** US-23 (rappel quotidien, une fois par jour) et US-24 (heure de l'alarme du jour, sinon 9 h 30). */
class ReminderPolicyTest {

    private val tue = LocalDate.of(2026, 12, 15)
    private val wed = tue.plusDays(1)
    private fun at(day: LocalDate, h: Int, m: Int = 0) = day.atTime(h, m)

    @Test
    fun `sans alarme, rappel a 9 h 30 le jour meme s'il n'est pas passe`() {
        assertEquals(ScheduleAt(at(tue, 9, 30)), ReminderPolicy.decide(at(tue, 6), null, null, null))
    }

    @Test
    fun `alarme du jour, rappel a son heure`() {
        assertEquals(
            ScheduleAt(at(tue, 7, 15)),
            ReminderPolicy.decide(at(tue, 6), nextAlarm = at(tue, 7, 15), lastHandledDay = null, planned = null),
        )
    }

    @Test
    fun `alarme du jour plus tard que 9 h 30, rappel a l'heure de l'alarme`() {
        assertEquals(ScheduleAt(at(tue, 11)), ReminderPolicy.decide(at(tue, 6), at(tue, 11), null, null))
    }

    @Test
    fun `alarme d'un autre jour, 9 h 30`() {
        assertEquals(ScheduleAt(at(tue, 9, 30)), ReminderPolicy.decide(at(tue, 6), at(wed, 7), null, null))
        assertEquals(LocalTime.of(9, 30), ReminderPolicy.timeFor(tue, at(wed, 7)))
    }

    @Test
    fun `heure prevue atteinte, envoi`() {
        assertEquals(FireNow, ReminderPolicy.decide(at(tue, 9, 30), null, null, planned = at(tue, 9, 30)))
    }

    @Test
    fun `declenchement un peu en avance, envoi quand meme`() {
        assertEquals(FireNow, ReminderPolicy.decide(at(tue, 9, 29).plusSeconds(30), null, null, at(tue, 9, 30)))
    }

    @Test
    fun `apres l'envoi, prochain passage le lendemain avec son alarme`() {
        assertEquals(
            ScheduleAt(at(wed, 6, 45)),
            ReminderPolicy.decide(at(tue, 9, 30), nextAlarm = at(wed, 6, 45), lastHandledDay = tue, planned = at(tue, 9, 30)),
        )
    }

    @Test
    fun `une seule fois par jour`() {
        // Jour déjà traité : même si une nouvelle alarme est posée plus tard dans la journée.
        assertEquals(ScheduleAt(at(wed, 9, 30)), ReminderPolicy.decide(at(tue, 10), at(tue, 14), tue, null))
    }

    @Test
    fun `alarme du telephone declenchee juste avant le rappel prevu a la meme heure`() {
        // Le réveil de 7 h sonne : la « prochaine alarme » devient celle de demain ; le rappel de 7 h part.
        assertEquals(FireNow, ReminderPolicy.decide(at(tue, 7).plusSeconds(2), at(wed, 7), null, at(tue, 7)))
    }

    @Test
    fun `rappel manque (telephone eteint), rattrape au redemarrage le jour meme`() {
        assertEquals(FireNow, ReminderPolicy.decide(at(tue, 11), null, null, planned = at(tue, 9, 30)))
    }

    @Test
    fun `rappel de la veille non envoye, pas de rattrapage le lendemain apres l'heure`() {
        assertEquals(ScheduleAt(at(wed.plusDays(1), 9, 30)), ReminderPolicy.decide(at(wed, 11), null, null, at(tue, 9, 30)))
    }

    @Test
    fun `premiere installation apres 9 h 30, premier rappel le lendemain`() {
        assertEquals(ScheduleAt(at(wed, 9, 30)), ReminderPolicy.decide(at(tue, 14), null, null, null))
    }

    @Test
    fun `alarme ajoutee pour plus tot aujourd'hui, rappel avance`() {
        assertEquals(ScheduleAt(at(tue, 8, 30)), ReminderPolicy.decide(at(tue, 8), at(tue, 8, 30), null, at(tue, 9, 30)))
    }

    @Test
    fun `alarme du jour supprimee apres 9 h 30 alors que le rappel etait cale dessus, envoi immediat`() {
        assertEquals(FireNow, ReminderPolicy.decide(at(tue, 10), null, null, planned = at(tue, 10, 30)))
    }

    @Test
    fun `les secondes et nanosecondes de l'alarme sont ignorees`() {
        assertEquals(LocalTime.of(7, 15), ReminderPolicy.timeFor(tue, LocalDateTime.of(tue, LocalTime.of(7, 15, 0, 123))))
    }
}
