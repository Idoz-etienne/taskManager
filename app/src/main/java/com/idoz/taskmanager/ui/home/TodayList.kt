package com.idoz.taskmanager.ui.home

import androidx.compose.foundation.background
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.idoz.taskmanager.R
import com.idoz.taskmanager.core.DelayEngine
import com.idoz.taskmanager.core.OccurrenceView
import com.idoz.taskmanager.core.StickerOutline
import com.idoz.taskmanager.ui.components.StickerView
import com.idoz.taskmanager.ui.shortLabel
import com.idoz.taskmanager.ui.theme.DoneGreen
import com.idoz.taskmanager.ui.theme.palette
import com.idoz.taskmanager.ui.theme.Muted

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SwipeToDoneRow(item: OccurrenceView, late: Boolean, daysLeft: Long?, onDone: () -> Unit) {
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.StartToEnd) {
                onDone()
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
        Surface(shape = RoundedCornerShape(14.dp), color = palette.card, shadowElevation = 1.dp) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                StickerView(item.sticker, size = 22.dp, outline = if (late) StickerOutline.LATE else StickerOutline.PLAIN)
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
