package com.idoz.taskmanager.increment8

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.DEMO_DAY
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.core.CategoryRules
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.core.Sticker
import com.idoz.taskmanager.core.StickerColor
import com.idoz.taskmanager.core.StickerShape
import com.idoz.taskmanager.core.Task
import com.idoz.taskmanager.data.BackupFormat
import com.idoz.taskmanager.data.CategoryResult
import com.idoz.taskmanager.data.ImportParse
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Incrément 8 côté données : catégories (US-46 à US-52). Aujourd'hui : mardi 15 décembre 2026. */
@RunWith(AndroidJUnit4::class)
class CategoryRepositoryTest {

    private val env = TestEnv()
    private val repo = env.repository

    @After fun tearDown() = env.close()

    private suspend fun tasks(): List<Task> = repo.observeTasks().first()
    private suspend fun task(name: String): Task = tasks().single { it.name == name }

    private suspend fun category(name: String, shape: StickerShape): Long =
        assertIs<CategoryResult.Saved>(repo.createCategory(name, shape)).category.id

    private val once = Schedule.Fixed(DEMO_DAY)

    @Test
    fun `creer, lister par nom, nom en double refuse`() = runBlocking<Unit> {
        category("Salon", StickerShape.STAR)
        category("  cuisine ", StickerShape.DROP)
        assertEquals(listOf("cuisine", "Salon"), repo.categories().map { it.name })
        val dup = assertIs<CategoryResult.Invalid>(repo.createCategory("CUISINE", StickerShape.HEART))
        assertEquals(CategoryRules.NameError.DUPLICATE, dup.error)
        assertEquals(CategoryRules.NameError.EMPTY, assertIs<CategoryResult.Invalid>(repo.createCategory(" ", StickerShape.HEART)).error)
        assertEquals(2, repo.categories().size)
    }

    @Test
    fun `renommer, en double refuse, son propre nom permis`() = runBlocking<Unit> {
        val salon = category("Salon", StickerShape.STAR)
        category("Cuisine", StickerShape.DROP)
        assertIs<CategoryResult.Invalid>(repo.updateCategory(salon, "cuisine", StickerShape.STAR))
        assertIs<CategoryResult.Saved>(repo.updateCategory(salon, "SALON", StickerShape.STAR))
        assertEquals(listOf("Cuisine", "SALON"), repo.categories().map { it.name })
    }

    @Test
    fun `une tache creee dans une categorie en prend la forme`() = runBlocking<Unit> {
        val cuisine = category("Cuisine", StickerShape.HEART)
        repo.createTask("Vaisselle", once, categoryId = cuisine)
        repo.createTask("Évier", once, categoryId = cuisine)
        val vaisselle = task("Vaisselle")
        val evier = task("Évier")
        assertEquals(cuisine, vaisselle.categoryId)
        assertEquals(StickerShape.HEART, vaisselle.sticker.shape)
        assertEquals(StickerShape.HEART, evier.sticker.shape)
        assertTrue(vaisselle.sticker != evier.sticker) // couleurs différentes
        assertFalse(vaisselle.shapeCustom)
    }

    @Test
    fun `gommette choisie d'une autre forme, forme changee a la main`() = runBlocking<Unit> {
        val cuisine = category("Cuisine", StickerShape.HEART)
        repo.createTask("Vaisselle", once, sticker = Sticker(StickerShape.SQUARE, StickerColor.AQUA), categoryId = cuisine)
        val t = task("Vaisselle")
        assertEquals(StickerShape.SQUARE, t.sticker.shape)
        assertTrue(t.shapeCustom)
    }

    @Test
    fun `sans categorie, attribution automatique inchangee`() = runBlocking<Unit> {
        repo.createTask("Loyer", once)
        val t = task("Loyer")
        assertNull(t.categoryId)
        assertFalse(t.shapeCustom)
    }

    @Test
    fun `changer la forme d'une categorie met a jour ses taches sauf celles changees a la main`() = runBlocking<Unit> {
        val cuisine = category("Cuisine", StickerShape.HEART)
        repo.createTask("Vaisselle", once, categoryId = cuisine)
        repo.createTask("Four", once, sticker = Sticker(StickerShape.SQUARE, StickerColor.AQUA), categoryId = cuisine)
        repo.createTask("Loyer", once)
        val loyerAvant = task("Loyer").sticker
        val color = task("Vaisselle").sticker.color

        repo.updateCategory(cuisine, "Cuisine", StickerShape.DROP)

        assertEquals(Sticker(StickerShape.DROP, color), task("Vaisselle").sticker) // couleur gardée
        assertEquals(Sticker(StickerShape.SQUARE, StickerColor.AQUA), task("Four").sticker)
        assertEquals(loyerAvant, task("Loyer").sticker)
    }

    @Test
    fun `essayer des formes puis revenir a la premiere rend les gommettes d'origine`() = runBlocking<Unit> {
        val cuisine = category("Cuisine", StickerShape.HEART)
        repo.createTask("Vaisselle", once, sticker = Sticker(StickerShape.HEART, StickerColor.PEACH), categoryId = cuisine)
        repo.createTask("Balai", once, sticker = Sticker(StickerShape.HEART, StickerColor.AQUA), categoryId = cuisine)
        repo.createTask("Loyer", once, sticker = Sticker(StickerShape.DROP, StickerColor.PEACH))
        val before = tasks().associate { it.name to it.sticker }
        val colors = repo.categoryColors(cuisine)
        repo.updateCategory(cuisine, "Cuisine", StickerShape.DROP, colors)
        assertTrue(task("Vaisselle").sticker.color != StickerColor.PEACH) // couple déjà pris par « Loyer »
        assertEquals(3, tasks().map { it.sticker }.distinct().size) // toujours des couples différents
        repo.updateCategory(cuisine, "Cuisine", StickerShape.HEART, colors)
        assertEquals(before, tasks().associate { it.name to it.sticker })
    }

    @Test
    fun `nouvelle forme de categorie, couleur changee si le couple est deja pris`() = runBlocking<Unit> {
        val cuisine = category("Cuisine", StickerShape.HEART)
        repo.createTask("Vaisselle", once, sticker = Sticker(StickerShape.HEART, StickerColor.PEACH), categoryId = cuisine)
        repo.createTask("Loyer", once, sticker = Sticker(StickerShape.DROP, StickerColor.PEACH))
        repo.updateCategory(cuisine, "Cuisine", StickerShape.DROP)
        val v = task("Vaisselle").sticker
        assertEquals(StickerShape.DROP, v.shape)
        assertTrue(v.color != StickerColor.PEACH)
    }

    @Test
    fun `changer de categorie en modification, la tache prend la nouvelle forme`() = runBlocking<Unit> {
        val cuisine = category("Cuisine", StickerShape.HEART)
        val salon = category("Salon", StickerShape.STAR)
        repo.createTask("Balai", once, categoryId = cuisine)
        val t = task("Balai")
        repo.updateTask(t.id, "Balai", once, sticker = t.sticker, categoryId = salon)
        val after = task("Balai")
        assertEquals(salon, after.categoryId)
        assertEquals(Sticker(StickerShape.STAR, t.sticker.color), after.sticker)
        assertFalse(after.shapeCustom)
        // Modification sans toucher à la catégorie : elle reste.
        repo.updateTask(t.id, "Balai salon", once)
        assertEquals(salon, task("Balai salon").categoryId)
        // Retirer la catégorie : la gommette ne change pas.
        repo.updateTask(t.id, "Balai salon", once, categoryId = null)
        assertNull(task("Balai salon").categoryId)
        assertEquals(after.sticker, task("Balai salon").sticker)
    }

    @Test
    fun `supprimer une categorie, ses taches passent sans categorie et gardent leur gommette`() = runBlocking<Unit> {
        val cuisine = category("Cuisine", StickerShape.HEART)
        repo.createTask("Vaisselle", once, categoryId = cuisine)
        val before = task("Vaisselle").sticker
        repo.deleteCategory(cuisine)
        assertEquals(emptyList(), repo.categories())
        val t = task("Vaisselle")
        assertNull(t.categoryId)
        assertEquals(before, t.sticker)
    }

    @Test
    fun `export puis import avec les categories`() = runBlocking<Unit> {
        val cuisine = category("Cuisine", StickerShape.HEART)
        repo.createTask("Vaisselle", once, categoryId = cuisine)
        repo.createTask("Four", once, sticker = Sticker(StickerShape.SQUARE, StickerColor.AQUA), categoryId = cuisine)
        repo.createTask("Loyer", once)
        val json = repo.exportJson("0.8.0")
        val root = JSONObject(json)
        assertEquals(com.idoz.taskmanager.data.BackupFormat.FORMAT_VERSION, root.getInt("formatVersion"))
        assertEquals("Cuisine", root.getJSONArray("categories").getJSONObject(0).getString("name"))

        val other = TestEnv()
        try {
            other.repository.importBackup(assertIs<ImportParse.Valid>(BackupFormat.parse(json)).data)
            assertEquals(listOf("Cuisine"), other.repository.categories().map { it.name })
            val imported = other.repository.observeTasks().first().associateBy { it.name }
            assertEquals(cuisine, imported.getValue("Vaisselle").categoryId)
            assertTrue(imported.getValue("Four").shapeCustom)
            assertNull(imported.getValue("Loyer").categoryId)
        } finally {
            other.close()
        }
    }

    @Test
    fun `import d'un ancien export sans categories`() = runBlocking<Unit> {
        repo.createTask("Loyer", once)
        val root = JSONObject(repo.exportJson("0.7.0"))
        root.remove("categories")
        root.put("formatVersion", 1) // export d'une 0.7.x
        val tasks = root.getJSONArray("tasks")
        for (i in 0 until tasks.length()) {
            tasks.getJSONObject(i).remove("categoryId")
            tasks.getJSONObject(i).remove("shapeCustom")
        }
        val data = assertIs<ImportParse.Valid>(BackupFormat.parse(root.toString())).data
        assertEquals(emptyList(), data.categories)
        // Et l'import va jusqu'au bout.
        val other = TestEnv()
        try {
            other.repository.importBackup(data)
            assertEquals(listOf("Loyer"), other.repository.observeTasks().first().map { it.name })
        } finally {
            other.close()
        }
        assertNull(data.tasks.single().categoryId)
    }

    @Test
    fun `import refuse une categorie inconnue ou un nom en double`() = runBlocking<Unit> {
        val cuisine = category("Cuisine", StickerShape.HEART)
        repo.createTask("Vaisselle", once, categoryId = cuisine)
        val root = JSONObject(repo.exportJson("0.8.0"))
        root.getJSONArray("tasks").getJSONObject(0).put("categoryId", 99)
        assertIs<ImportParse.Invalid>(BackupFormat.parse(root.toString()))

        val dup = JSONObject(repo.exportJson("0.8.0"))
        dup.getJSONArray("categories").put(JSONObject().put("id", 2).put("name", "cuisine").put("shape", "STAR"))
        assertIs<ImportParse.Invalid>(BackupFormat.parse(dup.toString()))
    }
}
