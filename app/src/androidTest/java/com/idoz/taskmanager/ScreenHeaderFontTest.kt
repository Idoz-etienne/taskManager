package com.idoz.taskmanager

import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.core.EclatLook
import com.idoz.taskmanager.ui.components.HeaderLink
import com.idoz.taskmanager.ui.components.ScreenPage
import com.idoz.taskmanager.ui.components.TAG_SCREEN_CONTENT
import com.idoz.taskmanager.ui.components.TAG_SCREEN_TITLE
import com.idoz.taskmanager.ui.home.EclatDecor
import com.idoz.taskmanager.ui.home.TAG_ECLAT_DECOR_BAND
import com.idoz.taskmanager.ui.theme.EclatTheme
import com.idoz.taskmanager.ui.theme.LocalEclat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs
import kotlin.test.assertTrue

/** Très grands caractères (réglage du téléphone) : la couleur grandit avec l'en-tête (1.15.2). */
@RunWith(AndroidJUnit4::class)
class ScreenHeaderFontTest {

    @get:Rule val compose = createComposeRule()

    @Test
    fun la_couleur_grandit_avec_les_tres_grands_caracteres() {
        compose.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(
                LocalEclat provides EclatTheme(look = EclatLook(15)),
                LocalDensity provides Density(density, fontScale = 2f),
            ) {
                EclatDecor(on = true) {
                    ScreenPage("Catégories", onBack = {}, spacing = 10.dp, action = { HeaderLink("+ Nouvelle catégorie") {} }) {
                        Text("Contenu")
                    }
                }
            }
        }
        compose.waitForIdle()
        val title = compose.onNodeWithTag(TAG_SCREEN_TITLE).getUnclippedBoundsInRoot()
        val band = compose.onNodeWithTag(TAG_ECLAT_DECOR_BAND).getUnclippedBoundsInRoot()
        val content = compose.onNodeWithTag(TAG_SCREEN_CONTENT).getUnclippedBoundsInRoot()
        assertTrue(title.bottom < band.bottom, "le titre tient dans la couleur")
        assertTrue(abs((content.top - band.bottom).value - 16f) < 1f, "le contenu commence sous la couleur")
    }
}
