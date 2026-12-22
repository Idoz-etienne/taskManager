package com.idoz.taskmanager.core

import java.time.DayOfWeek
import java.time.LocalDate

import java.time.LocalTime
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Incrément 11 (BAD-01, BAD-02) : critères des 51 badges, gagné / pas encore, frontière 4 h,
 * 31 décembre / 1er janvier, jour prévu, tirage, atteignabilité, remplacement.
 */
class BadgeEngineTest {

    private val y = 2027
    private fun d(month: Int, day: Int, year: Int = y): LocalDate = LocalDate.of(year, month, day)

    private val shapes = StickerShape.entries
    private val colors = StickerColor.entries

    /** Tâche [id] : gommette distincte par id, date flexible hebdomadaire par défaut. */
    private fun task(
        id: Long,
        recurrence: Recurrence = Recurrence.EveryWeeks(1),
        slot: Boolean = false,
        firm: Boolean = false,
        created: LocalDate = d(1, 1, 2026),
        active: Boolean = true,
    ) = BadgeTask(id, Sticker(shapes[(id % 8).toInt()], colors[(id % 8).toInt()]), recurrence, slot, firm, active, created)

    private fun done(task: Long, day: LocalDate, at: LocalTime = LocalTime.of(10, 0), planned: LocalDate = day, shifts: Int = 0, already: Boolean = false) =
        BadgeOccurrence(task, planned, OccurrenceStatus.DONE, doneAt = day.atTime(at), shifts = shifts, alreadyDone = already)

    private fun slotDone(task: Long, start: LocalDate, end: LocalDate, on: LocalDate, pinned: LocalDate? = null) =
        BadgeOccurrence(task, start, OccurrenceStatus.DONE, endDate = end, pinnedDate = pinned, doneAt = on.atTime(10, 0))

    private fun todo(task: Long, day: LocalDate, end: LocalDate = day) = BadgeOccurrence(task, day, OccurrenceStatus.TODO, endDate = end)
    private fun missed(task: Long, day: LocalDate) = BadgeOccurrence(task, day, OccurrenceStatus.MISSED)

    private fun history(occ: List<BadgeOccurrence>, tasks: List<BadgeTask> = (1L..9L).map { task(it) }, absences: List<Absence> = emptyList()) =
        BadgeHistory(tasks, occ, AbsenceCalendar(absences))

    private fun score(code: String, h: BadgeHistory, asOf: LocalDate = d(12, 31), year: Int = y) = BadgeEngine.score(code, year, h, asOf)
    private fun earned(code: String, h: BadgeHistory, asOf: LocalDate = d(12, 31), year: Int = y) = BadgeEngine.isEarned(code, year, h, asOf)

    /** [n] tâches faites, une par jour à partir de [from], tâche 1. */
    private fun daily(n: Int, from: LocalDate = d(1, 1), task: Long = 1, at: LocalTime = LocalTime.of(10, 0)) =
        (0 until n).map { done(task, from.plusDays(it.toLong()), at) }

    // ------------------------------------------------------------------ Catalogue

    @Test
    fun `catalogue de 51 badges, codes uniques, textes au vouvoiement sans bravo`() {
        assertEquals(12, BadgeCatalog.yearly.size)
        assertEquals(31, BadgeCatalog.surprises.size)
        assertEquals(8, BadgeCatalog.heritage.size)
        assertEquals(51, BadgeCatalog.all.map { it.code }.toSet().size)
        BadgeCatalog.all.forEach {
            assertFalse(it.text.contains("bravo", ignoreCase = true), it.code)
            assertFalse(Regex("(?U)\\btu\\b|\\bton\\b|\\bta\\b|\\btes\\b").containsMatchIn(it.text.lowercase()), it.code)
            assertTrue(it.target >= 1)
        }
        assertEquals("2 000 tâches ! Que dire :o", BadgeCatalog["H08"].text)
        assertEquals("Juste à temps, c'est toujours dans les temps.", BadgeCatalog["R02"].text)
    }

    /**
     * Règle des 75 % (catalogue, règle 2) : un badge qui compte des répétitions d'une même
     * période (jours, semaines, lundis, mois, occurrences d'une tâche hebdomadaire) n'en demande
     * jamais plus de 75 % du possible dans l'année. Les autres critères (totaux, formes, couleurs,
     * trimestres) ne demandent pas de série et ne sont pas concernés.
     */
    @Test
    fun `regle des 75 pourcent sur tout le catalogue`() {
        val possible = mapOf(
            "S08" to 365, "S09" to 365, "R07" to 52, "R08" to 52, "R11" to 12, "R15" to 52,
            "R21" to 12, "R25" to 365, "R26" to 12, "R27" to 52, "R16" to 93 * 8, "R17" to 62 * 8, "R18" to 12 * 8,
        )
        possible.forEach { (code, max) -> assertTrue(BadgeCatalog[code].target <= max * 0.75, "$code demande plus de 75 %") }
        // Aucun badge de série cachée : tous les critères de période sont dans la table ci-dessus.
        val periodic = setOf("S08", "S09", "R07", "R08", "R11", "R15", "R21", "R25", "R26", "R27")
        assertTrue(possible.keys.containsAll(periodic))
    }

    // ------------------------------------------------------------------ Socle

    @Test
    fun `S01 a S07 comptent les taches faites de l annee`() {
        val h = history(daily(200))
        listOf("S01" to 1, "S02" to 10, "S03" to 25, "S04" to 50, "S05" to 100, "S06" to 150, "S07" to 200).forEach { (code, n) ->
            assertTrue(earned(code, h), code)
            assertFalse(earned(code, history(daily(n - 1))), "$code pas encore")
        }
        assertFalse(earned("S01", history(emptyList())))
    }

    @Test
    fun `une tache compte pour son jour prevu, meme cochee en avance l annee d avant`() {
        // Cochée le 28 décembre 2026 pour le 2 janvier 2027 : elle compte pour 2027.
        val h = history(listOf(done(1, d(12, 28, 2026), planned = d(1, 2))))
        assertEquals(0, score("S01", h, d(12, 31, 2026), 2026))
        assertEquals(1, score("S01", h, d(12, 31, 2026), 2027))
        // Gagné au plus tôt le 1er janvier de la série.
        assertEquals(d(1, 1), BadgeEngine.earnedOn("S01", 2027, h, d(1, 3)))
    }

    @Test
    fun `frontiere 4 h - une tache cochee a 3 h compte pour la veille`() {
        // Créneau fait le 1er janvier à 3 h : jour de l'app = 31 décembre.
        val h = history(
            listOf(BadgeOccurrence(1, d(12, 20, 2026), OccurrenceStatus.DONE, endDate = d(1, 5), doneAt = d(1, 1).atTime(3, 0))),
            tasks = listOf(task(1, slot = true)),
        )
        assertEquals(1, score("S01", h, d(1, 1), 2026))
        assertEquals(0, score("S01", h, d(1, 1), 2027))
    }

    @Test
    fun `S08 et S09 - journees ou tout ce qui etait prevu est fait`() {
        val tasks = listOf(task(1), task(2), task(3, slot = true))
        val days = (0 until 10).map { d(2, 1).plusDays(it.toLong()) }
        val occ = days.flatMap { listOf(done(1, it), done(2, it)) } +
            // Un créneau non fixé ne compte pas ; un jour avec une manquée non plus.
            listOf(BadgeOccurrence(3, d(2, 1), OccurrenceStatus.TODO, endDate = d(2, 20))) +
            listOf(done(1, d(3, 1)), missed(2, d(3, 1)))
        val h = history(occ, tasks)
        assertEquals(10, score("S08", h))
        assertTrue(earned("S08", h))
        assertFalse(earned("S09", h))
        // Un jour fixé non fait bloque la journée.
        val pinned = history(occ + BadgeOccurrence(3, d(2, 1), OccurrenceStatus.TODO, endDate = d(2, 20), pinnedDate = d(2, 3)), tasks)
        assertEquals(9, score("S08", pinned))
        // Jour pas encore commencé : ne compte pas.
        assertEquals(5, score("S08", h, asOf = d(2, 5)))
    }

    @Test
    fun `S10 - 8 taches recurrentes differentes, ponctuelles exclues`() {
        val tasks = (1L..8L).map { task(it) } + task(9, Recurrence.None)
        val seven = (1L..7L).map { done(it, d(3, it.toInt())) } + done(9, d(3, 9))
        assertFalse(earned("S10", history(seven, tasks)))
        assertTrue(earned("S10", history(seven + done(8, d(3, 8)), tasks)))
    }

    @Test
    fun `S11 et R29 - retour d absence`() {
        val absences = listOf(Absence(1, "A", d(2, 1), d(2, 5)), Absence(2, "B", d(4, 1), d(4, 3)), Absence(3, "C", d(6, 1), d(6, 2)))
        val occ = listOf(done(1, d(2, 7)), done(1, d(4, 10)))
        val h = history(occ, absences = absences)
        assertTrue(earned("S11", h))
        assertEquals(2, score("R29", h))
        assertTrue(earned("R29", history(occ + done(1, d(6, 3)), absences = absences)))
        // Une absence de l'année d'avant revient l'année où la 1re tâche est faite après.
        val old = history(listOf(done(1, d(1, 3))), absences = listOf(Absence(1, "Noël", d(12, 24, 2026), d(1, 2))))
        assertTrue(earned("S11", old))
        // Pas de tâche faite après l'absence : pas encore.
        assertFalse(earned("S11", history(listOf(done(1, d(1, 30))), absences = absences)))
    }

    @Test
    fun `S12 - une tache a chaque saison astronomique`() {
        val three = listOf(done(1, d(1, 5)), done(1, d(4, 5)), done(1, d(7, 5)))
        assertFalse(earned("S12", history(three)))
        assertTrue(earned("S12", history(three + done(1, d(10, 5)))))
        // Vraies saisons, pas des trimestres : 19 mars = hiver, 20 mars = printemps, 21 juin = été,
        // 22 septembre = automne, 21 décembre = hiver de nouveau.
        assertFalse(earned("S12", history(listOf(done(1, d(1, 5)), done(1, d(3, 19)), done(1, d(6, 20)), done(1, d(9, 21))))))
        assertTrue(earned("S12", history(listOf(done(1, d(3, 19)), done(1, d(3, 20)), done(1, d(6, 21)), done(1, d(9, 22))))))
        assertFalse(earned("S12", history(listOf(done(1, d(3, 20)), done(1, d(6, 21)), done(1, d(9, 22)), done(1, d(12, 20))))))
        assertTrue(earned("S12", history(listOf(done(1, d(3, 20)), done(1, d(6, 21)), done(1, d(9, 22)), done(1, d(12, 21))))))
    }

    // ------------------------------------------------------------------ Surprises

    @Test
    fun `R01 - une tache faite dans les 2 jours apres un oubli`() {
        assertTrue(earned("R01", history(listOf(missed(1, d(3, 1)), done(2, d(3, 3))))))
        assertFalse(earned("R01", history(listOf(missed(1, d(3, 1)), done(2, d(3, 4))))))
        assertFalse(earned("R01", history(listOf(done(2, d(3, 3))))))
    }

    @Test
    fun `R02 - creneaux faits le dernier jour, jour reel`() {
        val tasks = listOf(task(1, slot = true))
        val four = (0 until 4).map { slotDone(1, d(3, 1).plusWeeks(it.toLong()), d(3, 7).plusWeeks(it.toLong()), d(3, 7).plusWeeks(it.toLong())) }
        assertFalse(earned("R02", history(four, tasks)))
        val fifth = slotDone(1, d(5, 1), d(5, 7), d(5, 7))
        assertTrue(earned("R02", history(four + fifth, tasks)))
        assertFalse(earned("R02", history(four + slotDone(1, d(5, 1), d(5, 7), d(5, 6)), tasks)))
    }

    @Test
    fun `R03 - 10 taches faites avant leur date`() {
        val ahead = (1..10).map { done(1, d(3, it), planned = d(3, it + 2)) }
        assertTrue(earned("R03", history(ahead)))
        assertFalse(earned("R03", history(ahead.drop(1))))
    }

    @Test
    fun `R04 - jour d un creneau choisi 10 fois, gagne le jour du calcul`() {
        val tasks = listOf(task(1, slot = true))
        val pins = (0 until 10).map { BadgeOccurrence(1, d(1, 4).plusWeeks(it.toLong()), OccurrenceStatus.TODO, endDate = d(1, 10).plusWeeks(it.toLong()), pinnedDate = d(1, 5).plusWeeks(it.toLong())) }
        val h = history(pins, tasks)
        assertTrue(earned("R04", h, asOf = d(1, 4)))
        assertFalse(earned("R04", history(pins.drop(1), tasks)))
        assertEquals(d(1, 4), BadgeEngine.earnedOn("R04", y, h, d(1, 4)))
    }

    @Test
    fun `R05 R22 R23 - deja faite, date ferme le jour prevu, flexible apres decalage`() {
        val tasks = listOf(task(1), task(2, firm = true))
        assertTrue(earned("R05", history((1..5).map { done(1, d(3, it), already = true) }, tasks)))
        assertFalse(earned("R05", history((1..4).map { done(1, d(3, it), already = true) }, tasks)))
        // Décision du 22 déc. : une coche depuis un jour passé du calendrier compte aussi ; R05 est
        // donc tirable même sans date flexible (ici, une date ferme hebdomadaire seulement).
        val dec = d(12, 1, 2026)
        val firmOnly = BadgeHistory(listOf(task(2, firm = true)), (0 until 52).map { todo(2, dec.plusWeeks(it.toLong())) })
        assertTrue(BadgeEngine.drawable("R05", 2026, firmOnly, dec))
        assertTrue(earned("R22", history((1..10).map { done(2, d(3, it)) }, tasks)))
        assertFalse(earned("R22", history((1..10).map { done(2, d(3, it + 1), planned = d(3, it)) }, tasks)))
        assertTrue(earned("R23", history((1..5).map { done(1, d(3, it), shifts = 1) }, tasks)))
        // Une date ferme n'est jamais décalée : elle ne compte pas pour R23.
        assertFalse(earned("R23", history((1..5).map { done(2, d(3, it), shifts = 1) }, tasks)))
    }

    @Test
    fun `R06 et R25 - taches le meme jour`() {
        assertTrue(earned("R06", history((1L..5L).map { done(it, d(3, 3)) })))
        assertFalse(earned("R06", history((1L..4L).map { done(it, d(3, 3)) })))
        val duos = (0 until 20).flatMap { listOf(done(1, d(1, 1).plusDays(it.toLong())), done(2, d(1, 1).plusDays(it.toLong()))) }
        assertTrue(earned("R25", history(duos)))
        // Deux fois la même tâche ne fait pas un duo.
        assertFalse(earned("R25", history((0 until 20).flatMap { listOf(done(1, d(1, 1).plusDays(it.toLong())), done(1, d(1, 1).plusDays(it.toLong()))) })))
    }

    @Test
    fun `R07 - semaines pleines, creneaux finissant dans la semaine compris`() {
        val tasks = listOf(task(1), task(2, slot = true))
        val mondays = (0 until 5).map { d(1, 4).plusWeeks(it.toLong()) }
        val occ = mondays.flatMap { listOf(done(1, it.plusDays(2)), slotDone(2, it.minusDays(3), it.plusDays(1), it)) }
        assertTrue(earned("R07", history(occ, tasks)))
        // Un créneau à faire qui finit dans la 5e semaine la bloque.
        val blocked = occ.dropLast(1) + todo(2, mondays[4].minusDays(3), mondays[4].plusDays(1))
        assertEquals(4, score("R07", history(blocked, tasks)))
    }

    @Test
    fun `R08 et R27 - meme tache hebdomadaire, plus ancienne tache`() {
        val tasks = listOf(task(1, created = d(1, 1, 2026)), task(2, created = d(6, 1, 2026)), task(3, Recurrence.EveryWeeks(2)))
        assertTrue(earned("R08", history((0 until 26).map { done(1, d(1, 1).plusWeeks(it.toLong())) }, tasks)))
        assertFalse(earned("R08", history((0 until 26).map { done(3, d(1, 1).plusWeeks(it.toLong())) }, tasks)))
        assertTrue(earned("R27", history((0 until 20).map { done(1, d(1, 1).plusWeeks(it.toLong())) }, tasks)))
        assertFalse(earned("R27", history((0 until 20).map { done(2, d(1, 1).plusWeeks(it.toLong())) }, tasks)))
    }

    @Test
    fun `R09 R13 R14 - heure reelle, frontiere 4 h`() {
        assertTrue(earned("R09", history(daily(15, at = LocalTime.of(8, 59)))))
        assertFalse(earned("R09", history(daily(15, at = LocalTime.of(9, 0)))))
        assertFalse(earned("R09", history(daily(15, at = LocalTime.of(3, 30))))) // la veille au soir
        assertTrue(earned("R13", history(daily(20, from = d(2, 1), at = LocalTime.of(3, 30)))))
        assertTrue(earned("R13", history(daily(20, at = LocalTime.of(20, 0)))))
        assertFalse(earned("R13", history(daily(20, at = LocalTime.of(19, 59)))))
        assertTrue(earned("R14", history(daily(20, at = LocalTime.of(12, 0)))))
        assertFalse(earned("R14", history(daily(20, at = LocalTime.of(14, 0)))))
    }

    @Test
    fun `R10 et R24 - formes et couleurs`() {
        val all = (1L..8L).map { done(it, d(3, 1).plusDays(it % 7)) }
        assertTrue(earned("R10", history(all)))
        assertFalse(earned("R10", history(all.drop(1))))
        // R24 : les 8 couleurs dans la même semaine (lundi 1er mars → dimanche 7 mars).
        val week = (1L..8L).map { done(it, d(3, 1).plusDays(it % 7)) }
        assertTrue(earned("R24", history(week)))
        val split = (1L..7L).map { done(it, d(3, 1)) } + done(8, d(3, 8))
        assertFalse(earned("R24", history(split)))
    }

    @Test
    fun `R11 R12 R15 - premier du mois, week-end, lundis distincts`() {
        assertTrue(earned("R11", history((1..4).map { done(1, d(it, 1)) })))
        assertFalse(earned("R11", history((1..4).map { done(it.toLong(), d(1, 1)) })))
        val weekend = (0 until 10).flatMap { listOf(done(1, d(1, 2).plusWeeks(it.toLong())), done(1, d(1, 3).plusWeeks(it.toLong()))) }
        assertTrue(earned("R12", history(weekend)))
        val mondays = (0 until 15).map { done(1, d(1, 4).plusWeeks(it.toLong())) }
        assertTrue(mondays.all { it.date.dayOfWeek == DayOfWeek.MONDAY })
        assertTrue(earned("R15", history(mondays)))
        assertFalse(earned("R15", history(mondays.take(14) + done(2, d(1, 4)))))
    }

    @Test
    fun `R16 R17 R18 - saisons`() {
        assertTrue(earned("R16", history(daily(30, from = d(3, 20)))))
        assertFalse(earned("R16", history(daily(30, from = d(3, 19)))))
        assertTrue(earned("R17", history(daily(10, from = d(8, 22)))))
        assertFalse(earned("R17", history(daily(10, from = d(8, 23)))))
        assertTrue(earned("R18", history(daily(3, from = d(12, 29)))))
        assertFalse(earned("R18", history(daily(3, from = d(12, 18)))))
    }

    @Test
    fun `R19 R20 R21 - mois et semaines charges`() {
        assertTrue(earned("R19", history(daily(30, from = d(4, 1)))))
        assertFalse(earned("R19", history(daily(30, from = d(4, 2)))))
        assertTrue(earned("R20", history((1L..10L).map { done(it % 3 + 1, d(3, 1).plusDays(it % 7)) })))
        val sixMonths = (1..6).flatMap { m -> daily(10, from = d(m, 1)) }
        assertTrue(earned("R21", history(sixMonths)))
        assertFalse(earned("R21", history(sixMonths.drop(1))))
    }

    @Test
    fun `R26 - toutes les taches mensuelles faites dans un meme mois`() {
        val tasks = listOf(task(1, Recurrence.MonthlySameDate), task(2, Recurrence.MonthlySameWeekday), task(3))
        val occ = (1..3).flatMap { m -> listOf(done(1, d(m, 5)), done(2, d(m, 12))) } + listOf(done(1, d(4, 5)), missed(2, d(4, 12)))
        assertEquals(3, score("R26", history(occ, tasks)))
        assertTrue(earned("R26", history(occ, tasks)))
        assertFalse(earned("R26", history(occ.drop(2), tasks)))
    }

    @Test
    fun `R28 - tache creee cette annee faite 5 fois`() {
        val tasks = listOf(task(1, created = d(12, 1, 2026)), task(2, created = d(2, 1)))
        assertFalse(earned("R28", history((1..5).map { done(1, d(3, it)) }, tasks)))
        assertTrue(earned("R28", history((1..5).map { done(2, d(3, it)) }, tasks)))
    }

    /** Rattrapée (RAT-03) le jour [on] : une manquée prévue 3 jours plus tôt. */
    private fun caughtUp(task: Long, on: LocalDate) =
        BadgeOccurrence(task, on.minusDays(3), OccurrenceStatus.DONE, doneAt = on.atTime(10, 0), caughtUp = true)

    @Test
    fun `R31 - 5 taches rattrapees dans l annee, comptees au jour du rattrapage`() {
        val four = (1..4).map { caughtUp(1, d(3, it * 7)) }
        assertEquals(4, score("R31", history(four + daily(20, from = d(5, 1)))))
        assertFalse(earned("R31", history(four)))
        assertTrue(earned("R31", history(four + caughtUp(2, d(6, 1)))))
        // Prévue le 29 décembre 2026, rattrapée le 2 janvier 2027 : compte pour 2027.
        val late = caughtUp(1, d(1, 2))
        assertEquals(0, score("R31", history(listOf(late)), d(12, 31, 2026), 2026))
        assertEquals(1, score("R31", history(listOf(late))))
        assertEquals(d(6, 1), BadgeEngine.earnedOn("R31", y, history(four + caughtUp(2, d(6, 1))), d(6, 20)))
    }

    @Test
    fun `R31 - tire seulement apres un premier rattrapage`() {
        val plan = (0 until 52L).map { todo(1, d(1, 4).plusWeeks(it)) }
        assertFalse(BadgeEngine.drawable("R31", y, history(plan), d(1, 1)))
        assertFalse(BadgeEngine.reachable("R31", y, history(plan), d(1, 1)))
        val once = history(plan + caughtUp(1, d(11, 20, 2026)))
        assertTrue(BadgeEngine.drawable("R31", y, once, d(1, 1)))
        assertTrue(BadgeEngine.reachable("R31", y, once, d(1, 1)))
        // Remplacement de septembre : il ne reste pas assez de mois pour 5 rattrapages.
        assertFalse(BadgeEngine.reachable("R31", y, once, d(10, 1)))
        val three = history(plan + (1..3).map { caughtUp(1, d(it, 10)) })
        assertTrue(BadgeEngine.reachable("R31", y, three, d(10, 1)))
    }

    @Test
    fun `R30 et H02 - anniversaire des debuts`() {
        val tasks = listOf(task(1, created = d(12, 10, 2026)))
        val h = history(listOf(done(1, d(12, 9))), tasks)
        assertFalse(earned("R30", h))
        assertTrue(earned("R30", history(listOf(done(1, d(12, 10))), tasks)))
        // Aucune anniversaire l'année des débuts.
        assertNull(BadgeEngine.anniversary(h, 2026))
        assertFalse(earned("H02", h, asOf = d(12, 9), year = 0))
        assertTrue(earned("H02", h, asOf = d(12, 10), year = 0))
        assertEquals(d(12, 10), BadgeEngine.earnedOn("H02", 0, h, d(12, 20)))
        assertFalse(earned("H04", h, asOf = d(12, 10), year = 0))
    }

    @Test
    fun `heritage - total depuis les debuts, toutes annees`() {
        val occ = daily(60, from = d(11, 1, 2026)) + daily(40, from = d(3, 1))
        assertTrue(earned("H01", history(occ), year = 0))
        assertFalse(earned("H01", history(occ.drop(1)), year = 0))
        assertFalse(earned("H03", history(occ), year = 0))
        // Gagné le jour de la 100e tâche.
        assertEquals(d(4, 9), BadgeEngine.earnedOn("H01", 0, history(occ), d(12, 1)))
    }

    // --------------------------------------------------------- Tirage et évaluation

    /** Un an de tâches variées, actives, matérialisées à faire. */
    private fun richYear(from: LocalDate): BadgeHistory {
        val tasks = (1L..8L).map { task(it, created = d(1, 1, 2026)) } +
            task(9, Recurrence.MonthlySameDate) + task(10, slot = true) + task(11, firm = true)
        val occ = (0 until 52).flatMap { w ->
            (1L..8L).map { todo(it, from.plusWeeks(w.toLong()).plusDays(it % 7)) } +
                todo(10, from.plusWeeks(w.toLong()), from.plusWeeks(w.toLong()).plusDays(5)) +
                todo(11, from.plusWeeks(w.toLong()).plusDays(2))
        } + (0 until 12).map { todo(9, from.plusMonths(it.toLong())) }
        return BadgeHistory(tasks, occ, AbsenceCalendar(listOf(Absence(1, "A", d(12, 1, 2026), d(12, 3, 2026)))))
    }

    @Test
    fun `tirage - 12 surprises sans doublon parmi les atteignables`() {
        val h = richYear(d(1, 1))
        val draw = BadgeEngine.draw(y, h, d(1, 1), Random(1))
        assertEquals(12, draw.size)
        assertEquals(12, draw.map { it.code }.toSet().size)
        assertEquals((0 until 12).toList(), draw.map { it.position })
        draw.forEach { assertTrue(BadgeEngine.drawable(it.code, y, h, d(1, 1)), it.code) }
        // Tirage différent selon le hasard, mais toujours parmi la réserve.
        assertTrue(BadgeEngine.draw(y, h, d(1, 1), Random(2)).all { BadgeCatalog[it.code].family == BadgeFamily.SURPRISE })
    }

    @Test
    fun `tirage tardif - 12 surprises sur une annee complete, meme si le temps manque`() {
        // Décision du 17 déc. : série 2026 normale, tirage compris, même tirée en décembre.
        val dec = d(12, 1, 2026)
        val h = richYear(dec)
        val draw = BadgeEngine.draw(2026, h, dec, Random(1))
        assertEquals(12, draw.size)
        // Ménage de printemps : tirable (année complète) mais plus atteignable en décembre.
        assertTrue(BadgeEngine.drawable("R16", 2026, h, dec))
        assertFalse(BadgeEngine.reachable("R16", 2026, h, dec))
        // Une seule tâche hebdomadaire : toujours pas 5 tâches le même jour ni 8 formes.
        val one = BadgeHistory(listOf(task(1)), (0 until 52).map { todo(1, dec.plusWeeks(it.toLong())) })
        assertFalse(BadgeEngine.drawable("R06", 2026, one, dec))
        assertFalse(BadgeEngine.drawable("R10", 2026, one, dec))
        assertTrue(BadgeEngine.drawable("R08", 2026, one, dec))
    }

    @Test
    fun `atteignabilite - selon les taches actives et le temps restant`() {
        // Une seule tâche hebdomadaire : pas 5 tâches le même jour, pas 8 formes, pas de mensuelle.
        val one = BadgeHistory(listOf(task(1)), (0 until 52).map { todo(1, d(1, 4).plusWeeks(it.toLong())) })
        assertFalse(BadgeEngine.reachable("R06", y, one, d(1, 1)))
        assertFalse(BadgeEngine.reachable("R10", y, one, d(1, 1)))
        assertFalse(BadgeEngine.reachable("R26", y, one, d(1, 1)))
        assertFalse(BadgeEngine.reachable("R29", y, one, d(1, 1))) // aucune absence déclarée
        assertTrue(BadgeEngine.reachable("R08", y, one, d(1, 1)))
        assertTrue(BadgeEngine.reachable("R15", y, one, d(1, 1)))
        // Ménage de printemps n'est plus atteignable après le 20 juin.
        val rich = richYear(d(1, 1))
        assertTrue(BadgeEngine.reachable("R16", y, rich, d(3, 1)))
        val after = rich.copy(occurrences = rich.occurrences.filter { it.date.isAfter(d(6, 21)) })
        assertFalse(BadgeEngine.reachable("R16", y, after, d(6, 21)))
    }

    @Test
    fun `moins de 12 surprises s il n y a pas assez d atteignables`() {
        val one = BadgeHistory(listOf(task(1)), (0 until 3).map { todo(1, d(12, 14).plusWeeks(it.toLong())) })
        val draw = BadgeEngine.draw(y, one, d(12, 14), Random(3))
        assertTrue(draw.size < 12)
        assertEquals(draw.map { it.code }.toSet().size, draw.size)
    }

    @Test
    fun `remplacement silencieux a partir de septembre seulement`() {
        val rich = richYear(d(1, 1))
        val state = BadgeState(draws = listOf(DrawnSurprise(y, "R16", 0), DrawnSurprise(y, "R08", 1)))
        // R16 (printemps) est impossible après le 20 juin.
        assertTrue(BadgeEngine.replacements(y, state, rich, d(8, 31), Random(1)).isEmpty())
        val sept = BadgeEngine.replacements(y, state, rich, d(9, 1), Random(1))
        assertEquals(1, sept.size)
        assertEquals("R16", sept[0].first.code)
        assertFalse(sept[0].first.active)
        assertEquals(0, sept[0].second.position)
        assertFalse(sept[0].second.code in setOf("R16", "R08"))
        // Déjà gagnée : jamais remplacée.
        val won = state.copy(earned = listOf(EarnedBadge("R16", y, d(6, 1))))
        assertTrue(BadgeEngine.replacements(y, won, rich, d(9, 1), Random(1)).isEmpty())
    }

    @Test
    fun `evaluation - tirage a la 1re ouverture, badges ajoutes jamais retires`() {
        val h = BadgeHistory(listOf(task(1, created = d(12, 10, 2026))), daily(12, from = d(12, 10, 2026)))
        val first = BadgeEngine.evaluate(BadgeState(), h, d(12, 21, 2026), Random(1))
        // Socle : 12 tâches faites, une par jour, toutes celles prévues (journées bouclées comprises).
        assertTrue(first.earned.map { it.code }.containsAll(listOf("S01", "S02", "S08")))
        assertTrue(first.earned.all { it.year == 2026 && (it.code.startsWith("S") || it.code in first.draws.map { d -> d.code }) })
        assertEquals(d(12, 10, 2026), first.earned.first { it.code == "S01" }.on)
        assertEquals(d(12, 19, 2026), first.earned.first { it.code == "S02" }.on)
        // Deuxième évaluation : rien de nouveau, pas de second tirage.
        val state = BadgeState(first.earned, first.draws + DrawnSurprise(2026, "R18", 99))
        val again = BadgeEngine.evaluate(state, h, d(12, 21, 2026), Random(1))
        assertTrue(again.isEmpty, again.toString())
        // Même si l'historique disparaît, rien n'est retiré.
        assertTrue(BadgeEngine.evaluate(state, h.copy(occurrences = emptyList()), d(12, 21, 2026), Random(1)).isEmpty)
    }

    @Test
    fun `31 decembre puis 1er janvier - nouvelle serie, tirage de la nouvelle annee`() {
        val h = BadgeHistory(listOf(task(1, created = d(12, 10, 2026))), daily(3, from = d(12, 29, 2026)) + listOf(todo(1, d(1, 5))))
        val dec = BadgeEngine.evaluate(BadgeState(), h, d(12, 31, 2026), Random(1))
        val state = BadgeState(dec.earned, dec.draws)
        assertTrue(state.has("S01", 2026))
        val jan = BadgeEngine.evaluate(state, h + done(1, d(1, 1)), d(1, 1), Random(1))
        assertTrue(jan.draws.all { it.year == y })
        assertTrue(jan.draws.isNotEmpty())
        assertTrue(jan.earned.any { it.code == "S01" && it.year == y })
        assertFalse(jan.earned.any { it.year == 2026 })
    }

    @Test
    fun `annee precedente - une tache de 2026 faite le 1er janvier gagne encore en 2026`() {
        // Date flexible du 31 décembre, faite par « Déjà faite » le 1er janvier : compte pour 2026.
        val h = BadgeHistory(listOf(task(1, created = d(12, 10, 2026))), listOf(done(1, d(1, 1), planned = d(12, 31, 2026))))
        val update = BadgeEngine.evaluate(BadgeState(), h, d(1, 1), Random(1))
        assertTrue(update.earned.any { it.code == "S01" && it.year == 2026 })
    }

    @Test
    fun `absences neutres - un jour d absence sans tache ne bloque rien`() {
        val absences = listOf(Absence(1, "A", d(3, 2), d(3, 4)))
        val occ = (1..10).map { done(1, d(3, if (it < 2) it else it + 3)) }
        assertEquals(10, score("S08", history(occ, absences = absences)))
        assertTrue(earned("S02", history(occ, absences = absences)))
    }

    private operator fun BadgeHistory.plus(o: BadgeOccurrence) = copy(occurrences = occurrences + o)

    @Test
    fun `jour de gain - date du premier jour ou le critere est rempli`() {
        val h = history(daily(25, from = d(2, 1)))
        assertEquals(d(2, 10), BadgeEngine.earnedOn("S02", y, h, d(6, 1)))
        assertEquals(d(2, 25), BadgeEngine.earnedOn("S03", y, h, d(6, 1)))
        // Calculé le jour même : aujourd'hui.
        assertEquals(d(2, 25), BadgeEngine.earnedOn("S03", y, h, d(2, 25)))
        // Heure non connue (ancien historique) : le jour prévu.
        val noTime = BadgeHistory(listOf(task(1)), listOf(BadgeOccurrence(1, d(3, 3), OccurrenceStatus.DONE)))
        assertEquals(d(3, 3), BadgeEngine.earnedOn("S01", y, noTime, d(5, 1)))

    }
}
