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
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.idoz.taskmanager.ui.components.opaqueOutlinedButtonColors
import com.idoz.taskmanager.R
import com.idoz.taskmanager.ui.theme.palette
import com.idoz.taskmanager.ui.ActivityFormat
import com.idoz.taskmanager.ui.French
import com.idoz.taskmanager.ui.theme.Ink
import com.idoz.taskmanager.ui.theme.Muted
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.ZoneOffset
import java.time.format.TextStyle

/**
 * Bloc « Activité » (F5, maquette validée le 22 déc.) : toute l'année, saison en mois entiers
 * (chaque année) ou pause jusqu'à une date de reprise obligatoire.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ActivityField(state: CreateTaskUiState, viewModel: CreateTaskViewModel) {
    var picking by rememberSaveable { mutableStateOf(false) }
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
                        .selectable(selected = selected, role = Role.Tab) {
                            viewModel.onActivityModeChange(mode)
                            if (mode == ActivityMode.PAUSE && state.resumeOn == null) picking = true
                        },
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
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.edit_activity_resume), fontWeight = FontWeight.Bold)
                    OutlinedButton(colors = opaqueOutlinedButtonColors(), onClick = { picking = true }) {
                        Text(state.resumeOn?.let { ActivityFormat.resume(it) } ?: stringResource(R.string.edit_activity_pick_date), color = palette.ink)
                    }
                }
                Text(
                    if (state.activity == null) stringResource(R.string.edit_activity_pick_date_note) else stringResource(R.string.edit_activity_pause_note),
                    color = if (state.activity == null) WarnText else palette.muted,
                    fontSize = 13.sp,
                )
            }
        }
    }

    if (picking) {
        val tomorrow = state.today.plusDays(1)
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = (state.resumeOn ?: tomorrow.plusWeeks(1)).toUtcMillis(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = !utcTimeMillis.toUtcDate().isBefore(tomorrow)
                override fun isSelectableYear(year: Int): Boolean = year >= tomorrow.year
            },
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    picker.selectedDateMillis?.let { viewModel.onResumeChange(it.toUtcDate()) }
                    picking = false
                }) { Text(stringResource(R.string.edit_activity_confirm)) }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.common_cancel)) } },
        ) { DatePicker(state = picker) }
    }
}

private fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
private fun Long.toUtcDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
