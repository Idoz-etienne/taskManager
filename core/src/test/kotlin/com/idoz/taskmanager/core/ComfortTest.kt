package com.idoz.taskmanager.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Incrément 6 : vue mois (US-16), message d'accueil (US-17), choix de gommette (US-07), bouton + (US-18). */
class ComfortTest {

    private val today = LocalDate.of(2026, 12, 15) // mardi
    private fun day(m: Int, d: Int) = LocalDate.of(2026, m, d)

    // ------------------------------------------------------------------ US-16 vue mois

    @Test
    fun `grille de decembre 2026 du lundi 30 novembre au dimanche 3 janvier`() {
        val days = MonthGrid.days(YearMonth.of(2026, 12))
        assertEquals(LocalDate.of(2026, 11, 30), days.first())
        assertEquals(LocalDate.of(2027, 1, 3), days.last())
        assertEquals(35, days.size)
        assertEquals(DayOfWeek.MONDAY, days.first().dayOfWeek)
    }

    @Test
    fun `mois sur six semaines et mois commencant un lundi`() {
        // Août 2026 commence un samedi et finit un lundi : 6 semaines.
        assertEquals(42, MonthGrid.days(YearMonth.of(2026, 8)).size)
        // Février 2027 : du lundi 1er au dimanche 28, exactement 4 semaines.
        val feb = MonthGrid.days(YearMonth.of(2027, 2))
        assertEquals(28, feb.size)
        assertEquals(LocalDate.of(2027, 2, 1), feb.first())
    }

    @Test
    fun `les gommettes du mois et des jours voisins sont placees`() {
        val occ = listOf(
            OccurrenceView(1, 1, "Loyer", Sticker(StickerShape.CIRCLE, StickerColor.BLUE), day(12, 1), OccurrenceStatus.TODO),
            OccurrenceView(2, 1, "Loyer", Sticker(StickerShape.CIRCLE, StickerColor.BLUE), LocalDate.of(2027, 1, 1), OccurrenceStatus.TODO),
            OccurrenceView(
                3, 2, "Balai", Sticker(StickerShape.STAR, StickerColor.PEACH), day(12, 14), OccurrenceStatus.TODO,
                endDate = day(12, 20), isSlot = true,
            ),
        )
        val plan = MonthGrid.plan(YearMonth.of(2026, 12), today, occ)
        fun on(d: LocalDate) = plan.first { it.date == d }.entries.map { it.taskName }
        assertEquals(listOf("Loyer"), on(day(12, 1)))
        assertEquals(listOf("Loyer"), on(LocalDate.of(2027, 1, 1))) // jour du mois suivant, estompé à l'affichage
        assertEquals(7, plan.count { "Balai" in it.entries.map { e -> e.taskName } })
        assertTrue(plan.single { it.isToday }.date == today)
    }

    // ------------------------------------------------------------------ US-17 message d'accueil

    @Test
    fun `jamais deux fois de suite le meme message sur trois ans`() {
        val g = Greetings.DEFAULT
        var d = LocalDate.of(2026, 1, 1)
        repeat(3 * 366) {
            assertNotEquals(g.messageFor(d), g.messageFor(d.plusDays(1)), "le $d")
            d = d.plusDays(1)
        }
    }

    @Test
    fun `meme message toute la journee et tous les messages servent`() {
        val g = Greetings.DEFAULT
        assertEquals(g.messageFor(today), g.messageFor(LocalDate.of(2026, 12, 15)))
        // Un cycle complet (n jours à partir d'un multiple de n) sert chaque message une fois.
        val n = g.messages.size.toLong()
        val cycleStart = LocalDate.ofEpochDay(Math.floorDiv(today.toEpochDay(), n) * n)
        val seen = (0L until n).map { g.messageFor(cycleStart.plusDays(it)) }
        assertEquals(g.messages.toSet(), seen.toSet())
        assertEquals(n.toInt(), seen.size)
    }

    @Test
    fun `trois messages suffisent, y compris avant 1970`() {
        val g = Greetings(listOf("A", "B", "C"))
        var d = LocalDate.of(1969, 12, 1)
        repeat(100) {
            assertNotEquals(g.messageFor(d), g.messageFor(d.plusDays(1)))
            d = d.plusDays(1)
        }
    }

    // ------------------------------------------------------------------ US-07 choix de gommette

    private val blueCircle = Sticker(StickerShape.CIRCLE, StickerColor.BLUE)
    private val pinkStar = Sticker(StickerShape.STAR, StickerColor.PINK)

    @Test
    fun `seuls les couples libres sont proposes`() {
        val choices = StickerPicker.choices(listOf(blueCircle, pinkStar))
        assertEquals(64, choices.size)
        assertEquals(62, choices.count { it.free })
        assertFalse(choices.first { it.sticker == pinkStar }.free)
        assertFalse(StickerPicker.canChoose(pinkStar, listOf(blueCircle, pinkStar)))
        assertTrue(StickerPicker.canChoose(Sticker(StickerShape.HEART, StickerColor.AQUA), listOf(blueCircle, pinkStar)))
    }

    @Test
    fun `la gommette actuelle de la tache modifiee reste libre pour elle`() {
        val used = listOf(blueCircle, pinkStar)
        assertTrue(StickerPicker.choices(used, own = pinkStar).first { it.sticker == pinkStar }.free)
        assertTrue(StickerPicker.canChoose(pinkStar, used, own = pinkStar))
        // Partagée par deux tâches (doublon) : toujours prise pour l'autre.
        assertFalse(StickerPicker.canChoose(pinkStar, used + pinkStar, own = pinkStar))
        assertFalse(StickerPicker.choices(used + pinkStar, own = pinkStar).first { it.sticker == pinkStar }.free)
    }

    @Test
    fun `les 64 couples pris - tout couple est permis (doublon)`() {
        val all = StickerAllocator.order
        assertTrue(StickerPicker.choices(all).none { it.free })
        assertTrue(StickerPicker.canChoose(pinkStar, all))
    }

    // ------------------------------------------------------------------ US-18 bouton +

    private val monday = day(12, 14)
    private val sunday = day(12, 20)

    @Test
    fun `tache - aujourd'hui si la periode le contient, sinon son premier jour non passe`() {
        assertEquals(today, QuickAdd.taskDate(monday, sunday, today))
        assertEquals(day(12, 21), QuickAdd.taskDate(day(12, 21), day(12, 27), today))
        assertEquals(LocalDate.of(2027, 1, 1), QuickAdd.taskDate(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 31), today))
        assertEquals(today, QuickAdd.taskDate(day(12, 7), day(12, 13), today)) // semaine passée : jamais dans le passé
    }

    @Test
    fun `absence depuis la semaine - jusqu'au dimanche`() {
        assertEquals(DateSpan(today, sunday), QuickAdd.absence(monday, sunday, PeriodKind.WEEK, today))
        assertEquals(DateSpan(day(12, 21), day(12, 27)), QuickAdd.absence(day(12, 21), day(12, 27), PeriodKind.WEEK, today))
    }

    @Test
    fun `absence depuis le mois - debut seul`() {
        assertEquals(DateSpan(today, today), QuickAdd.absence(day(12, 1), day(12, 31), PeriodKind.MONTH, today))
        val jan = LocalDate.of(2027, 1, 1)
        assertEquals(DateSpan(jan, jan), QuickAdd.absence(jan, LocalDate.of(2027, 1, 31), PeriodKind.MONTH, today))
    }

    @Test
    fun `absence depuis une periode passee - commence aujourd'hui`() {
        assertEquals(DateSpan(today, today), QuickAdd.absence(day(12, 7), day(12, 13), PeriodKind.WEEK, today))
        assertEquals(DateSpan(today, today), QuickAdd.absence(day(11, 1), day(11, 30), PeriodKind.MONTH, today))
    }
}
