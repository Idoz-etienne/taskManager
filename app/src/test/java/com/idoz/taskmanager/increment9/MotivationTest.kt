package com.idoz.taskmanager.increment9

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.DEMO_DAY
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.ViewModels
import com.idoz.taskmanager.core.DayMoment
import com.idoz.taskmanager.core.Encouragements
import com.idoz.taskmanager.core.Greetings
import com.idoz.taskmanager.core.HistorySample
import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.data.InMemoryReturnGreetingStore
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
    private val vms = ViewModels()

    /** Heure de réalisation = heure de l'app (l'environnement commun fige « maintenant » en 1970). */
    private val repo = TaskRepository(env.db, env.clock)

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() {
        vms.close(env)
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
        val s = stats(vms.track(StatsViewModel(repo))) { true }.summary!!
        assertEquals(0, s.total)
        assertEquals(8, s.weeks.size)
        assertNull(s.favoriteMoment)
        assertEquals(20, s.tasksBeforeMoment)
    }

    @Test
    fun `cocher une tache met a jour les compteurs, annuler les remet`() {
        val vm = vms.track(StatsViewModel(repo))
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
        val s = stats(vms.track(StatsViewModel(repo))) { it.summary!!.total == 2 }.summary!!
        assertEquals(listOf("Balai"), s.topTasks.map { it.name })
    }

    @Test
    fun `par categorie avec la forme de la categorie`() {
        val cuisine = runBlocking { assertIs<CategoryResult.Saved>(repo.createCategory("Cuisine", StickerShape.HEART)).category }
        createAndDo("Vaisselle", categoryId = cuisine.id)
        createAndDo("Courses")
        val s = stats(vms.track(StatsViewModel(repo))) { it.summary!!.total == 2 }.summary!!
        assertEquals(listOf(cuisine, null), s.categories.map { it.category })
    }

    @Test
    fun `absences de la semaine dans les barres (variante A gardee)`() {
        runBlocking { repo.addAbsence("Lyon", DEMO_DAY.minusDays(1), DEMO_DAY) } // lundi et mardi
        val a = stats(vms.track(StatsViewModel(repo))) { true }
        assertEquals(2, a.summary!!.weeks.last().absentDays)
    }

    @Test
    fun `inc10 - historique fictif a 100 taches - seules les 70 faites comptent, 5 en retard aujourd hui`() = runBlocking<Unit> {
        val entries = HistorySample.generate(env.clock.now(), kotlin.random.Random(3))
        entries.groupBy { it.task }.forEach { (i, list) -> repo.addHistory("T$i (test)", null, list) }
        val s = stats(vms.track(StatsViewModel(repo))) { it.summary!!.total == 70 }.summary!!
        assertNotNull(s.favoriteMoment)
        val done = entries.filter { it.status == OccurrenceStatus.DONE }
        assertEquals(done.count { it.date >= LocalDate.of(2026, 12, 14) }, s.thisWeek)
        repo.refreshDay()
        val today = repo.todayItems()
        assertEquals(5, today.size)
        assertTrue(today.all { it.shifts in 1..2 }, "en retard = décalées, avec fantômes")
        // Les décalées faites gardent leurs fantômes (jours quittés).
        val shiftedDone = repo.observeBetween(LocalDate.of(2026, 10, 1), DEMO_DAY).first()
            .filter { it.status == OccurrenceStatus.DONE && it.shifts > 0 }
        assertEquals(done.count { it.shifts > 0 }, shiftedDone.size)
    }

    @Test
    fun `heure de realisation relue en heure de l app - moment prefere`() {
        env.clock.time = LocalTime.of(20, 15)
        repeat(20) { createAndDo("Tâche $it") }
        assertEquals(DayMoment.EVENING, stats(vms.track(StatsViewModel(repo))) { it.summary!!.total == 20 }.summary!!.favoriteMoment)
    }

    // ------------------------------------------------------------------ messages

    @Test
    fun `accueil un mardi ordinaire, puis en retard`() {
        val vm = vms.track(HomeViewModel(repo))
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
        val vm = vms.track(HomeViewModel(repo))
        assertTrue(home(vm) { true }.message in Encouragements.MONDAY.messages)
        runBlocking { repo.addAbsence("Lyon", LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 14)) }
        env.clock.date = DEMO_DAY
        vm.refreshToday()
        val back = home(vm) { it.today == DEMO_DAY }
        assertTrue(back.message in Encouragements.ABSENCE_RETURN.messages, back.message)
    }

    @Test
    fun `inc10 - retour d absence salue a la 1re ouverture, meme 6 jours apres, puis plus le lendemain`() {
        val store = InMemoryReturnGreetingStore()
        env.clock.date = LocalDate.of(2026, 12, 1)
        runBlocking { repo.addAbsence("Lyon", LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 9)) }
        assertFalse(home(vms.track(HomeViewModel(repo, returnGreetings = store))) { true }.message in Encouragements.ABSENCE_RETURN.messages)
        env.clock.date = DEMO_DAY // mardi 15, 6 jours après la fin
        val back = home(vms.track(HomeViewModel(repo, returnGreetings = store))) { it.today == DEMO_DAY }
        assertTrue(back.message in Encouragements.ABSENCE_RETURN.messages, back.message)
        // Rouverte le même jour : toujours le message de retour.
        assertTrue(home(vms.track(HomeViewModel(repo, returnGreetings = store))) { true }.message in Encouragements.ABSENCE_RETURN.messages)
        env.clock.date = DEMO_DAY.plusDays(1)
        val next = home(vms.track(HomeViewModel(repo, returnGreetings = store))) { it.today == DEMO_DAY.plusDays(1) }
        assertFalse(next.message in Encouragements.ABSENCE_RETURN.messages, next.message)
    }

    @Test
    fun `inc10 - le lundi passe avant le retard`() {
        runBlocking {
            env.clock.date = LocalDate.of(2026, 12, 13)
            repo.createTask("Balai", Schedule.Fixed(LocalDate.of(2026, 12, 13)))
            env.clock.date = LocalDate.of(2026, 12, 14) // lundi : le balai d'hier est décalé, en retard
            repo.refreshDay()
        }
        val s = home(vms.track(HomeViewModel(repo))) { it.todayItems.isNotEmpty() }
        assertTrue(s.message in Encouragements.MONDAY.messages, s.message)
    }

    @Test
    fun `message apres une tache faite, different a chaque fois`() {
        val vm = vms.track(HomeViewModel(repo))
        val first = vm.doneMessage("Balai")
        val second = vm.doneMessage("Balai")
        assertTrue(first.startsWith("« Balai » faite. "))
        assertTrue(first.removePrefix("« Balai » faite. ") in Encouragements.DONE)
        assertTrue(first != second)
        // Inc.10 : tiré au hasard (graine fixée ici), général, sans le nom de la tâche.
        val seeded = vms.track(HomeViewModel(repo, random = kotlin.random.Random(1)))
        val messages = List(30) { seeded.doneMessage("Vitres").removePrefix("« Vitres » faite. ") }
        assertTrue(messages.none { "Vitres" in it })
        assertTrue(messages.zipWithNext().none { (x, y) -> x == y })
        assertTrue(messages.toSet().size > 3)
    }
}
