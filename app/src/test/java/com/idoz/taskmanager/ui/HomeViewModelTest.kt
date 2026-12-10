package com.idoz.taskmanager.ui

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.DEMO_DAY
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.ui.home.HomeUiState
import com.idoz.taskmanager.ui.home.HomeViewModel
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
        Dispatchers.resetMain()
        env.close()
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
}
