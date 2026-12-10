package com.idoz.taskmanager.core

import com.idoz.taskmanager.core.ConflictOption.AFTER
import com.idoz.taskmanager.core.ConflictOption.BEFORE
import com.idoz.taskmanager.core.ConflictOption.CANCEL
import com.idoz.taskmanager.core.ConflictOption.MISS
import com.idoz.taskmanager.core.OccurrenceStatus.CANCELLED
import com.idoz.taskmanager.core.OccurrenceStatus.DONE
import com.idoz.taskmanager.core.OccurrenceStatus.MISSED
import com.idoz.taskmanager.core.OccurrenceStatus.TODO
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Règles d'absence : US-06, US-28, US-29, US-30, US-31 (options), US-32 (échéance). */
class AbsenceEngineTest {

    private val today = LocalDate.of(2026, 12, 15) // mardi

    private fun day(n: Int) = LocalDate.of(2026, 12, n)
    private fun jan(n: Int) = LocalDate.of(2027, 1, n)

    /** Absence du lundi 21 au dimanche 27 décembre (« Vacances »). */
    private val holidays = AbsenceCalendar(listOf(Absence(1, "Vacances", day(21), day(27))))

    private fun fixedInput(
        date: LocalDate,
        firm: Boolean = false,
        recurring: Boolean = false,
        next: LocalDate? = null,
        previousEnd: LocalDate? = null,
        awayOk: Boolean = false,
        status: OccurrenceStatus = TODO,
    ) = AbsenceInput(Occurrence(1, 1, date, status), false, firm, recurring, awayOk, previousEnd, next)

    private fun slotInput(
        start: LocalDate,
        end: LocalDate,
        pinned: LocalDate? = null,
        recurring: Boolean = true,
        next: LocalDate? = null,
        awayOk: Boolean = false,
    ) = AbsenceInput(Occurrence(1, 1, start, TODO, endDate = end, pinnedDate = pinned), true, false, recurring, awayOk, null, next)

    private fun eval(input: AbsenceInput, cal: AbsenceCalendar = holidays, on: LocalDate = today) =
        AbsenceEngine.evaluate(input, cal, on)

    // --- US-06 : faisable hors domicile ---

    @Test
    fun `une tache faisable hors domicile n est jamais touchee`() {
        assertEquals(AbsenceOutcome.Untouched, eval(fixedInput(day(22), firm = true, awayOk = true)))
        assertEquals(AbsenceOutcome.Untouched, eval(slotInput(day(21), day(27), awayOk = true, next = day(28))))
    }

    @Test
    fun `hors absence, deja faite ou passee - pas touchee`() {
        assertEquals(AbsenceOutcome.Untouched, eval(fixedInput(day(20))))
        assertEquals(AbsenceOutcome.Untouched, eval(fixedInput(day(22), status = DONE)))
        assertEquals(AbsenceOutcome.Untouched, eval(fixedInput(day(22)), on = day(23)))
    }

    // --- US-29 : règle générale ---

    @Test
    fun `date flexible hebdomadaire - prochaine occurrence dans les 7 jours apres l absence - annulee`() {
        // Lundi 22 → suivante mardi 29 : 2 jours après la fin (27).
        assertEquals(AbsenceOutcome.Cancelled, eval(fixedInput(day(22), recurring = true, next = day(29))))
        // Pile 7 jours après la fin : encore annulée.
        assertEquals(AbsenceOutcome.Cancelled, eval(fixedInput(day(22), recurring = true, next = jan(3))))
    }

    @Test
    fun `date flexible recurrente - prochaine occurrence loin - conflit avant ou apres sans suppression, apres par defaut`() {
        val c = assertIs<AbsenceOutcome.Conflict>(eval(fixedInput(day(22), recurring = true, next = jan(5))))
        assertEquals(ConflictKind.FLEXIBLE_DATE, c.kind)
        assertEquals(listOf(BEFORE, AFTER), c.choices.map { it.option })
        assertEquals(day(20), c.choice(BEFORE)!!.target)
        assertEquals(day(28), c.choice(AFTER)!!.target)
        assertEquals(AFTER, c.default)
    }

    @Test
    fun `creneau hebdomadaire entierement couvert - annule`() {
        assertEquals(AbsenceOutcome.Cancelled, eval(slotInput(day(21), day(27), next = day(28))))
    }

    @Test
    fun `creneau mensuel entierement couvert - conflit avant ou apres`() {
        val c = assertIs<AbsenceOutcome.Conflict>(eval(slotInput(day(22), day(24), next = jan(22))))
        assertEquals(ConflictKind.SLOT_COVERED, c.kind)
        assertEquals(listOf(day(20), day(28)), c.choices.map { it.target })
        assertEquals(AFTER, c.default)
    }

    @Test
    fun `le delai de 7 jours se compte depuis la fin du bloc d absences accolees`() {
        val two = AbsenceCalendar(listOf(Absence(1, "A", day(21), day(23)), Absence(2, "B", day(24), day(27))))
        // Fin du bloc : 27 ; suivante le 5 janvier = 9 jours → conflit, après = 28.
        val c = assertIs<AbsenceOutcome.Conflict>(eval(fixedInput(day(22), recurring = true, next = jan(5)), two))
        assertEquals(day(28), c.choice(AFTER)!!.target)
    }

    // --- US-28 : créneau en partie couvert ---

    @Test
    fun `creneau lun-mer, absent lun et mar - reduit au mercredi`() {
        val cal = AbsenceCalendar(listOf(Absence(1, "Lyon", day(21), day(22))))
        assertEquals(AbsenceOutcome.Reduced(day(23), day(23)), eval(slotInput(day(21), day(23)), cal))
    }

    @Test
    fun `creneau lun-dim, absence au milieu - periode inchangee (les jours d absence sont masques a l affichage)`() {
        val cal = AbsenceCalendar(listOf(Absence(1, "Lyon", day(23), day(24))))
        assertEquals(AbsenceOutcome.Untouched, eval(slotInput(day(21), day(27)), cal))
    }

    @Test
    fun `jour fixe dans l absence - conflit jour libre avant ou apres`() {
        val cal = AbsenceCalendar(listOf(Absence(1, "Lyon", day(23), day(24))))
        val c = assertIs<AbsenceOutcome.Conflict>(eval(slotInput(day(21), day(27), pinned = day(23)), cal))
        assertEquals(ConflictKind.PINNED_DAY, c.kind)
        assertEquals(day(22), c.choice(BEFORE)!!.target)
        assertEquals(day(25), c.choice(AFTER)!!.target)
        assertEquals(AFTER, c.default)
        val resolved = AbsenceEngine.resolve(Occurrence(1, 1, day(21), TODO, day(27), day(23)), c, BEFORE)!!
        assertEquals(day(22), resolved.pinnedDate)
    }

    @Test
    fun `jour fixe dans l absence en fin de creneau - seul avant est possible`() {
        val cal = AbsenceCalendar(listOf(Absence(1, "Lyon", day(25), day(28))))
        val c = assertIs<AbsenceOutcome.Conflict>(eval(slotInput(day(21), day(27), pinned = day(26)), cal))
        assertEquals(Unavailable.NO_FREE_DAY, c.choice(AFTER)!!.unavailable)
        assertEquals(BEFORE, c.default)
        assertEquals(DateSpan(day(21), day(24)), c.reduced)
        val resolved = AbsenceEngine.resolve(Occurrence(1, 1, day(21), TODO, day(27), day(26)), c, BEFORE)!!
        assertEquals(Occurrence(1, 1, day(21), TODO, day(24), day(24)), resolved)
    }

    // --- US-30 : dates ponctuelles et fermes ---

    @Test
    fun `date flexible ponctuelle - refixer avant ou apres, apres par defaut`() {
        val c = assertIs<AbsenceOutcome.Conflict>(eval(fixedInput(day(22))))
        assertEquals(listOf(BEFORE, AFTER), c.choices.map { it.option })
        assertEquals(AFTER, c.default)
        val moved = AbsenceEngine.resolve(Occurrence(1, 1, day(22), TODO), c, BEFORE)!!
        assertEquals(day(20), moved.date)
        assertEquals(TODO, moved.status)
    }

    @Test
    fun `date ferme ponctuelle - quatre choix, avant par defaut (l echeance est respectee)`() {
        val c = assertIs<AbsenceOutcome.Conflict>(eval(fixedInput(day(22), firm = true)))
        assertEquals(ConflictKind.FIRM_DATE, c.kind)
        assertEquals(listOf(BEFORE, AFTER, CANCEL, MISS), c.choices.map { it.option })
        assertEquals(BEFORE, c.default)
        val o = Occurrence(1, 1, day(22), TODO)
        assertEquals(CANCELLED, AbsenceEngine.resolve(o, c, CANCEL)!!.status)
        assertEquals(MISSED, AbsenceEngine.resolve(o, c, MISS)!!.status)
    }

    @Test
    fun `date ferme hebdomadaire - apres grise car c est deja l occurrence suivante, annulee par defaut`() {
        val c = assertIs<AbsenceOutcome.Conflict>(eval(fixedInput(day(21), firm = true, recurring = true, next = day(28))))
        assertEquals(Unavailable.NEXT_OCCURRENCE, c.choice(AFTER)!!.unavailable)
        assertEquals(CANCEL, c.default)
        assertNull(AbsenceEngine.resolve(Occurrence(1, 1, day(21), TODO), c, AFTER))
    }

    @Test
    fun `avant grise si le jour est passe ou deja pris par l occurrence precedente`() {
        // Absence en cours (commencée le 21), on est le 22 : « avant » = 20, passé.
        val c = assertIs<AbsenceOutcome.Conflict>(eval(fixedInput(day(24), firm = true), on = day(22)))
        assertEquals(Unavailable.PAST, c.choice(BEFORE)!!.unavailable)
        assertEquals(AFTER, c.default)
        val p = assertIs<AbsenceOutcome.Conflict>(eval(fixedInput(day(22), firm = true, previousEnd = day(20))))
        assertEquals(Unavailable.PREVIOUS_OCCURRENCE, p.choice(BEFORE)!!.unavailable)
    }

    // --- US-32 : échéance du choix par défaut ---

    @Test
    fun `le choix par defaut s applique a la date de l occurrence, ou avant si sa cible vient avant`() {
        val after = assertIs<AbsenceOutcome.Conflict>(eval(fixedInput(day(22))))
        assertEquals(day(22), after.deadline)
        assertTrue(!AbsenceEngine.isDue(after, day(21)))
        assertTrue(AbsenceEngine.isDue(after, day(22)))
        val before = assertIs<AbsenceOutcome.Conflict>(eval(fixedInput(day(22), firm = true)))
        assertEquals(day(20), before.deadline)
    }

    @Test
    fun `annulation et reduction automatiques`() {
        val o = Occurrence(1, 1, day(21), TODO, day(23))
        assertEquals(CANCELLED, AbsenceEngine.applyAuto(o, AbsenceOutcome.Cancelled)!!.status)
        assertEquals(o.copy(date = day(23)), AbsenceEngine.applyAuto(o, AbsenceOutcome.Reduced(day(23), day(23))))
        assertNull(AbsenceEngine.applyAuto(o, AbsenceOutcome.Untouched))
    }

    @Test
    fun `occurrence suivante calculee au-dela de l horizon`() {
        val weekly = Schedule.Fixed(day(14), Recurrence.EveryWeeks(1))
        assertEquals(day(28), OccurrenceEngine.nextStartAfter(weekly, day(21)))
        assertEquals(day(21), OccurrenceEngine.nextStartAfter(weekly, day(15)))
        assertNull(OccurrenceEngine.nextStartAfter(Schedule.Fixed(day(14)), day(1)))
    }
}
