package com.idoz.taskmanager.f8

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.core.StickerColor
import com.idoz.taskmanager.data.Appearance
import com.idoz.taskmanager.data.UserSettings
import com.idoz.taskmanager.ui.theme.DarkPalette
import com.idoz.taskmanager.ui.theme.DoneGreen
import com.idoz.taskmanager.ui.theme.LightPalette
import com.idoz.taskmanager.ui.theme.MissedRed
import com.idoz.taskmanager.ui.theme.paletteBetween
import com.idoz.taskmanager.ui.theme.tint
import com.idoz.taskmanager.ui.theme.toColor
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.max
import kotlin.math.min
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** F8 : palette sombre lisible, gommettes visibles sur le fond sombre, réglage « Mode sombre ». */
@RunWith(AndroidJUnit4::class)
class DarkPaletteTest {

    private fun contrast(a: Color, b: Color): Double {
        val la = a.luminance() + 0.05
        val lb = b.luminance() + 0.05
        return (max(la, lb) / min(la, lb)).toDouble()
    }

    @Test
    fun `textes lisibles en sombre comme en clair`() {
        for (p in listOf(LightPalette, DarkPalette)) {
            assertTrue(contrast(p.ink, p.background) >= 7.0, "texte sur fond ${p.dark}")
            assertTrue(contrast(p.ink, p.card) >= 7.0, "texte sur carte ${p.dark}")
            // Le gris secondaire clair d'origine (3,85) est gardé ; le sombre vise 4,5.
            assertTrue(contrast(p.muted, p.card) >= if (p.dark) 4.5 else 3.5, "secondaire sur carte ${p.dark}")
            assertTrue(contrast(p.onButton, p.button) >= 7.0, "bouton principal ${p.dark}")
            assertTrue(contrast(p.ink, p.chip) >= 7.0, "puce ${p.dark}")
        }
    }

    @Test
    fun `gommettes et statuts visibles sur le fond sombre`() {
        val bg = DarkPalette.background
        StickerColor.entries.forEach { c ->
            assertTrue(contrast(c.toColor(), bg) >= 3.0, "pastel $c")
            assertTrue(contrast(c.toColor(saturated = true), bg) >= 3.0, "pastel saturé $c")
        }
        assertTrue(contrast(DoneGreen, bg) >= 3.0)
        assertTrue(contrast(MissedRed, bg) >= 3.0)
        // Le liseré sombre détache la gommette du pastel.
        StickerColor.entries.forEach { assertTrue(contrast(it.toColor(), DarkPalette.stickerEdge) >= 3.0) }
    }

    @Test
    fun `bande et vagues assombries, plus sombres que les cartes`() {
        StickerColor.entries.forEach { c ->
            val t = DarkPalette.tint(c)
            assertTrue(t.luminance() < DarkPalette.ink.luminance() / 4, "bande $c")
            val (back, front) = DarkPalette.waves(c, saturated = false)
            assertTrue(contrast(DarkPalette.ink, back) >= 7.0, "vague arrière $c")
            assertTrue(contrast(DarkPalette.ink, front) >= 7.0, "vague avant $c")
        }
        assertEquals(StickerColor.BLUE.tint(), LightPalette.tint(StickerColor.BLUE))
    }

    @Test
    fun `changement de mode - le fond d'abord, puis les textes, puis les blocs`() {
        assertEquals(LightPalette, paletteBetween(0f, 0f, 0f))
        assertEquals(DarkPalette, paletteBetween(1f, 1f, 1f))
        // À mi-parcours vers le sombre : fond déjà sombre, blocs encore clairs.
        with(paletteBetween(background = 1f, text = 0.5f, blocks = 0f)) {
            assertEquals(DarkPalette.background, background)
            assertEquals(LightPalette.card, card)
        }
        // Vers le clair : même ordre.
        with(paletteBetween(background = 0f, text = 0.5f, blocks = 1f)) {
            assertEquals(LightPalette.background, background)
            assertEquals(DarkPalette.card, card)
        }
    }

    @Test
    fun `apparence - comme le telephone par defaut, retenue`() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefs = ctx.getSharedPreferences("f8-test", android.content.Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        assertEquals(Appearance.SYSTEM, UserSettings(prefs).appearance.value)
        UserSettings(prefs).setAppearance(Appearance.DARK)
        assertEquals(Appearance.DARK, UserSettings(prefs).appearance.value)
    }

    @Test
    fun `palier 10 - decor plus soutenu, textes toujours lisibles`() {
        for (p in listOf(LightPalette, DarkPalette)) {
            StickerColor.entries.forEach { c ->
                val band = p.tint(c, vivid = true)
                assertTrue(band != p.tint(c), "bande $c, sombre ${p.dark}")
                assertTrue(contrast(p.ink, band) >= 7.0, "texte sur la bande $c, sombre ${p.dark}")
                assertTrue(contrast(p.onBand(vivid = true), band) >= 3.9, "message du jour sur la bande $c, sombre ${p.dark}")
                // Vagues : deux tons différents de la couleur de l'en-tête (22 déc.).
                val (back, front) = p.waves(c, saturated = true, vivid = true)
                assertTrue(back != front && back != p.background, "deux tons $c, sombre ${p.dark}")
                assertTrue(contrast(p.ink, back) >= 5.0, "vague arrière $c, sombre ${p.dark}")
                assertTrue(contrast(p.ink, front) >= 5.0, "vague avant $c, sombre ${p.dark}")
            }
        }
        // Lavande de la maquette (#DFD5F5), à un arrondi près.
        val lavender = LightPalette.tint(StickerColor.LAVENDER, vivid = true)
        assertEquals(0xDF / 255f, lavender.red, 0.01f)
        assertEquals(0xD5 / 255f, lavender.green, 0.01f)
        assertEquals(0xF5 / 255f, lavender.blue, 0.01f)
    }
}
