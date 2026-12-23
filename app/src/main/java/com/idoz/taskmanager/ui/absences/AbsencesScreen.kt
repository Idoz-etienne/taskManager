package com.idoz.taskmanager.ui.absences

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.idoz.taskmanager.R
import com.idoz.taskmanager.core.Absence
import com.idoz.taskmanager.ui.components.HatchSwatch
import com.idoz.taskmanager.ui.components.ScreenPage
import com.idoz.taskmanager.ui.components.opaqueOutlinedButtonColors
import com.idoz.taskmanager.ui.shortLabel
import com.idoz.taskmanager.ui.theme.palette

/** Libellé d'une absence : « lun. 21 déc. – dim. 27 déc. · 7 jours ». */
@Composable
fun Absence.periodLabel(): String {
    val n = days
    val range = if (start == end) start.shortLabel() else stringResource(R.string.range_from_to, start.shortLabel(), end.shortLabel())
    return stringResource(if (n > 1) R.string.absence_period_days else R.string.absence_period_day, range, n)
}

/** Mes absences (US-26, US-27) : liste ; ajout et modification dans leur page ([AbsenceFormScreen]). */
@Composable
fun AbsencesScreen(
    viewModel: AbsencesViewModel,
    onBack: () -> Unit,
    onCreate: () -> Unit,
    onEdit: (Absence) -> Unit,
    onOpenConflicts: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showLater by rememberSaveable { mutableStateOf(false) }

    ScreenPage(
        stringResource(R.string.absences_title),
        onBack,
        spacing = 14.dp,
        link = stringResource(R.string.absences_new_link),
        onLink = onCreate,
    ) {
        Text(
            stringResource(R.string.absences_intro),
            color = palette.muted,
            style = MaterialTheme.typography.bodyMedium,
        )

        Text(stringResource(R.string.absences_upcoming), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (state.loaded && state.shown.isEmpty()) Text(stringResource(R.string.absences_none), color = palette.muted)
        state.shown.forEach { row ->
            AbsenceCard(row, onEdit = { onEdit(row.absence) }, onOpenConflicts)
        }
        if (state.later.isNotEmpty()) {
            OutlinedButton(colors = opaqueOutlinedButtonColors(), onClick = { showLater = !showLater }, modifier = Modifier.fillMaxWidth()) {
                val n = state.later.size
                Text(
                    when {
                        showLater -> stringResource(R.string.absences_hide_later)
                        n > 1 -> stringResource(R.string.absences_later_many, n)
                        else -> stringResource(R.string.absences_later_one, n)
                    },
                )
            }
            if (showLater) {
                state.later.forEach { row ->
                    AbsenceCard(row, onEdit = { onEdit(row.absence) }, onOpenConflicts)
                }
            }
        }
    }
}

@Composable
private fun AbsenceCard(row: AbsenceRow, onEdit: () -> Unit, onOpenConflicts: () -> Unit) {
    val a = row.absence
    Surface(shape = RoundedCornerShape(14.dp), color = palette.card, shadowElevation = 1.dp) {
        Column(
            Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = stringResource(R.string.absences_edit), onClick = onEdit)
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HatchSwatch(a.hatch)
                Spacer(Modifier.width(8.dp))
                Text(a.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
            }
            Text(a.periodLabel(), style = MaterialTheme.typography.bodyMedium)
            if (row.conflicts > 0) {
                TextButton(onClick = onOpenConflicts) {
                    Text(
                        if (row.conflicts == 1) stringResource(R.string.conflicts_count_one) else stringResource(R.string.conflicts_count_many, row.conflicts),
                        color = if (palette.dark) Color(0xFFF2B48F) else Color(0xFF8A3E1E),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
