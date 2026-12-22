package com.idoz.taskmanager.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.DEMO_DAY
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.core.OccurrenceEngine
import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.core.Recurrence
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.core.StickerAllocator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Incrément 2 côté données : US-03, US-04, US-08, US-09, US-10, US-14, US-15, US-34. */
@RunWith(AndroidJUnit4::class)
class RecurringTaskRepositoryTest {

    private val env = TestEnv() // mardi 15 décembre 2026
    private val repo = env.repository
    private val monday = LocalDate.of(2026, 12, 14)
    private val sunday = LocalDate.of(2026, 12, 20)
    private val weeklySlot = Schedule.Slot(monday, sunday, Recurrence.EveryWeeks(1))

    @After fun tearDown() = env.close()

    private suspend fun between(from: LocalDate, to: LocalDate) = repo.observeBetween(from, to).first()
    private suspend fun week(start: LocalDate = monday) = between(start, start.plusDays(6))
    private suspend fun all() = between(DEMO_DAY.minusYears(2), DEMO_DAY.plusYears(2))

    @Test
    fun `tache hebdomadaire - occurrences sur un an`() = runBlocking {
        repo.createTask("Poubelles", Schedule.Fixed(DEMO_DAY, Recurrence.EveryWeeks(1)))
        val occ = all()
        assertEquals(53, occ.size)
        assertEquals(DEMO_DAY, occ.first().date)
        assertTrue(occ.all { it.date.dayOfWeek == DEMO_DAY.dayOfWeek && !it.isSlot })
    }

    @Test
    fun `creneau hebdomadaire lundi-dimanche - une occurrence par semaine couvrant la periode`() = runBlocking {
        repo.createTask("Balai", weeklySlot)
        val current = week().single()
        assertTrue(current.isSlot)
        assertEquals(monday, current.date)
        assertEquals(sunday, current.endDate)
        assertEquals(LocalDate.of(2026, 12, 21), week(monday.plusWeeks(1)).single().date)
        // Lecture par chevauchement : un mercredi seul trouve le créneau.
        assertEquals(1, between(monday.plusDays(2), monday.plusDays(2)).size)
    }

    @Test
    fun `planification invalide refusee`() = runBlocking<Unit> {
        assertFailsWith<IllegalArgumentException> {
            repo.createTask("Balai", Schedule.Slot(monday, monday.plusDays(7), Recurrence.EveryWeeks(1)))
        }
        assertTrue(all().isEmpty())
    }

    @Test
    fun `fixer puis retirer un jour dans le creneau`() = runBlocking {
        repo.createTask("Balai", weeklySlot)
        val id = week().single().occurrenceId
        val wednesday = monday.plusDays(2)

        repo.pinDay(id, wednesday)
        assertEquals(wednesday, week().single().pinnedDate)
        // La semaine suivante n'est pas concernée : le choix ne vaut que pour la période.
        assertNull(week(monday.plusWeeks(1)).single().pinnedDate)

        repo.pinDay(id, null)
        assertNull(week().single().pinnedDate)
    }

    @Test
    fun `jour fixe refuse hors creneau, dans le passe ou sur une date fixe`() = runBlocking {
        repo.createTask("Balai", weeklySlot)
        repo.createTask("Loyer", Schedule.Fixed(DEMO_DAY))
        val (slot, fixed) = week().sortedBy { it.taskId }
        repo.pinDay(slot.occurrenceId, monday) // hier
        repo.pinDay(slot.occurrenceId, sunday.plusDays(1))
        repo.pinDay(fixed.occurrenceId, DEMO_DAY)
        assertTrue(week().all { it.pinnedDate == null })
    }

    @Test
    fun `modifier - passe conserve, futur recalcule, nom change partout`() = runBlocking {
        // Créée la semaine précédente, faite, puis on avance au mardi 15.
        env.clock.date = LocalDate.of(2026, 12, 8)
        repo.createTask("Balai", Schedule.Slot(monday.minusWeeks(1), sunday.minusWeeks(1), Recurrence.EveryWeeks(1)))
        val past = week(monday.minusWeeks(1)).single()
        repo.markDone(past.occurrenceId)
        env.clock.date = DEMO_DAY

        val taskId = past.taskId
        repo.updateTask(
            taskId, "Balai cuisine",
            Schedule.Slot(monday.minusWeeks(1), sunday.minusWeeks(1), Recurrence.EveryWeeks(2)),
        )

        with(week(monday.minusWeeks(1)).single()) {
            assertEquals(past.occurrenceId, occurrenceId)
            assertEquals(OccurrenceStatus.DONE, status)
            assertEquals("Balai cuisine", taskName)
        }
        assertTrue(week().isEmpty(), "semaine en cours hors de la nouvelle récurrence")
        assertEquals(1, week(monday.plusWeeks(1)).size)
        assertTrue(week(monday.plusWeeks(2)).isEmpty())
    }

    @Test
    fun `modifier seulement le nom ne touche pas aux occurrences ni au jour fixe`() = runBlocking {
        repo.createTask("Balai", weeklySlot)
        val occ = week().single()
        repo.pinDay(occ.occurrenceId, DEMO_DAY.plusDays(1))
        repo.updateTask(occ.taskId, "Balai salon", weeklySlot)
        with(week().single()) {
            assertEquals(occ.occurrenceId, occurrenceId)
            assertEquals(DEMO_DAY.plusDays(1), pinnedDate)
            assertEquals("Balai salon", taskName)
        }
    }

    @Test
    fun `liste des taches et relecture pour modification`() = runBlocking {
        repo.createTask("Poubelles", Schedule.Fixed(DEMO_DAY, Recurrence.MonthlySameWeekday))
        repo.createTask("arroser", weeklySlot)
        val tasks = repo.observeTasks().first()
        assertEquals(listOf("arroser", "Poubelles"), tasks.map { it.name })
        assertEquals(weeklySlot, repo.task(tasks.first().id)?.schedule)
    }

    @Test
    fun `supprimer - futur efface, historique garde, gommette liberee`() = runBlocking {
        env.clock.date = LocalDate.of(2026, 12, 8)
        val first = repo.createTask("Balai", Schedule.Slot(monday.minusWeeks(1), sunday.minusWeeks(1), Recurrence.EveryWeeks(1)))
        val past = week(monday.minusWeeks(1)).single()
        repo.markDone(past.occurrenceId)
        env.clock.date = DEMO_DAY

        repo.deleteTask(past.taskId)

        assertEquals(OccurrenceStatus.DONE, week(monday.minusWeeks(1)).single().status)
        assertTrue(week().isEmpty())
        assertTrue(all().size == 1)
        assertTrue(repo.observeTasks().first().isEmpty())
        assertNull(repo.task(past.taskId))
        assertEquals(first.sticker, repo.createTask("Autre", Schedule.Fixed(DEMO_DAY)).sticker)
    }

    @Test
    fun `l'horizon d'un an se prolonge quand les jours passent`() = runBlocking {
        repo.createTask("Poubelles", Schedule.Fixed(DEMO_DAY, Recurrence.EveryWeeks(1)))
        val lastBefore = all().maxOf { it.date }
        env.clock.date = DEMO_DAY.plusWeeks(3)
        repo.extendHorizon()
        repo.extendHorizon() // idempotent
        val dates = all().map { it.date }
        assertEquals(lastBefore.plusWeeks(3), dates.max())
        assertEquals(dates.size, dates.toSet().size)
        assertTrue(dates.max() <= OccurrenceEngine.horizon(env.clock.date))
    }

    @Test
    fun `export JSON versionne avec taches et occurrences`() = runBlocking {
        repo.createTask("Balai", weeklySlot)
        repo.createTask("Loyer", Schedule.Fixed(DEMO_DAY))
        val slot = week().first { it.isSlot }
        repo.pinDay(slot.occurrenceId, DEMO_DAY)
        repo.markDone(slot.occurrenceId)

        val json = JSONObject(repo.exportJson("0.2.0"))
        assertEquals("hokori-export", json.getString("format"))
        assertEquals(com.idoz.taskmanager.data.BackupFormat.FORMAT_VERSION, json.getInt("formatVersion"))
        assertEquals("0.2.0", json.getString("appVersion"))
        val tasks = json.getJSONArray("tasks")
        assertEquals(2, tasks.length())
        with(tasks.getJSONObject(0)) {
            assertEquals("Balai", getString("name"))
            assertEquals("SLOT", getString("type"))
            assertEquals("2026-12-14", getString("start"))
            assertEquals("2026-12-20", getString("end"))
            assertEquals("WEEKS", getString("recurrence"))
            assertEquals(1, getInt("intervalWeeks"))
            assertEquals(StickerAllocator.order[0].shape.name, getJSONObject("sticker").getString("shape"))
        }
        assertTrue(tasks.getJSONObject(1).isNull("end"))
        val occurrences = json.getJSONArray("occurrences")
        assertEquals(all().size, occurrences.length())
        with(occurrences.getJSONObject(0)) {
            assertEquals("DONE", getString("status"))
            assertEquals("2026-12-15", getString("pinned"))
            assertTrue(!isNull("doneAt"))
        }
    }
}
