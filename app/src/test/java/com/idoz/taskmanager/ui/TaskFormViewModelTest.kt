package com.idoz.taskmanager.ui

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.DEMO_DAY
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.core.DatePick
import com.idoz.taskmanager.core.MonthMode
import com.idoz.taskmanager.core.Recurrence
import com.idoz.taskmanager.core.Repetition
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.core.TaskRules
import com.idoz.taskmanager.ui.create.CreateTaskUiState
import com.idoz.taskmanager.ui.create.CreateTaskViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Formulaire de tâche : récurrence et créneau (US-03, US-04), modification et suppression (US-09, US-10). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class TaskFormViewModelTest {

    private val env = TestEnv()
    private lateinit var vm: CreateTaskViewModel
    private val monday = LocalDate.of(2026, 12, 14)

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        vm = CreateTaskViewModel(env.repository)
    }

    @After fun tearDown() {
        Dispatchers.resetMain()
        env.close()
    }

    private fun await(predicate: (CreateTaskUiState) -> Boolean) = runBlocking {
        withTimeout(5_000) { vm.state.first(predicate) }
    }

    private fun tasks() = runBlocking { env.repository.observeTasks().first() }

    @Test
    fun `inc10 - deux jours touches font un creneau`() {
        vm.onDayTap(monday.plusDays(7))
        vm.onDayTap(monday.plusDays(13))
        with(vm.state.value) {
            assertTrue(isSlot)
            assertEquals(Schedule.Slot(monday.plusDays(7), monday.plusDays(13)), schedule())
        }
    }

    @Test
    fun `creer un creneau hebdomadaire`() {
        vm.onNameChange("Balai")
        vm.onDayTap(DEMO_DAY)
        vm.onDayTap(monday.plusDays(6))
        vm.onRepetitionChange(Repetition.WEEKS)
        vm.save()
        await { it.finished }
        assertEquals(Schedule.Slot(DEMO_DAY, monday.plusDays(6), Recurrence.EveryWeeks(1)), tasks().single().schedule)
    }

    @Test
    fun `date flexible par defaut, date ferme sur demande (US-05)`() {
        assertFalse(vm.state.value.firm)
        vm.onNameChange("Loyer")
        vm.onDayTap(DEMO_DAY)
        vm.onFirmChange(true)
        vm.save()
        await { it.finished }
        assertTrue(tasks().single().firm)
    }

    @Test
    fun `date ferme ignoree pour un creneau`() {
        vm.onNameChange("Balai")
        vm.onDayTap(DEMO_DAY)
        vm.onFirmChange(true)
        vm.onDayTap(DEMO_DAY.plusDays(2))
        vm.save()
        await { it.finished }
        assertFalse(tasks().single().firm)
    }

    @Test
    fun `modifier - date ferme pre-remplie`() {
        val id = runBlocking {
            env.repository.createTask("Loyer", Schedule.Fixed(DEMO_DAY), firm = true)
            env.repository.observeTasks().first().single().id
        }
        vm.startEdit(id)
        assertTrue(await { it.editingId == id && !it.saving }.firm)
        vm.onFirmChange(false)
        vm.save()
        await { it.finished }
        assertFalse(tasks().single().firm)
    }

    @Test
    fun `inc10 - compteur de semaines de 1 (chaque semaine) a 52`() {
        vm.onDayTap(DEMO_DAY)
        vm.onRepetitionChange(Repetition.WEEKS)
        assertEquals(Recurrence.EveryWeeks(1), vm.state.value.schedule()?.recurrence)
        vm.onWeeksChange(0)
        assertEquals(1, vm.state.value.weeks)
        vm.onWeeksChange(99)
        assertEquals(TaskRules.MAX_WEEKS, vm.state.value.weeks)
        assertEquals(Recurrence.EveryWeeks(52), vm.state.value.schedule()?.recurrence)
    }

    @Test
    fun `creneau trop long pour la recurrence - enregistrement bloque`() {
        vm.onNameChange("Balai")
        vm.onDayTap(DEMO_DAY)
        vm.onDayTap(DEMO_DAY.plusDays(9)) // 10 jours
        vm.onRepetitionChange(Repetition.WEEKS)
        with(vm.state.value) {
            assertEquals(TaskRules.ScheduleError.SLOT_TOO_LONG, scheduleError)
            assertEquals(2, minWeeks)
            assertFalse(canSave)
        }
        vm.save()
        assertFalse(vm.state.value.finished)
        assertTrue(tasks().isEmpty())
        vm.onWeeksChange(2)
        assertTrue(vm.state.value.canSave)
        vm.onRepetitionChange(Repetition.MONTH)
        assertTrue(vm.state.value.canSave)
    }

    @Test
    fun `modifier - formulaire pre-rempli puis enregistrement`() {
        runBlocking {
            env.repository.createTask("Poubelles", Schedule.Fixed(DEMO_DAY, Recurrence.EveryWeeks(3)))
        }
        val id = tasks().single().id
        vm.startEdit(id)
        with(await { it.editingId == id && !it.saving }) {
            assertTrue(isEditing)
            assertEquals("Poubelles", name)
            assertEquals(Repetition.WEEKS, repetition)
            assertEquals(3, weeks)
            assertEquals(DatePick(DEMO_DAY), pick)
        }
        vm.onNameChange("Sortir les poubelles")
        vm.onRepetitionChange(Repetition.MONTH)
        vm.onMonthModeChange(MonthMode.SAME_WEEKDAY)
        vm.save()
        await { it.finished }
        with(tasks().single()) {
            assertEquals("Sortir les poubelles", name)
            assertEquals(Schedule.Fixed(DEMO_DAY, Recurrence.MonthlySameWeekday), schedule)
        }
        assertNull(vm.state.value.saved, "pas de nouvelle gommette en modification")
    }

    @Test
    fun `supprimer depuis le formulaire`() {
        runBlocking { env.repository.createTask("Balai", Schedule.Fixed(DEMO_DAY)) }
        vm.startEdit(tasks().single().id)
        await { it.isEditing && !it.saving }
        vm.delete()
        await { it.finished }
        assertTrue(tasks().isEmpty())
    }

    @Test
    fun `modifier une tache inconnue ferme le formulaire`() {
        vm.startEdit(404)
        await { it.finished }
    }
}
