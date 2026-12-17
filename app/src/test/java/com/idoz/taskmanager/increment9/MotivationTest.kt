package com.idoz.taskmanager.increment9

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.DEMO_DAY
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.core.DayMoment
import com.idoz.taskmanager.core.Encouragements
import com.idoz.taskmanager.core.Greetings
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.core.StickerShape
import com.idoz.taskmanager.data.CategoryResult
import com.idoz.taskmanager.data.TaskRepository
import com.idoz.taskmanager.ui.home.HomeUiState
import com.idoz.taskmanager.ui.home.HomeViewModel
import com.idoz.taskmanager.ui.stats.StatsUiState
import com.idoz.taskmanager.ui.stats.StatsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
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
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Incrément 9 côté données et écrans : statistiques (US-53 à US-56), A/B des absences (US-54),
 * messages bienveillants (US-57, US-58), historique fictif des Outils de test.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class MotivationTest {

    private val env = TestEnv()

    /** Heure de réalisation = heure de l'app (l'environnement commun fige « maintenant » en 1970). */
    private val repo = TaskRepository(env.db, env.clock)

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() {
        Dispatchers.resetMain()
        env.close()
    }

    private fun stats(vm: StatsViewModel, predicate: (StatsUiState) -> Boolean) = runBlocking {
        withTimeout(5_000) { vm.state.first { it.loaded && predicate(it) } }
    }

    private fun home(vm: HomeViewModel, predicate: (HomeUiState) -> Boolean) = runBlocking {
        withTimeout(5_000) { vm.state.first { it.loaded && predicate(it) } }
    }

    private fun createAndDo(name: String, date: LocalDate = DEMO_DAY, categoryId: Long? = null) = runBlocking<Unit> {
        repo.createTask(name, Schedule.Fixed(date), categoryId = categoryId)
        val occ = repo.observeBetween(date, date).first().first { it.taskName == name }
        assertTrue(repo.markDone(occ.occurrenceId))
    }

    // ------------------------------------------------------------------ statistiques

    @Test
    fun `aucune tache faite, ecran a zero`() {
        val s = stats(StatsViewModel(repo)) { true }.summary!!
        assertEquals(0, s.total)
        assertEquals(8, s.weeks.size)
        assertNull(s.favoriteMoment)
        assertEquals(20, s.tasksBeforeMoment)
    }

    @Test
    fun `cocher une tache met a jour les compteurs, annuler les remet`() {
        val vm = StatsViewModel(repo)
        stats(vm) { it.summary!!.total == 0 }
        createAndDo("Balai")
        val s = stats(vm) { it.summary!!.total == 1 }.summary!!
        assertEquals(1, s.thisWeek)
        assertEquals(1, s.thisMonth)
        assertEquals(1, s.thisYear)
        assertEquals(1, s.weeks.last().done)
        assertEquals(listOf("Balai"), s.topTasks.map { it.name })
        val occ = runBlocking { repo.observeBetween(DEMO_DAY, DEMO_DAY).first().single() }
        runBlocking { repo.undoDone(occ.occurrenceId) }
        assertEquals(0, stats(vm) { it.summary!!.total == 0 }.summary!!.thisWeek)
    }

    @Test
    fun `une tache supprimee compte dans le total mais pas dans le top`() {
        createAndDo("Balai")
        createAndDo("Vitres")
        val vitres = runBlocking { repo.observeTasks().first().first { it.name == "Vitres" } }
        runBlocking { repo.deleteTask(vitres.id) }
        val s = stats(StatsViewModel(repo)) { it.summary!!.total == 2 }.summary!!
        assertEquals(listOf("Balai"), s.topTasks.map { it.name })
    }

    @Test
    fun `par categorie avec la forme de la categorie`() {
        val cuisine = runBlocking { assertIs<CategoryResult.Saved>(repo.createCategory("Cuisine", StickerShape.HEART)).category }
        createAndDo("Vaisselle", categoryId = cuisine.id)
        createAndDo("Courses")
        val s = stats(StatsViewModel(repo)) { it.summary!!.total == 2 }.summary!!
        assertEquals(listOf(cuisine, null), s.categories.map { it.category })
    }

    @Test
    fun `absences de la semaine dans les barres et bascule A B`() {
        runBlocking { repo.addAbsence("Lyon", DEMO_DAY.minusDays(1), DEMO_DAY) } // lundi et mardi
        val visible = MutableStateFlow(true)
        val vm = StatsViewModel(repo, visible)
        val a = stats(vm) { it.showAbsences }
        assertEquals(2, a.summary!!.weeks.last().absentDays)
        visible.value = false
        assertFalse(stats(vm) { !it.showAbsences }.showAbsences)
    }

    @Test
    fun `historique fictif - 60 taches faites et moment prefere`() = runBlocking<Unit> {
        val entries = com.idoz.taskmanager.core.HistorySample.generate(env.clock.now(), kotlin.random.Random(3))
        entries.groupBy { it.task }.forEach { (i, list) -> repo.addDoneHistory("T$i (test)", null, list.map { it.at }) }
        val s = stats(StatsViewModel(repo)) { it.summary!!.total == 60 }.summary!!
        assertNotNull(s.favoriteMoment)
        assertEquals(entries.count { it.at.toLocalDate() >= LocalDate.of(2026, 12, 14) }, s.thisWeek)
        // L'historique est fait : rien n'apparaît en retard ni en manquée.
        repo.refreshDay()
        assertTrue(repo.todayItems().isEmpty())
    }

    @Test
    fun `heure de realisation relue en heure de l app - moment prefere`() {
        env.clock.time = LocalTime.of(20, 15)
        repeat(20) { createAndDo("Tâche $it") }
        assertEquals(DayMoment.EVENING, stats(StatsViewModel(repo)) { it.summary!!.total == 20 }.summary!!.favoriteMoment)
    }

    // ------------------------------------------------------------------ messages

    @Test
    fun `accueil un mardi ordinaire, puis en retard`() {
        val vm = HomeViewModel(repo)
        val s = home(vm) { true }
        assertTrue(s.message in Greetings.DEFAULT.messages)
        // Date flexible d'hier non faite : décalée à aujourd'hui, donc en retard.
        runBlocking {
            env.clock.date = DEMO_DAY.minusDays(1)
            repo.createTask("Balai", Schedule.Fixed(DEMO_DAY.minusDays(1)))
            env.clock.date = DEMO_DAY
            repo.refreshDay()
        }
        vm.refreshToday()
        val late = home(vm) { it.todayItems.isNotEmpty() }
        assertTrue(late.message in Encouragements.LATE.messages, late.message)
    }

    @Test
    fun `accueil le lundi et au retour d absence`() {
        env.clock.date = LocalDate.of(2026, 12, 14) // lundi
        val vm = HomeViewModel(repo)
        assertTrue(home(vm) { true }.message in Encouragements.MONDAY.messages)
        runBlocking { repo.addAbsence("Lyon", LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 14)) }
        env.clock.date = DEMO_DAY
        vm.refreshToday()
        val back = home(vm) { it.today == DEMO_DAY }
        assertTrue(back.message in Encouragements.ABSENCE_RETURN.messages, back.message)
    }

    @Test
    fun `message apres une tache faite, different a chaque fois`() {
        val vm = HomeViewModel(repo)
        val first = vm.doneMessage("Balai")
        val second = vm.doneMessage("Balai")
        assertTrue(first.startsWith("« Balai » faite. "))
        assertTrue(first.removePrefix("« Balai » faite. ") in Encouragements.DONE)
        assertTrue(first != second)
    }
}
