package com.idoz.taskmanager.eclat

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.DEMO_DAY
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.core.DetailOutcome
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.data.TaskRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Écran Détail (palier 7) côté données : tout ce qui est réglé, rien de ce qui reste à faire. */
@RunWith(AndroidJUnit4::class)
class DetailRepositoryTest {

    private val env = TestEnv()
    private val repo = TaskRepository(env.db, env.clock)

    @After fun tearDown() = env.close()

    private suspend fun settled() = repo.observeSettled().first().associateBy { it.taskName }

    @Test
    fun `faite, manquee puis rattrapee, a faire`() = runBlocking<Unit> {
        repo.createTask("Balai", Schedule.Fixed(DEMO_DAY))
        repo.createTask("Poubelles", Schedule.Fixed(DEMO_DAY), firm = true)
        repo.createTask("Vitres", Schedule.Fixed(DEMO_DAY.plusDays(5)))
        val day = repo.observeBetween(DEMO_DAY, DEMO_DAY).first().associateBy { it.taskName }
        repo.markDone(day.getValue("Balai").occurrenceId)
        env.clock.date = DEMO_DAY.plusDays(1)
        repo.refreshDay()

        val before = settled()
        assertEquals(setOf("Balai", "Poubelles"), before.keys)
        assertEquals(DetailOutcome.DONE, before.getValue("Balai").outcome)
        assertNotNull(before.getValue("Balai").doneAt)
        assertEquals(DetailOutcome.MISSED, before.getValue("Poubelles").outcome)
        assertEquals(DEMO_DAY, before.getValue("Poubelles").day)
        assertNull(before.getValue("Poubelles").doneAt)

        assertTrue(repo.catchUp(day.getValue("Poubelles").occurrenceId))
        val after = settled().getValue("Poubelles")
        assertEquals(DetailOutcome.CAUGHT_UP, after.outcome)
        assertEquals(DEMO_DAY.plusDays(1), after.day, "compte au jour du rattrapage")
    }
}
