package com.idoz.taskmanager.ui.create

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.idoz.taskmanager.core.Category
import com.idoz.taskmanager.core.ChipRows
import com.idoz.taskmanager.core.MonthMode
import com.idoz.taskmanager.core.Repetition
import com.idoz.taskmanager.core.Sticker
import com.idoz.taskmanager.core.StickerChoice
import com.idoz.taskmanager.core.StickerColor
import com.idoz.taskmanager.core.TaskRules
import com.idoz.taskmanager.ui.components.CategoryShapeView
import com.idoz.taskmanager.ui.components.StickerView
import com.idoz.taskmanager.ui.theme.Ink
import com.idoz.taskmanager.ui.theme.Muted
import com.idoz.taskmanager.ui.theme.label

@Composable
internal fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = Muted, fontWeight = FontWeight.Bold)
}

/**
 * Répétition (variante A) : onglets Aucune / Semaines / Mois, détail sous l'onglet choisi.
 * Un rythme impossible pour la longueur du créneau est expliqué (et l'enregistrement bloqué).
 */
@Composable
internal fun RepetitionField(state: CreateTaskUiState, viewModel: CreateTaskViewModel, enabled: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel("Répétition")
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Tint)
                .padding(4.dp),
        ) {
            listOf(Repetition.NONE to "Aucune", Repetition.WEEKS to "Semaines", Repetition.MONTH to "Mois").forEach { (tab, label) ->
                val selected = state.repetition == tab
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (selected) Color.White else Color.Transparent)
                        .selectable(selected = selected, enabled = enabled, role = Role.Tab) {
                            viewModel.onRepetitionChange(tab)
                        },
                ) {
                    Text(
                        label,
                        fontSize = 15.sp,
                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = if (selected) Ink else Color(0xFF4A5163),
                    )
                }
            }
        }
        val start = state.pick.start
        when (state.repetition) {
            Repetition.NONE -> Unit
            Repetition.WEEKS -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = { viewModel.onWeeksChange(state.weeks - 1) },
                    enabled = enabled && state.weeks > maxOf(1, state.minWeeks),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(44.dp).semantics { contentDescription = "Moins de semaines" },
                ) { Text("−", fontSize = 20.sp, color = Ink) }
                Text(
                    FormTexts.weeksLabel(state.weeks),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    onClick = { viewModel.onWeeksChange(state.weeks + 1) },
                    enabled = enabled && state.weeks < TaskRules.MAX_WEEKS,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(44.dp).semantics { contentDescription = "Plus de semaines" },
                ) { Text("+", fontSize = 20.sp, color = Ink) }
            }
            Repetition.MONTH -> if (start != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MonthChip(FormTexts.monthDateLabel(start), state.monthMode == MonthMode.SAME_DATE, enabled, Modifier.weight(1f)) {
                        viewModel.onMonthModeChange(MonthMode.SAME_DATE)
                    }
                    MonthChip(FormTexts.monthWeekdayLabel(start), state.monthMode == MonthMode.SAME_WEEKDAY, enabled, Modifier.weight(1f)) {
                        viewModel.onMonthModeChange(MonthMode.SAME_WEEKDAY)
                    }
                }
            }
        }
        FormTexts.rhythmWarning(state.pick, state.repetition, state.weeks)?.let {
            Text(it, color = WarnText, fontSize = 13.sp)
        }
    }
}

@Composable
private fun MonthChip(label: String, selected: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(Color.White)
            .border(if (selected) 2.dp else 1.dp, if (selected) Ink else Border, shape)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(label, fontSize = 14.sp, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold, color = Ink)
    }
}

/** Date ferme / flexible (US-05), affichée seulement pour une date fixe. */
@Composable
internal fun FirmDateRow(firm: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = firm, onValueChange = onChange, role = Role.Switch),
    ) {
        Column(Modifier.weight(1f)) {
            Text("Date ferme", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
            Text(
                if (firm) {
                    "Non faite ce jour-là, elle sera manquée."
                } else {
                    "Date flexible : non faite, elle glisse au lendemain (2 fois au plus)."
                },
                color = Muted,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Switch(checked = firm, onCheckedChange = null)
    }
}

/**
 * Faisable hors domicile (US-06). Cochée d'office et verrouillée quand la date tombe pendant une
 * absence : un toucher affiche alors « Impossible de décocher » (décision du 17 déc.).
 */
@Composable
internal fun AwayOkRow(awayOk: Boolean, forced: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = awayOk, enabled = enabled, onValueChange = onChange, role = Role.Switch),
    ) {
        Column(Modifier.weight(1f)) {
            Text("Faisable hors domicile", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
            Text(
                when {
                    forced -> FormTexts.AWAY_FORCED
                    awayOk -> "Restera prévue pendant vos absences."
                    else -> "Domicile uniquement : mise en pause pendant vos absences."
                },
                color = Muted,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Switch(checked = awayOk, onCheckedChange = null, modifier = Modifier.alpha(if (forced) 0.6f else 1f))
    }
}

/**
 * Catégorie facultative (US-48) : bouton « + » au début pour en créer une sans quitter le
 * formulaire, puis « Aucune » et les catégories, sur 2 lignes au plus qui défilent vers la
 * droite (0.8.1).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CategoryField(
    categories: List<Category>,
    selected: Long?,
    onSelect: (Long?) -> Unit,
    onNew: () -> Unit,
) {
    // null = « Aucune ».
    val rows = ChipRows.split(listOf<Category?>(null) + categories)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("Catégorie (facultative)", style = MaterialTheme.typography.labelLarge, color = Muted)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            OutlinedButton(
                onClick = onNew,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.size(40.dp).semantics { contentDescription = "Nouvelle catégorie" },
            ) { Text("+", color = Ink, style = MaterialTheme.typography.titleLarge) }
            Column {
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { c ->
                            FilterChip(
                                selected = selected == c?.id,
                                onClick = { onSelect(c?.id) },
                                label = { Text(c?.name ?: "Aucune") },
                                leadingIcon = c?.let { { CategoryShapeView(it.shape, size = 16.dp) } },
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Choix de gommette (US-07) : les 64 couples forme × couleur ; seuls les couples libres sont
 * proposés (les autres sont estompés et inactifs). Si les 64 sont pris, tous sont permis (doublon).
 */
@Composable
internal fun StickerPickerDialog(
    choices: List<StickerChoice>,
    selected: Sticker?,
    onDismiss: () -> Unit,
    onPick: (Sticker) -> Unit,
) {
    val allTaken = choices.isNotEmpty() && choices.none { it.free }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choisir la gommette") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    if (allTaken) {
                        "Toutes les gommettes sont prises : la vôtre sera partagée avec une autre tâche."
                    } else {
                        "Les gommettes estompées sont déjà prises par une autre tâche."
                    },
                    color = Muted,
                    style = MaterialTheme.typography.bodySmall,
                )
                choices.chunked(StickerColor.entries.size).forEach { row ->
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        row.forEach { choice ->
                            val enabled = choice.free || allTaken
                            val isSelected = choice.sticker == selected
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .then(if (isSelected) Modifier.border(2.dp, Ink, CircleShape) else Modifier)
                                    .clickable(enabled = enabled) { onPick(choice.sticker) }
                                    .semantics(mergeDescendants = true) {
                                        contentDescription = "Gommette ${choice.sticker.label()}"
                                        stateDescription = when {
                                            isSelected -> "choisie"
                                            enabled -> "libre"
                                            else -> "prise"
                                        }
                                    },
                            ) {
                                StickerView(choice.sticker, size = 20.dp, modifier = Modifier.alpha(if (enabled) 1f else 0.2f))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fermer") } },
    )
}
