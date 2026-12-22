package com.idoz.taskmanager.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.idoz.taskmanager.ui.home.rememberDecorScroll
import com.idoz.taskmanager.R
import com.idoz.taskmanager.core.DayMoment
import com.idoz.taskmanager.core.Detail
import com.idoz.taskmanager.core.DetailCategory
import com.idoz.taskmanager.core.DetailCounts
import com.idoz.taskmanager.core.DetailKind
import com.idoz.taskmanager.core.DetailMonth
import com.idoz.taskmanager.core.DetailOutcome
import com.idoz.taskmanager.core.DetailPeriod
import com.idoz.taskmanager.core.DetailSummary
import com.idoz.taskmanager.core.DetailTask
import com.idoz.taskmanager.core.StickerColor
import com.idoz.taskmanager.ui.French
import com.idoz.taskmanager.ui.components.StickerView
import com.idoz.taskmanager.ui.monthTitle
import com.idoz.taskmanager.ui.theme.DoneGreen
import com.idoz.taskmanager.ui.theme.MissedRed
import com.idoz.taskmanager.ui.theme.palette
import com.idoz.taskmanager.ui.theme.toColor
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

const val TAG_DETAIL_PERIOD = "detail_period"
const val TAG_DETAIL_ABSENCE = "detail_absence"
const val TAG_DETAIL_TASK = "detail_task"
const val TAG_DETAIL_MONTHS = "detail_months"
const val TAG_DETAIL_HOURS = "detail_hours"
const val TAG_DETAIL_CATEGORIES = "detail_categories"
fun detailCountTag(outcome: DetailOutcome) = "detail_count_${outcome.name}"

private val CancelledDot = Color(0xFF5E6475)
private val HourBar = StickerColor.LAVENDER.toColor(saturated = true)
private val HourBarMax = Color(0xFF9B7FE6)
private val weekFormat = DateTimeFormatter.ofPattern("d MMMM yyyy", French)

private fun momentColor(m: DayMoment): Color = when (m) {
    DayMoment.MORNING -> StickerColor.YELLOW
    DayMoment.NOON -> StickerColor.PEACH
    DayMoment.AFTERNOON -> StickerColor.BLUE
    DayMoment.EVENING -> StickerColor.LAVENDER
}.toColor(saturated = true)

/**
 * Écran Détail (palier 7 de l'éclat, maquette validée le 21 déc.) : le seul qui montre les
 * manquées. Des nombres et des pastilles, jamais de pourcentage ; toucher une tâche ne fait rien (G6).
 */
@Composable
fun DetailScreen(viewModel: DetailViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberDecorScroll()).padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = onBack, modifier = Modifier.padding(top = 8.dp)) { Text(stringResource(R.string.detail_back)) }
        Text(stringResource(R.string.detail_title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        KindTabs(state.period.kind, viewModel::show)
        PeriodHeader(state, viewModel::previous, viewModel::next)
        val s = state.summary ?: return@Column
        Totals(s.counts)
        if (s.absentDays > 0) {
            Text(
                stringResource(if (s.absentDays == 1) R.string.detail_absent_day else R.string.detail_absent_days, s.absentDays) + " " +
                    stringResource(if (s.absences == 1) R.string.detail_absence else R.string.detail_absences, s.absences),
                color = palette.muted,
                fontSize = 13.sp,
                modifier = Modifier.testTag(TAG_DETAIL_ABSENCE),
            )
        }
        if (s.months.isNotEmpty()) DetailCard(stringResource(R.string.detail_by_month)) { Months(s.months) }
        Text(
            stringResource(R.string.detail_by_task),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 4.dp),
        )
        if (s.tasks.isEmpty()) Text(stringResource(R.string.detail_nothing), color = palette.muted)
        s.tasks.forEach { TaskRow(it, dots = state.period.kind != DetailKind.YEAR) }
        val busiest = s.busiestHour
        if (busiest != null) DetailCard(stringResource(R.string.detail_hours)) { Hours(s, busiest) }
        if (s.categories.isNotEmpty()) DetailCard(stringResource(R.string.detail_categories)) { Categories(s.categories) }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun KindTabs(current: DetailKind, onSelect: (DetailKind) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(palette.chip).padding(3.dp)) {
        listOf(DetailKind.WEEK to R.string.home_week, DetailKind.MONTH to R.string.home_month, DetailKind.YEAR to R.string.detail_year).forEach { (kind, label) ->
            val selected = kind == current
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                    .background(if (selected) palette.card else Color.Transparent)
                    .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(kind) })
                    .padding(vertical = 8.dp),
            ) {
                Text(stringResource(label), fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, color = if (selected) palette.ink else palette.muted)
            }
        }
    }
}

@Composable
private fun periodLabel(period: DetailPeriod): String = when (period.kind) {
    DetailKind.WEEK -> stringResource(R.string.detail_week_of, period.start.format(weekFormat))
    DetailKind.MONTH -> monthTitle(YearMonth.from(period.start))
    DetailKind.YEAR -> period.start.year.toString()
}

@Composable
private fun PeriodHeader(state: DetailUiState, onPrevious: () -> Unit, onNext: () -> Unit) {
    val previous = stringResource(R.string.detail_previous)
    val next = stringResource(R.string.detail_next)
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        TextButton(onClick = onPrevious, enabled = state.hasPrevious, modifier = Modifier.semantics { contentDescription = previous }) { Text("‹", fontSize = 22.sp) }
        Text(
            periodLabel(state.period),
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f).testTag(TAG_DETAIL_PERIOD),
        )
        TextButton(onClick = onNext, enabled = state.hasNext, modifier = Modifier.semantics { contentDescription = next }) { Text("›", fontSize = 22.sp) }
    }
}

/** Pastille d'une occurrence : verte, anneau vert (rattrapée), rouge ou grise. */
@Composable
private fun Dot(outcome: DetailOutcome, size: Dp) {
    val color = when (outcome) {
        DetailOutcome.DONE -> DoneGreen
        DetailOutcome.CAUGHT_UP -> palette.card
        DetailOutcome.MISSED -> MissedRed
        DetailOutcome.CANCELLED -> CancelledDot
    }
    val ring = if (outcome == DetailOutcome.CAUGHT_UP) Modifier.border(2.5.dp, DoneGreen, CircleShape) else Modifier
    Box(Modifier.size(size).background(color, CircleShape).then(ring))
}

/** Libellé accordé : « 0 faite », « 1 faite », « 2 faites ». */
@Composable
private fun labelOf(outcome: DetailOutcome, n: Int): String = stringResource(
    when (outcome) {
        DetailOutcome.DONE -> if (n < 2) R.string.detail_done_one else R.string.detail_done_many
        DetailOutcome.CAUGHT_UP -> if (n < 2) R.string.detail_caught_up_one else R.string.detail_caught_up_many
        DetailOutcome.MISSED -> if (n < 2) R.string.detail_missed_one else R.string.detail_missed_many
        DetailOutcome.CANCELLED -> if (n < 2) R.string.detail_cancelled_one else R.string.detail_cancelled_many
    },
)

private fun DetailCounts.of(outcome: DetailOutcome): Int = when (outcome) {
    DetailOutcome.DONE -> done
    DetailOutcome.CAUGHT_UP -> caughtUp
    DetailOutcome.MISSED -> missed
    DetailOutcome.CANCELLED -> cancelled
}

@Composable
private fun Totals(counts: DetailCounts) {
    Surface(shape = RoundedCornerShape(14.dp), color = palette.card, shadowElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DetailOutcome.entries.forEach { outcome ->
                val n = counts.of(outcome)
                val label = labelOf(outcome, n)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f).clearAndSetSemantics {
                        contentDescription = "$n $label"
                        testTag = detailCountTag(outcome)
                    },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Dot(outcome, 10.dp)
                        Text(n.toString(), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(label, color = palette.muted, fontSize = 12.sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun DetailCard(title: String, content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(14.dp), color = palette.card, shadowElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

private val MonthsHeight = 78.dp

/** Vue Année : une colonne par mois, manquées en rouge au-dessus des faites en vert. */
@Composable
private fun Months(months: List<DetailMonth>) {
    val max = months.maxOf { it.done + it.missed }.coerceAtLeast(1)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom, modifier = Modifier.testTag(TAG_DETAIL_MONTHS)) {
        months.forEach { m ->
            val name = m.month.month.getDisplayName(TextStyle.FULL_STANDALONE, French)
            val description = "$name : ${m.done} ${labelOf(DetailOutcome.DONE, m.done)}, ${m.missed} ${labelOf(DetailOutcome.MISSED, m.missed)}"
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f).clearAndSetSemantics { contentDescription = description },
            ) {
                if (m.missed > 0) Box(Modifier.fillMaxWidth().height(MonthsHeight * (m.missed / max.toFloat())).background(MissedRed, RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)))
                if (m.done > 0) Box(Modifier.fillMaxWidth().height(MonthsHeight * (m.done / max.toFloat())).background(DoneGreen, RoundedCornerShape(bottomStart = 2.dp, bottomEnd = 2.dp)))
                Text(m.month.month.getDisplayName(TextStyle.NARROW_STANDALONE, French).uppercase(French), color = palette.muted, fontSize = 10.sp)
            }
        }
    }
}

/** « 4 faites · 1 manquée », une pastille par occurrence (sauf en vue Année). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskRow(task: DetailTask, dots: Boolean) {
    val counts = task.counts
    val parts = DetailOutcome.entries.filter { counts.of(it) > 0 }.map { "${counts.of(it)} ${labelOf(it, counts.of(it))}" }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.card,
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.testTag(TAG_DETAIL_TASK),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StickerView(task.sticker, size = 20.dp)
                Column(Modifier.weight(1f)) {
                    Text(task.name, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    // Trois ou quatre sortes : la ligne passe sous le nom, qui garde sa largeur.
                    if (parts.size > 2) Text(parts.joinToString(" · "), color = palette.muted, fontSize = 12.sp)
                }
                if (parts.size <= 2) Text(parts.joinToString(" · "), color = palette.muted, fontSize = 12.sp)
            }
            if (dots) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(start = 30.dp),
                ) { task.outcomes.forEach { Dot(it, 12.dp) } }
            }
        }
    }
}

private val HoursHeight = 98.dp

/** Un bâton par heure, de 4 h à 3 h ; la plus chargée est plus foncée. */
@Composable
private fun Hours(summary: DetailSummary, busiest: Int) {
    val max = summary.hours.max()
    val sentence = stringResource(R.string.detail_busiest_hour, busiest, (busiest + 1) % 24)
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.fillMaxWidth().height(HoursHeight).testTag(TAG_DETAIL_HOURS),
    ) {
        summary.hours.forEachIndexed { i, n ->
            val color = if (Detail.hourAt(i) == busiest) HourBarMax else HourBar
            Box(
                Modifier.weight(1f).height(maxOf(2.dp, HoursHeight * (n / max.toFloat())))
                    .background(color, RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp, bottomStart = 1.dp, bottomEnd = 1.dp)),
            )
        }
    }
    // Repères sous leur bâton : six colonnes de quatre heures.
    Row(Modifier.fillMaxWidth()) {
        listOf(4, 8, 12, 16, 20, 0).forEach { h ->
            Text(stringResource(R.string.detail_hour, h), color = palette.muted, fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1)
        }
    }
    Text(sentence, color = palette.muted, fontSize = 13.sp)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Categories(categories: List<DetailCategory>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.testTag(TAG_DETAIL_CATEGORIES),
    ) {
        DayMoment.entries.forEach { m ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.size(10.dp).background(momentColor(m), RoundedCornerShape(3.dp)))
                Text(stringResource(momentName(m)), color = palette.muted, fontSize = 12.sp)
            }
        }
    }
    categories.forEach { c ->
        Column(verticalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.semantics(mergeDescendants = true) {}) {
            Row {
                Text(c.category?.name ?: stringResource(R.string.tasks_uncategorized), fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                val verdict = c.verdict
                Text(
                    if (verdict == null) stringResource(R.string.detail_no_moment) else stringResource(R.string.detail_mostly, verdict.label),
                    color = palette.muted,
                    fontSize = 14.sp,
                )
            }
            Row(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                c.moments.forEach { (m, n) ->
                    if (n > 0) Box(Modifier.weight(n.toFloat()).height(12.dp).background(momentColor(m)))
                }
            }
        }
    }
}

private fun momentName(m: DayMoment): Int = when (m) {
    DayMoment.MORNING -> R.string.history_moment_morning
    DayMoment.NOON -> R.string.history_moment_noon
    DayMoment.AFTERNOON -> R.string.history_moment_afternoon
    DayMoment.EVENING -> R.string.history_moment_evening
}
