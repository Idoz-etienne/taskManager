package com.idoz.taskmanager.ui

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.DEMO_DAY
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.ViewModels
import com.idoz.taskmanager.core.Recurrence
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.ui.tasks.TaskFilter
import com.idoz.taskmanager.ui.tasks.TaskListUiState
import com.idoz.taskmanager.ui.tasks.TaskListViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals

/** « Mes tâches » : recherche et filtres (US-08). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class TaskListViewModelTest {

    private val env = TestEnv()
    private val vms = ViewModels()
    private lateinit var vm: TaskListViewModel

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        runBlocking {
            env.repository.createTask("Ménage salon", Schedule.Slot(DEMO_DAY, DEMO_DAY.plusDays(2), Recurrence.EveryWeeks(1)))
            env.repository.createTask("Payer le loyer", Schedule.Fixed(DEMO_DAY, Recurrence.MonthlySameDate))
            env.repository.createTask("Rendez-vous dentiste", Schedule.Fixed(DEMO_DAY.plusDays(3)))
            env.repository.createTask("Vider le grenier", Schedule.Slot(DEMO_DAY, DEMO_DAY.plusDays(30)))
        }
        vm = vms.track(TaskListViewModel(env.repository))
    }

    @After fun tearDown() {
        vms.close(env)
    }

    private fun names(predicate: (TaskListUiState) -> Boolean = { true }) = runBlocking {
        withTimeout(5_000) { vm.state.first { it.loaded && predicate(it) } }.tasks.map { it.name }
    }

    @Test
    fun `toutes les taches triees par nom`() {
        assertEquals(listOf("Ménage salon", "Payer le loyer", "Rendez-vous dentiste", "Vider le grenier"), names())
    }

    @Test
    fun `filtres`() {
        vm.onFilterChange(TaskFilter.SLOTS)
        assertEquals(listOf("Ménage salon", "Vider le grenier"), names { it.filter == TaskFilter.SLOTS })
        vm.onFilterChange(TaskFilter.FIXED)
        assertEquals(listOf("Payer le loyer", "Rendez-vous dentiste"), names { it.filter == TaskFilter.FIXED })
        vm.onFilterChange(TaskFilter.ONE_OFF)
        assertEquals(listOf("Rendez-vous dentiste", "Vider le grenier"), names { it.filter == TaskFilter.ONE_OFF })
    }

    @Test
    fun `recherche insensible a la casse et aux accents, combinee au filtre`() {
        vm.onQueryChange("MENAGE")
        assertEquals(listOf("Ménage salon"), names { it.query == "MENAGE" })
        vm.onQueryChange("le")
        vm.onFilterChange(TaskFilter.SLOTS)
        assertEquals(listOf("Vider le grenier"), names { it.query == "le" && it.filter == TaskFilter.SLOTS })
    }

    @Test
    fun `aucun resultat mais des taches existent`() {
        vm.onQueryChange("zzz")
        val s = runBlocking { withTimeout(5_000) { vm.state.first { it.loaded && it.query == "zzz" } } }
        assertEquals(0, s.tasks.size)
        assertEquals(4, s.total)
    }
}
