package com.idoz.taskmanager.increment8

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.DEMO_DAY
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.ViewModels
import com.idoz.taskmanager.core.CategoryRules
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.core.Sticker
import com.idoz.taskmanager.core.StickerColor
import com.idoz.taskmanager.core.StickerShape
import com.idoz.taskmanager.data.CategoryResult
import com.idoz.taskmanager.ui.categories.CategoriesUiState
import com.idoz.taskmanager.ui.categories.CategoriesViewModel
import com.idoz.taskmanager.ui.categories.CategorySaved
import com.idoz.taskmanager.ui.create.CreateTaskViewModel
import com.idoz.taskmanager.ui.tasks.CategoryFilter
import com.idoz.taskmanager.ui.tasks.TaskListUiState
import com.idoz.taskmanager.ui.tasks.TaskListViewModel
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
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Incrément 8 côté écrans : formulaire (US-48, US-49), Mes tâches (US-50), gestion (US-46, US-47). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class CategoryViewModelTest {

    private val env = TestEnv()
    private val vms = ViewModels()
    private val repo = env.repository
    private val once = Schedule.Fixed(DEMO_DAY)

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() {
        vms.close(env)
    }

    private fun category(name: String, shape: StickerShape) = runBlocking {
        assertIs<CategoryResult.Saved>(repo.createCategory(name, shape)).category.id
    }

    private fun <T> await(flow: kotlinx.coroutines.flow.Flow<T>, predicate: (T) -> Boolean) = runBlocking {
        withTimeout(5_000) { flow.first(predicate) }
    }

    private fun tasks() = runBlocking { repo.observeTasks().first() }

    // ---------------------------------------------------------------- Formulaire

    @Test
    fun `choisir une categorie donne sa forme a la gommette, et on enregistre la categorie`() {
        val cuisine = category("Cuisine", StickerShape.HEART)
        val vm = vms.track(CreateTaskViewModel(repo))
        await(vm.categories) { it.isNotEmpty() }
        vm.onNameChange("Vaisselle")
        vm.onDayTap(repo.today())
        vm.onCategoryChange(cuisine)
        assertEquals(cuisine, vm.state.value.categoryId)
        assertEquals(StickerShape.HEART, vm.state.value.sticker?.shape)
        vm.save()
        await(vm.state) { it.finished }
        val t = tasks().single()
        assertEquals(cuisine, t.categoryId)
        assertEquals(StickerShape.HEART, t.sticker.shape)
        assertFalse(t.shapeCustom)
    }

    @Test
    fun `changer la gommette apres la categorie, forme changee a la main`() {
        val cuisine = category("Cuisine", StickerShape.HEART)
        val vm = vms.track(CreateTaskViewModel(repo))
        await(vm.categories) { it.isNotEmpty() }
        vm.onNameChange("Four")
        vm.onDayTap(repo.today())
        vm.onCategoryChange(cuisine)
        vm.onStickerChange(Sticker(StickerShape.SQUARE, StickerColor.AQUA))
        vm.save()
        await(vm.state) { it.finished }
        assertTrue(tasks().single().shapeCustom)
    }

    @Test
    fun `creer une categorie depuis le formulaire la choisit aussitot`() {
        val vm = vms.track(CreateTaskViewModel(repo))
        val bain = category("Salle de bain", StickerShape.DROP)
        vm.onCategoryCreated(runBlocking { repo.categories() }.single { it.id == bain })
        val s = await(vm.state) { it.categoryId != null }
        assertEquals(StickerShape.DROP, s.sticker?.shape)
        assertEquals(listOf("Salle de bain"), runBlocking { repo.categories() }.map { it.name })
    }

    @Test
    fun `modifier une tache pre-remplit sa categorie, aucune la retire`() {
        val cuisine = category("Cuisine", StickerShape.HEART)
        runBlocking { repo.createTask("Vaisselle", once, categoryId = cuisine) }
        val id = tasks().single().id
        val vm = vms.track(CreateTaskViewModel(repo))
        await(vm.categories) { it.isNotEmpty() }
        vm.startEdit(id)
        await(vm.state) { it.editingId == id && !it.saving }
        assertEquals(cuisine, vm.state.value.categoryId)
        vm.onCategoryChange(null)
        vm.save()
        await(vm.state) { it.finished }
        assertNull(tasks().single().categoryId)
        assertEquals(StickerShape.HEART, tasks().single().sticker.shape)
    }

    // ---------------------------------------------------------------- Mes tâches

    @Test
    fun `mes taches groupees par categorie puis sans categorie, et filtre`() {
        val cuisine = category("Cuisine", StickerShape.HEART)
        val salon = category("Salon", StickerShape.STAR)
        runBlocking {
            repo.createTask("Vaisselle", once, categoryId = cuisine)
            repo.createTask("Balai", once, categoryId = salon)
            repo.createTask("Four", once, categoryId = cuisine)
            repo.createTask("Loyer", once)
        }
        val vm = vms.track(TaskListViewModel(repo))
        val s = await(vm.state) { it.loaded && it.categories.size == 2 && it.total == 4 }
        assertEquals(listOf("Cuisine", "Salon", null), s.groups.map { it.category?.name })
        assertEquals(listOf("Four", "Vaisselle"), s.groups[0].tasks.map { it.name })
        assertEquals(listOf("Four", "Vaisselle", "Balai", "Loyer"), s.tasks.map { it.name })

        vm.onCategoryFilterChange(CategoryFilter.Of(cuisine))
        assertEquals(listOf("Four", "Vaisselle"), names(vm) { it.categoryFilter == CategoryFilter.Of(cuisine) })
        vm.onCategoryFilterChange(CategoryFilter.Uncategorized)
        assertEquals(listOf("Loyer"), names(vm) { it.categoryFilter == CategoryFilter.Uncategorized })
    }

    @Test
    fun `categorie filtree supprimee, retour a toutes`() {
        val cuisine = category("Cuisine", StickerShape.HEART)
        runBlocking { repo.createTask("Vaisselle", once, categoryId = cuisine) }
        val vm = vms.track(TaskListViewModel(repo))
        await(vm.state) { it.loaded && it.categories.isNotEmpty() }
        vm.onCategoryFilterChange(CategoryFilter.Of(cuisine))
        runBlocking { repo.deleteCategory(cuisine) }
        val s = await(vm.state) { it.categories.isEmpty() }
        assertEquals(CategoryFilter.All, s.categoryFilter)
        assertEquals(listOf("Vaisselle"), s.tasks.map { it.name })
    }

    private fun names(vm: TaskListViewModel, predicate: (TaskListUiState) -> Boolean) =
        await(vm.state) { it.loaded && predicate(it) }.tasks.map { it.name }

    // ---------------------------------------------------------------- Gestion

    private fun stored() = runBlocking { repo.categories() }

    private fun awaitStored(p: (com.idoz.taskmanager.core.Category) -> Boolean) = runBlocking {
        withTimeout(5_000) { repo.observeCategories().first { l -> l.singleOrNull()?.let(p) == true } }.single()
    }

    /** Page « Modifier la catégorie » ouverte sur [id]. */
    private fun edit(id: Long): CategoriesViewModel {
        val vm = vms.track(CategoriesViewModel(repo))
        vm.startEdit(id)
        await(vm.form) { it.shape != null }
        return vm
    }

    @Test
    fun `creation, forme proposee, question seulement si quelque chose est saisi`() {
        val vm = vms.track(CategoriesViewModel(repo))
        vm.startNew()
        assertEquals(StickerShape.CIRCLE, await(vm.form) { it.shape != null }.shape)
        assertFalse(vm.form.value.dirty)
        vm.save() // sans nom : refusé
        assertEquals(CategoryRules.NameError.EMPTY, await(vm.form) { it.error != null }.error)
        vm.onNameChange("Cuisine")
        assertNull(vm.form.value.error)
        assertTrue(vm.form.value.dirty)
        vm.save()
        val created = await(vm.form) { it.finished }.created
        assertEquals("Cuisine", created?.name)
        assertEquals(listOf("Cuisine"), stored().map { it.name })
        // La suivante propose une autre forme, et refuse le même nom dès la saisie.
        vm.startNew()
        assertEquals(StickerShape.SQUARE, await(vm.form) { it.shape != null }.shape)
        await(vm.state) { it.categories.size == 1 }
        vm.onNameChange("cuisine")
        vm.save()
        assertEquals(CategoryRules.NameError.DUPLICATE, await(vm.form) { it.error != null }.error)
        assertEquals(1, stored().size)
    }

    @Test
    fun `nombre de taches par categorie`() {
        val id = category("Cuisine", StickerShape.CIRCLE)
        runBlocking { repo.createTask("Vaisselle", once, categoryId = id) }
        val vm = vms.track(CategoriesViewModel(repo))
        val s: CategoriesUiState = await(vm.state) { it.taskCounts[id] == 1 }
        assertEquals(1, s.taskCounts[id])
    }

    @Test
    fun `modifier - la forme est enregistree tout de suite, annulable, gommette comprise`() {
        val id = category("Cuisine", StickerShape.CIRCLE)
        runBlocking { repo.createTask("Vaisselle", once, categoryId = id) }
        val before = tasks().single().sticker
        val vm = edit(id)
        vm.onShapeChange(StickerShape.HEART)
        awaitStored { it.shape == StickerShape.HEART }
        assertEquals(StickerShape.HEART, tasks().single().sticker.shape)
        vm.onShapeChange(StickerShape.DROP)
        awaitStored { it.shape == StickerShape.DROP }
        await(vm.form) { it.undo?.id == 2L }
        vm.undo() // revient avant la première des deux
        awaitStored { it.shape == StickerShape.CIRCLE }
        assertEquals(before, tasks().single().sticker)
        assertEquals(StickerShape.CIRCLE, vm.form.value.shape)
        assertNull(vm.form.value.undo)
    }

    @Test
    fun `modifier - le nom est enregistre a la fermeture du clavier, un nom refuse garde l ancien`() {
        val id = category("Cuisine", StickerShape.CIRCLE)
        val vm = edit(id)
        vm.onNameChange("Salon")
        assertEquals("Cuisine", stored().single().name)
        vm.commitName()
        awaitStored { it.name == "Salon" }
        assertEquals(CategorySaved.NAME, await(vm.form) { it.undo != null }.undo?.what)
        vm.onNameChange("  ")
        vm.commitName()
        assertEquals(CategoryRules.NameError.EMPTY, await(vm.form) { it.error != null }.error)
        assertEquals("Salon", stored().single().name)
    }

    @Test
    fun `modifier - retour enregistre le nom en attente, supprimer ferme la page`() {
        val id = category("Cuisine", StickerShape.CIRCLE)
        runBlocking { repo.createTask("Vaisselle", once, categoryId = id) }
        val vm = edit(id)
        vm.onNameChange("Salon")
        vm.leave()
        await(vm.form) { it.finished }
        assertEquals("Salon", stored().single().name)
        vm.startEdit(id)
        await(vm.form) { it.shape != null }
        vm.delete()
        await(vm.form) { it.finished }
        assertTrue(stored().isEmpty())
        assertNull(tasks().single().categoryId)
    }
}
