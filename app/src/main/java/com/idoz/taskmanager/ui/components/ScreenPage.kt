package com.idoz.taskmanager.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
 * [corner] : à droite de « Retour » ; [link] : lien d'ajout à droite du titre (« + Nouvelle tâche »).
 * Sur un téléphone étroit, le titre rapetisse pour tenir sur une ligne à côté du lien ([titleSize]).
 */
@Composable
fun ScreenHeader(
    title: String,
    onBack: () -> Unit,
    back: String = stringResource(R.string.common_back),
    corner: @Composable RowScope.() -> Unit = {},
    link: String? = null,
    onLink: () -> Unit = {},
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
        TitleRow(title, link, onLink)
    }
}

private val LinkPadding = PaddingValues(start = 4.dp, end = 12.dp)

@Composable
private fun TitleRow(title: String, link: String?, onLink: () -> Unit) {
    val titleStyle = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
    val linkStyle = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val size = remember(title, link, maxWidth, density, titleStyle, linkStyle) {
            fun width(text: String, style: TextStyle) = with(density) { measurer.measure(text, style, softWrap = false).size.width.toDp() }
            val room = if (link == null) maxWidth else maxWidth - width(link, linkStyle) - 18.dp
            titleSize(titleStyle.fontSize.value, link != null) { width(title, titleStyle.copy(fontSize = it.sp)) <= room }
        }
        val text: @Composable (Modifier) -> Unit = {
            Text(title, style = if (size == null) titleStyle else titleStyle.copy(fontSize = size.sp), modifier = it.testTag(TAG_SCREEN_TITLE))
        }
        if (link == null) {
            Box(Modifier.fillMaxWidth().heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) { text(Modifier) }
        } else if (size != null) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                text(Modifier.weight(1f))
                HeaderLink(link, linkStyle, onLink)
            }
        } else {
            // Très grands caractères : le lien passe sous le titre.
            Column(Modifier.fillMaxWidth()) {
                text(Modifier)
                HeaderLink(link, linkStyle, onLink, Modifier.align(Alignment.End))
            }
        }
    }
}

/** Plus petite taille du titre à côté d'un lien ; en dessous, le lien passe sous le titre. */
private const val MIN_TITLE = 18

/**
 * Taille du titre, en sp : la plus grande, de [normal] à [MIN_TITLE], qui [fits] sur la ligne. Null si
 * aucune ne tient. Sans lien, la taille ne change pas : le titre a toute la largeur et peut passer à la ligne.
 */
internal fun titleSize(normal: Float, hasLink: Boolean, fits: (Float) -> Boolean): Float? {
    if (!hasLink || fits(normal)) return normal
    return (normal.toInt() - 1 downTo MIN_TITLE).map { it.toFloat() }.firstOrNull(fits)
}

@Composable
private fun HeaderLink(text: String, style: TextStyle, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(onClick = onClick, contentPadding = LinkPadding, modifier = modifier) { Text(text, style = style, color = palette.ink) }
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
    link: String? = null,
    onLink: () -> Unit = {},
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
        ScreenHeader(title, onBack, back, corner, link, onLink)
        Column(
            Modifier.fillMaxWidth().testTag(TAG_SCREEN_CONTENT).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(spacing),
            content = content,
        )
    }
}
