package com.idoz.taskmanager.ui

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.ViewModels
import com.idoz.taskmanager.core.Absence
import com.idoz.taskmanager.core.AbsenceRules
import com.idoz.taskmanager.core.ConflictOption
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.ui.absences.AbsenceForm
import com.idoz.taskmanager.ui.absences.AbsenceSaved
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
import kotlin.test.assertFalse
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

    private fun AbsencesViewModel.awaitForm(p: (AbsenceForm) -> Boolean) = runBlocking {
        withTimeout(5_000) { form.first { p(it) } }
    }

    private fun absence() = runBlocking { repo.observeAbsences().first() }.single()

    private fun awaitAbsence(p: (Absence) -> Boolean) = runBlocking {
        withTimeout(5_000) { repo.observeAbsences().first { l -> l.singleOrNull()?.let(p) == true } }.single()
    }

    /** « Lyon », du 18 au 20, ouverte en modification. */
    private fun editLyon(vm: AbsencesViewModel) {
        runBlocking { repo.addAbsence("Lyon", day(18), day(20)) }
        vm.startEdit(absence())
    }

    private fun ConflictsViewModel.await(p: (ConflictsUiState) -> Boolean) = runBlocking {
        withTimeout(5_000) { state.first { it.loaded && p(it) } }
    }

    @Test
    fun `ajouter une absence - listee avec ses dates, la page se ferme`() {
        val vm = vms.track(AbsencesViewModel(repo))
        vm.startNew()
        assertFalse(vm.form.value.dirty)
        vm.onNameChange("Lyon")
        assertTrue(vm.form.value.dirty)
        vm.onDayTap(day(18))
        assertTrue(vm.form.value.pickingEnd)
        vm.onDayTap(day(20))
        vm.save()
        assertFalse(vm.awaitForm { it.finished }.openConflicts)
        val s = vm.await { it.shown.isNotEmpty() }
        assertEquals("Lyon", s.shown.single().absence.name)
        assertEquals(day(18), s.shown.single().absence.start)
        assertEquals(day(20), s.shown.single().absence.end)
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
        vm.startNew(day(10), day(12))
        vm.save()
        assertEquals(AbsenceRules.Error.IN_THE_PAST, vm.form.value.error)
        assertFalse(vm.form.value.finished)
        assertTrue(runBlocking { repo.observeAbsences().first() }.isEmpty())
    }

    @Test
    fun `une nouvelle absence qui cree des conflits ouvre l ecran des conflits`() {
        runBlocking { repo.createTask("Relevé", Schedule.Fixed(day(22)), firm = true) }
        val vm = vms.track(AbsencesViewModel(repo))
        vm.startNew(day(21), day(27))
        vm.save()
        assertTrue(vm.awaitForm { it.finished }.openConflicts)
        assertEquals(1, vm.await { it.shown.isNotEmpty() && it.shown.single().conflicts == 1 }.shown.single().conflicts)
    }

    @Test
    fun `modifier - le nom est enregistre a la fermeture du clavier, annulable`() {
        val vm = vms.track(AbsencesViewModel(repo, dateSaveDelayMs = 0))
        editLyon(vm)
        vm.onNameChange("Nantes")
        assertEquals("Lyon", absence().name) // pas pendant la saisie
        vm.commitName()
        awaitAbsence { it.name == "Nantes" }
        assertEquals(AbsenceSaved.NAME, vm.awaitForm { it.undo != null }.undo?.what)
        vm.undo()
        awaitAbsence { it.name == "Lyon" }
        assertEquals("Lyon", vm.form.value.name)
        assertNull(vm.form.value.undo)
    }

    @Test
    fun `modifier - nom trop long refuse, l ancien reste`() {
        val vm = vms.track(AbsencesViewModel(repo))
        editLyon(vm)
        vm.onNameChange("x".repeat(AbsenceRules.MAX_NAME_LENGTH + 1))
        vm.commitName()
        assertEquals(AbsenceRules.Error.NAME_TOO_LONG, vm.awaitForm { it.error != null }.error)
        assertEquals("Lyon", absence().name)
    }

    @Test
    fun `modifier - dates enregistrees des que la plage est complete, annulables`() {
        val vm = vms.track(AbsencesViewModel(repo, dateSaveDelayMs = 60_000))
        editLyon(vm)
        vm.onDayTap(day(22))
        assertEquals(day(18), absence().start) // dernier jour attendu
        vm.onDayTap(day(24))
        awaitAbsence { it.start == day(22) && it.end == day(24) }
        assertEquals(AbsenceSaved.DATES, vm.awaitForm { it.undo != null }.undo?.what)
        vm.undo()
        awaitAbsence { it.start == day(18) && it.end == day(20) }
        assertEquals(day(18) to day(20), vm.form.value.let { it.start to it.end })
    }

    @Test
    fun `modifier - un seul jour touche est enregistre apres le delai`() {
        val vm = vms.track(AbsencesViewModel(repo, dateSaveDelayMs = 0))
        editLyon(vm)
        vm.onDayTap(day(22))
        awaitAbsence { it.start == day(22) && it.end == day(22) }
    }

    @Test
    fun `modifier - retour enregistre ce qui est en attente et ouvre les conflits crees`() {
        runBlocking { repo.createTask("Relevé", Schedule.Fixed(day(23)), firm = true) }
        val vm = vms.track(AbsencesViewModel(repo, dateSaveDelayMs = 60_000))
        editLyon(vm)
        vm.onNameChange("Nantes")
        vm.onDayTap(day(23))
        vm.leave()
        assertTrue(vm.awaitForm { it.finished }.openConflicts)
        assertEquals("Nantes", absence().name)
        assertEquals(day(23) to day(23), absence().let { it.start to it.end })
    }

    @Test
    fun `modifier - retour sans rien changer ferme la page, sans conflit`() {
        val vm = vms.track(AbsencesViewModel(repo))
        editLyon(vm)
        assertFalse(vm.form.value.dirty)
        vm.leave()
        assertFalse(vm.awaitForm { it.finished }.openConflicts)
        assertEquals("Lyon", absence().name)
    }

    @Test
    fun `supprimer une absence depuis sa page`() {
        val vm = vms.track(AbsencesViewModel(repo))
        editLyon(vm)
        vm.delete()
        vm.awaitForm { it.finished }
        assertTrue(runBlocking { repo.observeAbsences().first() }.isEmpty())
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
