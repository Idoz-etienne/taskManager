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
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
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
    Surface(shape = RoundedCornerShape(14.dp), color = palette.card, modifier = Modifier.alpha(0.55f).testTag(TAG_DONE_TODAY)) {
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

/** [onDone] reçoit le centre de la gommette dans la fenêtre : les étincelles partent de là (palier 7). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SwipeToDoneRow(item: OccurrenceView, late: Boolean, daysLeft: Long?, onDone: (stickerCenter: Offset) -> Unit) {
    var stickerCenter by remember { mutableStateOf(Offset.Zero) }
    val toSticker = with(LocalDensity.current) { (ROW_PADDING + STICKER_SIZE / 2).toPx() }
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.StartToEnd) {
                onDone(stickerCenter)
                true
            } else {
                false
            }
        },
    )
    SwipeToDismissBox(
        state = state,
        enableDismissFromEndToStart = false,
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
            // Suit la ligne qui glisse : les étincelles partent de la gommette là où elle est.
            modifier = Modifier.onGloballyPositioned { stickerCenter = it.positionInWindow() + Offset(toSticker, it.size.height / 2f) },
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
