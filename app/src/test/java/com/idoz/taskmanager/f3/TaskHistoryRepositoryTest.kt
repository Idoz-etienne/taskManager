package com.idoz.taskmanager.f3

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.DEMO_DAY
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.core.Recurrence
import com.idoz.taskmanager.core.Schedule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** F3 côté données : historique d'une tâche (réalisations seulement, tâche supprimée = rien). */
@RunWith(AndroidJUnit4::class)
class TaskHistoryRepositoryTest {

    private val env = TestEnv()
    // Heure réelle de l'horloge (TestEnv fixe `now` en 1970) : la réalisation tombe le 15 déc.
    private val repo = com.idoz.taskmanager.data.TaskRepository(env.db, env.clock)

    @After fun tearDown() = env.close()

    @Test
    fun `historique - realisations de la tache seulement, perdu a la suppression`() = runBlocking<Unit> {
        repo.createTask("Plantes", Schedule.Fixed(DEMO_DAY, Recurrence.EveryWeeks(1)))
        repo.createTask("Balai", Schedule.Fixed(DEMO_DAY, Recurrence.EveryWeeks(1)))
        val (plantes, balai) = repo.observeTasks().first().sortedBy { it.name == "Balai" }
        val occ = repo.observeBetween(DEMO_DAY, DEMO_DAY).first()
        occ.forEach { repo.markDone(it.occurrenceId) }

        val view = assertNotNull(repo.observeTaskHistory(plantes.id).first())
        assertEquals("Plantes", view.task.name)
        assertEquals(1, view.history.total)
        assertEquals(1, view.history.months.last().done)
        assertEquals(DEMO_DAY, view.history.entries.single().day)

        repo.deleteTask(balai.id)
        assertNull(repo.observeTaskHistory(balai.id).first())
    }
}
