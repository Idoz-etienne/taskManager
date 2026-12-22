package com.idoz.taskmanager.ui.stats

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.idoz.taskmanager.ui.home.rememberDecorScroll
import com.idoz.taskmanager.R
import com.idoz.taskmanager.core.Hatch
import com.idoz.taskmanager.core.Stats
import com.idoz.taskmanager.core.StatsSummary
import com.idoz.taskmanager.core.StickerColor
import com.idoz.taskmanager.core.WeekBar
import com.idoz.taskmanager.ui.components.CategoryShapeView
import com.idoz.taskmanager.ui.components.HatchSwatch
import com.idoz.taskmanager.ui.components.StickerView
import com.idoz.taskmanager.ui.components.hatched
import com.idoz.taskmanager.ui.theme.Ink
import com.idoz.taskmanager.ui.theme.Muted
import com.idoz.taskmanager.ui.theme.toColor
import java.time.format.DateTimeFormatter
import com.idoz.taskmanager.ui.theme.palette
import androidx.compose.runtime.ReadOnlyComposable

const val TAG_STATS_TOTAL = "stats_total"
const val TAG_STATS_WEEK = "stats_week"
const val TAG_STATS_MONTH = "stats_month"
const val TAG_STATS_YEAR = "stats_year"
const val TAG_STATS_BAR = "stats_bar"
const val TAG_STATS_ABSENCE = "stats_bar_absence"
const val TAG_STATS_MOMENT = "stats_moment"

private val BarColor = StickerColor.BLUE.toColor()
private val TrackColor: Color
    @Composable @ReadOnlyComposable get() = palette.chip
private val BarHeight = 96.dp
private val weekLabel = DateTimeFormatter.ofPattern("d/MM")

/**
 * Statistiques (incrément 9) : seulement des compteurs positifs et cumulés. Ni pourcentage,
 * ni tâche manquée, ni série, ni comparaison.
 */
@Composable
fun StatsScreen(viewModel: StatsViewModel, onBack: () -> Unit, onOpenDetail: (() -> Unit)? = null) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    Column(
        Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberDecorScroll()).padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TextButton(onClick = onBack, modifier = Modifier.padding(top = 8.dp)) { Text(stringResource(R.string.common_back)) }
        Text(stringResource(R.string.stats_title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        val s = state.summary ?: return@Column
        Hero(s.total)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Counter(stringResource(R.string.stats_this_week), s.thisWeek, TAG_STATS_WEEK, Modifier.weight(1f))
            Counter(stringResource(R.string.stats_this_month), s.thisMonth, TAG_STATS_MONTH, Modifier.weight(1f))
            Counter(stringResource(R.string.stats_this_year), s.thisYear, TAG_STATS_YEAR, Modifier.weight(1f))
        }
        Card(stringResource(R.string.stats_last_weeks, Stats.WEEKS)) { Bars(s.weeks) }
        if (s.categories.any { it.category != null }) {
            Card(stringResource(R.string.stats_by_category)) {
                s.categories.forEach { c ->
                    Line(
                        icon = {
                            if (c.category != null) {
                                CategoryShapeView(c.category!!.shape, size = 20.dp)
                            } else {
                                Box(Modifier.size(20.dp).padding(5.dp).clip(CircleShape).background(palette.muted.copy(alpha = 0.4f)))
                            }
                        },
                        label = c.category?.name ?: stringResource(R.string.tasks_uncategorized),
                        count = c.done,
                    )
                }
            }
        }
        if (s.topTasks.isNotEmpty()) {
            Card(stringResource(R.string.stats_top_tasks)) {
                s.topTasks.forEach { t ->
                    Line(icon = { StickerView(t.sticker, size = 20.dp) }, label = t.name, count = t.done, unit = true)
                }
            }
        }
        Card(stringResource(R.string.stats_moment)) { Moment(s) }
        // Palier 7 de l'éclat : volontairement discret, tout en bas.
        if (onOpenDetail != null) {
            TextButton(onClick = onOpenDetail, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(stringResource(R.string.stats_open_detail), color = palette.muted, fontSize = 13.sp, textDecoration = TextDecoration.Underline)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Hero(total: Int) {
    Surface(shape = RoundedCornerShape(18.dp), color = palette.card, shadowElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 22.dp, horizontal = 16.dp)) {
            Text(
                total.toString(),
                fontSize = 56.sp,
                fontWeight = FontWeight.Bold,
                color = palette.ink,
                modifier = Modifier.testTag(TAG_STATS_TOTAL),
            )
            Text(
                when (total) {
                    0 -> stringResource(R.string.stats_total_none)
                    1 -> stringResource(R.string.stats_total_one)
                    else -> stringResource(R.string.stats_total_many)
                },
                color = palette.muted,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun Counter(label: String, value: Int, tag: String, modifier: Modifier) {
    val description = stringResource(R.string.stats_counter_desc, label, value)
    Surface(shape = RoundedCornerShape(14.dp), color = palette.card, shadowElevation = 1.dp, modifier = modifier) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 12.dp)) {
            Text(
                value.toString(),
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = palette.ink,
                modifier = Modifier.testTag(tag).semantics { contentDescription = description },
            )
            Text(label, color = palette.muted, style = MaterialTheme.typography.bodySmall)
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

/**
 * Barres des 8 dernières semaines (tâches faites seulement). Une semaine vide reste neutre.
 * Variante A : la part de la semaine passée en absence est hachurée au pied de la colonne.
 */
@Composable
private fun Bars(weeks: List<WeekBar>) {
    // Variante A gardée (17 déc.) : jours d'absence hachurés au pied de la colonne.
    val anyAbsence = weeks.any { it.absentDays > 0 }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
        weeks.forEachIndexed { i, w ->
            val current = i == weeks.lastIndex
            val barDescription = stringResource(
                if (w.done > 1) R.string.stats_week_many else R.string.stats_week_one,
                w.weekStart.format(weekLabel),
                w.done,
            ) + if (w.absentDays > 0) stringResource(R.string.stats_week_absence, w.absentDays) else ""
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                Text(w.done.toString(), style = MaterialTheme.typography.labelSmall, color = if (w.done == 0) palette.muted else palette.ink)
                Box(
                    contentAlignment = Alignment.BottomCenter,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(BarHeight)
                        .clip(RoundedCornerShape(6.dp))
                        .background(TrackColor)
                        .semantics {
                            contentDescription = barDescription
                        }
                        .testTag(TAG_STATS_BAR),
                ) {
                    if (w.absentDays > 0) {
                        Box(
                            Modifier.fillMaxWidth()
                                .height(BarHeight * (w.absentDays / 7f))
                                .hatched(Hatch.SLASH)
                                .testTag(TAG_STATS_ABSENCE),
                        )
                    }
                    val ratio = Stats.barRatio(w, weeks)
                    if (ratio > 0f) {
                        Box(
                            Modifier.fillMaxWidth(0.62f)
                                .height(BarHeight * ratio)
                                .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                .background(BarColor),
                        )
                    }
                }
                Text(
                    if (current) stringResource(R.string.stats_current_week) else w.weekStart.format(weekLabel),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.muted,
                    maxLines = 1,
                    fontSize = 9.sp,
                )
            }
        }
    }
    if (anyAbsence) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HatchSwatch(Hatch.SLASH)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.stats_absence_days), color = palette.muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Line(icon: @Composable () -> Unit, label: String, count: Int, unit: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        icon()
        Spacer(Modifier.width(12.dp))
        Text(label, modifier = Modifier.weight(1f), maxLines = 1)
        Text(if (unit) stringResource(R.string.stats_times, count) else count.toString(), fontWeight = FontWeight.Bold, color = palette.ink)
    }
}

@Composable
private fun Moment(s: StatsSummary) {
    val moment = s.favoriteMoment
    Text(
        if (moment != null) {
            stringResource(R.string.stats_moment_known, moment.label)
        } else {
            val n = s.tasksBeforeMoment
            stringResource(if (n > 1) R.string.stats_moment_wait_many else R.string.stats_moment_wait_one, n)
        },
        color = if (moment != null) palette.ink else palette.muted,
        modifier = Modifier.testTag(TAG_STATS_MOMENT),
    )
}
