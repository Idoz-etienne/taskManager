package com.idoz.taskmanager.increment10

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.DEMO_DAY
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.ViewModels
import com.idoz.taskmanager.core.Absence
import com.idoz.taskmanager.core.DatePick
import com.idoz.taskmanager.core.DateSpan
import com.idoz.taskmanager.core.MonthMode
import com.idoz.taskmanager.core.Recurrence
import com.idoz.taskmanager.core.Repetition
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.ui.create.CreateTaskUiState
import com.idoz.taskmanager.ui.create.CreateTaskViewModel
import com.idoz.taskmanager.ui.create.FormTexts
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
import java.time.YearMonth
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Incrément 10 : formulaire date/créneau (US-61 à US-64), avec les décisions du 17 déc.
 * Aujourd'hui : mardi 15 décembre 2026.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class TaskFormIncrement10Test {

    private val env = TestEnv()
    private val vms = ViewModels()
    private lateinit var vm: CreateTaskViewModel
    private fun d(day: Int) = LocalDate.of(2026, 12, day)

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        vm = vms.track(CreateTaskViewModel(env.repository))
    }

    @After fun tearDown() {
        vms.close(env)
    }

    private fun await(predicate: (CreateTaskUiState) -> Boolean) = runBlocking {
        withTimeout(5_000) { vm.state.first(predicate) }
    }

    private fun tasks() = runBlocking { env.repository.observeTasks().first() }

    private fun withTrip() {
        runBlocking { env.repository.addAbsence("Voyage", d(26), d(29)) }
        await { it.absences.isNotEmpty() }
    }

    // ------------------------------------------------------------------ US-61

    @Test
    fun `sans date - date ferme masquee, reglages grises, Effacer revient a cet etat`() {
        assertFalse(vm.state.value.hasDate)
        vm.onDayTap(DEMO_DAY)
        assertTrue(vm.state.value.isFixed)
        vm.onDayTap(d(20))
        assertTrue(vm.state.value.isSlot)
        assertFalse(vm.state.value.isFixed, "« Date ferme » masquée pour un créneau")
        vm.onClearDates()
        assertFalse(vm.state.value.hasDate)
        assertFalse(vm.state.value.canSave)
    }

    @Test
    fun `changer de mois garde la 1re date, creneau sur deux mois`() {
        vm.onDayTap(d(28))
        vm.onMonthChange(YearMonth.of(2027, 1))
        assertEquals(DatePick(d(28)), vm.state.value.pick)
        vm.onDayTap(LocalDate.of(2027, 1, 3))
        assertEquals(Schedule.Slot(d(28), LocalDate.of(2027, 1, 3)), vm.state.value.schedule())
    }

    // ------------------------------------------------------------------ US-62, US-63

    @Test
    fun `mois - le 4e jeudi, 3 prochaines occurrences`() {
        vm.onNameChange("Factures")
        vm.onDayTap(d(24)) // jeudi 24 = 4e jeudi
        vm.onRepetitionChange(Repetition.MONTH)
        vm.onMonthModeChange(MonthMode.SAME_WEEKDAY)
        assertEquals(
            listOf(d(24), LocalDate.of(2027, 1, 28), LocalDate.of(2027, 2, 25)),
            vm.state.value.nextSpans.map { it.start },
        )
        vm.save()
        await { it.finished }
        assertEquals(Schedule.Fixed(d(24), Recurrence.MonthlySameWeekday), tasks().single().schedule)
    }

    // ------------------------------------------------------------------ US-64

    @Test
    fun `jour d absence - hors domicile coche d office et verrouille avec message`() {
        withTrip()
        vm.onNameChange("Arroser")
        vm.onDayTap(d(27))
        with(vm.state.value) {
            assertTrue(awayForced)
            assertTrue(awayOkEffective)
            assertFalse(awayLockMessage)
        }
        vm.onAwayOkChange(false)
        assertTrue(vm.state.value.awayOkEffective, "reste coché")
        assertTrue(vm.state.value.awayLockMessage, "message « Impossible de décocher »")
        vm.save()
        await { it.finished }
        assertTrue(tasks().single().awayOk)
    }

    @Test
    fun `creneau partiellement dans l absence - pas coche d office, retour au choix utilisateur`() {
        withTrip()
        vm.onDayTap(d(24))
        vm.onDayTap(d(28))
        assertFalse(vm.state.value.awayForced)
        assertFalse(vm.state.value.awayOkEffective)
        vm.onDayTap(d(26)) // nouvelle sélection : date fixe dans l'absence
        assertTrue(vm.state.value.awayForced)
        vm.onDayTap(d(29)) // créneau 26–29 : entièrement dans l'absence
        assertTrue(vm.state.value.awayForced)
        vm.onDayTap(d(30)) // date hors absence : le choix de l'utilisateur (non) revient
        assertFalse(vm.state.value.awayOkEffective)
    }

    // ------------------------------------------------------------------ textes

    @Test
    fun `textes du resume et de la repetition`() {
        assertEquals("Aucune date choisie", FormTexts.summaryTitle(DatePick(), DEMO_DAY))
        assertEquals("Date fixe : jeudi 24 décembre", FormTexts.summaryTitle(DatePick(d(24)), DEMO_DAY))
        assertEquals("Créneau : du lundi 21 au mercredi 30 déc.", FormTexts.summaryTitle(DatePick(d(21), d(30)), DEMO_DAY))
        assertEquals(
            "Créneau : du lundi 28 déc. 2026 au dimanche 3 janv. 2027",
            FormTexts.summaryTitle(DatePick(d(28), LocalDate.of(2027, 1, 3)), DEMO_DAY),
        )
        assertEquals("10 jours · un nouveau toucher recommence la sélection.", FormTexts.summarySub(DatePick(d(21), d(30))))
        assertEquals("Chaque semaine", FormTexts.weeksLabel(1))
        assertEquals("Toutes les 3 semaines", FormTexts.weeksLabel(3))
        assertEquals("Le 24 du mois", FormTexts.monthDateLabel(d(24)))
        assertEquals("Le 1er du mois", FormTexts.monthDateLabel(d(1)))
        assertEquals("Le 29 du mois (ou le dernier jour)", FormTexts.monthDateLabel(d(29)))
        assertEquals("Le 4e jeudi", FormTexts.monthWeekdayLabel(d(24)))
        assertEquals("Le dernier mercredi", FormTexts.monthWeekdayLabel(d(30)))
        assertEquals("Le 1er mardi", FormTexts.monthWeekdayLabel(d(1)))
        assertEquals(
            "Créneau de 10 jours : il faut au moins 2 semaines entre deux créneaux.",
            FormTexts.rhythmWarning(DatePick(d(21), d(30)), Repetition.WEEKS, 1),
        )
        assertNull(FormTexts.rhythmWarning(DatePick(d(21), d(30)), Repetition.WEEKS, 2))
        assertEquals(
            "Créneau de 31 jours : trop long pour une répétition chaque mois (28 jours au plus).",
            FormTexts.rhythmWarning(DatePick(d(1), d(31)), Repetition.MONTH, 1),
        )
        assertEquals(
            "jeu. 24 déc. · dim. 24 janv. · mer. 24 févr.",
            FormTexts.nextText(listOf(d(24), LocalDate.of(2027, 1, 24), LocalDate.of(2027, 2, 24)).map { DateSpan(it, it) }),
        )
        // Incrément 11 (FORM-02) : la légende devient l'astuce sur les hachures.
        assertEquals(
            "Les jours hachurés sont vos absences prévues (26–29 déc.).",
            FormTexts.absenceTip(listOf(Absence(1, "Voyage", d(26), d(29)))),
        )
        assertEquals(
            "Les jours hachurés sont vos absences prévues (3 déc., 30 déc.–2 janv.).",
            FormTexts.absenceTip(listOf(Absence(1, "Voyage", d(30), LocalDate.of(2027, 1, 2)), Absence(2, "RDV", d(3), d(3)))),
        )
    }
}
