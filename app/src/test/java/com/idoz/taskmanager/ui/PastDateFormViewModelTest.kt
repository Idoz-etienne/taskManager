package com.idoz.taskmanager.ui

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.DEMO_DAY
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.ViewModels
import com.idoz.taskmanager.core.DatePick
import com.idoz.taskmanager.core.Recurrence
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.core.TaskRules
import com.idoz.taskmanager.ui.create.CreateTaskUiState
import com.idoz.taskmanager.ui.create.CreateTaskViewModel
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
import java.time.LocalDate
import java.time.YearMonth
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
    private val vms = ViewModels()
    private lateinit var vm: CreateTaskViewModel
    private val today = DEMO_DAY
    private val past = TaskRules.ScheduleError.IN_THE_PAST

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        vm = vms.track(CreateTaskViewModel(env.repository))
    }

    @After fun tearDown() {
        vms.close(env)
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
    fun `inc10 - creation - date seule passee refusee, creneau en cours permis`() {
        vm.onNameChange("Loyer")
        vm.onDayTap(today.minusDays(1))
        assertTrue(vm.state.value.isFixed)
        assertEquals(past, vm.state.value.scheduleError)
        assertFalse(vm.state.value.canSave)
        vm.save()
        assertFalse(vm.state.value.finished)
        assertTrue(tasks().isEmpty())
        vm.onDayTap(today.plusDays(2)) // créneau commencé hier : permis (règle gardée le 17 déc.)
        assertNull(vm.state.value.scheduleError)
        assertTrue(vm.state.value.canSave)
        vm.save()
        await { it.finished }
        assertEquals(Schedule.Slot(today.minusDays(1), today.plusDays(2)), tasks().single().schedule)
    }

    @Test
    fun `inc10 - creation - jour d un mois passe ignore, creneau termine refuse`() {
        vm.onDayTap(today.withDayOfMonth(1).minusDays(1)) // 30 novembre : ignoré
        assertFalse(vm.state.value.hasDate)
        vm.onDayTap(today.minusDays(5))
        vm.onDayTap(today.minusDays(1))
        assertTrue(vm.state.value.isSlot)
        assertEquals(past, vm.state.value.scheduleError)
        assertFalse(vm.state.value.canSave)
    }

    @Test
    fun `inc10 - formulaire neuf sans date, calendrier sur le mois de la periode affichee`() {
        vm.reset(today.minusDays(40)) // période passée : mois du jour
        assertEquals(YearMonth.from(today), vm.state.value.month)
        assertFalse(vm.state.value.hasDate)
        vm.reset(LocalDate.of(2027, 2, 3))
        assertEquals(YearMonth.of(2027, 2), vm.state.value.month)
        assertFalse(vm.state.value.hasDate)
    }

    @Test
    fun `modification - tache ancienne renommee sans toucher a sa date`() {
        val start = today.minusDays(14)
        val id = oldTask("Poubelles", Schedule.Fixed(start, Recurrence.EveryWeeks(1)))
        vm.startEdit(id)
        with(await { it.editingId == id && !it.saving }) {
            assertEquals(DatePick(start), pick)
            assertEquals(setOf(start), allowedPast)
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
        val start = today.minusDays(15)
        val end = today.minusDays(9)
        val id = oldTask("Balai", Schedule.Slot(start, end, Recurrence.EveryWeeks(1)))
        vm.startEdit(id)
        assertNull(await { it.editingId == id && !it.saving }.scheduleError)
        vm.onDayTap(start) // 3e toucher : nouvelle sélection sur la date d'origine (permise)
        vm.onDayTap(today.minusDays(10)) // créneau déjà terminé : refusé
        assertEquals(past, vm.state.value.scheduleError)
        vm.onDayTap(start) // nouvelle sélection
        vm.onDayTap(end) // retour au créneau d'origine
        assertNull(vm.state.value.scheduleError)
        vm.onDayTap(today)
        vm.onDayTap(today.plusDays(6))
        assertNull(vm.state.value.scheduleError)
    }

    @Test
    fun `modification - date ancienne remplacee par une date a venir`() {
        val start = today.minusDays(14)
        val id = oldTask("Vitres", Schedule.Fixed(start, Recurrence.EveryWeeks(4)))
        vm.startEdit(id)
        await { it.editingId == id && !it.saving }
        vm.onDayTap(start) // désélection
        assertFalse(vm.state.value.hasDate)
        vm.onDayTap(start.plusDays(1)) // autre date seule passée : refusée
        assertEquals(past, vm.state.value.scheduleError)
        vm.onDayTap(start.plusDays(1)) // désélection
        assertFalse(vm.state.value.hasDate)
        vm.onDayTap(today.plusDays(2))
        assertNull(vm.state.value.scheduleError)
        vm.save()
        await { it.finished }
        assertEquals(Schedule.Fixed(today.plusDays(2), Recurrence.EveryWeeks(4)), tasks().single().schedule)
    }
}
