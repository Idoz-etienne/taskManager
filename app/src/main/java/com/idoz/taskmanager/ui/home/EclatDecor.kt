package com.idoz.taskmanager.ui.home

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.idoz.taskmanager.ui.theme.LocalEclat
import com.idoz.taskmanager.ui.theme.LocalPalette
import com.idoz.taskmanager.ui.theme.palette

const val TAG_ECLAT_DECOR = "eclat_decor"
const val TAG_ECLAT_DECOR_BAND = "eclat_decor_band"

/** Défilement et hauteur d'en-tête, en px, de l'écran affiché : la bande suit son titre. */
internal class DecorScroll {
    var state by mutableStateOf<ScrollState?>(null)
    var header by mutableIntStateOf(0)
    fun offset(): Int = state?.value ?: 0
}

private val LocalDecorScroll = staticCompositionLocalOf<DecorScroll?> { null }

/**
 * Défilement d'un écran entier, titre compris : la bande teintée du palier 15 défile avec lui. Un
 * écran dont le titre reste en place (Mes tâches) ne l'utilise pas : sa bande reste aussi.
 */
@Composable
fun rememberDecorScroll(): ScrollState {
    val scroll = rememberScrollState()
    val decor = LocalDecorScroll.current
    DisposableEffect(decor, scroll) {
        decor?.state = scroll
        onDispose { if (decor?.state === scroll) decor.state = null }
    }
    return scroll
}

/** À appeler avec la hauteur de l'en-tête affiché : la bande s'arrête exactement avec lui. */
@Composable
internal fun rememberDecorHeader(): (Int) -> Unit {
    val decor = LocalDecorScroll.current
    return remember(decor) { { height: Int -> decor?.header = height } }
}

/** Hauteur de l'en-tête commun en taille de caractères ordinaire, avant sa première mesure. */
private val DECOR_BAND_HEIGHT = 118.dp

/**
 * Éclat sur tous les écrans (palier 15, maquette validée le 21 déc.) : bande teintée derrière le
 * titre, qui défile avec lui (retour du 22 déc., voir [rememberDecorScroll]), et fond du bas de
 * l'accueil, fixe, tous deux derrière [content]. Avant le palier 15, ou si
 * l'écran n'est pas décoré ([on] faux : l'accueil, qui a le sien), [content] seul.
 */
@Composable
fun EclatDecor(on: Boolean, content: @Composable () -> Unit) {
    val eclat = LocalEclat.current
    val look = eclat.look
    if (!on || !look.everywhere) {
        content()
        return
    }
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val colors = palette
    val scroll = remember { DecorScroll() }
    val bandHeight = if (scroll.header == 0) DECOR_BAND_HEIGHT else with(LocalDensity.current) { scroll.header.toDp() }
    Box(Modifier.fillMaxSize().testTag(TAG_ECLAT_DECOR)) {
        Box(Modifier.offset { IntOffset(0, -scroll.offset()) }.testTag(TAG_ECLAT_DECOR_BAND).fillMaxWidth().height(statusBar + bandHeight).background(colors.tint(eclat.headerTint, look.vividDecor)))
        EclatBackdrop(
            background = eclat.background,
            color = eclat.headerTint,
            saturated = look.saturatedStickers,
            animated = look.animatedBackground,
            arrival = rememberEclatArrival(emptySet(), blocked = false, onPlayed = {}),
            finale = rememberFinale(com.idoz.taskmanager.core.EclatFinale.NONE, due = false, onPlayed = {}),
            modifier = Modifier.align(Alignment.BottomCenter),
            vivid = look.vividDecor,
        )
        // Textes secondaires un peu plus foncés en clair : ils passent sur la bande et les collines.
        CompositionLocalProvider(LocalPalette provides colors.copy(muted = colors.onBand(look.vividDecor)), LocalDecorScroll provides scroll) { content() }
    }
}
