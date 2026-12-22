package com.idoz.taskmanager.increment7

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.ViewModels
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.data.UserSettings
import com.idoz.taskmanager.ui.absences.AbsencesViewModel
import com.idoz.taskmanager.ui.home.HomeUiState
import com.idoz.taskmanager.ui.home.HomeViewModel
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
import kotlin.test.assertTrue

/** Incrément 7 côté écrans : tri (US-37), journée à 4 h (US-38), absences repliées (US-42), légende (US-45). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class ErgonomieViewModelTest {

    private val env = TestEnv() // mardi 15 décembre 2026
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

    @Test
    fun `calendrier - le jour liste a faire avant faites`() = runBlocking<Unit> {
        repo.createTask("Arroser", Schedule.Fixed(day(15)))
        repo.createTask("Balai", Schedule.Fixed(day(15)))
        repo.markDone(repo.todayItems().first { it.taskName == "Arroser" }.occurrenceId)
        val vm = vms.track(HomeViewModel(repo))
        val today = vm.await { s -> s.days.any { d -> d.entries.size == 2 } }.days.single { it.date == day(15) }
        assertEquals(listOf("Balai", "Arroser"), today.entries.map { it.taskName })
    }

    @Test
    fun `accueil a 1 h du matin - aujourd'hui est encore la veille, puis 4 h fait passer au jour suivant`() {
        val vm = vms.track(HomeViewModel(repo))
        env.clock.date = day(16)
        env.clock.time = LocalTime.of(1, 0)
        vm.onTick()
        assertEquals(day(15), vm.await { true }.today)
        env.clock.time = LocalTime.of(4, 0)
        vm.onTick()
        assertEquals(day(16), vm.await { it.today == day(16) }.today)
    }

    @Test
    fun `lundi 1 h - la semaine affichee reste celle de dimanche`() {
        env.clock.date = day(20) // dimanche
        val vm = vms.track(HomeViewModel(repo))
        env.clock.date = day(21)
        env.clock.time = LocalTime.of(1, 0)
        vm.onTick()
        assertEquals(day(14), vm.await { true }.weekStart)
        env.clock.time = LocalTime.of(4, 0)
        vm.onTick()
        assertEquals(day(21), vm.await { it.today == day(21) }.weekStart)
    }

    @Test
    fun `legende - absences de la periode affichee seulement`() = runBlocking<Unit> {
        repo.addAbsence("Lyon", day(18), day(20))
        repo.addAbsence("Bretagne", day(28), day(31))
        val vm = vms.track(HomeViewModel(repo))
        val week = vm.await { s -> s.days.any { it.absences.isNotEmpty() } }
        assertEquals(listOf("Lyon"), week.periodAbsences.map { it.name })
        vm.showView(com.idoz.taskmanager.core.PeriodKind.MONTH)
        val month = vm.await { it.view == com.idoz.taskmanager.core.PeriodKind.MONTH }
        assertEquals(listOf("Lyon", "Bretagne"), month.periodAbsences.map { it.name })
    }

    @Test
    fun `legende masquee - etat memorise`() {
        val prefs = ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("test_legend", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        val settings = UserSettings(prefs)
        assertFalse(settings.absenceLegendHidden.value)
        settings.setAbsenceLegendHidden(true)
        assertTrue(UserSettings(prefs).absenceLegendHidden.value) // relu au redémarrage
        settings.setAbsenceLegendHidden(false)
        assertFalse(UserSettings(prefs).absenceLegendHidden.value)
    }

    @Test
    fun `absences - liste repliee pendant la saisie, redepliee a l'enregistrement`() = runBlocking<Unit> {
        val vm = vms.track(AbsencesViewModel(repo))
        assertFalse(vm.entering.value)
        vm.onNameChange("Lyon")
        assertTrue(vm.entering.value)
        vm.onRangeChange(day(18), day(20))
        vm.save()
        withTimeout(5_000) { vm.entering.first { !it } }
        assertEquals(listOf("Lyon"), withTimeout(5_000) { vm.state.first { it.shown.isNotEmpty() } }.shown.map { it.absence.name })
    }

    @Test
    fun `absences - repliee aussi en modification et depuis le bouton +, redepliee a l'annulation`() = runBlocking<Unit> {
        repo.addAbsence("Lyon", day(18), day(20))
        val vm = vms.track(AbsencesViewModel(repo))
        val lyon = withTimeout(5_000) { vm.state.first { it.shown.isNotEmpty() } }.shown.single().absence
        vm.startEdit(lyon)
        assertTrue(vm.entering.value)
        vm.cancelEdit()
        assertFalse(vm.entering.value)
        vm.prefill(day(21), day(27))
        assertTrue(vm.entering.value)
        vm.cancelEdit()
        assertFalse(vm.entering.value)
        vm.startEntry()
        assertTrue(vm.entering.value)
    }

    @Test
    fun `saisie invalide - la liste reste repliee`() {
        val vm = vms.track(AbsencesViewModel(repo))
        vm.onRangeChange(day(10), day(12)) // passée
        vm.save()
        assertTrue(vm.entering.value)
        assertTrue(vm.form.value.error != null)
    }
}
