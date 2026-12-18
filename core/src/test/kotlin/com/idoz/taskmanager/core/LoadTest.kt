package com.idoz.taskmanager.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters
import kotlin.random.Random
import kotlin.system.measureNanoTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Test de charge (T3) : 5 ans d'historique, environ 10 000 occurrences, 40 tâches.
 * Mesure ce que l'app recalcule à chaque coche (badges) et à l'ouverture des statistiques.
 * Les plafonds sont larges (un téléphone d'entrée de gamme est plusieurs fois plus lent que
 * la machine de CI) : le test sert d'alarme en cas de régression grossière, pas de banc précis.
 * Les temps mesurés sont imprimés dans la sortie du test.
 */
class LoadTest {

    private val start = LocalDate.of(2027, 1, 1)
    private val today = LocalDate.of(2031, 12, 15)
    private val random = Random(42)

    private fun sticker(i: Int) = Sticker(StickerShape.entries[i % 8], StickerColor.entries[(i / 8) % 8])

    /** 40 tâches : 36 hebdomadaires, 2 toutes les 2 semaines, 2 mensuelles ; la dernière supprimée. */
    private val tasks: List<BadgeTask> = (1..40).map { i ->
        val recurrence = when {
            i <= 36 -> Recurrence.EveryWeeks(1)
            i <= 38 -> Recurrence.EveryWeeks(2)
            else -> Recurrence.MonthlySameDate
        }
        BadgeTask(i.toLong(), sticker(i), recurrence, slot = false, firm = i % 5 == 0, active = i != 40, createdOn = start)
    }

    private fun datesOf(task: BadgeTask): List<LocalDate> {
        val firstMonday = start.with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY)).plusDays(task.id % 7)
        val step: (LocalDate) -> LocalDate = when (val r = task.recurrence) {
            is Recurrence.EveryWeeks -> { d -> d.plusWeeks(r.weeks.toLong()) }
            else -> { d -> d.plusMonths(1) }
        }
        return generateSequence(firstMonday, step)
            .takeWhile { it.isBefore(today) }
            .toList()
    }

    /** 90 % faites (heures variées, parfois en retard), 7 % manquées, le reste à faire ou rattrapé. */
    private val occurrences: List<BadgeOccurrence> = tasks.flatMap { task ->
        datesOf(task).map { date ->
            val roll = random.nextInt(100)
            val at = LocalTime.of(random.nextInt(6, 23), random.nextInt(60))
            when {
                roll < 85 -> BadgeOccurrence(task.id, date, OccurrenceStatus.DONE, doneAt = date.atTime(at))
                roll < 90 -> BadgeOccurrence(task.id, date, OccurrenceStatus.DONE, doneAt = date.plusDays(1).atTime(at), shifts = 1)
                roll < 97 -> BadgeOccurrence(task.id, date, OccurrenceStatus.MISSED)
                roll < 99 -> BadgeOccurrence(task.id, date, OccurrenceStatus.DONE, doneAt = date.plusDays(3).atTime(at), caughtUp = true)
                else -> BadgeOccurrence(task.id, date, OccurrenceStatus.TODO)
            }
        }
    }

    /** Deux semaines d'absence chaque été et une semaine à Noël. */
    private val absences = AbsenceCalendar(
        (2027..2031).flatMap { y ->
            listOf(
                Absence(y * 10L, "Été", LocalDate.of(y, 8, 1), LocalDate.of(y, 8, 14)),
                Absence(y * 10L + 1, "Noël", LocalDate.of(y, 12, 23), LocalDate.of(y, 12, 30)),
            )
        },
    )

    private val history = BadgeHistory(tasks, occurrences, absences)

    private val records: List<DoneRecord> = occurrences.filter { it.status == OccurrenceStatus.DONE }.map { o ->
        DoneRecord(o.taskId, "Tâche ${o.taskId}", sticker(o.taskId.toInt()), categoryId = o.taskId % 4, taskActive = o.taskId != 40L, date = o.date, doneAt = o.doneAt, caughtUp = o.caughtUp)
    }

    private val categories = (0L..3L).map { Category(it, "Catégorie $it", StickerShape.entries[it.toInt()]) }

    /** Médiane en millisecondes de [runs] exécutions, après 2 tours de chauffe. */
    private fun medianMs(runs: Int = 5, block: () -> Unit): Double {
        repeat(2) { block() }
        return (1..runs).map { measureNanoTime(block) / 1e6 }.sorted()[runs / 2]
    }

    private fun report(label: String, ms: Double, ceilingMs: Double) {
        println("Charge 5 ans (${occurrences.size} occurrences) : $label = ${"%.1f".format(ms)} ms (plafond ${ceilingMs.toInt()} ms)")
        assertTrue(ms < ceilingMs, "$label : ${"%.1f".format(ms)} ms, plafond $ceilingMs ms")
    }

    @Test
    fun `le jeu de donnees fait bien environ 10 000 occurrences sur 5 ans`() {
        println("Charge 5 ans : ${tasks.size} tâches, ${occurrences.size} occurrences, ${records.size} faites")
        assertTrue(occurrences.size in 9_000..12_000, "${occurrences.size} occurrences")
    }

    @Test
    fun `badges apres une coche, etat deja a jour`() {
        val upToDate = BadgeEngine.evaluate(BadgeState(), history, today, Random(1)).let { u ->
            BadgeState(u.earned, u.draws + u.retired)
        }
        report("badges après une coche", medianMs { BadgeEngine.evaluate(upToDate, history, today, Random(1)) }, 300.0)
    }

    @Test
    fun `l evaluation partagee donne les memes badges que le calcul badge par badge`() {
        val update = BadgeEngine.evaluate(BadgeState(), history, today, Random(1))
        val state = BadgeState(draws = update.draws + update.retired)
        val expected = (listOf(today.year - 1, today.year).flatMap { y ->
            (BadgeCatalog.yearly.map { it.code } + state.surprisesOf(y)).filter { BadgeEngine.isEarned(it, y, history, today) }.map { it to y }
        } + BadgeCatalog.heritage.map { it.code }.filter { BadgeEngine.isEarned(it, 0, history, today) }.map { it to 0 }).toSet()
        assertEquals(expected, update.earned.map { it.code to it.year }.toSet())
        assertTrue(expected.isNotEmpty())
    }

    @Test
    fun `badges a la premiere evaluation, 5 series a calculer`() {
        report("badges, 1re évaluation", medianMs { BadgeEngine.evaluate(BadgeState(), history, today, Random(1)) }, 1_500.0)
    }

    @Test
    fun `statistiques sur 5 ans`() {
        report("statistiques", medianMs { Stats.summarize(records, today, categories, absences) }, 300.0)
    }
}
