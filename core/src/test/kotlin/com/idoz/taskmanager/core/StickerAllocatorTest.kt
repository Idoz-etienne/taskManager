package com.idoz.taskmanager.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StickerAllocatorTest {

    @Test
    fun `l'ordre couvre les 64 couples sans doublon`() {
        assertEquals(64, StickerAllocator.order.toSet().size)
    }

    @Test
    fun `les 8 premieres gommettes ont toutes une forme et une couleur differentes`() {
        val first = StickerAllocator.order.take(8)
        assertEquals(8, first.map { it.shape }.toSet().size)
        assertEquals(8, first.map { it.color }.toSet().size)
    }

    @Test
    fun `premiere tache recoit la premiere gommette`() {
        val result = StickerAllocator.allocate(emptyList())
        assertEquals(StickerAllocator.order.first(), result.sticker)
        assertFalse(result.isDuplicate)
    }

    @Test
    fun `une gommette deja prise n'est pas reattribuee`() {
        val used = StickerAllocator.order.take(3)
        val result = StickerAllocator.allocate(used)
        assertEquals(StickerAllocator.order[3], result.sticker)
        assertFalse(result.isDuplicate)
    }

    @Test
    fun `une gommette liberee redevient disponible`() {
        val used = StickerAllocator.order.take(5) - StickerAllocator.order[1]
        assertEquals(StickerAllocator.order[1], StickerAllocator.allocate(used).sticker)
    }

    @Test
    fun `quand les 64 couples sont pris, doublon signale sur le moins utilise`() {
        val used = StickerAllocator.order + StickerAllocator.order.first()
        val result = StickerAllocator.allocate(used)
        assertTrue(result.isDuplicate)
        assertEquals(StickerAllocator.order[1], result.sticker)
    }

    @Test
    fun `aucune couleur de tache n'est verte, rouge ou grise`() {
        val names = StickerColor.entries.map { it.name }
        listOf("GREEN", "RED", "GREY", "GRAY").forEach { assertFalse(it in names) }
    }
}
