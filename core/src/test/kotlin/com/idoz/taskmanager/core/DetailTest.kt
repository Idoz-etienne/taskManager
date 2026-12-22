package com.idoz.taskmanager.core

import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Écran Détail (palier 7 de l'éclat, maquette validée le 21 déc.). */
class DetailTest {
    private val today = LocalDate.of(2026, 12, 17)
    private val month = DetailPeriod.of(DetailKind.MONTH, today)
    private val circle = Sticker(StickerShape.CIRCLE, StickerColor.BLUE)

    private fun day(d: Int) = LocalDate.of(2026, 12, d)

    private fun rec(
        name: String,
        outcome: DetailOutcome,
        day: LocalDate,
        at: LocalTime? = null,
        category: Long? = null,
    ) = SettledRecord(name.hashCode().toLong(), name, circle, category, outcome, day, at?.let(day::atTime))

    private fun summary(
        records: List<SettledRecord>,
        period: DetailPeriod = month,
        categories: List<Category> = emptyList(),
        absences: List<Absence> = emptyList(),
    ) = Detail.summarize(records, period, today, categories, absences)

    @Test
    fun `periodes - semaine du lundi, mois, annee, precedente et suivante`() {
        val week = DetailPeriod.of(DetailKind.WEEK, today)
        assertEquals(day(14), week.start)
        assertEquals(day(20), week.end)
        assertEquals(LocalDate.of(2026, 11, 1), month.previous().start)
        assertEquals(LocalDate.of(2027, 1, 31), month.next().end)
        assertEquals(LocalDate.of(2025, 12, 31), DetailPeriod.of(DetailKind.YEAR, today).previous().end)
        // Changer de vue garde aujourd'hui s'il était affiché, sinon le début de la période.
        assertEquals(day(14), month.to(DetailKind.WEEK, today).start)
        assertEquals(LocalDate.of(2026, 10, 26), DetailPeriod(DetailKind.MONTH, LocalDate.of(2026, 11, 1)).to(DetailKind.WEEK, today).start)
    }

    @Test
    fun `quatre totaux, taches les plus manquees d'abord, pastilles dans l'ordre des jours`() {
        val s = summary(
            listOf(
                rec("Balai", DetailOutcome.DONE, day(8)),
                rec("Balai", DetailOutcome.CAUGHT_UP, day(3)),
                rec("Lessive", DetailOutcome.MISSED, day(9)),
                rec("Lessive", DetailOutcome.DONE, day(2)),
                rec("Plantes", DetailOutcome.CANCELLED, day(10)),
                rec("Hors mois", DetailOutcome.MISSED, LocalDate.of(2026, 11, 30)),
            ),
        )
        assertEquals(DetailCounts(done = 2, caughtUp = 1, missed = 1, cancelled = 1), s.counts)
        assertEquals(listOf("Lessive", "Balai", "Plantes"), s.tasks.map { it.name })
        assertEquals(listOf(DetailOutcome.DONE, DetailOutcome.MISSED), s.tasks.first().outcomes)
        assertTrue(s.months.isEmpty())
    }

    @Test
    fun `a venir - une annulee ne compte pas encore, une faite en avance oui`() {
        val s = summary(listOf(rec("Balai", DetailOutcome.CANCELLED, day(20)), rec("Vitres", DetailOutcome.DONE, day(21))))
        assertEquals(DetailCounts(done = 1), s.counts)
    }

    @Test
    fun `absences - jours commences dans la periode, sans compter deux fois un jour`() {
        val absences = listOf(
            Absence(1, "Lyon", LocalDate.of(2026, 11, 29), day(2)),
            Absence(2, "Dijon", day(2), day(3)),
            Absence(3, "Noël", day(16), day(26)),
            Absence(4, "Janvier", LocalDate.of(2027, 1, 2), LocalDate.of(2027, 1, 3)),
        )
        val s = summary(emptyList(), absences = absences)
        assertEquals(5, s.absentDays, "1, 2, 3, 16 et 17 déc.")
        assertEquals(3, s.absences)
        assertEquals(0, summary(emptyList(), period = month.next(), absences = absences).absentDays)
    }

    @Test
    fun `annee - douze mois, les rattrapees avec les faites`() {
        val s = summary(
            listOf(rec("A", DetailOutcome.DONE, day(1)), rec("A", DetailOutcome.CAUGHT_UP, day(2)), rec("A", DetailOutcome.MISSED, LocalDate.of(2026, 3, 1))),
            period = DetailPeriod.of(DetailKind.YEAR, today),
        )
        assertEquals(12, s.months.size)
        assertEquals(2, s.months[11].done)
        assertEquals(1, s.months[2].missed)
    }

    @Test
    fun `heures - de 4 h a 3 h, heure la plus chargee`() {
        val s = summary(
            listOf(LocalTime.of(9, 5), LocalTime.of(9, 50), LocalTime.of(4, 0), LocalTime.of(3, 59)).map { rec("A", DetailOutcome.DONE, day(5), it) } +
                rec("A", DetailOutcome.DONE, day(6)) + // heure inconnue
                rec("A", DetailOutcome.MISSED, day(7)),
        )
        assertEquals(24, s.hours.size)
        assertEquals(4, s.hours.sum())
        assertEquals(1, s.hours.first())
        assertEquals(1, s.hours.last())
        assertEquals(2, s.hours[5])
        assertEquals(9, s.busiestHour)
        assertNull(summary(emptyList()).busiestHour)
    }

    @Test
    fun `H4 - surtout le matin au-dela de la moitie et a partir de 10 taches`() {
        val home = Category(1, "Ménage", StickerShape.CIRCLE)
        fun at(hour: Int, n: Int) = List(n) { rec("A", DetailOutcome.DONE, day(5), LocalTime.of(hour, 0), 1L) }
        fun verdict(records: List<SettledRecord>) = summary(records, categories = listOf(home)).categories.single().verdict
        assertEquals(DayMoment.MORNING, verdict(at(9, 6) + at(20, 4)))
        assertNull(verdict(at(9, 5) + at(20, 5)), "la moitié ne suffit pas")
        assertNull(verdict(at(9, 9)), "moins de 10 tâches")
        // Sans aucune catégorie, rien à comparer.
        assertTrue(summary(at(9, 12)).categories.isEmpty())
    }

    @Test
    fun `jour compte - manquee au dernier jour du creneau, annulee au premier, faite comme les statistiques`() {
        val slot = DoneRecord(1, "A", circle, null, true, day(7), day(9).atTime(10, 0), endDate = day(13))
        assertEquals(day(13), SettledRecord.dayOf(DetailOutcome.MISSED, slot))
        assertEquals(day(7), SettledRecord.dayOf(DetailOutcome.CANCELLED, slot))
        assertEquals(day(9), SettledRecord.dayOf(DetailOutcome.DONE, slot))
        val fixed = DoneRecord(1, "A", circle, null, true, day(7), day(9).atTime(10, 0))
        assertEquals(day(7), SettledRecord.dayOf(DetailOutcome.DONE, fixed))
        assertEquals(day(9), SettledRecord.dayOf(DetailOutcome.CAUGHT_UP, fixed.copy(caughtUp = true)))
    }
}
