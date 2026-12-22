package com.idoz.taskmanager.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.idoz.taskmanager.R
import com.idoz.taskmanager.core.Absence
import com.idoz.taskmanager.core.DayPlan
import com.idoz.taskmanager.core.Planner
import com.idoz.taskmanager.core.StickerOutline
import com.idoz.taskmanager.ui.components.HatchSwatch
import com.idoz.taskmanager.ui.components.StickerView
import com.idoz.taskmanager.ui.components.hatched
import com.idoz.taskmanager.ui.dayInitial
import com.idoz.taskmanager.ui.dayMonthLabel
import com.idoz.taskmanager.ui.shortLabel
import com.idoz.taskmanager.ui.stickerState
import com.idoz.taskmanager.ui.theme.Ink
import com.idoz.taskmanager.ui.theme.palette
import com.idoz.taskmanager.ui.theme.Muted
import java.time.LocalDate

private const val MAX_STICKERS_PER_DAY = 4

/** Badge « Xj » d'un créneau en vue semaine (incrément 13). */
const val TAG_SLOT_BADGE = "slot_badge"

/** Jours restants d'un créneau, collés à sa gommette (« 4j »), comme sur la maquette validée. */
@Composable
private fun SlotBadge(days: Long) {
    val description = if (days == 1L) stringResource(R.string.home_slot_badge_last) else stringResource(R.string.home_slot_badge_days, days.toInt())
    Text(
        stringResource(R.string.home_slot_badge, days.toInt()),
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        color = palette.ink,
        maxLines = 1,
        modifier = Modifier
            .padding(start = 1.dp)
            .background(palette.card, RoundedCornerShape(6.dp))
            .border(1.dp, if (palette.dark) palette.muted else Color(0xFFDCDCE2), RoundedCornerShape(6.dp))
            .padding(horizontal = 3.dp)
            .clearAndSetSemantics {
                testTag = TAG_SLOT_BADGE
                contentDescription = description
            },
    )
}

@Composable
internal fun WeekHeader(
    title: String,
    showToday: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    previousLabel: String = stringResource(R.string.home_previous_week),
    nextLabel: String = stringResource(R.string.home_next_week),
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        TextButton(onClick = onPrevious, modifier = Modifier.semantics { contentDescription = previousLabel }) {
            Text("‹", fontSize = 22.sp)
        }
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        if (showToday) {
            TextButton(onClick = onToday) { Text(stringResource(R.string.home_today)) }
        }
        TextButton(onClick = onNext, modifier = Modifier.semantics { contentDescription = nextLabel }) {
            Text("›", fontSize = 22.sp)
        }
    }
}

@Composable
internal fun WeekStrip(days: List<DayPlan>, today: LocalDate, onDayClick: (LocalDate) -> Unit) {
    Surface(shape = RoundedCornerShape(16.dp), color = palette.card, tonalElevation = 0.dp, shadowElevation = 1.dp) {
        // Hauteur commune : les hachures d'un jour d'absence descendent jusqu'en bas du bloc (incrément 7).
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(vertical = 12.dp, horizontal = 4.dp)) {
            days.forEach { day -> DayColumn(day, today, Modifier.weight(1f).fillMaxHeight(), onClick = { onDayClick(day.date) }) }
        }
    }
}

/**
 * Un jour de la semaine. Un jour d'absence est hachuré sous la lettre du jour, jusqu'en bas du
 * bloc semaine (incrément 7).
 */
@Composable
private fun DayColumn(day: DayPlan, today: LocalDate, modifier: Modifier, onClick: () -> Unit) {
    val absence = day.absences.firstOrNull()
    val absenceState = absence?.let { stringResource(R.string.home_absence_state, it.name) }
    Column(
        modifier
            // 2 dp de chaque côté : 4 dp entre deux jours hachurés voisins, comme en vue Mois (inc.14 C1).
            .padding(horizontal = 2.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClickLabel = stringResource(R.string.home_see_day), onClick = onClick)
            .semantics {
                contentDescription = day.date.dayMonthLabel()
                if (absenceState != null) stateDescription = absenceState
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(day.date.dayInitial(), color = palette.muted, fontSize = 12.sp)
        Spacer(Modifier.height(4.dp))
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .hatched(absence?.hatch)
                .then(if (absence != null) Modifier.testTag(TAG_HATCHED) else Modifier),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(if (day.isToday) palette.button else Color.Transparent),
            ) {
                Text(
                    day.date.dayOfMonth.toString(),
                    color = if (day.isToday) palette.onButton else palette.ink,
                    fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Normal,
                )
            }
            Spacer(Modifier.height(6.dp))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.heightIn(min = 20.dp).padding(bottom = 4.dp),
            ) {
                val stickers = day.stickers.map { it to Planner.outlineOn(it, day.date, today) } +
                    day.ghosts.map { it to StickerOutline.GHOST }
                stickers.take(MAX_STICKERS_PER_DAY).forEach { (entry, outline) ->
                    // Créneau à faire sans jour fixé : une seule gommette, avec le badge « Xj » (CRE-01, CRE-04).
                    val left = if (outline == StickerOutline.PLAIN) Planner.slotBadgeDays(entry, today) else null
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StickerView(
                            entry.sticker,
                            modifier = Modifier.sparkAnchor(entry.occurrenceId),
                            status = entry.status,
                            size = 16.dp,
                            contentDescription = entry.taskName,
                            outline = outline,
                            stateDescription = stickerState(entry.status, outline),
                        )
                        if (left != null) SlotBadge(left)
                    }
                }
                val extra = stickers.size - MAX_STICKERS_PER_DAY
                if (extra > 0) Text("+$extra", fontSize = 11.sp, color = palette.muted)
            }
        }
    }
}

/**
 * Glisser horizontalement : vers la gauche = période suivante, vers la droite = précédente
 * (incrément 7). Un geste trop court ne fait rien ; un simple toucher reste un toucher de jour.
 */
internal fun Modifier.swipePeriod(onPrevious: () -> Unit, onNext: () -> Unit): Modifier = pointerInput(Unit) {
    val threshold = SWIPE_THRESHOLD.toPx()
    var total = 0f
    detectHorizontalDragGestures(
        onDragStart = { total = 0f },
        onDragEnd = {
            when {
                total > threshold -> onPrevious()
                total < -threshold -> onNext()
            }
        },
        onHorizontalDrag = { change, dx ->
            change.consume()
            total += dx
        },
    )
}

private val SWIPE_THRESHOLD = 48.dp

/** Légende des absences de la période (incrément 7) : masquable, l'app s'en souvient. */
@Composable
internal fun AbsenceLegend(
    absences: List<Absence>,
    title: String,
    periodStart: LocalDate,
    hidden: Boolean,
    onHiddenChange: (Boolean) -> Unit,
) {
    if (hidden) {
        TextButton(onClick = { onHiddenChange(false) }, modifier = Modifier.testTag(TAG_LEGEND_SHOW)) {
            val n = absences.size
            Text(stringResource(R.string.home_legend_show, n), color = palette.muted, fontSize = 13.sp)
        }
        return
    }
    Surface(shape = RoundedCornerShape(16.dp), color = palette.card, shadowElevation = 1.dp, modifier = Modifier.testTag(TAG_LEGEND)) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = { onHiddenChange(true) }) { Text(stringResource(R.string.home_legend_hide), color = palette.muted) }
            }
            absences.forEach { a ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                    HatchSwatch(a.hatch)
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(R.string.home_legend_entry, a.name, legendDates(a, periodStart)), style = MaterialTheme.typography.bodyMedium)
                }
            }
            Text(stringResource(R.string.home_legend_hint), color = palette.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

/** « ven. 11 déc. – dim. 13 déc. », « jusqu'au mer. 2 déc. » si l'absence a commencé avant la période. */
@Composable
private fun legendDates(a: Absence, periodStart: LocalDate): String = when {
    a.start.isBefore(periodStart) -> stringResource(R.string.home_until, a.end.shortLabel())
    a.start == a.end -> a.start.shortLabel()
    else -> stringResource(R.string.range_from_to, a.start.shortLabel(), a.end.shortLabel())
}

const val TAG_CALENDAR = "home_calendar"
const val TAG_HATCHED = "home_hatched_day"
const val TAG_LEGEND = "home_absence_legend"
const val TAG_LEGEND_SHOW = "home_absence_legend_show"
