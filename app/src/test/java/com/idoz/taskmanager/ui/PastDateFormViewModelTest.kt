package com.idoz.taskmanager.ui

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.DEMO_DAY
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.core.Recurrence
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.core.TaskRules
import com.idoz.taskmanager.ui.create.CreateTaskUiState
import com.idoz.taskmanager.ui.create.CreateTaskViewModel
import com.idoz.taskmanager.ui.create.ScheduleKind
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
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Formulaire de tâche : pas de date passée à la création ni en modification, sans casser une
 * tâche ancienne dont on ne change pas les dates. Aujourd'hui : mardi 15 décembre 2026.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class PastDateFormViewModelTest {

    private val env = TestEnv()
    private lateinit var vm: CreateTaskViewModel
    private val today = DEMO_DAY
    private val past = TaskRules.ScheduleError.IN_THE_PAST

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

    /** Tâche créée il y a 14 jours (horloge reculée), puis retour à aujourd'hui. */
    private fun oldTask(name: String, schedule: Schedule): Long = runBlocking {
        env.clock.date = today.minusDays(14)
        env.repository.createTask(name, schedule)
        env.clock.date = today
        env.repository.observeTasks().first().single { it.name == name }.id
    }

    @Test
    fun `creation - date passee refusee, enregistrement bloque`() {
        vm.onNameChange("Loyer")
        vm.onDateChange(today.minusDays(1))
        assertEquals(past, vm.state.value.scheduleError)
        vm.save()
        assertFalse(vm.state.value.finished)
        assertTrue(tasks().isEmpty())
        vm.onDateChange(today)
        assertNull(vm.state.value.scheduleError)
    }

    @Test
    fun `creation - creneau de la semaine en cours permis, creneau termine refuse`() {
        vm.onNameChange("Balai")
        vm.onKindChange(ScheduleKind.SLOT) // lundi 14 → dimanche 20 : lundi passé, mais créneau en cours
        assertNull(vm.state.value.scheduleError)
        vm.onRangeChange(today.minusDays(8), today.minusDays(2))
        assertEquals(past, vm.state.value.scheduleError)
        vm.save()
        assertTrue(tasks().isEmpty())
    }

    @Test
    fun `creneau puis date fixe - le lundi passe redevient aujourd'hui`() {
        vm.onKindChange(ScheduleKind.SLOT)
        assertEquals(today.minusDays(1), vm.state.value.date)
        vm.onKindChange(ScheduleKind.FIXED)
        assertEquals(today, vm.state.value.date)
        assertNull(vm.state.value.scheduleError)
    }

    @Test
    fun `formulaire pre-rempli sur une periode passee - date du jour proposee`() {
        vm.reset(today.minusDays(8))
        assertEquals(today, vm.state.value.date)
        vm.reset(today.plusDays(6))
        assertEquals(today.plusDays(6), vm.state.value.date)
    }

    @Test
    fun `modification - tache ancienne renommee sans toucher a sa date`() {
        val start = today.minusDays(14)
        val id = oldTask("Poubelles", Schedule.Fixed(start, Recurrence.EveryWeeks(1)))
        vm.startEdit(id)
        with(await { it.editingId == id && !it.saving }) {
            assertEquals(start, date)
            assertEquals(start, allowedPastDate)
            assertNull(scheduleError)
        }
        vm.onNameChange("Sortir les poubelles")
        vm.save()
        await { it.finished }
        with(tasks().single()) {
            assertEquals("Sortir les poubelles", name)
            assertEquals(Schedule.Fixed(start, Recurrence.EveryWeeks(1)), schedule)
        }
    }

    @Test
    fun `modification - creneau ancien conserve, autre date passee refusee`() {
        val id = oldTask("Balai", Schedule.Slot(today.minusDays(15), today.minusDays(9), Recurrence.EveryWeeks(1)))
        vm.startEdit(id)
        assertNull(await { it.editingId == id && !it.saving }.scheduleError)
        vm.onRangeChange(today.minusDays(15), today.minusDays(10))
        assertEquals(past, vm.state.value.scheduleError)
        vm.save()
        assertFalse(vm.state.value.finished)
        vm.onRangeChange(today, today.plusDays(6))
        assertNull(vm.state.value.scheduleError)
    }

    @Test
    fun `modification - date ancienne changee pour une autre date passee refusee`() {
        val start = today.minusDays(14)
        val id = oldTask("Vitres", Schedule.Fixed(start, Recurrence.EveryWeeks(4)))
        vm.startEdit(id)
        await { it.editingId == id && !it.saving }
        vm.onDateChange(start.plusDays(1))
        assertEquals(past, vm.state.value.scheduleError)
        vm.onDateChange(start) // retour à la date d'origine : permis
        assertNull(vm.state.value.scheduleError)
        // Passer en créneau : semaine en cours (pas la semaine passée de la date d'origine).
        vm.onKindChange(ScheduleKind.SLOT)
        assertEquals(today.minusDays(1), vm.state.value.date)
        assertNull(vm.state.value.scheduleError)
    }
}
