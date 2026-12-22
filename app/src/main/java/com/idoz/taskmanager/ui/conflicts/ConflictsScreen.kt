package com.idoz.taskmanager.ui.conflicts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.idoz.taskmanager.R
import com.idoz.taskmanager.core.ConflictChoice
import com.idoz.taskmanager.core.ConflictKind
import com.idoz.taskmanager.core.ConflictOption
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.core.Unavailable
import com.idoz.taskmanager.core.isRecurring
import com.idoz.taskmanager.data.TaskRepository
import com.idoz.taskmanager.ui.components.StickerView
import com.idoz.taskmanager.ui.label
import com.idoz.taskmanager.ui.shortLabel
import com.idoz.taskmanager.ui.theme.Ink
import com.idoz.taskmanager.ui.theme.Muted
import com.idoz.taskmanager.ui.theme.palette

@Composable
fun ConflictOption.label(): String = stringResource(
    when (this) {
        ConflictOption.BEFORE -> R.string.conflict_option_before
        ConflictOption.AFTER -> R.string.conflict_option_after
        ConflictOption.CANCEL -> R.string.conflict_option_cancel
        ConflictOption.MISS -> R.string.conflict_option_miss
    },
)

/** Pourquoi une option est grisée (affiché quand on la touche, US-31). */
@Composable
fun explanation(choice: ConflictChoice): String = when (choice.unavailable) {
    Unavailable.PAST -> stringResource(R.string.conflict_unavailable_past, choice.option.label())
    Unavailable.PREVIOUS_OCCURRENCE -> stringResource(R.string.conflict_unavailable_previous)
    Unavailable.NEXT_OCCURRENCE ->
        stringResource(R.string.conflict_unavailable_next, choice.target?.shortLabel() ?: "")
    Unavailable.NO_FREE_DAY -> stringResource(R.string.conflict_unavailable_no_free_day, choice.option.label())
    null -> ""
}

/** « Date ferme, chaque lundi · prévue lun. 21 déc. » */
@Composable
fun describe(item: TaskRepository.ConflictItem): String {
    val task = item.task
    val occ = item.occurrence
    val kind = when {
        task.schedule is Schedule.Slot -> stringResource(R.string.conflict_kind_slot)
        task.firm -> stringResource(R.string.conflict_kind_firm)
        else -> stringResource(R.string.conflict_kind_flexible)
    }
    val recurrence = if (task.schedule.isRecurring) task.schedule.recurrence.label(task.schedule.start).lowercase() else stringResource(R.string.conflict_one_off)
    val planned = when {
        item.conflict.kind == ConflictKind.PINNED_DAY -> stringResource(R.string.conflict_planned_pinned, occ.pinnedDate?.shortLabel().toString())
        occ.isSlot -> stringResource(R.string.conflict_planned_slot, occ.date.shortLabel(), occ.endDate.shortLabel())
        else -> stringResource(R.string.conflict_planned_date, occ.date.shortLabel())
    }
    return stringResource(R.string.conflict_describe, kind, recurrence, planned)
}

@Composable
fun ConflictsScreen(viewModel: ConflictsViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.finished) { if (state.finished) onBack() }

    Column(
        Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = onBack) { Text(stringResource(R.string.common_back)) }
        Text(stringResource(R.string.conflicts_title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(
            stringResource(R.string.conflicts_intro),
            color = palette.muted,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (state.loaded && state.rows.isEmpty()) Text(stringResource(R.string.conflicts_none), color = palette.muted)
        state.rows.forEach { row ->
            ConflictCard(
                row = row,
                explained = state.explained?.takeIf { it.first == row.item.occurrence.occurrenceId }?.second,
                onPick = { viewModel.pick(row.item.occurrence.occurrenceId, it) },
            )
        }
        if (state.rows.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = viewModel::validate,
                enabled = !state.saving,
                colors = ButtonDefaults.buttonColors(containerColor = palette.button, contentColor = palette.onButton),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text(stringResource(R.string.conflicts_validate_all)) }
        }
    }
}

@Composable
private fun ConflictCard(row: ConflictRow, explained: ConflictOption?, onPick: (ConflictOption) -> Unit) {
    val item = row.item
    Surface(shape = RoundedCornerShape(14.dp), color = palette.card, shadowElevation = 1.dp) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StickerView(item.occurrence.sticker, size = 22.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.occurrence.taskName, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(describe(item), color = palette.muted, fontSize = 12.sp)
                    if (item.absences.isNotEmpty()) {
                        Text(
                            stringResource(R.string.conflicts_absences, item.absences.joinToString(", ") { "« ${it.name} »" }),
                            color = palette.muted,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
            item.conflict.choices.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    pair.forEach { choice ->
                        OptionButton(
                            taskName = item.occurrence.taskName,
                            choice = choice,
                            selected = row.selected == choice.option,
                            modifier = Modifier.weight(1f),
                            onClick = { onPick(choice.option) },
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            val shown = explained?.let { item.conflict.choice(it) }
            if (shown != null) Text(explanation(shown), color = palette.muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun OptionButton(
    taskName: String,
    choice: ConflictChoice,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val border = when {
        selected -> BorderStroke(2.dp, palette.ink)
        !choice.available -> BorderStroke(1.dp, if (palette.dark) palette.chip else Color(0xFFE2E2DD))
        else -> BorderStroke(1.dp, if (palette.dark) palette.border else Color(0xFFDCDCD6))
    }
    val background = when {
        selected -> if (palette.dark) Color(0xFF2B3A52) else Color(0xFFEAF2FC)
        !choice.available -> if (palette.dark) palette.background else Color(0xFFF4F4F1)
        else -> palette.card
    }
    val text = if (choice.available) palette.ink else palette.pastText
    val optionDescription = stringResource(R.string.conflict_option_description, taskName, choice.option.label())
    val optionState = stringResource(
        when {
            selected -> R.string.conflict_state_chosen
            !choice.available -> R.string.conflict_state_unavailable
            else -> R.string.conflict_state_not_chosen
        },
    )
    Surface(shape = RoundedCornerShape(10.dp), color = background, border = border, modifier = modifier) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .clickable(role = Role.RadioButton, onClick = onClick)
                .heightIn(min = 48.dp)
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .semantics(mergeDescendants = true) {
                    contentDescription = optionDescription
                    stateDescription = optionState
                },
        ) {
            Text(choice.option.label(), color = text, fontWeight = FontWeight.Bold, fontSize = 14.sp, textAlign = TextAlign.Center)
            Text(choice.target?.shortLabel() ?: "—", color = palette.muted, fontSize = 11.sp, textAlign = TextAlign.Center)
        }
    }
}
