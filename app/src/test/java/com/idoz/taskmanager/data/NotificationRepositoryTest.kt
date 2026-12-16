package com.idoz.taskmanager.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.DEMO_DAY
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.core.OccurrenceView
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.core.ShiftNotice
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Incrément 4 côté données : décalages à notifier, « Déjà faite », liste du rappel (US-23, US-25). */
@RunWith(AndroidJUnit4::class)
class NotificationRepositoryTest {

    private val shifted = mutableListOf<ShiftNotice>()
    private val settled = mutableListOf<Long>()
    private val env = TestEnv(
        events = object : OccurrenceEvents {
            override fun onShifted(notices: List<ShiftNotice>) {
                shifted += notices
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

    private suspend fun single(name: String) = all().single { it.taskName == name }

    private suspend fun openOn(n: Int) {
        env.clock.date = day(n)
        repo.refreshDay()
    }

    @Test
    fun `un decalage est signale avec la nouvelle date`() = runBlocking {
        repo.createTask("Arroser", Schedule.Fixed(DEMO_DAY))
        openOn(16)
        val notice = shifted.single()
        assertEquals("Arroser", notice.taskName)
        assertEquals(DEMO_DAY, notice.originalDate)
        assertEquals(day(16), notice.newDate)
        assertEquals(single("Arroser").occurrenceId, notice.occurrenceId)
        assertFalse(notice.isLast)
    }

    @Test
    fun `deuxieme decalage signale comme le dernier, rien le jour ou elle est manquee`() = runBlocking {
        repo.createTask("Arroser", Schedule.Fixed(DEMO_DAY))
        openOn(16)
        openOn(17)
        assertEquals(listOf(1, 2), shifted.map { it.shifts })
        assertTrue(shifted.last().isLast)
        openOn(18)
        assertEquals(2, shifted.size)
    }

    @Test
    fun `date ferme et creneau ne sont jamais signales`() = runBlocking {
        repo.createTask("Loyer", Schedule.Fixed(DEMO_DAY), firm = true)
        repo.createTask("Balai", Schedule.Slot(day(14), DEMO_DAY))
        openOn(16)
        assertTrue(shifted.isEmpty())
    }

    @Test
    fun `rattrapage - un seul avis par occurrence, rien si elle est deja manquee`() = runBlocking {
        repo.createTask("Arroser", Schedule.Fixed(DEMO_DAY))
        repo.createTask("Vieux papiers", Schedule.Fixed(day(10)))
        openOn(17)
        assertEquals(listOf("Arroser"), shifted.map { it.taskName })
        assertEquals(2, shifted.single().shifts)
    }

    @Test
    fun `deja faite - faite a la date d'origine, plus de fantome`() = runBlocking {
        repo.createTask("Arroser", Schedule.Fixed(DEMO_DAY))
        openOn(17)
        val id = single("Arroser").occurrenceId
        assertTrue(repo.markDoneAtOrigin(id))
        val occ = single("Arroser")
        assertEquals(OccurrenceStatus.DONE, occ.status)
        assertEquals(DEMO_DAY, occ.date)
        assertEquals(0, occ.shifts)
        assertTrue(occ.ghostDates.isEmpty())
        assertEquals(listOf(id), settled)
        assertTrue(repo.todayItems().isEmpty())
    }

    @Test
    fun `deja faite une seconde fois - sans effet`() = runBlocking {
        repo.createTask("Arroser", Schedule.Fixed(DEMO_DAY))
        openOn(16)
        val id = single("Arroser").occurrenceId
        assertTrue(repo.markDoneAtOrigin(id))
        assertFalse(repo.markDoneAtOrigin(id))
    }

    @Test
    fun `cocher dans l'app retire l'avis de decalage`() = runBlocking {
        repo.createTask("Arroser", Schedule.Fixed(DEMO_DAY))
        openOn(16)
        val id = single("Arroser").occurrenceId
        repo.markDone(id)
        assertEquals(listOf(id), settled)
    }

    @Test
    fun `liste du rappel - taches du jour, decalees et creneaux en retard`() = runBlocking {
        repo.createTask("Arroser", Schedule.Fixed(DEMO_DAY))
        repo.createTask("Balai", Schedule.Slot(day(14), DEMO_DAY))
        repo.createTask("Loyer", Schedule.Fixed(day(16)))
        repo.createTask("Plus tard", Schedule.Fixed(day(20)))
        openOn(16)
        assertEquals(setOf("Arroser", "Balai", "Loyer"), repo.todayItems().map { it.taskName }.toSet())
    }

    @Test
    fun `liste du rappel vide un jour sans tache`() = runBlocking {
        repo.createTask("Plus tard", Schedule.Fixed(day(20)))
        assertTrue(repo.todayItems().isEmpty())
    }
}
