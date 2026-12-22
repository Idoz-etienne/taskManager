package com.idoz.taskmanager.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.DEMO_DAY
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.ViewModels
import com.idoz.taskmanager.core.DateSpan
import com.idoz.taskmanager.core.Greetings
import com.idoz.taskmanager.core.PeriodKind
import com.idoz.taskmanager.core.Recurrence
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.core.Sticker
import com.idoz.taskmanager.core.StickerColor
import com.idoz.taskmanager.core.StickerShape
import com.idoz.taskmanager.data.UserSettings
import com.idoz.taskmanager.ui.absences.AbsencesViewModel
import com.idoz.taskmanager.ui.backup.BackupUiState
import com.idoz.taskmanager.ui.backup.BackupViewModel
import com.idoz.taskmanager.ui.backup.ImportResult
import com.idoz.taskmanager.ui.create.CreateTaskViewModel
import com.idoz.taskmanager.ui.home.HomeUiState
import com.idoz.taskmanager.ui.home.HomeViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.time.LocalDate
import java.time.YearMonth
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Incrément 6 côté écrans : vue mois (US-16), accueil (US-17), choix de gommette (US-07),
 * bouton + pré-rempli (US-18), import (US-35). Aujourd'hui : mardi 15 décembre 2026.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class ComfortViewModelTest {

    private val env = TestEnv()
    private val vms = ViewModels()
    private val repo = env.repository

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() {
        vms.close(env)
    }

    private fun day(n: Int) = LocalDate.of(2026, 12, n)

    private fun HomeViewModel.await(p: (HomeUiState) -> Boolean) = runBlocking {
        withTimeout(5_000) { state.first { it.loaded && p(it) } }
    }

    // ------------------------------------------------------------------ US-16 vue mois

    @Test
    fun `bascule en vue mois - grille de 5 semaines, gommettes et retour en semaine`() {
        runBlocking { repo.createTask("Loyer", Schedule.Fixed(day(18), Recurrence.MonthlySameDate)) }
        val vm = vms.track(HomeViewModel(repo))
        vm.await { it.view == PeriodKind.WEEK }
        vm.showView(PeriodKind.MONTH)
        val month = vm.await { it.view == PeriodKind.MONTH }
        assertEquals(YearMonth.of(2026, 12), month.month)
        assertEquals(35, month.days.size)
        assertEquals(LocalDate.of(2026, 11, 30), month.days.first().date)
        assertEquals(listOf("Loyer"), month.days.first { it.date == day(18) }.entries.map { it.taskName })
        assertTrue(month.showsToday)

        vm.next() // janvier 2027 : le loyer du 18, aujourd'hui hors période
        val jan = vm.await { it.month == YearMonth.of(2027, 1) }
        assertFalse(jan.showsToday)
        assertEquals(listOf("Loyer"), jan.days.first { it.date == LocalDate.of(2027, 1, 18) }.entries.map { it.taskName })
        // La liste du jour reste celle d'aujourd'hui.
        assertEquals(DEMO_DAY, jan.today)

        vm.showView(PeriodKind.WEEK) // mois sans aujourd'hui : 1ʳᵉ semaine du mois
        val week = vm.await { it.view == PeriodKind.WEEK }
        assertEquals(day(28), week.weekStart)
        vm.backToToday()
        assertEquals(day(14), vm.await { it.weekStart == day(14) }.weekStart)
    }

    @Test
    fun `vue mois depuis une semaine lointaine - le mois de cette semaine`() {
        val vm = vms.track(HomeViewModel(repo))
        vm.await { true }
        repeat(3) { vm.next() } // semaine du 4 janvier 2027
        vm.showView(PeriodKind.MONTH)
        assertEquals(YearMonth.of(2027, 1), vm.await { it.view == PeriodKind.MONTH }.month)
        vm.previous()
        assertEquals(YearMonth.of(2026, 12), vm.await { it.month == YearMonth.of(2026, 12) && it.view == PeriodKind.MONTH }.month)
    }

    // ------------------------------------------------------------------ US-17 accueil

    @Test
    fun `bonjour avec le prenom et message du jour`() {
        val name = MutableStateFlow("")
        val vm = vms.track(HomeViewModel(repo, name))
        val s = vm.await { true }
        assertEquals("Bonjour,", s.greeting)
        assertEquals(Greetings.DEFAULT.messageFor(DEMO_DAY), s.message)
        name.value = "Camille"
        assertEquals("Bonjour Camille,", vm.await { it.firstName == "Camille" }.greeting)
        // Le lendemain, un autre message.
        env.clock.date = day(16)
        vm.refreshToday()
        val tomorrow = vm.await { it.today == day(16) }
        assertTrue(tomorrow.message != s.message)
    }

    @Test
    fun `le prenom est enregistre dans les reglages`() {
        val prefs = ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("test_settings", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        val settings = UserSettings(prefs)
        assertEquals("", settings.firstName.value)
        settings.setFirstName("  Jean   Pierre ")
        assertEquals("Jean Pierre", settings.firstName.value)
        assertEquals("Jean Pierre", UserSettings(prefs).firstName.value) // relu au redémarrage
        settings.setFirstName("x".repeat(50))
        assertEquals(UserSettings.MAX_FIRST_NAME, settings.firstName.value.length)
    }

    // ------------------------------------------------------------------ US-18 bouton +

    @Test
    fun `bouton plus - dates proposees selon la periode affichee`() {
        val vm = vms.track(HomeViewModel(repo))
        var s = vm.await { true }
        assertEquals(DEMO_DAY, s.newTaskDate)
        assertEquals(DateSpan(DEMO_DAY, day(20)), s.newAbsence)
        vm.next()
        s = vm.await { it.weekStart == day(21) }
        assertEquals(day(21), s.newTaskDate)
        assertEquals(DateSpan(day(21), day(27)), s.newAbsence)
        vm.showView(PeriodKind.MONTH) // décembre : contient aujourd'hui
        s = vm.await { it.view == PeriodKind.MONTH }
        assertEquals(DEMO_DAY, s.newTaskDate)
        assertEquals(DateSpan(DEMO_DAY, DEMO_DAY), s.newAbsence)
    }

    @Test
    fun `nouvelle tache pre-remplie a la date proposee`() {
        val form = vms.track(CreateTaskViewModel(repo))
        form.reset(day(21))
        assertFalse(form.state.value.hasDate) // inc.10 : sans date, le calendrier montre le mois
        form.onDayTap(day(21))
        form.onNameChange("Vitres")
        form.save()
        runBlocking { withTimeout(5_000) { form.state.first { it.finished } } }
        assertEquals(Schedule.Fixed(day(21)), runBlocking { repo.observeTasks().first() }.single().schedule)
    }

    @Test
    fun `nouvelle absence pre-remplie`() {
        val vm = vms.track(AbsencesViewModel(repo))
        vm.prefill(day(21), day(27))
        assertEquals(day(21), vm.form.value.start)
        assertEquals(day(27), vm.form.value.end)
        assertTrue(vm.focusForm.value)
        vm.formFocused()
        assertFalse(vm.focusForm.value)
        vm.reset()
        assertEquals(DEMO_DAY, vm.form.value.start)
    }

    // ------------------------------------------------------------------ US-07 choix de gommette

    @Test
    fun `selecteur - couples libres, gommette choisie a la creation et en modification`() {
        runBlocking { repo.createTask("Balai", Schedule.Fixed(DEMO_DAY)) }
        val balai = runBlocking { repo.observeTasks().first() }.single()
        val form = vms.track(CreateTaskViewModel(repo))
        val choices = runBlocking { withTimeout(5_000) { form.stickerChoices.first { it.isNotEmpty() } } }
        assertEquals(63, choices.count { it.free })
        assertFalse(choices.first { it.sticker == balai.sticker }.free)

        val heart = Sticker(StickerShape.HEART, StickerColor.YELLOW)
        form.reset()
        form.onDayTap(DEMO_DAY)
        form.onNameChange("Plantes")
        form.onStickerChange(heart)
        form.save()
        runBlocking { withTimeout(5_000) { form.state.first { it.finished } } }
        assertEquals(heart, runBlocking { repo.observeTasks().first() }.first { it.name == "Plantes" }.sticker)

        // Modification : la gommette actuelle est proposée comme libre.
        form.startEdit(balai.id)
        runBlocking { withTimeout(5_000) { form.state.first { it.editingId == balai.id && !it.saving } } }
        assertEquals(balai.sticker, form.state.value.sticker)
        val editChoices = runBlocking {
            withTimeout(5_000) { form.stickerChoices.first { c -> c.isNotEmpty() && c.first { it.sticker == balai.sticker }.free } }
        }
        assertFalse(editChoices.first { it.sticker == heart }.free)
    }

    // ------------------------------------------------------------------ US-35 import

    private fun BackupViewModel.await(p: (BackupUiState) -> Boolean) = runBlocking {
        withTimeout(5_000) { state.first(p) }
    }

    @Test
    fun `import - lecture, confirmation puis remplacement`() {
        runBlocking { repo.createTask("Balai", Schedule.Fixed(DEMO_DAY)) }
        val json = runBlocking { repo.exportJson("0.6.0") }
        val other = TestEnv()
        try {
            var synced = 0
            runBlocking { other.repository.createTask("Ancienne", Schedule.Fixed(DEMO_DAY)) }
            val vm = vms.track(BackupViewModel(other.repository, "0.6.0", onImported = { synced++ }))
            vm.readImport { ByteArrayInputStream(json.toByteArray()) }
            val pending = vm.await { it.pendingImport != null }.pendingImport!!
            assertEquals(1, pending.activeTasks)
            // Rien n'a changé avant la confirmation.
            assertEquals(listOf("Ancienne"), runBlocking { other.repository.observeTasks().first() }.map { it.name })
            vm.confirmImport()
            val done = vm.await { it.importResult != null }
            assertEquals(ImportResult.Success(tasks = 1, absences = 0), done.importResult)
            assertNull(done.pendingImport)
            assertEquals(listOf("Balai"), runBlocking { other.repository.observeTasks().first() }.map { it.name })
            assertEquals(1, synced)
        } finally {
            other.close()
        }
    }

    @Test
    fun `import - annulation et fichier invalide ne changent rien`() {
        runBlocking { repo.createTask("Balai", Schedule.Fixed(DEMO_DAY)) }
        val vm = vms.track(BackupViewModel(repo, "0.6.0"))
        vm.readImport { ByteArrayInputStream(runBlocking { repo.exportJson("0.6.0") }.toByteArray()) }
        assertNotNull(vm.await { it.pendingImport != null }.pendingImport)
        vm.cancelImport()
        assertNull(vm.state.value.pendingImport)

        vm.readImport { ByteArrayInputStream("{ cassé".toByteArray()) }
        assertIs<ImportResult.Failure>(vm.await { it.importResult != null }.importResult)
        vm.readImport { null }
        assertIs<ImportResult.Failure>(vm.await { it.importResult != null && !it.importing }.importResult)
        assertEquals(listOf("Balai"), runBlocking { repo.observeTasks().first() }.map { it.name })
    }
}
