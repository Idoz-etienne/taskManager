package com.idoz.taskmanager.ui

import androidx.lifecycle.viewModelScope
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
import kotlinx.coroutines.cancel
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
        vm = CreateTaskViewModel(env.repository, dateSaveDelayMs = 0)
    }

    @After fun tearDown() {
        vm.viewModelScope.cancel() // sauvegardes automatiques en cours : avant de fermer la base
        env.close()
        Dispatchers.resetMain()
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

    private fun awaitTask(predicate: (com.idoz.taskmanager.core.Task) -> Boolean) = runBlocking {
        withTimeout(5_000) { env.repository.observeTasks().first { list -> list.singleOrNull()?.let(predicate) == true } }.single()
    }

    private fun editPoubelles(): Long {
        runBlocking { env.repository.createTask("Poubelles", Schedule.Fixed(DEMO_DAY, Recurrence.EveryWeeks(3))) }
        val id = tasks().single().id
        vm.startEdit(id)
        await { it.editingId == id && !it.saving }
        return id
    }

    @Test
    fun `1-3-0 - modification enregistree a chaque changement, nom a la fermeture du clavier`() {
        editPoubelles()
        vm.onNameChange("Sortir les poubelles")
        vm.onRepetitionChange(Repetition.MONTH)
        // Le nom tapé n'est pas encore enregistré ; la répétition, si.
        awaitTask { it.schedule.recurrence == Recurrence.MonthlySameDate && it.name == "Poubelles" }
        assertEquals(com.idoz.taskmanager.ui.create.SavedWhat.REPETITION, await { it.undo != null }.undo?.what)
        vm.commitName()
        awaitTask { it.name == "Sortir les poubelles" }
        vm.onMonthModeChange(MonthMode.SAME_WEEKDAY)
        awaitTask { it.schedule == Schedule.Fixed(DEMO_DAY, Recurrence.MonthlySameWeekday) && it.name == "Sortir les poubelles" }
        assertFalse(vm.state.value.finished, "l'écran reste ouvert")
    }

    @Test
    fun `1-3-0 - Annuler remet le reglage d'avant`() {
        editPoubelles()
        vm.onWeeksChange(4)
        vm.onWeeksChange(5)
        awaitTask { it.schedule.recurrence == Recurrence.EveryWeeks(5) }
        await { it.undo != null }
        vm.undo()
        // Deux changements de suite du même réglage : « Annuler » revient avant le premier.
        awaitTask { it.schedule.recurrence == Recurrence.EveryWeeks(3) }
        assertEquals(3, vm.state.value.weeks)
        assertNull(vm.state.value.undo)
    }

    /** « Annuler » touché pendant qu'un second changement s'enregistre : tout revient, sans nouvelle barre. */
    @Test
    fun `1-3-0 - Annuler pendant un enregistrement`() {
        editPoubelles()
        vm.onWeeksChange(4)
        await { it.undo != null }
        vm.onWeeksChange(5)
        vm.undo()
        awaitTask { it.schedule.recurrence == Recurrence.EveryWeeks(3) }
        runBlocking { kotlinx.coroutines.delay(200) }
        assertEquals(Recurrence.EveryWeeks(3), tasks().single().schedule.recurrence)
        assertEquals(3, vm.state.value.weeks)
        assertNull(vm.state.value.undo)
    }

    @Test
    fun `1-3-0 - reglage invalide ou nom vide non enregistres`() {
        editPoubelles()
        vm.onNameChange("  ")
        vm.commitName()
        assertEquals(TaskRules.NameError.EMPTY, vm.state.value.nameError)
        vm.onClearDates() // plus de date : rien n'est enregistré
        vm.onFirmChange(true)
        runBlocking { kotlinx.coroutines.delay(200) }
        with(tasks().single()) {
            assertEquals("Poubelles", name)
            assertEquals(Schedule.Fixed(DEMO_DAY, Recurrence.EveryWeeks(3)), schedule)
            assertFalse(firm)
        }
        // Une nouvelle date valable : enregistrée avec l'ancien nom, et la date ferme demandée.
        vm.onDayTap(DEMO_DAY.plusDays(1))
        awaitTask { it.schedule.start == DEMO_DAY.plusDays(1) && it.firm && it.name == "Poubelles" }
    }

    @Test
    fun `F5 - activite - pause enregistree seulement avec sa date, saison au toucher des mois`() {
        editPoubelles()
        assertTrue(vm.state.value.canHaveActivity)
        vm.onActivityModeChange(com.idoz.taskmanager.ui.create.ActivityMode.PAUSE)
        assertNull(vm.state.value.activity) // pas de date de reprise : rien d'enregistré
        runBlocking { kotlinx.coroutines.delay(200) }
        assertEquals(com.idoz.taskmanager.core.Activity.ALWAYS, tasks().single().activity)
        val resume = DEMO_DAY.plusDays(20)
        vm.onResumeChange(resume)
        awaitTask { it.activity.resumeOn == resume }
        assertEquals(com.idoz.taskmanager.ui.create.SavedWhat.ACTIVITY, await { it.undo != null }.undo?.what)

        vm.onActivityModeChange(com.idoz.taskmanager.ui.create.ActivityMode.SEASON)
        vm.onSeasonMonthToggle(java.time.Month.APRIL)
        vm.onSeasonMonthToggle(java.time.Month.MAY)
        awaitTask { it.activity == com.idoz.taskmanager.core.Activity(seasonMonths = setOf(java.time.Month.APRIL, java.time.Month.MAY)) }
        // Série de changements du même bloc sans que la barre ait disparu : « Annuler » revient avant le premier.
        vm.undo()
        awaitTask { it.activity == com.idoz.taskmanager.core.Activity.ALWAYS }
        assertEquals(com.idoz.taskmanager.ui.create.ActivityMode.ALWAYS, vm.state.value.activityMode)
    }

    @Test
    fun `saison ou pause retiree - le creneau reste un creneau, avec les memes periodes`() {
        val rhythms = listOf(
            Recurrence.EveryWeeks(1), Recurrence.EveryWeeks(4), Recurrence.MonthlySameDate, Recurrence.MonthlySameWeekday,
        )
        rhythms.forEachIndexed { i, rhythm ->
            val slot = Schedule.Slot(monday, monday.plusDays(6), rhythm)
            runBlocking { env.repository.createTask("Créneau $i", slot) }
            val id = tasks().single { it.name == "Créneau $i" }.id
            fun task() = tasks().single { it.id == id }
            fun periods() = runBlocking {
                env.repository.observeBetween(DEMO_DAY.minusYears(1), DEMO_DAY.plusYears(2)).first()
                    .filter { it.taskId == id }.map { Triple(it.date, it.endDate, it.isSlot) }
            }
            fun open() {
                vm.startEdit(id)
                await { it.editingId == id && !it.saving }
            }
            fun awaitActivity(expected: com.idoz.taskmanager.core.Activity) = runBlocking {
                withTimeout(5_000) { env.repository.observeTasks().first { l -> l.single { it.id == id }.activity == expected } }
            }
            val before = periods()
            val june = com.idoz.taskmanager.core.Activity(seasonMonths = setOf(java.time.Month.JUNE))
            val always = com.idoz.taskmanager.core.Activity.ALWAYS

            // Saison posée, formulaire quitté puis rouvert, « Toute l'année ».
            open()
            vm.onActivityModeChange(com.idoz.taskmanager.ui.create.ActivityMode.SEASON)
            vm.onSeasonMonthToggle(java.time.Month.JUNE)
            awaitActivity(june)
            assertEquals(slot, task().schedule, "saison posée, $rhythm")
            open()
            assertTrue(vm.state.value.isSlot, "formulaire rouvert, $rhythm")
            vm.onActivityModeChange(com.idoz.taskmanager.ui.create.ActivityMode.ALWAYS)
            awaitActivity(always)
            assertEquals(slot, task().schedule, "saison retirée, $rhythm")
            assertEquals(before, periods(), "saison retirée, $rhythm")

            // Saison posée puis retirée par « Annuler ».
            open()
            vm.onActivityModeChange(com.idoz.taskmanager.ui.create.ActivityMode.SEASON)
            vm.onSeasonMonthToggle(java.time.Month.JUNE)
            awaitActivity(june)
            await { it.undo != null }
            vm.undo()
            awaitActivity(always)
            assertEquals(slot, task().schedule, "saison annulée, $rhythm")
            assertEquals(before, periods(), "saison annulée, $rhythm")

            // Pause posée puis retirée.
            open()
            vm.onActivityModeChange(com.idoz.taskmanager.ui.create.ActivityMode.PAUSE)
            vm.onResumeChange(DEMO_DAY.plusDays(60))
            awaitActivity(com.idoz.taskmanager.core.Activity(resumeOn = DEMO_DAY.plusDays(60)))
            open()
            vm.onActivityModeChange(com.idoz.taskmanager.ui.create.ActivityMode.ALWAYS)
            awaitActivity(always)
            assertEquals(slot, task().schedule, "pause retirée, $rhythm")
            assertEquals(before, periods(), "pause retirée, $rhythm")
        }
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
        // save() reste possible en modification (l'écran ne l'appelle plus depuis la 1.3.0).
        vm.onNameChange("Sortir les poubelles")
        vm.save()
        await { it.finished }
        with(tasks().single()) {
            assertEquals("Sortir les poubelles", name)
            assertEquals(Schedule.Fixed(DEMO_DAY, Recurrence.EveryWeeks(3)), schedule)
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
