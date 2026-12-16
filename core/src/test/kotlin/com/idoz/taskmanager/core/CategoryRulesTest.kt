package com.idoz.taskmanager.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Règles des catégories (incrément 8, US-46 à US-50). */
class CategoryRulesTest {

    private val cuisine = Category(1, "Cuisine", StickerShape.STAR)
    private val salle = Category(2, "Salle de bain", StickerShape.DROP)

    @Test
    fun `nom vide ou trop long refuse`() {
        assertEquals(CategoryRules.NameError.EMPTY, CategoryRules.validateName("   ", emptyList()))
        assertEquals(CategoryRules.NameError.TOO_LONG, CategoryRules.validateName("x".repeat(31), emptyList()))
        assertNull(CategoryRules.validateName("x".repeat(30), emptyList()))
    }

    @Test
    fun `nom en double refuse, sans tenir compte de la casse, des accents ni des espaces`() {
        val existing = listOf(cuisine, Category(3, "Entrée", StickerShape.CIRCLE))
        assertEquals(CategoryRules.NameError.DUPLICATE, CategoryRules.validateName("cuisine", existing))
        assertEquals(CategoryRules.NameError.DUPLICATE, CategoryRules.validateName("  CUISINE ", existing))
        assertEquals(CategoryRules.NameError.DUPLICATE, CategoryRules.validateName("entree", existing))
        assertNull(CategoryRules.validateName("Cuisine d'été", existing))
    }

    @Test
    fun `renommer une categorie avec son propre nom est permis`() {
        assertNull(CategoryRules.validateName("CUISINE", listOf(cuisine), ownId = 1))
    }

    @Test
    fun `forme par defaut, premiere non utilisee par une autre categorie`() {
        assertEquals(StickerShape.CIRCLE, CategoryRules.defaultShape(emptyList()))
        assertEquals(StickerShape.SQUARE, CategoryRules.defaultShape(listOf(StickerShape.CIRCLE)))
        assertEquals(StickerShape.CIRCLE, CategoryRules.defaultShape(listOf(StickerShape.STAR, StickerShape.DROP)))
    }

    @Test
    fun `au dela de 8 categories, la forme la moins utilisee est reproposee`() {
        val all = StickerShape.entries
        assertEquals(StickerShape.CIRCLE, CategoryRules.defaultShape(all))
        assertEquals(StickerShape.SQUARE, CategoryRules.defaultShape(all + StickerShape.CIRCLE))
        assertEquals(
            StickerShape.HEART,
            CategoryRules.defaultShape(all + all.filter { it != StickerShape.HEART }),
        )
    }

    @Test
    fun `gommette de categorie, la couleur est gardee si le couple est libre`() {
        val a = CategoryRules.stickerFor(StickerShape.STAR, StickerColor.PEACH, emptyList())
        assertEquals(Sticker(StickerShape.STAR, StickerColor.PEACH), a.sticker)
        assertFalse(a.isDuplicate)
    }

    @Test
    fun `gommette de categorie, sinon premiere couleur libre de la forme`() {
        val used = listOf(Sticker(StickerShape.STAR, StickerColor.PEACH))
        val a = CategoryRules.stickerFor(StickerShape.STAR, StickerColor.PEACH, used)
        assertEquals(StickerShape.STAR, a.sticker.shape)
        assertTrue(a.sticker.color != StickerColor.PEACH)
        assertFalse(a.isDuplicate)
        // Sans couleur préférée : l'ordre de l'attribution automatique.
        val first = StickerAllocator.order.first { it.shape == StickerShape.STAR }
        assertEquals(first, CategoryRules.stickerFor(StickerShape.STAR, null, emptyList()).sticker)
    }

    @Test
    fun `gommette de categorie, 8 couleurs prises donne un doublon`() {
        val used = StickerColor.entries.map { Sticker(StickerShape.STAR, it) }
        val a = CategoryRules.stickerFor(StickerShape.STAR, StickerColor.AQUA, used)
        assertEquals(Sticker(StickerShape.STAR, StickerColor.AQUA), a.sticker)
        assertTrue(a.isDuplicate)
        val b = CategoryRules.stickerFor(StickerShape.STAR, null, used + Sticker(StickerShape.STAR, StickerColor.BLUE))
        assertEquals(StickerShape.STAR, b.sticker.shape)
        assertTrue(b.sticker.color != StickerColor.BLUE)
        assertTrue(b.isDuplicate)
    }

    private fun task(id: Long, name: String, category: Long?) = Task(
        id, name, Sticker(StickerShape.CIRCLE, StickerColor.BLUE), Schedule.Fixed(LocalDate.of(2026, 12, 15)),
        categoryId = category,
    )

    @Test
    fun `groupes par categorie dans l'ordre des noms, puis sans categorie`() {
        val tasks = listOf(task(1, "Balai", 2), task(2, "Loyer", null), task(3, "Vaisselle", 1), task(4, "Évier", 1))
        val groups = CategoryRules.group(tasks, listOf(salle, cuisine))
        assertEquals(listOf("Cuisine", "Salle de bain", null), groups.map { it.category?.name })
        assertEquals(listOf("Vaisselle", "Évier"), groups[0].tasks.map { it.name })
        assertEquals(listOf("Loyer"), groups[2].tasks.map { it.name })
    }

    @Test
    fun `sections vides omises, categorie inconnue rangee sans categorie`() {
        val groups = CategoryRules.group(listOf(task(1, "Balai", 99)), listOf(cuisine))
        assertEquals(1, groups.size)
        assertNull(groups.single().category)
        assertEquals(emptyList(), CategoryRules.group(emptyList(), listOf(cuisine)))
    }

    @Test
    fun `ordre des categories insensible a la casse et aux accents`() {
        val list = listOf(Category(1, "salon", StickerShape.CIRCLE), Category(2, "Entrée", StickerShape.CIRCLE), Category(3, "Bureau", StickerShape.CIRCLE))
        assertEquals(listOf("Bureau", "Entrée", "salon"), CategoryRules.sorted(list).map { it.name })
    }
}

/** Puces de catégorie du formulaire sur 2 lignes au plus (0.8.1). */
class ChipRowsTest {
    @Test
    fun `peu de puces, une seule ligne`() {
        assertEquals(listOf(listOf(1, 2, 3)), ChipRows.split(listOf(1, 2, 3)))
        assertEquals(emptyList(), ChipRows.split(emptyList<Int>()))
    }

    @Test
    fun `au dela, deux lignes, la premiere un peu plus longue`() {
        assertEquals(listOf(listOf(1, 2), listOf(3, 4)), ChipRows.split(listOf(1, 2, 3, 4)))
        assertEquals(listOf(listOf(1, 2, 3), listOf(4, 5)), ChipRows.split(listOf(1, 2, 3, 4, 5)))
        val many = (1..21).toList()
        assertEquals(listOf(11, 10), ChipRows.split(many).map { it.size })
    }
}
