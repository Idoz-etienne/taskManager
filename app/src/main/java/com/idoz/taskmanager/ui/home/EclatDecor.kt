package com.idoz.taskmanager.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.idoz.taskmanager.ui.theme.LocalEclat
import com.idoz.taskmanager.ui.theme.LocalPalette
import com.idoz.taskmanager.ui.theme.palette

const val TAG_ECLAT_DECOR = "eclat_decor"

/** Bande des autres écrans, sous la barre d'état (maquette) : du bord haut au dessous du titre. */
private val DECOR_BAND_HEIGHT = 118.dp

/**
 * Éclat sur tous les écrans (palier 15, maquette validée le 21 déc.) : bande teintée derrière le
 * titre et fond du bas de l'accueil, tous deux fixes derrière [content]. Avant le palier 15, ou si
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
    Box(Modifier.fillMaxSize().testTag(TAG_ECLAT_DECOR)) {
        Box(Modifier.fillMaxWidth().height(statusBar + DECOR_BAND_HEIGHT).background(colors.tint(eclat.headerTint, look.vividDecor)))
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
        CompositionLocalProvider(LocalPalette provides colors.copy(muted = colors.onBand(look.vividDecor))) { content() }
    }
}
