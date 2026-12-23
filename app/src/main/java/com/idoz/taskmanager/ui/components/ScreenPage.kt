package com.idoz.taskmanager.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.idoz.taskmanager.R
import com.idoz.taskmanager.ui.home.rememberDecorHeader
import com.idoz.taskmanager.ui.home.rememberDecorScroll
import com.idoz.taskmanager.ui.theme.palette

const val TAG_SCREEN_BACK = "screen_back"
const val TAG_SCREEN_TITLE = "screen_title"
const val TAG_SCREEN_CONTENT = "screen_content"

/** Marge de part et d'autre de tous les écrans. */
val ScreenMargin = 20.dp

/** Entre le bas de l'en-tête (donc de sa couleur, au palier 15) et le contenu. */
private val HEADER_GAP = 16.dp

/**
 * En-tête commun à tous les écrans sauf l'accueil (maquette validée le 23 déc.) : « Retour » puis le
 * titre, toujours à la même hauteur, avec ou sans éclat. Sa hauteur est celle de la bande teintée du
 * palier 15 : rien ne peut donc se trouver à cheval sur sa limite, même avec de très grands caractères.
 * [corner] : à droite de « Retour » ; [action] : à droite du titre (« + Nouvelle tâche »).
 */
@Composable
fun ScreenHeader(
    title: String,
    onBack: () -> Unit,
    back: String = stringResource(R.string.common_back),
    corner: @Composable RowScope.() -> Unit = {},
    action: @Composable RowScope.() -> Unit = {},
) {
    val onHeight = rememberDecorHeader()
    Column(
        Modifier
            .padding(bottom = HEADER_GAP)
            .fillMaxWidth()
            .onSizeChanged { onHeight(it.height) }
            .padding(top = 8.dp, bottom = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            TextButton(onClick = onBack, modifier = Modifier.testTag(TAG_SCREEN_BACK)) { Text(back) }
            Spacer(Modifier.weight(1f))
            corner()
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f).testTag(TAG_SCREEN_TITLE),
            )
            action()
        }
    }
}

/** Lien d'ajout de l'en-tête, à droite du titre. */
@Composable
fun HeaderLink(text: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) { Text(text, color = palette.ink, fontWeight = FontWeight.Bold) }
}

/**
 * Écran qui défile en entier, en-tête compris. « Mes tâches », dont la recherche reste en place,
 * n'utilise que [ScreenHeader]. [modifier] s'applique à la zone visible, avant le défilement.
 */
@Composable
fun ScreenPage(
    title: String,
    onBack: () -> Unit,
    spacing: Dp,
    modifier: Modifier = Modifier,
    scroll: ScrollState = rememberDecorScroll(),
    back: String = stringResource(R.string.common_back),
    corner: @Composable RowScope.() -> Unit = {},
    action: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
            .then(modifier)
            .verticalScroll(scroll)
            .padding(horizontal = ScreenMargin),
    ) {
        ScreenHeader(title, onBack, back, corner, action)
        Column(
            Modifier.fillMaxWidth().testTag(TAG_SCREEN_CONTENT).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(spacing),
            content = content,
        )
    }
}
