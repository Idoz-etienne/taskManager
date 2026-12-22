package com.idoz.taskmanager.ui

import androidx.lifecycle.viewModelScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.DEMO_DAY
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.core.StickerAllocator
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
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class CreateTaskViewModelTest {

    private val env = TestEnv()
    private lateinit var vm: CreateTaskViewModel

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        vm = CreateTaskViewModel(env.repository)
    }

    @After fun tearDown() {
        // Collectes du ViewModel arrêtées avant de fermer la base, puis Main rendu (sinon
        // « Dispatchers.Main is used concurrently with setting it »).
        vm.viewModelScope.cancel()
        env.close()
        Dispatchers.resetMain()
    }

    private fun await(predicate: (CreateTaskUiState) -> Boolean) = runBlocking {
        withTimeout(5_000) { vm.state.first(predicate) }
    }

    private fun stored() = runBlocking { env.repository.observeBetween(DEMO_DAY.minusYears(1), DEMO_DAY.plusYears(1)).first() }

    @Test
    fun `inc10 - formulaire neuf sans date, enregistrement bloque`() {
        with(vm.state.value) {
            assertFalse(hasDate)
            assertNull(schedule())
            assertFalse(canSave)
            assertEquals(java.time.YearMonth.from(DEMO_DAY), month)
        }
    }

    @Test
    fun `enregistrer sans nom est bloque avec un message`() {
        vm.onDayTap(DEMO_DAY)
        vm.save()
        assertEquals(TaskRules.NameError.EMPTY, vm.state.value.nameError)
        assertNull(vm.state.value.saved)
        assertTrue(stored().isEmpty())
    }

    @Test
    fun `l'erreur nom vide n'apparait pas pendant la saisie`() {
        vm.onNameChange("a")
        vm.onNameChange("")
        assertNull(vm.state.value.nameError)
    }

    @Test
    fun `nom trop long signale des la saisie et bloque l'enregistrement`() {
        vm.onDayTap(DEMO_DAY)
        vm.onNameChange("x".repeat(TaskRules.MAX_NAME_LENGTH + 1))
        assertEquals(TaskRules.NameError.TOO_LONG, vm.state.value.nameError)
        vm.save()
        assertTrue(stored().isEmpty())
    }

    @Test
    fun `enregistrer cree la tache a la date choisie`() {
        vm.onNameChange("Payer le loyer")
        vm.onDayTap(DEMO_DAY.plusDays(3))
        vm.save()
        val saved = await { it.saved != null }.saved
        assertNotNull(saved)
        assertEquals(StickerAllocator.order.first(), saved.sticker)
        val occurrence = stored().single()
        assertEquals("Payer le loyer", occurrence.taskName)
        assertEquals(DEMO_DAY.plusDays(3), occurrence.date)
    }

    @Test
    fun `gommette annoncee avant enregistrement`() {
        runBlocking { env.repository.createOneOffTask("Existante", DEMO_DAY) }
        val next = runBlocking { withTimeout(5_000) { vm.nextSticker.first { it != null } } }
        assertEquals(StickerAllocator.order[1], next?.sticker)
    }

    @Test
    fun `reset rend un formulaire neuf apres un enregistrement`() {
        vm.onNameChange("Payer le loyer")
        vm.onDayTap(DEMO_DAY)
        vm.save()
        await { it.saved != null }
        vm.reset()
        with(vm.state.value) {
            assertEquals("", name)
            assertNull(saved)
            assertNull(nameError)
            assertFalse(hasDate)
        }
    }
}
