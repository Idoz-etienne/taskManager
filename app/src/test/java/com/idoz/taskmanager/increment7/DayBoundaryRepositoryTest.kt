package com.idoz.taskmanager.increment7

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.DEMO_DAY
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.core.FixedClock
import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.core.OccurrenceView
import com.idoz.taskmanager.core.Recurrence
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.data.AppDatabase
import com.idoz.taskmanager.data.TaskRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Incrément 7 côté données : journée qui commence à 4 h (US-38), heure de réalisation en
 * heure de l'app (US-39), « Décaler » (US-44). Mardi 15 déc. 2026 = DEMO_DAY.
 */
@RunWith(AndroidJUnit4::class)
class DayBoundaryRepositoryTest {

    private val env = TestEnv()
    private val repo = env.repository

    @After fun tearDown() = env.close()

    private fun day(n: Int) = LocalDate.of(2026, 12, n)

    /** Horloge réglée au jour [n] du calendrier, à [h]:[m]. */
    private suspend fun at(n: Int, h: Int, m: Int = 0) {
        env.clock.date = day(n)
        env.clock.time = LocalTime.of(h, m)
        repo.refreshDay()
    }

    private suspend fun single(name: String): OccurrenceView =
        repo.observeBetween(day(1), day(31)).first().single { it.taskName == name }

    @Test
    fun `a 1 h du matin on coche encore la tache de la veille`() = runBlocking<Unit> {
        repo.createTask("Vaisselle", Schedule.Fixed(DEMO_DAY))
        at(16, 1)
        assertEquals(DEMO_DAY, repo.today())
        val item = repo.todayItems().single()
        assertEquals(0, item.shifts)
        assertTrue(repo.markDone(item.occurrenceId))
        assertEquals(OccurrenceStatus.DONE, single("Vaisselle").status)
        assertEquals(DEMO_DAY, single("Vaisselle").date)
    }

    @Test
    fun `date flexible - pas decalee a 3 h 59, decalee a 4 h`() = runBlocking<Unit> {
        repo.createTask("Arroser", Schedule.Fixed(DEMO_DAY))
        at(16, 3, 59)
        assertEquals(0, single("Arroser").shifts)
        at(16, 4, 0)
        assertEquals(day(16), single("Arroser").date)
        assertEquals(1, single("Arroser").shifts)
    }

    @Test
    fun `date ferme - pas manquee a 1 h, manquee a 4 h`() = runBlocking<Unit> {
        repo.createTask("Loyer", Schedule.Fixed(DEMO_DAY), firm = true)
        at(16, 1)
        assertEquals(OccurrenceStatus.TODO, single("Loyer").status)
        at(16, 4)
        assertEquals(OccurrenceStatus.MISSED, single("Loyer").status)
    }

    @Test
    fun `creneau - en retard seulement a partir de 4 h le lendemain de sa fin`() = runBlocking<Unit> {
        repo.createTask("Balai", Schedule.Slot(day(14), DEMO_DAY))
        at(16, 2)
        val late = repo.todayItems().single()
        assertFalse(com.idoz.taskmanager.core.Planner.isLate(late, repo.today()))
        at(16, 4)
        assertTrue(com.idoz.taskmanager.core.Planner.isLate(repo.todayItems().single(), repo.today()))
    }

    @Test
    fun `dimanche 1 h - encore la semaine en cours pour une tache hebdo`() = runBlocking<Unit> {
        // Lundi 21 déc. 1 h : le créneau lun. 14 – dim. 20 se coche encore, sans retard.
        repo.createTask("Draps", Schedule.Slot(day(14), day(20)))
        at(21, 1)
        assertEquals(day(20), repo.today())
        val item = repo.todayItems().single()
        assertTrue(repo.markDone(item.occurrenceId))
    }

    @Test
    fun `heure de realisation enregistree en heure de l'app`() = runBlocking<Unit> {
        val clock = FixedClock(day(16), LocalTime.of(1, 30))
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
        try {
            val repository = TaskRepository(db, clock) // horodatage par défaut : heure de l'app
            repository.createTask("Vaisselle", Schedule.Fixed(DEMO_DAY))
            val id = repository.todayItems().single().occurrenceId
            repository.markDone(id)
            val expected = day(16).atTime(1, 30).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            assertEquals(expected, db.occurrenceDao().byId(id)!!.doneAt)
        } finally {
            db.close()
        }
    }

    @Test
    fun `decaler - date flexible du jour reportee au lendemain, comptee dans la limite`() = runBlocking<Unit> {
        repo.createTask("Arroser", Schedule.Fixed(DEMO_DAY))
        val id = repo.todayItems().single().occurrenceId
        assertEquals(setOf(id), repo.postponableIds(repo.todayItems()))
        assertTrue(repo.postpone(id))
        assertEquals(day(16), single("Arroser").date)
        assertEquals(1, single("Arroser").shifts)
        assertTrue(repo.todayItems().isEmpty())
        // Le lendemain, un second décalage manuel est encore permis, puis plus rien.
        at(16, 9)
        assertTrue(repo.postpone(id))
        at(17, 9)
        assertTrue(repo.postponableIds(repo.todayItems()).isEmpty())
        assertFalse(repo.postpone(id))
    }

    @Test
    fun `decaler - refuse pour date ferme et creneau, permis pour une hebdo flexible`() = runBlocking<Unit> {
        repo.createTask("Loyer", Schedule.Fixed(DEMO_DAY), firm = true)
        repo.createTask("Balai", Schedule.Slot(day(14), DEMO_DAY))
        repo.createTask("Poubelles", Schedule.Fixed(DEMO_DAY, Recurrence.EveryWeeks(1)))
        val items = repo.todayItems()
        val postponable = repo.postponableIds(items)
        assertEquals(setOf(items.single { it.taskName == "Poubelles" }.occurrenceId), postponable)
        items.filter { it.taskName != "Poubelles" }.forEach { assertFalse(repo.postpone(it.occurrenceId)) }
    }
}
