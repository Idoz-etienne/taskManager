package com.idoz.taskmanager.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.idoz.taskmanager.R
import com.idoz.taskmanager.core.DelayEngine
import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.core.OccurrenceView
import com.idoz.taskmanager.core.StickerOutline
import com.idoz.taskmanager.ui.components.StickerView
import com.idoz.taskmanager.ui.components.shapePath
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

/** Squelette laissé par une tâche cochée, le temps des étincelles, puis repli de la ligne. */
private const val ROW_SPARKS_MILLIS = 1_100
private const val ROW_FOLD_MILLIS = 300
const val TAG_DONE_SKELETON = "home_done_skeleton"

/**
 * Ligne à glisser vers la droite pour la cocher ; [onDone] est appelé quand elle a fini de glisser.
 * [sparks] (palier 7, null = aucune) : la ligne laisse alors son squelette, le temps des étincelles.
 * Un toucher ouvre la tâche ([onOpen], 1.18.0). [onLeaving] est appelé juste avant [onDone], pour que l'accueil garde la ligne, et [onLeft] à la fin.
 */
@Composable
internal fun SwipeToDoneRow(
    item: OccurrenceView,
    late: Boolean,
    daysLeft: Long?,
    sparks: SparkStyle?,
    onLeaving: () -> Unit,
    onLeft: () -> Unit,
    onOpen: () -> Unit,
    onDone: () -> Unit,
) {
    // Rien à restaurer : après « Annuler », la ligne revient à sa place et non glissée au bout.
    CompositionLocalProvider(LocalSaveableStateRegistry provides null) {
        SwipeRow(item, late, daysLeft, sparks, onLeaving, onLeft, onOpen, onDone)
    }
}

/** Squelette de la tâche cochée : contour pointillé, silhouette de la gommette et du texte. */
@Composable
private fun DoneSkeleton(item: OccurrenceView, sparks: SparkStyle, height: Dp, progress: () -> Float, fold: () -> Float) {
    val dash = if (palette.dark) Color(0xFF6B7488) else Color(0xFFA9AFBC)
    val fill = if (palette.dark) Color(0xFF3A4152) else Color(0xFFDAD9D6)
    val background = MaterialTheme.colorScheme.background
    Canvas(
        Modifier.fillMaxWidth().height(height * (1f - fold())).graphicsLayer { alpha = 1f - fold() }.testTag(TAG_DONE_SKELETON),
    ) {
        val stroke = 2.dp.toPx()
        val corner = CornerRadius(14.dp.toPx())
        val inner = Size(size.width - stroke, (size.height - stroke).coerceAtLeast(0f))
        val origin = Offset(stroke / 2, stroke / 2)
        drawRoundRect(background, origin, inner, corner)
        drawRoundRect(dash, origin, inner, corner, Stroke(stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))))
        val side = STICKER_SIZE.toPx()
        val middle = size.height / 2
        val left = ROW_PADDING.toPx()
        translate(left, middle - side / 2) { drawPath(shapePath(item.sticker.shape, Size(side, side)), fill) }
        val text = left + side + 14.dp.toPx()
        drawRoundRect(fill, Offset(text, middle - 12.dp.toPx()), Size(112.dp.toPx(), 11.dp.toPx()), CornerRadius(6.dp.toPx()))
        drawRoundRect(fill, Offset(text, middle + 5.dp.toPx()), Size(70.dp.toPx(), 8.dp.toPx()), CornerRadius(4.dp.toPx()))
        drawSparks(Offset(left + side / 2, middle), sparks, progress(), ROW_SPARKS)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeRow(
    item: OccurrenceView,
    late: Boolean,
    daysLeft: Long?,
    sparks: SparkStyle?,
    onLeaving: () -> Unit,
    onLeft: () -> Unit,
    onOpen: () -> Unit,
    onDone: () -> Unit,
) {
    val finish by rememberUpdatedState(onDone)
    val leaving by rememberUpdatedState(onLeaving)
    val left by rememberUpdatedState(onLeft)
    val currentSparks by rememberUpdatedState(sparks)
    var width by remember { mutableIntStateOf(0) }
    var height by remember { mutableIntStateOf(0) }
    /** Étincelles du squelette : non null une fois la ligne glissée jusqu'au bout. */
    var skeleton by remember { mutableStateOf<SparkStyle?>(null) }
    val burst = remember { Animatable(0f) }
    val fold = remember { Animatable(0f) }
    /** Lâchée assez loin : elle glisse toute seule jusqu'au bout. */
    var released by remember { mutableStateOf(false) }
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            released = value == SwipeToDismissBoxValue.StartToEnd
            released
        },
    )
    // La tâche est cochée (et la ligne retirée) une fois le glissement fini, pas dès que le doigt se
    // lève : sinon la ligne disparaît en route (retour du 22 déc.).
    val done = remember { booleanArrayOf(false) }
    LaunchedEffect(state) {
        snapshotFlow { released && width > 0 && state.offsetOrZero() >= width - 1f }.first { it }
        done[0] = true
        val style = currentSparks
        if (style == null) {
            finish()
            return@LaunchedEffect
        }
        skeleton = style
        leaving()
        finish()
        burst.animateTo(1f, tween(ROW_SPARKS_MILLIS, easing = LinearEasing))
        fold.animateTo(1f, tween(ROW_FOLD_MILLIS))
        left()
    }
    // Accueil quitté pendant que la ligne glisse encore : la coche compte quand même.
    DisposableEffect(state) {
        onDispose {
            if (released && !done[0]) finish()
            if (skeleton != null) left()
        }
    }
    val leftBehind = skeleton
    if (leftBehind != null) {
        DoneSkeleton(item, leftBehind, with(LocalDensity.current) { height.toDp() }, { burst.value }, { fold.value })
        return
    }
    SwipeToDismissBox(
        state = state,
        enableDismissFromEndToStart = false,
        modifier = Modifier.onSizeChanged {
            width = it.width
            height = it.height
        },
        backgroundContent = {
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(DoneGreen)
                    .padding(horizontal = 20.dp),
            ) { Text(stringResource(R.string.home_swipe_done), color = Color(0xFF17301F), fontWeight = FontWeight.Bold) }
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
                    .clickable(onClickLabel = stringResource(R.string.home_edit_desc), onClick = onOpen)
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

/** Tâche cochée dont la ligne est encore à l'écran, à sa place d'origine. */
internal data class LeavingRow(val index: Int, val item: OccurrenceView)

/** Lignes du jour : celles à faire, plus les tâches tout juste cochées ([leaving]), chacune une fois. */
internal fun withLeaving(items: List<OccurrenceView>, leaving: Collection<LeavingRow>): List<OccurrenceView> {
    if (leaving.isEmpty()) return items
    val present = items.mapTo(mutableSetOf()) { it.occurrenceId }
    val rows = items.toMutableList()
    leaving.filter { it.item.occurrenceId !in present }.sortedBy { it.index }.forEach { rows.add(it.index.coerceAtMost(rows.size), it.item) }
    return rows
}
