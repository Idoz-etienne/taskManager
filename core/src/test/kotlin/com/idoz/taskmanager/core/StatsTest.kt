package com.idoz.taskmanager.core

import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Incrément 9 : statistiques positives (US-53 à US-56). */
class StatsTest {

    private val today = LocalDate.of(2026, 12, 17) // jeudi
    private val blue = Sticker(StickerShape.CIRCLE, StickerColor.BLUE)
    private val pink = Sticker(StickerShape.STAR, StickerColor.PINK)
    private val kitchen = Category(1, "Cuisine", StickerShape.SQUARE)
    private val bath = Category(2, "Bain", StickerShape.DROP)

    private fun done(
        day: LocalDate,
        at: LocalTime? = LocalTime.of(10, 0),
        task: Long = 1,
        name: String = "Balai",
        category: Long? = null,
        active: Boolean = true,
        date: LocalDate = day,
    ) = DoneRecord(task, name, if (task % 2 == 0L) pink else blue, category, active, date, at?.let(day::atTime))

    // ------------------------------------------------------------------ US-53 compteurs

    @Test
    fun `chiffre heros et compteurs semaine mois annee`() {
        val records = listOf(
            done(today), // jeudi
            done(LocalDate.of(2026, 12, 14)), // lundi de la semaine
            done(LocalDate.of(2026, 12, 13)), // dimanche précédent : mois, pas semaine
            done(LocalDate.of(2026, 11, 30)), // novembre : année seulement
            done(LocalDate.of(2025, 12, 31)), // l'an dernier : total seulement
        )
        val s = Stats.summarize(records, today)
        assertEquals(5, s.total)
        assertEquals(2, s.thisWeek)
        assertEquals(3, s.thisMonth)
        assertEquals(4, s.thisYear)
    }

    @Test
    fun `une tache faite avant 4 h compte pour la veille`() {
        val s = Stats.summarize(listOf(done(LocalDate.of(2026, 12, 14), at = LocalTime.of(2, 30))), today)
        // Faite le lundi 14 à 2 h 30 : journée de l'app du dimanche 13, hors semaine.
        assertEquals(0, s.thisWeek)
        assertEquals(1, s.thisMonth)
    }

    @Test
    fun `sans heure, la date de l occurrence fait foi`() {
        val s = Stats.summarize(listOf(done(today, at = null)), today)
        assertEquals(1, s.thisWeek)
    }

    @Test
    fun `cochee en avance, elle compte le jour ou elle a ete faite`() {
        val s = Stats.summarize(listOf(done(today, date = today.plusDays(5))), today)
        assertEquals(1, s.thisWeek)
    }

    @Test
    fun `aucune tache faite, tout est a zero`() {
        val s = Stats.summarize(emptyList(), today)
        assertEquals(0, s.total)
        assertEquals(Stats.WEEKS, s.weeks.size)
        assertTrue(s.weeks.all { it.done == 0 })
        assertTrue(s.categories.isEmpty())
        assertTrue(s.topTasks.isEmpty())
        assertNull(s.favoriteMoment)
    }

    // ------------------------------------------------------------------ US-54 barres

    @Test
    fun `huit semaines, de la plus ancienne a la semaine en cours`() {
        val s = Stats.summarize(
            listOf(done(today), done(today), done(LocalDate.of(2026, 10, 26)), done(LocalDate.of(2026, 10, 25))),
            today,
        )
        assertEquals(LocalDate.of(2026, 10, 26), s.weeks.first().weekStart)
        assertEquals(LocalDate.of(2026, 12, 14), s.weeks.last().weekStart)
        assertEquals(1, s.weeks.first().done) // le 25 octobre est hors des 8 semaines
        assertEquals(2, s.weeks.last().done)
        assertEquals(1f, Stats.barRatio(s.weeks.last(), s.weeks))
        assertEquals(0.5f, Stats.barRatio(s.weeks.first(), s.weeks))
    }

    @Test
    fun `jours d absence par semaine, jamais apres aujourd hui`() {
        val absences = AbsenceCalendar(
            listOf(
                Absence(1, "Lyon", LocalDate.of(2026, 12, 3), LocalDate.of(2026, 12, 9)), // jeu → mer
                Absence(2, "Futur", LocalDate.of(2026, 12, 16), LocalDate.of(2026, 12, 25)),
            ),
        )
        val bars = Stats.weekBars(emptyList(), today, absences).associateBy { it.weekStart }
        assertEquals(4, bars.getValue(LocalDate.of(2026, 11, 30)).absentDays) // jeu → dim
        assertEquals(3, bars.getValue(LocalDate.of(2026, 12, 7)).absentDays) // lun → mer
        assertEquals(2, bars.getValue(LocalDate.of(2026, 12, 14)).absentDays) // mer, jeu (aujourd'hui)
    }

    // ------------------------------------------------------------------ US-55 catégories et top 3

    @Test
    fun `par categorie, la plus fournie d abord, sans categorie en dernier a egalite`() {
        val records = listOf(
            done(today, category = 1), done(today, category = 1),
            done(today, category = 2),
            done(today, category = null),
            done(today, category = 99), // catégorie supprimée : « Sans catégorie »
        )
        val c = Stats.byCategory(records, listOf(kitchen, bath))
        assertEquals(listOf(kitchen, null, bath), c.map { it.category })
        assertEquals(listOf(2, 2, 1), c.map { it.done })
    }

    @Test
    fun `categorie sans tache faite absente`() {
        val c = Stats.byCategory(listOf(done(today, category = 1)), listOf(kitchen, bath))
        assertEquals(listOf(kitchen), c.map { it.category })
    }

    @Test
    fun `top 3 des taches actives les plus faites`() {
        val records = listOf(
            done(today, task = 1, name = "Balai"), done(today, task = 1, name = "Balai"),
            done(today, task = 2, name = "Lessive"), done(today, task = 2, name = "Lessive"), done(today, task = 2, name = "Lessive"),
            done(today, task = 3, name = "Vitres"),
            done(today.minusDays(3), task = 5, name = "Courses"),
            done(today, task = 4, name = "Ancienne", active = false), done(today, task = 4, name = "Ancienne", active = false),
            done(today, task = 4, name = "Ancienne", active = false), done(today, task = 4, name = "Ancienne", active = false),
        )
        val top = Stats.topTasks(records)
        // Vitres et Courses : 1 chacune, Vitres faite plus récemment.
        assertEquals(listOf("Lessive", "Balai", "Vitres"), top.map { it.name })
        assertEquals(listOf(3, 2, 1), top.map { it.done })
    }

    @Test
    fun `le top prend le nom actuel de la tache`() {
        val top = Stats.topTasks(listOf(done(today.minusDays(1), name = "Balai"), done(today, name = "Balai cuisine")))
        assertEquals("Balai cuisine", top.single().name)
    }

    // ------------------------------------------------------------------ US-56 moment préféré

    @Test
    fun `tranches matin midi apres-midi soir`() {
        assertEquals(DayMoment.MORNING, DayMoment.of(LocalTime.of(4, 0)))
        assertEquals(DayMoment.MORNING, DayMoment.of(LocalTime.of(11, 59)))
        assertEquals(DayMoment.NOON, DayMoment.of(LocalTime.of(12, 0)))
        assertEquals(DayMoment.NOON, DayMoment.of(LocalTime.of(13, 59)))
        assertEquals(DayMoment.AFTERNOON, DayMoment.of(LocalTime.of(14, 0)))
        assertEquals(DayMoment.AFTERNOON, DayMoment.of(LocalTime.of(17, 59)))
        assertEquals(DayMoment.EVENING, DayMoment.of(LocalTime.of(18, 0)))
        assertEquals(DayMoment.EVENING, DayMoment.of(LocalTime.of(3, 59)))
    }

    @Test
    fun `moment prefere apres 20 taches avec heure seulement`() {
        val nineteen = List(19) { done(today, at = LocalTime.of(19, 0)) } + done(today, at = null)
        val s = Stats.summarize(nineteen, today)
        assertNull(s.favoriteMoment)
        assertEquals(1, s.tasksBeforeMoment)
        val twenty = nineteen + done(today, at = LocalTime.of(8, 0))
        val t = Stats.summarize(twenty, today)
        assertEquals(DayMoment.EVENING, t.favoriteMoment)
        assertEquals(0, t.tasksBeforeMoment)
    }

    @Test
    fun `a egalite, le moment le plus tot`() {
        val records = List(10) { done(today, at = LocalTime.of(20, 0)) } + List(10) { done(today, at = LocalTime.of(12, 30)) }
        assertEquals(DayMoment.NOON, Stats.favoriteMoment(records))
    }
}

/** Outils de test (incrément 9) : historique fictif. */
class HistorySampleTest {
    private val now = LocalDate.of(2026, 12, 17).atTime(9, 0)

    @Test
    fun `60 taches sur 10 semaines, jamais dans le futur`() {
        val entries = HistorySample.generate(now, kotlin.random.Random(1))
        assertEquals(60, entries.size)
        assertTrue(entries.all { !it.at.isAfter(now) })
        assertTrue(entries.all { !it.at.toLocalDate().isBefore(LocalDate.of(2026, 10, 9)) })
        assertTrue(entries.all { it.task in 0 until HistorySample.TASKS })
        assertEquals(entries.sortedBy { it.at }, entries)
    }

    @Test
    fun `assez de taches pour le moment prefere et toutes les taches representees`() {
        val entries = HistorySample.generate(now, kotlin.random.Random(7))
        val records = entries.map {
            DoneRecord(it.task.toLong(), "T${it.task}", Sticker(StickerShape.CIRCLE, StickerColor.BLUE), null, true, it.at.toLocalDate(), it.at)
        }
        val s = Stats.summarize(records, now.toLocalDate())
        assertTrue(s.favoriteMoment != null)
        assertEquals(60, s.total)
        assertEquals(HistorySample.TASKS, entries.map { it.task }.toSet().size)
    }
}
