package com.idoz.taskmanager.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.idoz.taskmanager.ui.home.rememberDecorScroll
import com.idoz.taskmanager.R
import com.idoz.taskmanager.core.DayMoment
import com.idoz.taskmanager.core.HistoryEntry
import com.idoz.taskmanager.core.MonthCount
import com.idoz.taskmanager.core.TaskHistory
import com.idoz.taskmanager.data.TaskHistoryView
import com.idoz.taskmanager.ui.French
import com.idoz.taskmanager.ui.label
import com.idoz.taskmanager.ui.shortLabel
import com.idoz.taskmanager.ui.theme.Ink
import com.idoz.taskmanager.ui.theme.Muted
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import com.idoz.taskmanager.ui.theme.palette
import androidx.compose.runtime.ReadOnlyComposable

const val TAG_HISTORY_TOTAL = "history_total"
const val TAG_HISTORY_YEAR = "history_year"
const val TAG_HISTORY_BAR = "history_bar"
const val TAG_HISTORY_ENTRY = "history_entry"

private val BarHeight = 72.dp
private val TrackColor: Color
    @Composable @ReadOnlyComposable get() = palette.chip
private val BarColor = Color(0xFFB9D7EA)
private val MarkColor: Color
    @Composable @ReadOnlyComposable get() = palette.chip
private val time = DateTimeFormatter.ofPattern("H 'h' mm", French)

/**
 * Historique d'une tâche (F3, maquette lot D validée le 22 déc.) : 100 % positif, réalisations
 * seulement, barres par mois sur 12 mois glissants, « Dernières fois » avec repères.
 * [view] null : chargement, ou tâche supprimée entre-temps.
 */
@Composable
fun HistoryScreen(view: TaskHistoryView?, onBack: () -> Unit) {
    var all by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberDecorScroll()).padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TextButton(onClick = onBack, modifier = Modifier.padding(top = 8.dp)) { Text(stringResource(R.string.common_back)) }
        Text(stringResource(R.string.history_title), style = MaterialTheme.typography.labelLarge, color = palette.muted)
        if (view == null) return@Column
        val h = view.history
        Text(view.task.name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        val rhythm = view.task.schedule.recurrence.label(view.task.schedule.start).replaceFirstChar { it.lowercase(French) }
        Text(
            view.since?.let { stringResource(R.string.history_since, it.format(sinceFormat), rhythm) } ?: rhythm,
            color = palette.muted,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tile(h.total.toString(), stringResource(R.string.history_total), TAG_HISTORY_TOTAL, Modifier.weight(1f))
            Tile(h.thisYear.toString(), stringResource(R.string.history_in_year, h.year), TAG_HISTORY_YEAR, Modifier.weight(1f))
            h.moment?.let { Tile(momentLabel(it), stringResource(R.string.history_moment), "history_moment", Modifier.weight(1f)) }
        }
        Card(stringResource(R.string.history_by_month)) { Bars(h.months) }
        Card(stringResource(R.string.history_last_times)) {
            if (h.entries.isEmpty()) {
                Text(stringResource(R.string.history_none), color = palette.muted)
            } else {
                val shown = if (all) h.entries else h.entries.take(TaskHistory.RECENT)
                shown.forEach { Entry(it) }
                if (!all && h.entries.size > TaskHistory.RECENT) {
                    TextButton(onClick = { all = true }) { Text(stringResource(R.string.history_show_all)) }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

private val sinceFormat = DateTimeFormatter.ofPattern("d MMM yyyy", French)

@Composable
private fun momentLabel(m: DayMoment): String = stringResource(
    when (m) {
        DayMoment.MORNING -> R.string.history_moment_morning
        DayMoment.NOON -> R.string.history_moment_noon
        DayMoment.AFTERNOON -> R.string.history_moment_afternoon
        DayMoment.EVENING -> R.string.history_moment_evening
    },
)

@Composable
private fun Tile(value: String, label: String, tag: String, modifier: Modifier) {
    Surface(shape = RoundedCornerShape(14.dp), color = palette.card, shadowElevation = 1.dp, modifier = modifier) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp)) {
            Text(
                value,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = palette.ink,
                maxLines = 1,
                modifier = Modifier.testTag(tag).semantics { contentDescription = "$label : $value" },
            )
            Text(label, color = palette.muted, style = MaterialTheme.typography.bodySmall, maxLines = 1)
        }
    }
}

@Composable
private fun Card(title: String, content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(14.dp), color = palette.card, shadowElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

/** Une barre par mois, initiale du mois dessous ; un mois sans réalisation reste neutre. */
@Composable
private fun Bars(months: List<MonthCount>) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
        months.forEach { m ->
            val monthName = m.month.month.getDisplayName(TextStyle.FULL_STANDALONE, French)
            val description = stringResource(R.string.history_bar_desc, "$monthName ${m.month.year}", m.done)
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                Box(
                    contentAlignment = Alignment.BottomCenter,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(BarHeight)
                        .clip(RoundedCornerShape(5.dp))
                        .background(TrackColor)
                        .semantics { contentDescription = description }
                        .testTag(TAG_HISTORY_BAR),
                ) {
                    val ratio = TaskHistory.ratio(m, months)
                    if (ratio > 0f) {
                        Box(Modifier.fillMaxWidth().height(BarHeight * ratio).background(BarColor))
                    }
                }
                Text(
                    m.month.month.getDisplayName(TextStyle.NARROW_STANDALONE, French).uppercase(French),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.muted,
                    fontSize = 10.sp,
                )
            }
        }
    }
}

@Composable
private fun Entry(e: HistoryEntry) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().testTag(TAG_HISTORY_ENTRY)) {
        Text(e.day.shortLabel(), color = palette.ink, modifier = Modifier.weight(1f))
        when {
            e.caughtUp -> Mark(stringResource(R.string.history_caught_up))
            e.ahead -> Mark(stringResource(R.string.history_ahead))
        }
        Spacer(Modifier.width(10.dp))
        Text(e.time?.format(time) ?: "", color = palette.muted, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun Mark(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = palette.ink,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(MarkColor).padding(horizontal = 8.dp, vertical = 2.dp),
    )
}
