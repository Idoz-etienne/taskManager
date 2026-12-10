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
import org.json.JSONObject
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Incrément 3 côté données : US-05, US-19, US-20, US-21, US-22 (base Room, horloge avancée à la main). */
@RunWith(AndroidJUnit4::class)
class DelayRepositoryTest {

    private val env = TestEnv() // mardi 15 décembre 2026
    private val repo = env.repository
    private val monday = LocalDate.of(2026, 12, 14)

    @After fun tearDown() = env.close()

    private fun day(n: Int) = LocalDate.of(2026, 12, n)

    private suspend fun all(): List<OccurrenceView> =
        repo.observeBetween(DEMO_DAY.minusYears(1), DEMO_DAY.plusYears(1)).first()

    private suspend fun single(name: String) = all().single { it.taskName == name }

    /** Avance l'horloge au jour [n] et lance la mise à jour du jour, comme à l'ouverture de l'app. */
    private suspend fun openOn(n: Int) {
        env.clock.date = day(n)
        repo.refreshDay()
    }

    @Test
    fun `date ferme memorisee, flexible par defaut, jamais ferme pour un creneau`() = runBlocking {
        repo.createTask("Loyer", Schedule.Fixed(DEMO_DAY), firm = true)
        repo.createTask("Arroser", Schedule.Fixed(DEMO_DAY))
        repo.createTask("Balai", Schedule.Slot(monday, day(20)), firm = true)
        val tasks = repo.observeTasks().first().associateBy { it.name }
        assertTrue(tasks.getValue("Loyer").firm)
        assertFalse(tasks.getValue("Arroser").firm)
        assertFalse(tasks.getValue("Balai").firm)
        assertTrue(single("Loyer").isFirm)
    }

    @Test
    fun `modifier une tache change ferme ou flexible`() = runBlocking {
        repo.createTask("Loyer", Schedule.Fixed(DEMO_DAY))
        val id = repo.observeTasks().first().single().id
        repo.updateTask(id, "Loyer", Schedule.Fixed(DEMO_DAY), firm = true)
        assertTrue(repo.task(id)!!.firm)
        // L'occurrence n'est pas recréée pour un simple changement ferme / flexible.
        assertEquals(1, all().size)
    }

    @Test
    fun `demo - flexible decalee deux fois puis manquee, ferme manquee le lendemain`() = runBlocking {
        repo.createTask("Arroser", Schedule.Fixed(DEMO_DAY))
        repo.createTask("Loyer", Schedule.Fixed(DEMO_DAY), firm = true)

        openOn(16)
        with(single("Arroser")) {
            assertEquals(day(16), date)
            assertEquals(1, shifts)
            assertEquals(listOf(DEMO_DAY), ghostDates)
            assertEquals(OccurrenceStatus.TODO, status)
        }
        assertEquals(OccurrenceStatus.MISSED, single("Loyer").status)
        assertEquals(DEMO_DAY, single("Loyer").date)

        openOn(17)
        assertEquals(listOf(DEMO_DAY, day(16)), single("Arroser").ghostDates)
        assertEquals(OccurrenceStatus.TODO, single("Arroser").status)

        openOn(18)
        with(single("Arroser")) {
            assertEquals(OccurrenceStatus.MISSED, status)
            assertEquals(day(17), date)
        }
    }

    @Test
    fun `date decalee faite - verte sur sa nouvelle date, fantome conserve`() = runBlocking {
        repo.createTask("Arroser", Schedule.Fixed(DEMO_DAY))
        openOn(16)
        repo.markDone(single("Arroser").occurrenceId)
        openOn(20)
        with(single("Arroser")) {
            assertEquals(OccurrenceStatus.DONE, status)
            assertEquals(day(16), date)
            assertEquals(1, shifts)
        }
    }

    @Test
    fun `rattrapage - app ouverte 5 jours plus tard`() = runBlocking {
        repo.createTask("Arroser", Schedule.Fixed(DEMO_DAY))
        repo.createTask("Loyer", Schedule.Fixed(DEMO_DAY), firm = true)
        openOn(20)
        assertEquals(OccurrenceStatus.MISSED, single("Arroser").status)
        assertEquals(2, single("Arroser").shifts)
        assertEquals(OccurrenceStatus.MISSED, single("Loyer").status)
    }

    @Test
    fun `flexible hebdomadaire - chaque occurrence a ses propres decalages`() = runBlocking {
        repo.createTask("Poubelles", Schedule.Fixed(DEMO_DAY, Recurrence.EveryWeeks(1)))
        openOn(17)
        val firstTwo = all().take(2)
        assertEquals(listOf(day(17), day(22)), firstTwo.map { it.date })
        assertEquals(listOf(2, 0), firstTwo.map { it.shifts })
    }

    @Test
    fun `creneau en retard visible depuis n'importe quelle semaine, puis manque a l'occurrence suivante`() = runBlocking {
        repo.createTask("Balai", Schedule.Slot(monday, day(16), Recurrence.EveryWeeks(1))) // lun.–mer.
        openOn(17)
        val late = repo.observeOverdue(day(17)).first().single()
        assertEquals(OccurrenceStatus.TODO, late.status)
        assertEquals(monday, late.date)

        openOn(21)
        assertTrue(repo.observeOverdue(day(21)).first().isEmpty())
        assertEquals(OccurrenceStatus.MISSED, all().first().status)
        assertEquals(OccurrenceStatus.TODO, all()[1].status)
    }

    @Test
    fun `creneau ponctuel - manque 7 jours apres sa fin`() = runBlocking {
        repo.createTask("Vitres", Schedule.Slot(monday, day(16)))
        openOn(22)
        assertEquals(OccurrenceStatus.TODO, single("Vitres").status)
        assertEquals(1, repo.observeOverdue(day(22)).first().size)
        openOn(23)
        assertEquals(OccurrenceStatus.MISSED, single("Vitres").status)
    }

    @Test
    fun `creneau en retard fait d'un swipe`() = runBlocking {
        repo.createTask("Balai", Schedule.Slot(monday, day(16), Recurrence.EveryWeeks(1)))
        openOn(18)
        val late = repo.observeOverdue(day(18)).first().single()
        repo.markDone(late.occurrenceId)
        assertTrue(repo.observeOverdue(day(18)).first().isEmpty())
        openOn(25)
        assertEquals(OccurrenceStatus.DONE, all().first().status)
    }

    @Test
    fun `supprimer une tache efface aussi ses retards`() = runBlocking {
        repo.createTask("Balai", Schedule.Slot(monday, day(16), Recurrence.EveryWeeks(1)))
        openOn(17)
        val taskId = repo.observeTasks().first().single().id
        repo.deleteTask(taskId)
        assertTrue(repo.observeOverdue(day(17)).first().isEmpty())
        assertTrue(all().none { it.status == OccurrenceStatus.TODO })
    }

    @Test
    fun `export - cles firm et shifts`() = runBlocking {
        repo.createTask("Arroser", Schedule.Fixed(DEMO_DAY), firm = true)
        repo.createTask("Plantes", Schedule.Fixed(DEMO_DAY))
        openOn(16)
        val json = JSONObject(repo.exportJson("0.3.0"))
        assertTrue(json.getJSONArray("tasks").getJSONObject(0).getBoolean("firm"))
        val occurrences = json.getJSONArray("occurrences")
        assertEquals(0, occurrences.getJSONObject(0).getInt("shifts"))
        assertEquals(1, occurrences.getJSONObject(1).getInt("shifts"))
        assertEquals("2026-12-16", occurrences.getJSONObject(1).getString("start"))
    }
}
