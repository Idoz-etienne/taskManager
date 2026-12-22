package com.idoz.taskmanager.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.idoz.taskmanager.R
import com.idoz.taskmanager.core.DelayEngine
import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.core.OccurrenceView
import com.idoz.taskmanager.core.StickerOutline
import com.idoz.taskmanager.ui.components.StickerView
import com.idoz.taskmanager.ui.shortLabel
import com.idoz.taskmanager.ui.theme.DoneGreen
import com.idoz.taskmanager.ui.theme.palette
import com.idoz.taskmanager.ui.theme.Muted
import kotlinx.coroutines.flow.first

const val TAG_HOME_LIST = "home_list"
const val TAG_ALL_DONE = "home_all_done"
const val TAG_DONE_TODAY = "home_done_today"

/** Carte « Tout est fait pour aujourd'hui. » (maquette des paliers 7 à 16, B1) : texte seul, pour tous. */
@Composable
internal fun AllDoneCard() {
    Surface(shape = RoundedCornerShape(14.dp), color = palette.card, shadowElevation = 1.dp, modifier = Modifier.testTag(TAG_ALL_DONE)) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 20.dp),
        ) {
            Text(
                stringResource(R.string.home_all_done),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(stringResource(R.string.home_all_done_detail), color = palette.muted, fontSize = 14.sp, textAlign = TextAlign.Center)
        }
    }
}

/** Une tâche de « Fait aujourd'hui » : estompée, gommette verte, heure ; rien à glisser. */
@Composable
internal fun DoneTodayRow(item: OccurrenceView) {
    Surface(shape = RoundedCornerShape(14.dp), color = palette.card, modifier = Modifier.background(MaterialTheme.colorScheme.background, RoundedCornerShape(14.dp)).alpha(0.55f).testTag(TAG_DONE_TODAY)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            StickerView(item.sticker, size = 22.dp, status = OccurrenceStatus.DONE)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(item.taskName, style = MaterialTheme.typography.bodyLarge)
                item.doneAt?.let { at ->
                    val text = if (item.caughtUpAt != null) R.string.home_caught_up_at else R.string.home_done_at
                    Text(stringResource(text, at.toLocalTime().hourLabel()), color = palette.muted, fontSize = 12.sp)
                }
            }
        }
    }
}

private val ROW_PADDING = 16.dp
private val STICKER_SIZE = 22.dp

/**
 * Ligne à glisser vers la droite pour la cocher ; [onDone] est appelé quand elle a fini de glisser.
 * [sparks] : étincelles autour de la gommette (palier 7), au rythme du glissement, ou null.
 */
@Composable
internal fun SwipeToDoneRow(item: OccurrenceView, late: Boolean, daysLeft: Long?, sparks: SparkStyle?, onDone: () -> Unit) {
    // Rien à restaurer : après « Annuler », la ligne revient à sa place et non glissée au bout.
    CompositionLocalProvider(LocalSaveableStateRegistry provides null) {
        SwipeRow(item, late, daysLeft, sparks, onDone)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeRow(item: OccurrenceView, late: Boolean, daysLeft: Long?, sparks: SparkStyle?, onDone: () -> Unit) {
    val finish by rememberUpdatedState(onDone)
    var width by remember { mutableIntStateOf(0) }
    /** Lâchée assez loin : elle glisse toute seule jusqu'au bout. */
    var released by remember { mutableStateOf(false) }
    val toSticker = with(LocalDensity.current) { (ROW_PADDING + STICKER_SIZE / 2).toPx() }
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            released = value == SwipeToDismissBoxValue.StartToEnd
            released
        },
    )
    // La tâche est cochée (et la ligne retirée) une fois le glissement fini, pas dès que le doigt se
    // lève : sinon la ligne et ses étincelles disparaissent en route (retour du 22 déc.).
    val done = remember { booleanArrayOf(false) }
    LaunchedEffect(state) {
        snapshotFlow { released && width > 0 && state.offsetOrZero() >= width - 1f }.first { it }
        done[0] = true
        finish()
    }
    // Accueil quitté pendant que la ligne glisse encore : la coche compte quand même.
    DisposableEffect(state) { onDispose { if (released && !done[0]) finish() } }
    SwipeToDismissBox(
        state = state,
        enableDismissFromEndToStart = false,
        modifier = Modifier.onSizeChanged { width = it.width }.drawWithContent {
            drawContent()
            if (sparks != null && width > 0) {
                val offset = state.offsetOrZero()
                drawSparks(Offset(offset + toSticker, size.height / 2), sparks, offset / width)
            }
        },
        backgroundContent = {
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(DoneGreen)
                    .padding(horizontal = 20.dp),
            ) { Text(stringResource(R.string.home_swipe_done), color = Color.White, fontWeight = FontWeight.Bold) }
        },
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = palette.card,
            shadowElevation = 1.dp,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ROW_PADDING, vertical = 14.dp),
            ) {
                StickerView(item.sticker, size = STICKER_SIZE, outline = if (late) StickerOutline.LATE else StickerOutline.PLAIN)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.taskName, style = MaterialTheme.typography.bodyLarge)
                    val detail = when {
                        late -> stringResource(R.string.home_late_slot_ended, item.endDate.shortLabel())
                        item.shifts > 0 -> stringResource(R.string.home_shifted_from, item.originalDate.shortLabel()) +
                            if (item.shifts >= DelayEngine.MAX_SHIFTS) stringResource(R.string.home_last_shift) else ""
                        daysLeft != null -> if (daysLeft <= 1L) stringResource(R.string.home_slot_last_day) else stringResource(R.string.home_slot_days_left, daysLeft.toInt())
                        else -> null
                    }
                    if (detail != null) Text(detail, color = palette.muted, fontSize = 12.sp)
                }
                Text(stringResource(R.string.home_swipe_hint), color = palette.muted, fontSize = 12.sp)
            }
        }
    }
}

/** Distance glissée en pixels ; 0 avant la première mise en page. */
@OptIn(ExperimentalMaterial3Api::class)
private fun SwipeToDismissBoxState.offsetOrZero(): Float = runCatching { requireOffset() }.getOrDefault(0f)
