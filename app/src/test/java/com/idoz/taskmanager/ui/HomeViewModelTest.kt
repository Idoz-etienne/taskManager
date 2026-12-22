package com.idoz.taskmanager.ui

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.DEMO_DAY
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.data.TaskRepository
import com.idoz.taskmanager.ui.home.HomeUiState
import com.idoz.taskmanager.ui.home.HomeViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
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
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class HomeViewModelTest {

    private val env = TestEnv()
    private lateinit var vm: HomeViewModel

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        vm = HomeViewModel(env.repository)
    }

    @After fun tearDown() {
        // Arrêter les collectes de la vue avant de rendre Dispatchers.Main : sinon une émission de
        // Room qui reprend sur Main pendant resetMain fait échouer le test (« used concurrently »).
        // Attendre aussi la fin du travail en cours : après une coche, le calcul des badges continue
        // alors que l'état attendu est déjà arrivé ; il ne doit ni reprendre sur Main pendant
        // resetMain, ni trouver la base fermée (instabilité vue sur la PR 34).
        runBlocking { withTimeout(10_000) { vm.viewModelScope.coroutineContext.job.cancelAndJoin() } }
        env.close()
        Dispatchers.resetMain()
    }

    private fun awaitState(predicate: (HomeUiState) -> Boolean): HomeUiState = runBlocking {
        withTimeout(5_000) { vm.state.first { it.loaded && predicate(it) } }
    }

    @Test
    fun `semaine du lundi au dimanche contenant aujourd'hui`() {
        val s = awaitState { true }
        assertEquals(LocalDate.of(2026, 12, 14), s.weekStart)
        assertEquals(7, s.days.size)
        assertTrue(s.days[1].isToday)
        assertTrue(s.todayItems.isEmpty())
    }

    @Test
    fun `une tache du jour apparait dans la semaine et dans la liste du jour`() {
        runBlocking { env.repository.createOneOffTask("Payer le loyer", DEMO_DAY) }
        val s = awaitState { it.todayItems.isNotEmpty() }
        assertEquals(listOf("Payer le loyer"), s.todayItems.map { it.taskName })
        assertEquals(listOf("Payer le loyer"), s.days[1].entries.map { it.taskName })
    }

    @Test
    fun `une tache d'un autre jour est dans la semaine mais pas dans la liste du jour`() {
        runBlocking { env.repository.createOneOffTask("Balai", DEMO_DAY.plusDays(2)) }
        val s = awaitState { it.days[3].entries.isNotEmpty() }
        assertTrue(s.todayItems.isEmpty())
    }

    @Test
    fun `swipe = faite, quitte la liste, gommette verte, annuler la remet`() {
        runBlocking { env.repository.createOneOffTask("Payer le loyer", DEMO_DAY) }
        val id = awaitState { it.todayItems.isNotEmpty() }.todayItems.single().occurrenceId

        vm.markDone(id)
        val done = awaitState { it.todayItems.isEmpty() }
        assertEquals(OccurrenceStatus.DONE, done.days[1].entries.single().status)

        vm.undoDone(id)
        val back = awaitState { it.todayItems.isNotEmpty() }
        assertEquals(OccurrenceStatus.TODO, back.days[1].entries.single().status)
    }

    /** 1.9.0 : « Tout est fait » seulement quand la dernière tâche prévue est faite ; annuler la retire. */
    @Test
    fun `tout est fait - apres la derniere coche, avec les taches faites aujourd'hui`() {
        // Heure de réalisation au jour de la démo (l'horloge de TestEnv répond 1970).
        val repo = TaskRepository(env.db, env.clock)
        runBlocking {
            repo.createOneOffTask("Payer le loyer", DEMO_DAY)
            repo.createOneOffTask("Arroser", DEMO_DAY)
        }
        val (first, second) = awaitState { it.todayItems.size == 2 }.todayItems.map { it.occurrenceId }
        runBlocking { repo.markDone(first) }
        assertEquals(false, awaitState { it.todayItems.size == 1 }.allDone)
        runBlocking { repo.markDone(second) }
        val done = awaitState { it.allDone && it.doneToday.size == 2 }
        assertTrue(done.todayItems.isEmpty())
        assertTrue(done.doneToday.all { it.doneDay == DEMO_DAY && it.doneAt != null })
        runBlocking { repo.undoDone(second) }
        awaitState { !it.allDone && it.todayItems.size == 1 && it.doneToday.size == 1 }
    }

    @Test
    fun `navigation semaine precedente, suivante et retour a aujourd'hui`() {
        vm.nextWeek()
        val next = awaitState { it.weekStart == LocalDate.of(2026, 12, 21) }
        assertTrue(next.days.none { it.isToday })
        vm.previousWeek(); vm.previousWeek()
        val previous = awaitState { it.weekStart == LocalDate.of(2026, 12, 7) }
        assertTrue(previous.days.none { it.isToday })
        vm.backToToday()
        assertTrue(awaitState { it.weekStart == LocalDate.of(2026, 12, 14) }.days[1].isToday)
    }

    @Test
    fun `la liste du jour suit le changement de date au retour dans l'app`() {
        runBlocking { env.repository.createOneOffTask("Lundi suivant", LocalDate.of(2026, 12, 21)) }
        awaitState { true }
        env.clock.date = LocalDate.of(2026, 12, 21)
        vm.refreshToday()
        // La date et la semaine changent ensemble : aucun état intermédiaire n'est publié.
        val s = awaitState { it.today == LocalDate.of(2026, 12, 21) }
        assertEquals(LocalDate.of(2026, 12, 21), s.weekStart)
        assertEquals(listOf("Lundi suivant"), awaitState { it.todayItems.isNotEmpty() }.todayItems.map { it.taskName })
    }

    @Test
    fun `changement de date sans deplacer une autre semaine consultee`() {
        vm.nextWeek(); vm.nextWeek()
        awaitState { it.weekStart == LocalDate.of(2026, 12, 28) }
        env.clock.date = DEMO_DAY.plusDays(1)
        vm.refreshToday()
        assertEquals(LocalDate.of(2026, 12, 28), awaitState { it.today == DEMO_DAY.plusDays(1) }.weekStart)
    }

    @Test
    fun `changement de jour - date flexible decalee en tete de liste, fantome sur la veille (US-19, US-20)`() {
        runBlocking { env.repository.createOneOffTask("Arroser", DEMO_DAY) }
        awaitState { it.todayItems.isNotEmpty() }
        env.clock.date = DEMO_DAY.plusDays(1)
        vm.onTick()
        val s = awaitState { it.today == DEMO_DAY.plusDays(1) && it.todayItems.isNotEmpty() }
        assertEquals(1, s.todayItems.single().shifts)
        assertEquals(listOf("Arroser"), s.days[1].ghosts.map { it.taskName })
        assertEquals(listOf("Arroser"), s.days[2].entries.map { it.taskName })
    }

    @Test
    fun `creneau d'une semaine passee en retard - affiche sur aujourd'hui (US-22)`() {
        runBlocking {
            env.clock.date = LocalDate.of(2026, 12, 7)
            env.repository.createTask("Vitres", com.idoz.taskmanager.core.Schedule.Slot(LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 9)))
            env.clock.date = DEMO_DAY
        }
        vm.refreshToday()
        val s = awaitState { it.todayItems.isNotEmpty() }
        assertEquals(listOf("Vitres"), s.todayItems.map { it.taskName })
        assertEquals(listOf("Vitres"), s.days[1].entries.map { it.taskName })
        assertTrue(s.days.filter { !it.isToday }.all { it.entries.isEmpty() })
    }

    @Test
    fun `onTick sans changement de jour ne fait rien`() {
        val before = awaitState { true }
        vm.onTick()
        assertEquals(before.today, vm.state.value.today)
    }
}
