package com.idoz.taskmanager.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.idoz.taskmanager.R
import com.idoz.taskmanager.core.DayPlan
import com.idoz.taskmanager.core.Planner
import com.idoz.taskmanager.core.StickerOutline
import com.idoz.taskmanager.ui.components.StickerView
import com.idoz.taskmanager.ui.components.hatched
import com.idoz.taskmanager.ui.dayMonthLabel
import com.idoz.taskmanager.ui.stickerState
import com.idoz.taskmanager.ui.theme.Ink
import com.idoz.taskmanager.ui.theme.palette
import com.idoz.taskmanager.ui.theme.Muted
import java.time.LocalDate
import java.time.YearMonth

private const val MAX_STICKERS_PER_CELL = 3

/**
 * Vue mois (US-16) : grille du lundi au dimanche ; les jours des mois voisins sont estompés
 * (date gris clair, gommettes en transparence). Absences hachurées comme dans la semaine.
 */
@Composable
internal fun MonthGridView(days: List<DayPlan>, month: YearMonth, today: LocalDate, onDayClick: (LocalDate) -> Unit) {
    Surface(shape = RoundedCornerShape(16.dp), color = palette.card, shadowElevation = 1.dp) {
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 4.dp)) {
            Row(Modifier.fillMaxWidth()) {
                listOf("L", "M", "M", "J", "V", "S", "D").forEach {
                    Text(it, color = palette.muted, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(4.dp))
            days.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth()) {
                    week.forEach { day ->
                        MonthCell(day, inMonth = YearMonth.from(day.date) == month, today, Modifier.weight(1f)) { onDayClick(day.date) }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthCell(day: DayPlan, inMonth: Boolean, today: LocalDate, modifier: Modifier, onClick: () -> Unit) {
    val absence = day.absences.firstOrNull()
    val faded = if (inMonth) 1f else 0.35f
    val otherMonth = stringResource(R.string.home_other_month)
    val absenceState = absence?.let { stringResource(R.string.home_absence_state, it.name) }
    Column(
        modifier
            .heightIn(min = 54.dp)
            .padding(1.dp)
            .clip(RoundedCornerShape(6.dp))
            .hatched(absence?.hatch)
            .clickable(onClickLabel = stringResource(R.string.home_see_day), onClick = onClick)
            .semantics {
                contentDescription = day.date.dayMonthLabel()
                val states = listOfNotNull(
                    if (!inMonth) otherMonth else null,
                    absenceState,
                )
                if (states.isNotEmpty()) stateDescription = states.joinToString(", ")
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(if (day.isToday) palette.button else Color.Transparent),
        ) {
            Text(
                day.date.dayOfMonth.toString(),
                fontSize = 12.sp,
                color = when {
                    day.isToday -> palette.onButton
                    inMonth -> palette.ink
                    else -> palette.muted.copy(alpha = 0.5f)
                },
                fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Normal,
            )
        }
        // Vue mois : un créneau n'a qu'une gommette, sans badge (CRE-02).
        val stickers = day.stickers.map { it to Planner.outlineOn(it, day.date, today) } +
            day.ghosts.map { it to StickerOutline.GHOST }
        Row(
            horizontalArrangement = Arrangement.spacedBy(1.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 2.dp).alpha(faded),
        ) {
            stickers.take(MAX_STICKERS_PER_CELL).forEach { (entry, outline) ->
                StickerView(
                    entry.sticker,
                    modifier = Modifier.sparkAnchor(entry.occurrenceId),
                    status = entry.status,
                    size = 10.dp,
                    contentDescription = entry.taskName,
                    outline = outline,
                    stateDescription = stickerState(entry.status, outline),
                )
            }
        }
        val extra = stickers.size - MAX_STICKERS_PER_CELL
        if (extra > 0) Text("+$extra", fontSize = 9.sp, color = palette.muted, modifier = Modifier.alpha(faded))
    }
}
