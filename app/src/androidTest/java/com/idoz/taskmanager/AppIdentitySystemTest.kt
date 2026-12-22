package com.idoz.taskmanager

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Sur appareil réel : le lanceur voit l'application sous le nom « Hokori », et l'icône
 * (gommette rose décollée) se dessine réellement, dégradés et clip compris.
 */
@RunWith(AndroidJUnit4::class)
class AppIdentitySystemTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val pm = context.packageManager

    private fun launcherEntry() = assertNotNull(
        pm.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(context.packageName),
            0,
        ).firstOrNull(),
        "aucune activité visible dans le lanceur",
    )

    @Test
    fun le_lanceur_affiche_l_application_sous_le_nom_hokori() {
        // APK debug : « Hokori-debug », à côté de la vraie app « Hokori » (1.0.0), paquet .debug.
        assertEquals("Hokori-debug", launcherEntry().loadLabel(pm).toString())
        assertEquals("com.idoz.taskmanager.debug", context.packageName)
    }

    @Test
    fun l_icone_du_lanceur_se_dessine_avec_la_gommette_rose_au_centre() {
        val icon = launcherEntry().loadIcon(pm)
        val size = 216
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        icon.setBounds(0, 0, size, size)
        icon.draw(Canvas(bitmap))
        // L'icône adaptative n'affiche que les 72 dp centraux des 108 dp du calque, agrandis.
        // Point (44, 44) du calque : dans la gommette, hors coche et hors rabat.
        fun px(v: Int) = (v - 18) * size / 72
        val center = bitmap.getPixel(px(44), px(44))
        val pink = Color.parseColor("#F4B8C8")
        assertTrue(
            Color.red(center) > Color.blue(center) && Color.alpha(center) == 255,
            "pixel attendu proche de #%06X, obtenu #%08X".format(pink and 0xFFFFFF, center),
        )
    }
}
