package com.idoz.taskmanager

import android.graphics.drawable.AdaptiveIconDrawable
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.content.Context
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Nom affiché et icône du lanceur (logo Hokori, gommette décollée). */
@RunWith(AndroidJUnit4::class)
class AppIdentityTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `le nom affiche de l application est Hokori`() {
        // Les tests tournent sur l'APK debug, nommé « Hokori-debug » depuis la 1.0.0 (la vraie app : « Hokori »).
        assertEquals("Hokori-debug", context.getString(R.string.app_name))
        assertEquals("Hokori-debug", context.applicationInfo.loadLabel(context.packageManager).toString())
    }

    @Test
    fun `l icone du lanceur est adaptative et son premier plan vectoriel se charge`() {
        val icon = context.getDrawable(R.mipmap.ic_launcher)
        assertTrue(icon is AdaptiveIconDrawable, "icône adaptative attendue, obtenu $icon")
        val foreground = assertNotNull(context.getDrawable(R.drawable.ic_launcher_foreground))
        assertTrue(foreground.intrinsicWidth > 0 && foreground.intrinsicHeight > 0)
    }
}
