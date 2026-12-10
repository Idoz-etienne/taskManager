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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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

fun ConflictOption.label(): String = when (this) {
    ConflictOption.BEFORE -> "Avant"
    ConflictOption.AFTER -> "Après"
    ConflictOption.CANCEL -> "Annulée"
    ConflictOption.MISS -> "Manquée"
}

/** Pourquoi une option est grisée (affiché quand on la touche, US-31). */
fun explanation(choice: ConflictChoice): String = when (choice.unavailable) {
    Unavailable.PAST -> "« ${choice.option.label()} » indisponible : ce jour est déjà passé."
    Unavailable.PREVIOUS_OCCURRENCE -> "« Avant » indisponible : ce jour tombe sur l'occurrence précédente."
    Unavailable.NEXT_OCCURRENCE ->
        "« Après » indisponible : le ${choice.target?.shortLabel() ?: ""} atteint déjà la prochaine occurrence."
    Unavailable.NO_FREE_DAY -> "« ${choice.option.label()} » indisponible : pas de jour libre de ce côté dans le créneau."
    null -> ""
}

/** « Date ferme, chaque lundi · prévue lun. 21 déc. » */
fun describe(item: TaskRepository.ConflictItem): String {
    val task = item.task
    val occ = item.occurrence
    val kind = when {
        task.schedule is Schedule.Slot -> "Créneau"
        task.firm -> "Date ferme"
        else -> "Date flexible"
    }
    val recurrence = if (task.schedule.isRecurring) task.schedule.recurrence.label(task.schedule.start).lowercase() else "ponctuelle"
    val planned = when {
        item.conflict.kind == ConflictKind.PINNED_DAY -> "jour fixé ${occ.pinnedDate?.shortLabel()}"
        occ.isSlot -> "du ${occ.date.shortLabel()} au ${occ.endDate.shortLabel()}"
        else -> "prévue ${occ.date.shortLabel()}"
    }
    return "$kind, $recurrence · $planned"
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
        TextButton(onClick = onBack) { Text("‹ Retour") }
        Text("Conflits à arbitrer", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(
            "Ces tâches tombent pendant une absence. Le choix pré-coché s'applique tout seul si vous ne tranchez pas avant la date.",
            color = Muted,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (state.loaded && state.rows.isEmpty()) Text("Aucun conflit à arbitrer.", color = Muted)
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
                colors = ButtonDefaults.buttonColors(containerColor = Ink),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text("Valider tous les choix") }
        }
    }
}

@Composable
private fun ConflictCard(row: ConflictRow, explained: ConflictOption?, onPick: (ConflictOption) -> Unit) {
    val item = row.item
    Surface(shape = RoundedCornerShape(14.dp), color = Color.White, shadowElevation = 1.dp) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StickerView(item.occurrence.sticker, size = 22.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.occurrence.taskName, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(describe(item), color = Muted, fontSize = 12.sp)
                    if (item.absences.isNotEmpty()) {
                        Text(
                            "Absence " + item.absences.joinToString(", ") { "« ${it.name} »" },
                            color = Muted,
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
            if (shown != null) Text(explanation(shown), color = Muted, fontSize = 12.sp)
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
        selected -> BorderStroke(2.dp, Ink)
        !choice.available -> BorderStroke(1.dp, Color(0xFFE2E2DD))
        else -> BorderStroke(1.dp, Color(0xFFDCDCD6))
    }
    val background = when {
        selected -> Color(0xFFEAF2FC)
        !choice.available -> Color(0xFFF4F4F1)
        else -> Color.White
    }
    val text = if (choice.available) Ink else Color(0xFF9A9FA8)
    Surface(shape = RoundedCornerShape(10.dp), color = background, border = border, modifier = modifier) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .clickable(role = Role.RadioButton, onClick = onClick)
                .heightIn(min = 48.dp)
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .semantics(mergeDescendants = true) {
                    contentDescription = "$taskName : ${choice.option.label()}"
                    stateDescription = when {
                        selected -> "choisi"
                        !choice.available -> "indisponible"
                        else -> "non choisi"
                    }
                },
        ) {
            Text(choice.option.label(), color = text, fontWeight = FontWeight.Bold, fontSize = 14.sp, textAlign = TextAlign.Center)
            Text(choice.target?.shortLabel() ?: "—", color = Muted, fontSize = 11.sp, textAlign = TextAlign.Center)
        }
    }
}
