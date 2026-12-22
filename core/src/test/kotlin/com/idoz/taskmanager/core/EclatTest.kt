package com.idoz.taskmanager.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Éclat (incrément 12, ECL-01, ECL-08, ECL-09). */
class EclatTest {

    @Test
    fun `ECL-01 seuils de chaque palier`() {
        val expected = mapOf(0 to 0, 1 to 0, 2 to 1, 4 to 1, 5 to 2, 7 to 2, 8 to 3, 11 to 3, 12 to 4, 15 to 4, 16 to 5, 19 to 5, 20 to 6, 24 to 6, 25 to 7, 29 to 7, 30 to 8, 35 to 9, 40 to 10, 45 to 11, 50 to 11, 51 to 12, 57 to 13, 63 to 14, 67 to 14, 68 to 15, 200 to Eclat.MAX_PALIER)
        expected.forEach { (badges, palier) -> assertEquals(palier, Eclat.palierFor(badges), "$badges badges") }
    }

    @Test
    fun `ECL-01 le palier ne redescend jamais`() {
        assertEquals(4, Eclat.reached(badges = 3, highest = 4), "import d'une sauvegarde plus ancienne")
        assertEquals(5, Eclat.reached(badges = 16, highest = 2))
        assertEquals(Eclat.MAX_PALIER, Eclat.reached(badges = 0, highest = 99), "valeur hors bornes ramenée au dernier palier")
        assertEquals(Eclat.MAX_PALIER, Eclat.THRESHOLDS.size)
        assertEquals(0, Eclat.reached(badges = 0, highest = -1))
    }

    @Test
    fun `ECL-09 eteint = design d'origine, palier force pour les tests`() {
        assertEquals(0, Eclat.shown(enabled = false, reached = 5))
        assertEquals(0, Eclat.shown(enabled = false, reached = 5, forced = 3))
        assertEquals(5, Eclat.shown(enabled = true, reached = 5))
        assertEquals(2, Eclat.shown(enabled = true, reached = 5, forced = 2))
        assertEquals(Eclat.MAX_PALIER, Eclat.shown(enabled = true, reached = 0, forced = 99))
    }

    @Test
    fun `ECL-02 a ECL-07 ce que montre chaque palier`() {
        val p = (0..6).map { EclatLook(it) }
        assertEquals(listOf(false, true, true, true, true, true, true), p.map { it.greetingSticker })
        assertEquals(listOf(false, false, true, true, true, true, true), p.map { it.tintedHeader })
        assertEquals(listOf(false, false, false, true, true, true, true), p.map { it.stickerChoice })
        assertEquals(listOf(false, false, false, true, true, true, true), p.map { it.hills })
        assertEquals(listOf(false, false, false, false, true, true, true), p.map { it.warmBackground })
        assertEquals(listOf(false, false, false, false, false, true, true), p.map { it.saturatedStickers })
        assertEquals(listOf(false, false, false, false, false, false, true), p.map { it.tintChoice })
        assertEquals(listOf(0, 1, 2, 2, 3, 4, 4), p.map { it.level }, "Éclat 1 à 4 ; paliers 3 et 6 = personnalisations")
    }

    @Test
    fun `ECL-11 ECL-12 choix et animation du fond au palier 5, niveau inchange`() {
        val p = (0..6).map { EclatLook(it) }
        assertEquals(listOf(false, false, false, false, false, true, true), p.map { it.backgroundChoice })
        assertEquals(listOf(false, false, false, false, false, true, true), p.map { it.animatedBackground })
        assertEquals(4, EclatLook(5).level, "le palier 5 reste « Éclat 4 » malgré sa personnalisation")
        assertEquals(EclatPerso.BACKGROUND, EclatPerso.entries.single { it.palier == 5 })
    }

    @Test
    fun `ECL-08 annonce une seule fois, avec les personnalisations debloquees`() {
        assertNull(Eclat.announcement(enabled = true, reached = 2, announced = 2))
        assertNull(Eclat.announcement(enabled = false, reached = 3, announced = 0), "pas d'annonce éclat éteint")

        val p1 = Eclat.announcement(enabled = true, reached = 1, announced = 0)!!
        assertEquals("Hokori s'illumine un peu.", p1.title)
        assertNull(p1.detail)

        val p3 = Eclat.announcement(enabled = true, reached = 3, announced = 2)!!
        assertEquals("Nouveau : vous pouvez choisir la gommette de l'accueil dans Réglages.", p3.detail)

        // Plusieurs paliers d'un coup (mise à jour, import) : une seule annonce, celle du plus haut.
        val all = Eclat.announcement(enabled = true, reached = 6, announced = 0)!!
        assertEquals(6, all.palier)
        assertEquals(
            "Nouveau : vous pouvez choisir la gommette de l'accueil, le fond du bas de l'accueil et la teinte de l'en-tête dans Réglages.",
            all.detail,
        )
        val p5 = Eclat.announcement(enabled = true, reached = 5, announced = 4)!!
        assertEquals("Nouveau : vous pouvez choisir le fond du bas de l'accueil dans Réglages.", p5.detail)
        assertEquals(6, Eclat.announcedAfter(reached = 6, announced = 0))
        assertEquals(4, Eclat.announcedAfter(reached = 2, announced = 4))
    }

    @Test
    fun `palier 7 - etincelles a la coche, eclat 5`() {
        assertFalse(EclatLook(6).sparks)
        assertTrue(EclatLook(7).sparks)
        assertEquals(5, EclatLook(7).level)
        assertNull(Eclat.announcement(enabled = true, reached = 7, announced = 6)!!.detail, "rien à choisir")
    }

    @Test
    fun `palier 8 - animation de fin de journee a choisir, meme niveau`() {
        assertFalse(EclatLook(7).finaleChoice)
        assertTrue(EclatLook(8).finaleChoice)
        assertEquals(5, EclatLook(8).level)
        assertEquals(
            "Nouveau : vous pouvez choisir l'animation de fin de journée dans Réglages.",
            Eclat.announcement(enabled = true, reached = 8, announced = 7)!!.detail,
        )
    }

    @Test
    fun `paliers 9 a 12 - motif, decor soutenu, choix des etincelles, reflet`() {
        val p = (8..12).map { EclatLook(it) }
        assertEquals(listOf(false, true, true, true, true), p.map { it.headerMotif })
        assertEquals(listOf(false, false, true, true, true), p.map { it.vividDecor })
        assertEquals(listOf(false, false, false, true, true), p.map { it.sparkChoice })
        assertEquals(listOf(false, false, false, false, true), p.map { it.stickerSheen })
        assertEquals(listOf(5, 6, 7, 7, 8), p.map { it.level }, "Éclat 6, 7 et 8 ; palier 11 = personnalisation")
        assertEquals(setOf(EclatElement.COLORS), EclatLook(9).arrivalsSince(8))
        assertEquals(setOf(EclatElement.COLORS), EclatLook(10).arrivalsSince(9))
        assertTrue(EclatLook(12).arrivalsSince(10).isEmpty())
        assertEquals(
            "Nouveau : vous pouvez choisir la forme et la couleur des étincelles dans Réglages.",
            Eclat.announcement(enabled = true, reached = 11, announced = 10)!!.detail,
        )
    }

    @Test
    fun `palier 11 - forme des etincelles selon le choix`() {
        val task = Sticker(StickerShape.DROP, StickerColor.BLUE)
        assertNull(SparkChoice().shapeFor(task), "étoile à 4 branches par défaut")
        assertEquals(StickerShape.HEART, SparkChoice(SparkShape.STICKER, StickerShape.HEART).shapeFor(task))
        assertEquals(StickerShape.DROP, SparkChoice(SparkShape.TASK, StickerShape.HEART).shapeFor(task))
    }

    @Test
    fun `paliers 13 a 15 - silence, degrade du calendrier, eclat partout`() {
        assertNull(Eclat.announcement(enabled = true, reached = 13, announced = 12), "rien de neuf au palier 13")
        assertEquals(8, EclatLook(13).level)
        assertFalse(EclatLook(13).calendarGradient)
        assertTrue(EclatLook(14).calendarGradient)
        assertEquals("Hokori s'illumine un peu.", Eclat.announcement(enabled = true, reached = 14, announced = 12)!!.title)
        assertFalse(EclatLook(14).everywhere)
        assertTrue(EclatLook(15).everywhere)
        assertEquals(listOf(9, 10), listOf(14, 15).map { EclatLook(it).level })
        assertEquals("Hokori a trouvé tout son éclat.", Eclat.announcement(enabled = true, reached = 15, announced = 14)!!.title)
    }

    @Test
    fun `seul l'element nouveau s'anime`() {
        assertEquals(setOf(EclatElement.STICKER), EclatLook(1).arrivalsSince(0))
        assertEquals(setOf(EclatElement.HEADER), EclatLook(2).arrivalsSince(1))
        assertEquals(setOf(EclatElement.HILLS), EclatLook(3).arrivalsSince(2))
        assertEquals(setOf(EclatElement.COLORS), EclatLook(4).arrivalsSince(3))
        assertEquals(setOf(EclatElement.COLORS), EclatLook(5).arrivalsSince(4))
        assertTrue(EclatLook(6).arrivalsSince(5).isEmpty(), "palier 6 : seulement une personnalisation")
        assertEquals(EclatElement.entries.toSet(), EclatLook(6).arrivalsSince(0))
        assertFalse(EclatLook.ORIGINAL.greetingSticker)
    }
}
