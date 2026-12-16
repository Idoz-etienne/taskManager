package com.idoz.taskmanager.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.DEMO_DAY
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.core.OccurrenceView
import com.idoz.taskmanager.core.Recurrence
import com.idoz.taskmanager.core.Schedule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Prise d'avance (US-36) côté données. Aujourd'hui : mardi 15 décembre 2026. */
@RunWith(AndroidJUnit4::class)
class AheadRepositoryTest {

    private val conflictEvents = mutableListOf<Pair<Int, Int>>()
    private val settled = mutableListOf<Long>()
    private val env = TestEnv(
        events = object : OccurrenceEvents {
            override fun onConflicts(created: Int, pending: Int) {
                conflictEvents += created to pending
            }

            override fun onSettled(occurrenceId: Long, taskId: Long) {
                settled += occurrenceId
            }
        },
    )
    private val repo = env.repository

    @After fun tearDown() = env.close()

    private fun day(n: Int) = LocalDate.of(2026, 12, n)

    private suspend fun all(): List<OccurrenceView> =
        repo.observeBetween(DEMO_DAY.minusYears(1), DEMO_DAY.plusYears(1)).first()

    private suspend fun at(name: String, date: LocalDate) = all().single { it.taskName == name && it.date == date }

    private suspend fun taskId(name: String) = repo.observeTasks().first().single { it.name == name }.id

    private suspend fun ahead(name: String) = repo.observeAhead(env.clock.today()).first()[taskId(name)]

    private suspend fun openOn(date: LocalDate) {
        env.clock.date = date
        repo.refreshDay()
    }

    @Test
    fun `seule la prochaine occurrence future se coche`() = runBlocking {
        repo.createTask("Balai", Schedule.Fixed(day(18), Recurrence.EveryWeeks(1)))
        val first = at("Balai", day(18))
        val second = at("Balai", day(25))

        assertFalse(repo.markDone(second.occurrenceId))
        assertEquals(OccurrenceStatus.TODO, at("Balai", day(25)).status)

        assertTrue(repo.markDone(first.occurrenceId))
        assertEquals(OccurrenceStatus.DONE, at("Balai", day(18)).status)
        assertEquals(listOf(first.occurrenceId), settled)

        // La suivante devient la prochaine, mais elle est à 10 jours : pas avant le 18.
        assertFalse(repo.markDone(second.occurrenceId))
        env.clock.date = day(18)
        assertTrue(repo.markDone(second.occurrenceId))
        assertEquals(OccurrenceStatus.DONE, at("Balai", day(25)).status)
    }

    @Test
    fun `au plus 7 jours a l'avance`() = runBlocking {
        repo.createTask("Vitres", Schedule.Fixed(day(23)))
        repo.createTask("Loyer", Schedule.Fixed(day(22)))
        assertFalse(repo.markDone(at("Vitres", day(23)).occurrenceId))
        assertTrue(repo.markDone(at("Loyer", day(22)).occurrenceId))
    }

    @Test
    fun `resume par tache - prochaine fois et faite en avance`() = runBlocking {
        repo.createTask("Balai", Schedule.Fixed(day(18), Recurrence.EveryWeeks(1)))
        assertEquals(day(18), ahead("Balai")?.next?.date)
        assertNull(ahead("Balai")?.doneAhead)

        repo.markDone(at("Balai", day(18)).occurrenceId)
        assertEquals(day(25), ahead("Balai")?.next?.date)
        assertEquals(day(18), ahead("Balai")?.doneAhead?.date)
    }

    @Test
    fun `remettre a faire une occurrence cochee en avance`() = runBlocking {
        repo.createTask("Balai", Schedule.Fixed(day(18), Recurrence.EveryWeeks(1)))
        val first = at("Balai", day(18)).occurrenceId
        repo.markDone(first)
        repo.undoDone(first)
        assertEquals(OccurrenceStatus.TODO, at("Balai", day(18)).status)
        assertEquals(day(18), ahead("Balai")?.next?.date)
        assertNull(ahead("Balai")?.doneAhead)
    }

    @Test
    fun `cochee en avance - ni dans le jour, ni decalee, ni manquee`() = runBlocking {
        repo.createTask("Arroser", Schedule.Fixed(day(17)))
        repo.createTask("Balai", Schedule.Slot(day(21), day(27), Recurrence.EveryWeeks(1)))
        repo.markDone(at("Arroser", day(17)).occurrenceId)
        repo.markDone(at("Balai", day(21)).occurrenceId)

        openOn(day(17))
        assertTrue(repo.todayItems().none { it.taskName == "Arroser" })
        openOn(day(19)) // une date flexible non faite aurait été décalée
        assertEquals(OccurrenceStatus.DONE, at("Arroser", day(17)).status)
        openOn(day(28)) // un créneau non fait serait en retard
        assertEquals(OccurrenceStatus.DONE, at("Balai", day(21)).status)
        assertTrue(repo.todayItems().none { it.taskName == "Balai" && it.date == day(21) })
    }

    @Test
    fun `une occurrence commencee ne s'annule plus comme une avance`() = runBlocking {
        repo.createTask("Arroser", Schedule.Fixed(day(17), Recurrence.EveryWeeks(1)))
        repo.markDone(at("Arroser", day(17)).occurrenceId)
        env.clock.date = day(18)
        assertNull(ahead("Arroser")?.doneAhead)
        assertEquals(day(24), ahead("Arroser")?.next?.date)
    }

    @Test
    fun `conflit d'absence en attente - disparait si la tache est cochee, revient si on annule`() = runBlocking {
        repo.createTask("Loyer", Schedule.Fixed(day(22)), firm = true)
        repo.addAbsence("Vacances", day(21), day(27))
        assertTrue(at("Loyer", day(22)).pendingConflict)
        conflictEvents.clear()

        repo.markDone(at("Loyer", day(22)).occurrenceId)
        assertFalse(at("Loyer", day(22)).pendingConflict)
        assertEquals(0, repo.observePendingCount().first())
        assertEquals(listOf(0 to 0), conflictEvents)

        repo.undoDone(at("Loyer", day(22)).occurrenceId)
        assertEquals(OccurrenceStatus.TODO, at("Loyer", day(22)).status)
        assertTrue(at("Loyer", day(22)).pendingConflict)
        assertEquals(1, repo.observePendingCount().first())
    }

    @Test
    fun `une occurrence annulee par une absence est sautee`() = runBlocking {
        repo.createTask("Balai", Schedule.Fixed(day(17), Recurrence.EveryWeeks(1)))
        repo.addAbsence("Week-end", day(16), day(18))
        assertEquals(OccurrenceStatus.CANCELLED, at("Balai", day(17)).status)
        // Celle du 17 est annulée : la prochaine à faire est celle du 24 (dans 9 jours).
        assertEquals(day(24), ahead("Balai")?.next?.date)
        assertFalse(repo.markDone(at("Balai", day(24)).occurrenceId))
        env.clock.date = day(17)
        assertTrue(repo.markDone(at("Balai", day(24)).occurrenceId))
    }

    @Test
    fun `un creneau en retard passe avant l'occurrence suivante`() = runBlocking {
        env.clock.date = day(10)
        repo.createTask("Balai", Schedule.Slot(day(10), day(12), Recurrence.EveryWeeks(1))) // jeu.–sam.
        openOn(DEMO_DAY) // mardi : le créneau du 10 est en retard
        val late = at("Balai", day(10))
        val next = at("Balai", day(17))
        assertEquals(late.occurrenceId, ahead("Balai")?.next?.id)
        assertFalse(repo.markDone(next.occurrenceId))
        assertTrue(repo.markDone(late.occurrenceId))
        assertTrue(repo.markDone(next.occurrenceId))
    }
}
