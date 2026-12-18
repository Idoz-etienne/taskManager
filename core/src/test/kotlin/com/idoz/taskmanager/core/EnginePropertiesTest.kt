package com.idoz.taskmanager.core

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Tests de propriétés du moteur (T4) : des milliers de cas tirés au hasard (graine fixe, donc
 * reproductibles), et des règles qui doivent toujours tenir, quel que soit le cas. Ils complètent
 * les tests par l'exemple : ils trouvent les combinaisons que personne n'a pensé à écrire.
 * En cas d'échec, le message donne la graine et le cas pour le rejouer.
 */
class EnginePropertiesTest {

    private val seeds = 0 until 2_000
    private val base = LocalDate.of(2026, 1, 1)

    // --- Tirages ---

    private fun Random.date(spanDays: Int = 3 * 365): LocalDate = base.plusDays(nextInt(spanDays).toLong())

    private fun Random.policy() = DelayPolicy.entries[nextInt(DelayPolicy.entries.size)]

    /** Occurrence à faire, telle qu'elle peut exister en base (décalages seulement si flexible). */
    private fun Random.occurrence(policy: DelayPolicy): Occurrence {
        val date = date()
        return when (policy) {
            DelayPolicy.FLEXIBLE -> Occurrence(1, 1, date, OccurrenceStatus.TODO, shifts = nextInt(DelayEngine.MAX_SHIFTS + 1))
            DelayPolicy.FIRM -> Occurrence(1, 1, date, OccurrenceStatus.TODO)
            DelayPolicy.SLOT -> Occurrence(1, 1, date, OccurrenceStatus.TODO, endDate = date.plusDays(nextInt(28).toLong()))
        }
    }

    /** Début de l'occurrence suivante : absent, ou après l'occurrence (comme dans une vraie série). */
    private fun Random.nextStart(o: Occurrence): LocalDate? =
        if (nextInt(4) == 0) null else o.endDate.plusDays(1L + nextInt(40))

    /** Jours bloqués (absence) : quelques jours au hasard autour de l'occurrence. */
    private fun Random.blocked(o: Occurrence): Set<LocalDate> =
        if (nextBoolean()) emptySet() else (0 until nextInt(1, 6)).map { o.date.plusDays(nextInt(-2, 10).toLong()) }.toSet()

    private fun Random.recurrence(): Recurrence = when (nextInt(4)) {
        0 -> Recurrence.None
        1 -> Recurrence.EveryWeeks(nextInt(1, TaskRules.MAX_WEEKS + 1))
        2 -> Recurrence.MonthlySameDate
        else -> Recurrence.MonthlySameWeekday
    }

    /** Planification valide (comme après le formulaire) : dates fixes et créneaux. */
    private fun Random.schedule(): Schedule {
        val r = recurrence()
        val start = date()
        return if (nextBoolean()) {
            Schedule.Fixed(start, r)
        } else {
            val maxDays = minOf(TaskRules.maxSlotDays(r), 60L)
            Schedule.Slot(start, start.plusDays(nextLong(maxDays)), r)
        }.also { check(TaskRules.validateSchedule(it) == null) }
    }

    private fun forAll(name: String, body: (Random) -> Unit) {
        for (seed in seeds) {
            try {
                body(Random(seed))
            } catch (e: AssertionError) {
                fail("$name, graine $seed : ${e.message}")
            }
        }
    }

    // --- Retards et décalages (US-19 à US-22) ---

    @Test
    fun `rattrapage - N jours d un coup donnent le meme resultat que N passages quotidiens`() = forAll("rattrapage") { r ->
        val policy = r.policy()
        val o = r.occurrence(policy)
        val next = r.nextStart(o)
        val blocked = r.blocked(o)
        val from = o.date.plusDays(r.nextInt(-3, 3).toLong())
        val to = from.plusDays(r.nextInt(0, 60).toLong())
        var daily = o
        var day = from
        while (!day.isAfter(to)) {
            daily = DelayEngine.update(daily, policy, next, day) { it in blocked }
            day = day.plusDays(1)
        }
        val once = DelayEngine.update(o, policy, next, to) { it in blocked }
        assertEquals(daily, once, "$policy $o next=$next blocked=$blocked du $from au $to")
    }

    @Test
    fun `mise a jour - idempotente, jamais faite, une manquee le reste`() = forAll("idempotence") { r ->
        val policy = r.policy()
        val o = r.occurrence(policy)
        val next = r.nextStart(o)
        val blocked = r.blocked(o)
        val today = o.date.plusDays(r.nextInt(-5, 60).toLong())
        val once = DelayEngine.update(o, policy, next, today) { it in blocked }
        assertEquals(once, DelayEngine.update(once, policy, next, today) { it in blocked }, "$policy $o au $today")
        assertTrue(once.status == OccurrenceStatus.TODO || once.status == OccurrenceStatus.MISSED, "$once")
        val later = DelayEngine.update(once, policy, next, today.plusDays(r.nextInt(0, 30).toLong())) { it in blocked }
        if (once.status == OccurrenceStatus.MISSED) assertEquals(once, later, "une manquée ne bouge plus")
    }

    @Test
    fun `decalage - seulement une date flexible, 2 fois au plus, jamais sur un jour bloque ni sur l occurrence suivante`() =
        forAll("décalage") { r ->
            val policy = r.policy()
            val o = r.occurrence(policy)
            val next = r.nextStart(o)
            val blocked = r.blocked(o)
            val today = o.date.plusDays(r.nextInt(0, 30).toLong())
            val after = DelayEngine.update(o, policy, next, today) { it in blocked }
            val what = "$policy $o next=$next blocked=$blocked au $today → $after"
            assertEquals(o.originalDate, after.originalDate, "date d'origine perdue : $what")
            assertTrue(after.shifts <= DelayEngine.MAX_SHIFTS, what)
            if (policy != DelayPolicy.FLEXIBLE) {
                assertEquals(o.date, after.date, "seule une date flexible glisse : $what")
                assertEquals(o.endDate, after.endDate, what)
            } else if (after.shifts > o.shifts) {
                for (d in 1..(after.shifts - o.shifts)) {
                    val shiftedTo = o.date.plusDays(d.toLong())
                    assertTrue(shiftedTo !in blocked, "décalée sur un jour bloqué : $what")
                    assertTrue(next == null || shiftedTo.isBefore(next), "décalée sur l'occurrence suivante : $what")
                }
            }
            if (after.status == OccurrenceStatus.TODO && policy != DelayPolicy.SLOT) {
                assertTrue(!after.date.isBefore(today), "à faire mais dans le passé : $what")
            }
        }

    @Test
    fun `creneau - manque au debut de l occurrence suivante, ou 7 jours apres sa fin s il est ponctuel`() =
        forAll("créneau") { r ->
            val o = r.occurrence(DelayPolicy.SLOT)
            val next = r.nextStart(o)
            val limit = next ?: o.endDate.plusDays(DelayEngine.ONE_OFF_SLOT_GRACE_DAYS)
            val before = DelayEngine.update(o, DelayPolicy.SLOT, next, limit.minusDays(1))
            val at = DelayEngine.update(o, DelayPolicy.SLOT, next, limit)
            assertEquals(OccurrenceStatus.TODO, before.status, "$o next=$next")
            assertEquals(OccurrenceStatus.MISSED, at.status, "$o next=$next")
        }

    @Test
    fun `Decaler et Deja faite - memes limites que le decalage automatique, retour a la date d origine`() =
        forAll("Décaler") { r ->
            val o = r.occurrence(DelayPolicy.FLEXIBLE)
            val next = r.nextStart(o)
            val blocked = r.blocked(o)
            val postponed = DelayEngine.postpone(o, DelayPolicy.FLEXIBLE, next, o.date) { it in blocked }
            if (postponed != null) {
                assertEquals(o.shifts + 1, postponed.shifts)
                assertTrue(postponed.shifts <= DelayEngine.MAX_SHIFTS)
                assertTrue(postponed.date !in blocked && (next == null || postponed.date.isBefore(next)), "$o → $postponed")
            }
            val shifted = postponed ?: o
            val done = DelayEngine.doneAtOrigin(shifted)
            if (shifted.shifts > 0) {
                assertNotNull(done)
                assertEquals(o.originalDate, done.date)
                assertEquals(0, done.shifts)
                assertEquals(OccurrenceStatus.DONE, done.status)
            }
        }

    // --- Récurrences (US-03, US-04) ---

    @Test
    fun `recurrence - occurrences dans l ordre, sans chevauchement, de la meme longueur`() = forAll("récurrence") { r ->
        val s = r.schedule()
        if (!s.isRecurring) return@forAll
        val length = ChronoUnit.DAYS.between(OccurrenceEngine.nthSpan(s, 0).start, OccurrenceEngine.nthSpan(s, 0).end)
        var previous = OccurrenceEngine.nthSpan(s, 0)
        for (k in 1..30) {
            val span = OccurrenceEngine.nthSpan(s, k)
            assertTrue(span.start.isAfter(previous.end), "$s : occurrence $k (${span.start}) chevauche la précédente (fin ${previous.end})")
            assertEquals(length, ChronoUnit.DAYS.between(span.start, span.end), "$s : longueur de l'occurrence $k")
            previous = span
        }
    }

    @Test
    fun `recurrence - meme jour de semaine ou meme date (ou dernier jour du mois)`() = forAll("rythme") { r ->
        val s = r.schedule()
        for (k in 0..24) {
            val start = OccurrenceEngine.nthStart(s, k)
            when (val rec = s.recurrence) {
                Recurrence.None -> assertEquals(s.start, start)
                is Recurrence.EveryWeeks -> assertEquals(7L * rec.weeks * k, ChronoUnit.DAYS.between(s.start, start), "$s k=$k")
                Recurrence.MonthlySameDate ->
                    assertEquals(minOf(s.start.dayOfMonth, start.lengthOfMonth()), start.dayOfMonth, "$s k=$k → $start")
                Recurrence.MonthlySameWeekday -> {
                    assertEquals(s.start.dayOfWeek, start.dayOfWeek, "$s k=$k → $start")
                    val ordinal = TaskRules.weekdayOrdinal(s.start)
                    if (ordinal == -1) assertTrue(start.plusWeeks(1).month != start.month, "« le dernier » : $s k=$k → $start")
                    else assertEquals(ordinal, (start.dayOfMonth - 1) / 7 + 1, "$s k=$k → $start")
                }
            }
        }
    }

    @Test
    fun `occurrence suivante - la premiere qui commence apres la date, jamais avant`() = forAll("suivante") { r ->
        val s = r.schedule()
        val date = s.start.plusDays(r.nextInt(-10, 400).toLong())
        val next = OccurrenceEngine.nextStartAfter(s, date)
        if (!s.isRecurring) {
            assertEquals(null, next)
            return@forAll
        }
        assertNotNull(next, "$s après $date")
        assertTrue(next.isAfter(date), "$s après $date → $next")
        val planned = OccurrenceEngine.plannedDates(s, s.start, next)
        assertTrue(next in planned, "$s : $next n'est pas une occurrence prévue")
        assertTrue(planned.none { it.isAfter(date) && it.isBefore(next) }, "$s : une occurrence entre $date et $next a été sautée")
    }
}
