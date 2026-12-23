package com.idoz.taskmanager.ui.create

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.idoz.taskmanager.R
import com.idoz.taskmanager.core.RangeSelection
import com.idoz.taskmanager.ui.components.MonthCalendar
import com.idoz.taskmanager.ui.theme.palette
import com.idoz.taskmanager.ui.ActivityFormat
import com.idoz.taskmanager.ui.French
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.TextStyle

/**
 * Bloc « Activité » (F5, maquette validée le 22 déc.) : toute l'année, saison en mois entiers
 * (chaque année) ou pause jusqu'à une date de reprise obligatoire.
 */
@Composable
internal fun ActivityField(state: CreateTaskUiState, viewModel: CreateTaskViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Tint).padding(4.dp),
        ) {
            listOf(
                ActivityMode.ALWAYS to stringResource(R.string.edit_activity_always),
                ActivityMode.SEASON to stringResource(R.string.edit_activity_season),
                ActivityMode.PAUSE to stringResource(R.string.edit_activity_pause),
            ).forEach { (mode, label) ->
                val selected = state.activityMode == mode
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (selected) palette.card else Color.Transparent)
                        .selectable(selected = selected, role = Role.Tab) { viewModel.onActivityModeChange(mode) },
                ) {
                    Text(label, fontSize = 14.sp, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold, color = palette.ink)
                }
            }
        }
        when (state.activityMode) {
            ActivityMode.ALWAYS -> Unit
            ActivityMode.SEASON -> {
                Text(stringResource(R.string.edit_activity_months), color = palette.muted, fontSize = 13.sp)
                Month.entries.chunked(4).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        row.forEach { m ->
                            val on = m in state.seasonMonths
                            val shape = RoundedCornerShape(10.dp)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .clip(shape)
                                    .background(if (on) palette.button else palette.card)
                                    .border(1.dp, if (on) palette.button else Border, shape)
                                    .toggleable(value = on, role = Role.Checkbox) { viewModel.onSeasonMonthToggle(m) },
                            ) {
                                Text(
                                    m.getDisplayName(TextStyle.SHORT_STANDALONE, French),
                                    color = if (on) palette.onButton else palette.ink,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                )
                            }
                        }
                    }
                }
                Text(
                    if (state.seasonMonths.isEmpty()) {
                        stringResource(R.string.edit_activity_pick_months)
                    } else {
                        stringResource(R.string.edit_activity_season_note, ActivityFormat.season(state.seasonMonths))
                    },
                    color = if (state.seasonMonths.isEmpty()) WarnText else palette.muted,
                    fontSize = 13.sp,
                )
            }
            ActivityMode.PAUSE -> {
                Text(
                    state.resumeOn?.let { stringResource(R.string.edit_activity_resume_on, ActivityFormat.resume(it)) }
                        ?: stringResource(R.string.edit_activity_resume),
                    color = palette.ink,
                    fontWeight = FontWeight.Bold,
                )
                ResumeCalendar(state, viewModel::onResumeChange)
                Text(
                    if (state.activity == null) stringResource(R.string.edit_activity_pick_date_note) else stringResource(R.string.edit_activity_pause_note),
                    color = if (state.activity == null) WarnText else palette.muted,
                    fontSize = 13.sp,
                )
            }
        }
    }
}

/** Calendrier de fin de pause, dans la page (1.18.0) : un toucher choisit le jour de reprise, dès demain. */
@Composable
private fun ResumeCalendar(state: CreateTaskUiState, onPick: (LocalDate) -> Unit) {
    val tomorrow = state.today.plusDays(1)
    var monthText by rememberSaveable { mutableStateOf(YearMonth.from(state.resumeOn ?: tomorrow).toString()) }
    val month = YearMonth.parse(monthText)
    MonthCalendar(
        month = month,
        today = state.today,
        roleOf = { day -> if (day == state.resumeOn) RangeSelection.DayRole.SINGLE else RangeSelection.DayRole.NONE },
        enabled = { day -> !day.isBefore(tomorrow) },
        absences = state.absences,
        canGoBack = month.isAfter(YearMonth.from(tomorrow)),
        onMonthChange = { monthText = it.toString() },
        onTap = onPick,
    )
}
