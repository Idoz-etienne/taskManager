package com.idoz.taskmanager.notify

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.R
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.hypot
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** 0.14.5 : icône de la barre de notification = rond coché (choix du 21 déc.). */
@RunWith(AndroidJUnit4::class)
class NotificationIconTest {

    private val xml = File("src/main/res/drawable/ic_notification.xml").readText()
    private val pathData = Regex("""android:pathData="([^"]+)"""").findAll(xml).map { it.groupValues[1] }.toList()

    @Test
    fun `l icone se charge en 24 dp`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val icon = assertNotNull(context.getDrawable(R.drawable.ic_notification))
        assertTrue(icon.intrinsicWidth > 0 && icon.intrinsicWidth == icon.intrinsicHeight)
    }

    @Test
    fun `contour rond, centre sur 12 12, avec la coche evidee`() {
        assertEquals(1, pathData.size, "un seul tracé attendu")
        assertTrue(xml.contains("""android:fillType="evenOdd""""), "coche évidée : remplissage pair-impair")
        val (outline, check) = pathData.single().split(Regex("""Z\s*M""")).let { it[0] to it[1] }
        // Les points d'extrémité du contour (fin de chaque segment) sont tous à 9,5 du centre : un disque, pas un carré.
        val ends = outline.removePrefix("M").split(Regex("""\s*[CL]\s*""")).map { segment ->
            segment.trim().split(Regex("""\s+""")).last().split(",").map(String::toDouble)
        }
        assertEquals(5, ends.size)
        ends.forEach { (x, y) -> assertEquals(9.5, hypot(x - 12, y - 12), 0.01, "point ($x, $y) hors du cercle") }
        // La coche est entièrement dans le disque.
        Regex("""(\d+(?:\.\d+)?),(\d+(?:\.\d+)?)""").findAll(check).forEach {
            val (x, y) = it.destructured
            assertTrue(hypot(x.toDouble() - 12, y.toDouble() - 12) < 9.5, "coche hors du disque en ($x, $y)")
        }
    }
}
