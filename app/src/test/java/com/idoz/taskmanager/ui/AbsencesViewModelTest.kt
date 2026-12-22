package com.idoz.taskmanager.ui

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.ViewModels
import com.idoz.taskmanager.core.AbsenceRules
import com.idoz.taskmanager.core.ConflictOption
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.ui.absences.AbsencesUiState
import com.idoz.taskmanager.ui.absences.AbsencesViewModel
import com.idoz.taskmanager.ui.conflicts.ConflictsUiState
import com.idoz.taskmanager.ui.conflicts.ConflictsViewModel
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
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Écrans Absences (US-26), Conflits à arbitrer (US-31) et formulaire de tâche (US-06, plage). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class AbsencesViewModelTest {

    private val env = TestEnv() // mardi 15 décembre 2026
    private val vms = ViewModels()
    private val repo = env.repository

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() {
        vms.close(env)
    }

    private fun day(n: Int) = LocalDate.of(2026, 12, n)

    private fun AbsencesViewModel.await(p: (AbsencesUiState) -> Boolean) = runBlocking {
        withTimeout(5_000) { state.first { it.loaded && p(it) } }
    }

    private fun ConflictsViewModel.await(p: (ConflictsUiState) -> Boolean) = runBlocking {
        withTimeout(5_000) { state.first { it.loaded && p(it) } }
    }

    @Test
    fun `ajouter une absence - listee avec ses dates, formulaire remis a zero`() {
        val vm = vms.track(AbsencesViewModel(repo))
        vm.onNameChange("Lyon")
        vm.onRangeChange(day(18), day(20))
        vm.save()
        val s = vm.await { it.shown.isNotEmpty() }
        assertEquals("Lyon", s.shown.single().absence.name)
        assertEquals(day(18), s.shown.single().absence.start)
        assertEquals(day(20), s.shown.single().absence.end)
        // Formulaire remis à zéro une fois l'enregistrement terminé.
        runBlocking { withTimeout(5_000) { vm.saving.first { !it } } }
        assertEquals("", vm.form.value.name)
        assertEquals(0, vm.conflictsCreated.value)
    }

    @Test
    fun `absence lointaine - rangee dans plus tard`() {
        runBlocking { repo.addAbsence("Été", LocalDate.of(2027, 7, 1), LocalDate.of(2027, 7, 15)) }
        val s = vms.track(AbsencesViewModel(repo)).await { it.later.isNotEmpty() }
        assertTrue(s.shown.isEmpty())
    }

    @Test
    fun `dates invalides - erreur, rien n est enregistre`() {
        val vm = vms.track(AbsencesViewModel(repo))
        vm.onRangeChange(day(10), day(12))
        vm.save()
        assertEquals(AbsenceRules.Error.IN_THE_PAST, vm.form.value.error)
        assertTrue(runBlocking { repo.observeAbsences().first() }.isEmpty())
    }

    @Test
    fun `une absence qui cree des conflits le signale (ouverture de l ecran des conflits)`() {
        runBlocking { repo.createTask("Relevé", Schedule.Fixed(day(22)), firm = true) }
        val vm = vms.track(AbsencesViewModel(repo))
        vm.onRangeChange(day(21), day(27))
        vm.save()
        runBlocking { withTimeout(5_000) { vm.conflictsCreated.first { it == 1 } } }
        assertEquals(1, vm.await { it.shown.isNotEmpty() && it.shown.single().conflicts == 1 }.shown.single().conflicts)
    }

    @Test
    fun `modifier puis supprimer une absence`() {
        val vm = vms.track(AbsencesViewModel(repo))
        vm.onRangeChange(day(18), day(20))
        vm.save()
        val absence = vm.await { it.shown.isNotEmpty() }.shown.single().absence
        runBlocking { withTimeout(5_000) { vm.saving.first { !it } } }
        vm.startEdit(absence)
        assertEquals(absence.id, vm.form.value.editingId)
        vm.onNameChange("Nantes")
        vm.save()
        assertEquals("Nantes", vm.await { it.shown.singleOrNull()?.absence?.name == "Nantes" }.shown.single().absence.name)
        vm.delete(absence.id)
        assertTrue(vm.await { it.shown.isEmpty() }.shown.isEmpty())
    }

    @Test
    fun `conflits - choix par defaut coche, option grisee expliquee, tout valider`() {
        runBlocking {
            repo.createTask("Relevé", Schedule.Fixed(day(22)), firm = true)
            repo.createTask("Poubelles", Schedule.Fixed(day(14), com.idoz.taskmanager.core.Recurrence.EveryWeeks(1)), firm = true)
            repo.addAbsence("Vacances", day(21), day(27))
        }
        val vm = vms.track(ConflictsViewModel(repo))
        val s = vm.await { it.rows.size == 2 }
        val byName = s.rows.associateBy { it.item.occurrence.taskName }
        assertEquals(ConflictOption.BEFORE, byName.getValue("Relevé").selected)
        assertEquals(ConflictOption.CANCEL, byName.getValue("Poubelles").selected)

        val poubelles = byName.getValue("Poubelles").item.occurrence.occurrenceId
        vm.pick(poubelles, ConflictOption.AFTER) // grisée
        val explained = vm.await { it.explained != null }
        assertEquals(poubelles to ConflictOption.AFTER, explained.explained)
        assertEquals(ConflictOption.CANCEL, explained.rows.first { it.item.occurrence.occurrenceId == poubelles }.selected)

        val releve = byName.getValue("Relevé").item.occurrence.occurrenceId
        vm.pick(releve, ConflictOption.MISS)
        assertEquals(ConflictOption.MISS, vm.await { r -> r.rows.any { it.selected == ConflictOption.MISS } }.rows.first { it.item.occurrence.occurrenceId == releve }.selected)
        assertNull(vm.state.value.explained)

        vm.validate()
        assertTrue(vm.await { it.finished }.finished)
        assertEquals(0, runBlocking { repo.observePendingCount().first() })
    }

    @Test
    fun `formulaire de tache - hors domicile et periode choisie sur le calendrier`() {
        val vm = vms.track(CreateTaskViewModel(repo))
        vm.onNameChange("Plantes")
        vm.onDayTap(day(18))
        vm.onDayTap(day(20))
        vm.onAwayOkChange(true)
        assertEquals(Schedule.Slot(day(18), day(20)), vm.state.value.schedule())
        vm.save()
        runBlocking { withTimeout(5_000) { vm.state.first { it.finished } } }
        val task = runBlocking { repo.observeTasks().first() }.single()
        assertTrue(task.awayOk)
        vm.startEdit(task.id)
        assertTrue(runBlocking { withTimeout(5_000) { vm.state.first { it.editingId == task.id && !it.saving } } }.awayOk)
    }
}
