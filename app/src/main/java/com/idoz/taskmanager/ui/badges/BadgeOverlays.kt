package com.idoz.taskmanager.ui.badges

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.idoz.taskmanager.R
import com.idoz.taskmanager.core.BadgeCell
import com.idoz.taskmanager.core.BadgeFamily
import com.idoz.taskmanager.core.EclatAnnouncement
import com.idoz.taskmanager.ui.components.Sparkle
import com.idoz.taskmanager.ui.fullDateLabel
import com.idoz.taskmanager.ui.theme.Ink
import com.idoz.taskmanager.ui.theme.tint
import com.idoz.taskmanager.ui.theme.palette

const val TAG_BADGE_POPIN = "badge_popin"
const val TAG_BADGE_SHEET = "badge_sheet"
const val TAG_BADGE_MORE = "badge_popin_more"

/** Arrête les touchers sous un voile. */
private fun Modifier.swallowTouches() = pointerInput(Unit) { detectTapGestures { } }

/**
 * Fiche d'un badge gagné (BAD-04, maquette validée) : volet du bas, grand badge animé à
 * l'ouverture, nom, texte, « Comment : … », date de gain, « Rejouer l'animation ».
 */
@Composable
fun BadgeSheet(cell: BadgeCell, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    var replay by remember(cell) { mutableIntStateOf(0) }
    val closeLabel = stringResource(R.string.common_close)
    Box(
        // Toucher le voile ferme la fiche. Pas de `clickable` ici : il fusionnerait la sémantique
        // de toute la fiche (boutons, textes) dans le voile.
        Modifier.fillMaxSize().background(Ink.copy(alpha = 0.45f))
            .pointerInput(onClose) { detectTapGestures { onClose() } },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier.fillMaxWidth()
                .background(MaterialTheme.colorScheme.background, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .swallowTouches()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 28.dp)
                .testTag(TAG_BADGE_SHEET),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(Modifier.width(40.dp).height(5.dp).background(ButtonBorder, RoundedCornerShape(3.dp)))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    familyLabel(cell),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = BadgeMuted,
                    modifier = Modifier.background(BadgeChip, RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
                )
                Box(
                    Modifier.size(44.dp).clickable(onClick = onClose).semantics { contentDescription = closeLabel },
                    contentAlignment = Alignment.Center,
                ) { Text("✕", fontSize = 22.sp, color = BadgeMuted) }
            }
            BadgeArt(cell.def, earned = true, size = 200.dp, playKey = cell to replay)
            Text(cell.def.name, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = palette.ink, textAlign = TextAlign.Center)
            Text(cell.def.text, fontSize = 17.sp, lineHeight = 24.sp, textAlign = TextAlign.Center, color = palette.ink)
            Column(
                Modifier.fillMaxWidth().background(palette.card, RoundedCornerShape(14.dp))
                    .border(1.dp, BadgeBorder, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val how = stringResource(R.string.badge_how)
                Text(
                    androidx.compose.ui.text.buildAnnotatedString {
                        pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold))
                        append(how)
                        pop()
                        append(" ${cell.def.how}")
                    },
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = palette.ink,
                )
                cell.earnedOn?.let { Text(stringResource(R.string.badge_earned_on, it.fullDateLabel()), fontSize = 14.sp, color = BadgeMuted) }
            }
            OutlinedButton(
                onClick = { replay++ },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, ButtonBorder),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = palette.card, contentColor = palette.ink),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.badge_replay), fontSize = 15.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun familyLabel(cell: BadgeCell) = when (cell.def.family) {
    BadgeFamily.YEARLY -> stringResource(R.string.badge_family_yearly, cell.year)
    BadgeFamily.SURPRISE -> stringResource(R.string.badge_family_surprise, cell.year)
    BadgeFamily.HERITAGE -> stringResource(R.string.badges_heritage)
}

/**
 * Popin des nouveaux badges (BAD-05, maquettes validées) : 1 badge en grand avec son texte ;
 * 2 côte à côte avec texte ; 3–4 en grille 2×2 (nom seul) ; 5 et plus : 3 badges et une case
 * « +N » qui ouvre la galerie. Les animations se jouent l'une après l'autre.
 */
@Composable
fun BadgePopin(
    cells: List<BadgeCell>,
    onOpen: (BadgeCell) -> Unit,
    onGallery: () -> Unit,
    onClose: () -> Unit,
    /** Palier d'éclat franchi avec ces badges (incrément 12) : annoncé dans la popin. */
    eclat: EclatAnnouncement? = null,
) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    val shown = if (cells.size > 4) cells.take(3) else cells
    // Départ de chaque animation : après la fin de la précédente.
    val delays = remember(cells) {
        shown.runningFold(0) { acc, c -> acc + runCatching { BadgeAssets.anim(context, c.def.code).duration }.getOrDefault(1500) }
    }
    val title = if (cells.size == 1) stringResource(R.string.badge_popin_title_one) else stringResource(R.string.badge_popin_title_many, cells.size)
    val popinDescription = stringResource(if (cells.size == 1) R.string.badge_popin_desc_one else R.string.badge_popin_desc_many)
    Box(
        Modifier.fillMaxSize().background(Ink.copy(alpha = 0.55f)).swallowTouches().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.fillMaxWidth()
                .shadow(16.dp, RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.background, RoundedCornerShape(24.dp))
                .verticalScroll(rememberScrollState())
                .padding(start = 22.dp, end = 22.dp, top = 24.dp, bottom = 20.dp)
                .testTag(TAG_BADGE_POPIN)
                .semantics { contentDescription = popinDescription },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = BadgeMuted, letterSpacing = 0.56.sp)
            when (shown.size) {
                1 -> {
                    val c = shown[0]
                    BadgeArt(c.def, earned = true, size = 170.dp, playKey = c)
                    Text(c.def.name, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = palette.ink, textAlign = TextAlign.Center)
                    Text(c.def.text, fontSize = 16.sp, lineHeight = 22.sp, textAlign = TextAlign.Center, color = palette.ink)
                }
                2 -> {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        shown.forEachIndexed { i, c ->
                            Column(
                                Modifier.weight(1f).clickable { onOpen(c) }.testTag(badgeTag(c.def.code, c.year)),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                BadgeArt(c.def, earned = true, size = 120.dp, playKey = c, startDelayMs = delays[i])
                                Text(c.def.name, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = palette.ink, textAlign = TextAlign.Center)
                                Text(c.def.text, fontSize = 14.sp, lineHeight = 19.sp, textAlign = TextAlign.Center, color = palette.ink)
                            }
                        }
                    }
                    Hint(stringResource(R.string.badge_popin_hint_big))
                }
                else -> {
                    val items: List<BadgeCell?> = if (cells.size > 4) shown + null else shown
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        items.chunked(2).forEachIndexed { r, row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                row.forEachIndexed { k, c ->
                                    val i = r * 2 + k
                                    if (c == null) {
                                        More(cells.size - 3, Modifier.weight(1f), onGallery)
                                    } else {
                                        Column(
                                            Modifier.weight(1f).heightIn(min = 44.dp).clickable { onOpen(c) }
                                                .testTag(badgeTag(c.def.code, c.year)),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            BadgeArt(c.def, earned = true, size = 104.dp, playKey = c, startDelayMs = delays[i])
                                            Text(c.def.name, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = palette.ink, textAlign = TextAlign.Center)
                                        }
                                    }
                                }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                    Hint(stringResource(R.string.badge_popin_hint_story))
                }
            }
            if (eclat != null) EclatLine(eclat)
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onGallery,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ButtonBorder),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = palette.card, contentColor = palette.ink),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.badge_see_all), fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
                Button(
                    onClick = onClose,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.button, contentColor = palette.onButton),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.common_close), fontSize = 15.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

const val TAG_POPIN_ECLAT = "badge_popin_eclat"

/** Ligne « Hokori s'illumine un peu. » (+ personnalisation débloquée) dans la popin (maquette validée). */
@Composable
private fun EclatLine(announcement: EclatAnnouncement) {
    Row(
        Modifier.fillMaxWidth().background(com.idoz.taskmanager.ui.theme.LocalEclat.current.headerTint.tint(), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp).testTag(TAG_POPIN_ECLAT),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Sparkle(size = 20.dp)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(announcement.title, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = palette.ink)
            announcement.detail?.let { Text(it, fontSize = 13.sp, lineHeight = 18.sp, color = palette.ink) }
        }
    }
}

@Composable
private fun Hint(text: String) = Text(text, fontSize = 13.sp, color = BadgeMuted, textAlign = TextAlign.Center)

/** Case « +N » (5 badges et plus) : ouvre la galerie. */
@Composable
private fun More(count: Int, modifier: Modifier, onClick: () -> Unit) {
    val moreLabel = stringResource(R.string.badge_more, count)
    Box(
        modifier.size(104.dp + 24.dp).clickable(onClick = onClick).testTag(TAG_BADGE_MORE)
            .semantics { contentDescription = moreLabel },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(104.dp).background(BadgeChip, RoundedCornerShape(52.dp)), contentAlignment = Alignment.Center) {
            Text("+$count", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = palette.ink)
        }
    }
}
