package com.idoz.taskmanager.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Inc.14 C4 : quand envoyer le rappel du jour (Le matin / Avant mon moment habituel / À heure
 * fixe) et moment habituel sur les 8 dernières semaines.
 */
class ReminderModeTest {

    private val day = LocalDate.of(2026, 12, 15)
    private val alarm = day.atTime(7, 10)
    private fun t(h: Int, m: Int = 0) = LocalTime.of(h, m)

    @Test
    fun `le matin - reveil du jour sinon 9 h 30, comme avant`() {
        assertEquals(t(7, 10), ReminderPolicy.timeFor(day, alarm, ReminderMode.Morning))
        assertEquals(t(9, 30), ReminderPolicy.timeFor(day, null, ReminderMode.Morning))
        assertEquals(ReminderPolicy.timeFor(day, alarm), ReminderPolicy.timeFor(day, alarm, ReminderMode.Morning))
    }

    @Test
    fun `avant mon moment habituel - 30 min avant midi, apres-midi, soir`() {
        assertEquals(t(11, 30), ReminderPolicy.timeFor(day, alarm, ReminderMode.BeforeMoment(DayMoment.NOON)))
        assertEquals(t(13, 30), ReminderPolicy.timeFor(day, alarm, ReminderMode.BeforeMoment(DayMoment.AFTERNOON)))
        assertEquals(t(17, 30), ReminderPolicy.timeFor(day, alarm, ReminderMode.BeforeMoment(DayMoment.EVENING)))
    }

    @Test
    fun `moment du matin ou inconnu - comme le matin`() {
        assertEquals(t(7, 10), ReminderPolicy.timeFor(day, alarm, ReminderMode.BeforeMoment(DayMoment.MORNING)))
        assertEquals(t(9, 30), ReminderPolicy.timeFor(day, null, ReminderMode.BeforeMoment(null)))
        assertNull(ReminderPolicy.beforeMoment(DayMoment.MORNING))
    }

    @Test
    fun `a heure fixe - l heure choisie, jamais avant 4 h`() {
        assertEquals(t(20, 15), ReminderPolicy.timeFor(day, alarm, ReminderMode.Fixed(t(20, 15))))
        assertEquals(t(4), ReminderPolicy.timeFor(day, alarm, ReminderMode.Fixed(t(2, 30))))
    }

    @Test
    fun `decision - heure fixe programmee le jour meme puis le lendemain`() {
        val mode = ReminderMode.Fixed(t(20, 0))
        assertEquals(
            ReminderPolicy.Decision.ScheduleAt(day.atTime(20, 0)),
            ReminderPolicy.decide(day.atTime(10, 0), alarm, null, null, mode),
        )
        assertEquals(
            ReminderPolicy.Decision.ScheduleAt(day.plusDays(1).atTime(20, 0)),
            ReminderPolicy.decide(day.atTime(21, 0), alarm, day, day.atTime(20, 0), mode),
        )
        // Passage prévu atteint : on envoie.
        assertEquals(
            ReminderPolicy.Decision.FireNow,
            ReminderPolicy.decide(day.atTime(20, 0), alarm, day.minusDays(1), day.atTime(20, 0), mode),
        )
    }

    private val sticker = Sticker(StickerShape.CIRCLE, StickerColor.BLUE)
    private fun done(on: LocalDate, at: LocalTime) =
        DoneRecord(1, "T", sticker, null, true, on, LocalDateTime.of(on, at))

    @Test
    fun `moment habituel - 8 dernieres semaines seulement, 20 taches au moins`() {
        val old = (1..40).map { done(day.minusDays(60L + it), t(19)) } // soir, il y a plus de 8 semaines
        val recent = (0 until 20).map { done(day.minusDays(it.toLong()), t(12, 30)) } // midi, récent
        assertEquals(DayMoment.NOON, Stats.recentMoment(old + recent, day))
        assertNull(Stats.recentMoment(old + recent.drop(1), day), "19 tâches récentes : pas assez")
        assertEquals(DayMoment.EVENING, Stats.favoriteMoment(old + recent), "toutes périodes confondues : le soir")
    }

    @Test
    fun `moment habituel - le 56e jour compte, pas le 57e`() {
        val edge = (1..20).map { done(day.minusDays(55), t(15)) }
        assertEquals(DayMoment.AFTERNOON, Stats.recentMoment(edge, day))
        val outside = (1..20).map { done(day.minusDays(56), t(15)) }
        assertNull(Stats.recentMoment(outside, day))
    }
}
