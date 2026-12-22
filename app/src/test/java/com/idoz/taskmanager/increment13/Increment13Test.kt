package com.idoz.taskmanager.increment13

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.DEMO_DAY
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.ViewModels
import com.idoz.taskmanager.core.EclatBackground
import com.idoz.taskmanager.core.EclatLook
import com.idoz.taskmanager.core.FixedClock
import com.idoz.taskmanager.core.Planner
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.data.BackupFormat
import com.idoz.taskmanager.data.ImportParse
import com.idoz.taskmanager.data.UserSettings
import com.idoz.taskmanager.data.TaskRepository
import com.idoz.taskmanager.ui.eclat.EclatUiState
import com.idoz.taskmanager.ui.eclat.EclatViewModel
import com.idoz.taskmanager.ui.settings.levelLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/**
 * Incrément 13 côté app : prénom limité à 20 caractères (FIN-03), fond du bas de l'accueil au
 * palier 5 (ECL-11), sauvegarde format 5 avec le fond, niveau d'éclat inchangé ; créneau fait
 * dessiné le jour où il a été fait (CRE-03, 0.13.1).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class Increment13Test {

    private val env = TestEnv()
    private val vms = ViewModels()
    private val prefs = ApplicationProvider.getApplicationContext<Context>()
        .getSharedPreferences("test_inc13", Context.MODE_PRIVATE).also { it.edit().clear().commit() }
    private val settings = UserSettings(prefs)
    private val count = MutableStateFlow(0)

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() {
        vms.close(env)
    }

    private fun EclatViewModel.await(p: (EclatUiState) -> Boolean) = runBlocking {
        withTimeout(5_000) { state.first(p) }
    }

    @Test
    fun `CRE-03 jour de realisation lu avec l'occurrence, une gommette le jour fait`() = runBlocking {
        val clock = FixedClock(DEMO_DAY)
        val repo = TaskRepository(env.db, clock)
        repo.createTask("Balai", Schedule.Slot(DEMO_DAY, DEMO_DAY.plusDays(6)))
        clock.date = DEMO_DAY.plusDays(2)
        val todo = repo.observeBetween(DEMO_DAY, DEMO_DAY.plusDays(6)).first().single()
        assertNull(todo.doneDay)
        repo.markDone(todo.occurrenceId)
        val done = repo.observeBetween(DEMO_DAY, DEMO_DAY.plusDays(6)).first().single()
        assertEquals(DEMO_DAY.plusDays(2), done.doneDay)
        val week = Planner.days((0L..6L).map { DEMO_DAY.plusDays(it) }, clock.today(), listOf(done))
        assertEquals(listOf(DEMO_DAY.plusDays(2)), week.filter { it.stickers.isNotEmpty() }.map { it.date })
        // Finitions 1.1.0 : le dialogue du jour ne montre plus le créneau fait que le jour fait.
        assertEquals(listOf(DEMO_DAY.plusDays(2)), week.filter { it.entries.isNotEmpty() }.map { it.date })
    }

    @Test
    fun `FIN-03 prenom coupe a 20 caracteres`() {
        assertEquals(20, UserSettings.MAX_FIRST_NAME)
        settings.setFirstName("Marie-Charlotte-Eugénie de la Tour")
        assertEquals(20, settings.firstName.value.length)
        assertEquals("Marie-Charlotte-Eugé", settings.firstName.value)
    }

    @Test
    fun `ECL-11 fond collines par defaut, choix garde au redemarrage`() {
        assertEquals(EclatBackground.HILLS, settings.background.value)
        settings.setBackground(EclatBackground.STICKERS)
        assertEquals(EclatBackground.STICKERS, UserSettings(prefs).background.value)
    }

    @Test
    fun `ECL-11 fond choisi applique seulement a partir du palier 5`() {
        settings.setBackground(EclatBackground.STICKERS)
        val vm = vms.track(EclatViewModel(settings, count))
        settings.setEclatForced(4)
        assertEquals(EclatBackground.HILLS, vm.await { it.forced == 4 }.theme.background)
        settings.setEclatForced(5)
        val p5 = vm.await { it.forced == 5 }
        assertEquals(EclatBackground.STICKERS, p5.theme.background)
        vm.setBackground(EclatBackground.HILLS)
        assertEquals(EclatBackground.HILLS, vm.await { it.theme.background == EclatBackground.HILLS }.theme.background)
        settings.setEclatForced(null)
    }

    @Test
    fun `ECL-12 le palier 5 garde le niveau d'eclat 4`() {
        assertEquals("Éclat 4 · 16 badges", levelLabel(ApplicationProvider.getApplicationContext(), EclatLook(5), 16))
        assertEquals("Éclat 4 · 21 badges", levelLabel(ApplicationProvider.getApplicationContext(), EclatLook(6), 21))
    }

    @Test
    fun `sauvegarde v5 - fond exporte et reimporte, v4 sans fond = collines, prenom trop long coupe`() {
        val repo = TaskRepository(env.db, FixedClock(DEMO_DAY), badgeRandom = Random(1))
        settings.setFirstName("Camille")
        settings.setBackground(EclatBackground.STICKERS)
        val json = runBlocking { repo.exportJson("0.13.0", settings.preferences()) }
        val root = JSONObject(json)
        assertEquals(BackupFormat.FORMAT_VERSION, root.getInt("formatVersion"))
        val eclat = root.getJSONObject("preferences").getJSONObject("eclat")
        assertEquals("STICKERS", eclat.getString("background"))
        val parsed = assertIs<ImportParse.Valid>(BackupFormat.parse(json)).data.preferences
        assertEquals(EclatBackground.STICKERS, parsed?.background)

        // Sauvegarde de la 0.12.0 (format 4, sans fond) : collines.
        eclat.remove("background")
        root.put("formatVersion", 4)
        root.getJSONObject("preferences").put("firstName", "Marie-Charlotte-Eugénie de la Tour")
        val old = assertIs<ImportParse.Valid>(BackupFormat.parse(root.toString())).data.preferences
        assertEquals(EclatBackground.HILLS, old?.background)
        val other = UserSettings(
            ApplicationProvider.getApplicationContext<Context>()
                .getSharedPreferences("test_inc13_other", Context.MODE_PRIVATE).also { it.edit().clear().commit() },
        )
        other.restore(old!!)
        assertEquals("Marie-Charlotte-Eugé", other.firstName.value)

        // Fond inconnu : sauvegarde refusée.
        eclat.put("background", "MER")
        root.put("formatVersion", 5)
        assertIs<ImportParse.Invalid>(BackupFormat.parse(root.toString()))
    }
}
