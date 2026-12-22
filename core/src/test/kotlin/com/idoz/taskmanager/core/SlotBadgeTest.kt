package com.idoz.taskmanager.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Incrément 13 : créneaux en une seule gommette avec badge « Xj » (CRE-01 à CRE-05). */
class SlotBadgeTest {

    private val today = LocalDate.of(2026, 12, 17) // jeudi
    private val monday = LocalDate.of(2026, 12, 14)
    private val sunday = LocalDate.of(2026, 12, 20)
    private val sticker = StickerAllocator.order.first()

    private fun slot(
        start: LocalDate = monday,
        end: LocalDate = sunday,
        status: OccurrenceStatus = OccurrenceStatus.TODO,
        pinned: LocalDate? = null,
        doneDay: LocalDate? = null,
        awayOk: Boolean = false,
    ) = OccurrenceView(1, 1, "Balai", sticker, start, status, endDate = end, pinnedDate = pinned, isSlot = true, awayOk = awayOk, doneDay = doneDay)

    private fun stickerDays(o: OccurrenceView, absences: AbsenceCalendar = AbsenceCalendar.EMPTY) =
        Planner.week(monday, today, listOf(o), absences).filter { it.stickers.isNotEmpty() }.map { it.date }

    @Test
    fun `CRE-01 creneau en cours - une gommette sur aujourd'hui, badge des jours restants`() {
        assertEquals(listOf(today), stickerDays(slot()))
        assertEquals(4L, Planner.slotBadgeDays(slot(), today))
        assertEquals(1L, Planner.slotBadgeDays(slot(), sunday))
        // Le dialogue du jour garde le créneau sur chacun de ses jours.
        assertEquals(7, Planner.week(monday, today, listOf(slot())).count { it.entries.isNotEmpty() })
    }

    @Test
    fun `CRE-02 vue mois - une seule gommette aussi`() {
        val days = Planner.days(MonthGrid.days(java.time.YearMonth.of(2026, 12)), today, listOf(slot()))
        assertEquals(listOf(today), days.filter { it.stickers.isNotEmpty() }.map { it.date })
    }

    @Test
    fun `CRE-03 creneau fait - une gommette verte le jour fait, ramene dans le creneau`() {
        val tuesday = monday.plusDays(1)
        assertEquals(listOf(tuesday), stickerDays(slot(status = OccurrenceStatus.DONE, doneDay = tuesday)))
        assertEquals(listOf(monday), stickerDays(slot(status = OccurrenceStatus.DONE))) // heure inconnue
        assertEquals(listOf(monday), stickerDays(slot(status = OccurrenceStatus.DONE, doneDay = monday.minusDays(3))))
        val late = slot(start = monday.minusDays(7), end = monday.minusDays(1), status = OccurrenceStatus.DONE, doneDay = today)
        assertEquals(monday.minusDays(1), Planner.slotStickerDay(late, today))
        assertNull(Planner.slotBadgeDays(slot(status = OccurrenceStatus.DONE), today))
    }

    @Test
    fun `CRE-04 creneau a venir - gommette sur son 1er jour, badge de sa duree`() {
        val next = slot(start = LocalDate.of(2026, 12, 19), end = LocalDate.of(2026, 12, 25))
        assertEquals(listOf(LocalDate.of(2026, 12, 19)), stickerDays(next))
        assertEquals(7L, Planner.slotBadgeDays(next, today))
    }

    @Test
    fun `CRE-05 absence - premier jour libre, badge absence comprise`() {
        val away = AbsenceCalendar(listOf(Absence(1, "Vacances", today, today.plusDays(1))))
        assertEquals(listOf(today.plusDays(2)), stickerDays(slot(), away))
        assertEquals(4L, Planner.slotBadgeDays(slot(), today))
        assertEquals(listOf(today), stickerDays(slot(awayOk = true), away)) // faisable hors domicile
        val full = AbsenceCalendar(listOf(Absence(1, "Vacances", monday, sunday)))
        assertEquals(emptyList(), stickerDays(slot(), full))
    }

    @Test
    fun `inchanges - jour fixe, retard, manque, date fixe`() {
        val wednesday = monday.plusDays(2)
        assertEquals(listOf(wednesday), stickerDays(slot(pinned = wednesday)))
        assertNull(Planner.slotBadgeDays(slot(pinned = wednesday), today))
        val late = slot(start = monday.minusDays(7), end = monday.minusDays(1))
        assertEquals(listOf(today), stickerDays(late))
        assertNull(Planner.slotBadgeDays(late, today))
        // Manqué : une seule gommette rouge, sur son dernier jour (finitions 1.1.0).
        assertEquals(1, stickerDays(slot(status = OccurrenceStatus.MISSED)).size)
        val fixed = OccurrenceView(2, 2, "Linge", sticker, monday, OccurrenceStatus.TODO)
        assertEquals(listOf(monday), stickerDays(fixed))
        assertNull(Planner.slotBadgeDays(fixed, today))
    }
}
