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
    fun `inc10 - une date fixe compte pour son jour prevu, meme faite la veille au soir apres minuit`() {
        // Prévue le lundi 14, faite le lundi 14 à 2 h 30 (journée de l'app du dimanche 13) : compte le 14.
        val s = Stats.summarize(listOf(done(LocalDate.of(2026, 12, 14), at = LocalTime.of(2, 30))), today)
        assertEquals(1, s.thisWeek)
        // Prévue le dimanche 13, faite en retard le lundi 14 : compte le 13, hors semaine.
        val late = Stats.summarize(listOf(done(LocalDate.of(2026, 12, 14), date = LocalDate.of(2026, 12, 13))), today)
        assertEquals(0, late.thisWeek)
        assertEquals(1, late.thisMonth)
    }

    @Test
    fun `sans heure, la date de l occurrence fait foi`() {
        val s = Stats.summarize(listOf(done(today, at = null)), today)
        assertEquals(1, s.thisWeek)
    }

    @Test
    fun `inc10 - cochee en avance, elle compte pour son jour prevu a venir`() {
        // Prévue le samedi 19 (même semaine), cochée aujourd'hui : dans la semaine.
        assertEquals(1, Stats.summarize(listOf(done(today, date = today.plusDays(2))), today).thisWeek)
        // Prévue le mardi 22 (semaine suivante) : hors semaine, mais dans le mois.
        val next = Stats.summarize(listOf(done(today, date = today.plusDays(5))), today)
        assertEquals(0, next.thisWeek)
        assertEquals(1, next.thisMonth)
        assertEquals(1, next.total)
        // Prévue le 2 janvier : compte pour l'an prochain, pas pour décembre.
        val january = Stats.summarize(listOf(done(today, date = LocalDate.of(2027, 1, 2))), today)
        assertEquals(0, january.thisMonth)
        assertEquals(0, january.thisYear)
        assertEquals(1, january.total)
    }

    @Test
    fun `inc10 - creneau - compte au jour ou il a ete fait`() {
        val monday = LocalDate.of(2026, 12, 14)
        val sunday = LocalDate.of(2026, 12, 20)
        fun slot(doneOn: LocalDate, pinned: LocalDate? = null) =
            DoneRecord(1, "Balai", blue, null, true, monday, doneOn.atTime(10, 0), sunday, pinned)
        assertEquals(LocalDate.of(2026, 12, 16), slot(LocalDate.of(2026, 12, 16)).plannedDay)
        assertEquals(LocalDate.of(2026, 12, 16), slot(LocalDate.of(2026, 12, 16), pinned = LocalDate.of(2026, 12, 19)).plannedDay)
        assertEquals(LocalDate.of(2026, 12, 10), slot(LocalDate.of(2026, 12, 10)).plannedDay) // cochée en avance
        assertEquals(LocalDate.of(2026, 12, 22), slot(LocalDate.of(2026, 12, 22)).plannedDay) // faite en retard
        assertEquals(LocalDate.of(2026, 12, 21), DoneRecord(1, "Vitres", blue, null, true, sunday.plusDays(1), sunday.plusDays(1).atTime(9, 0)).plannedDay) // date fixe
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

/** Outils de test : historique fictif à 100 tâches (inc.10). */
class HistorySampleTest {
    private val now = LocalDate.of(2026, 12, 17).atTime(9, 0)
    private val today = now.toLocalDate()

    @Test
    fun `100 taches - 70 faites, 25 manquees, 5 en retard aujourd hui`() {
        val entries = HistorySample.generate(now, kotlin.random.Random(1))
        assertEquals(100, entries.size)
        assertEquals(70, entries.count { it.status == OccurrenceStatus.DONE })
        assertEquals(25, entries.count { it.status == OccurrenceStatus.MISSED })
        val late = entries.filter { it.status == OccurrenceStatus.TODO }
        assertEquals(5, late.size)
        assertTrue(late.all { it.date == today && it.shifts in 1..2 }, "en retard = date flexible décalée, à faire aujourd'hui")
        assertTrue(entries.all { it.task in 0 until HistorySample.TASKS })
    }

    @Test
    fun `faites - jamais dans le futur, sur 10 semaines, une partie apres decalage`() {
        val entries = HistorySample.generate(now, kotlin.random.Random(1))
        val done = entries.filter { it.status == OccurrenceStatus.DONE }
        assertTrue(done.all { it.at != null && !it.at!!.isAfter(now) && AppDay.of(it.at!!) == it.date })
        val first = LocalDate.of(2026, 10, 9)
        assertTrue(entries.all { !it.date.minusDays(it.shifts.toLong()).isBefore(first) }, "origine dans la période")
        assertTrue(done.count { it.shifts > 0 } in 10..40, "environ 1 sur 3 décalée")
        assertTrue(entries.filter { it.status == OccurrenceStatus.MISSED }.all { it.date.isBefore(today) && it.at == null })
    }

    @Test
    fun `seules les faites comptent, assez pour le moment prefere`() {
        val entries = HistorySample.generate(now, kotlin.random.Random(7))
        val records = entries.filter { it.status == OccurrenceStatus.DONE }.map {
            DoneRecord(it.task.toLong(), "T${it.task}", Sticker(StickerShape.CIRCLE, StickerColor.BLUE), null, true, it.date, it.at)
        }
        val s = Stats.summarize(records, today)
        assertTrue(s.favoriteMoment != null)
        assertEquals(70, s.total)
        assertEquals(HistorySample.TASKS, entries.map { it.task }.toSet().size)
    }
}
