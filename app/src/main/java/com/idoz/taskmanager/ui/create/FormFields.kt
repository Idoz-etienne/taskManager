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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.idoz.taskmanager.ui.components.opaqueChipColors
import com.idoz.taskmanager.ui.components.opaqueOutlinedButtonColors
import com.idoz.taskmanager.R
import com.idoz.taskmanager.ui.theme.palette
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
    Text(text, style = MaterialTheme.typography.labelLarge, color = palette.muted, fontWeight = FontWeight.Bold)
}

/**
 * Répétition (variante A) : onglets Aucune / Semaines / Mois, détail sous l'onglet choisi.
 * Un rythme impossible pour la longueur du créneau est expliqué (et l'enregistrement bloqué).
 */
@Composable
internal fun RepetitionField(state: CreateTaskUiState, viewModel: CreateTaskViewModel, enabled: Boolean, showLabel: Boolean = true) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (showLabel) SectionLabel(stringResource(R.string.form_repetition))
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Tint)
                .padding(4.dp),
        ) {
            listOf(Repetition.NONE to stringResource(R.string.form_rep_none), Repetition.WEEKS to stringResource(R.string.form_rep_weeks), Repetition.MONTH to stringResource(R.string.form_rep_month)).forEach { (tab, label) ->
                val selected = state.repetition == tab
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (selected) palette.card else Color.Transparent)
                        .selectable(selected = selected, enabled = enabled, role = Role.Tab) {
                            viewModel.onRepetitionChange(tab)
                        },
                ) {
                    Text(
                        label,
                        fontSize = 15.sp,
                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = if (selected) palette.ink else palette.tabText,
                    )
                }
            }
        }
        val start = state.pick.start
        val fewerWeeks = stringResource(R.string.form_fewer_weeks)
        val moreWeeks = stringResource(R.string.form_more_weeks)
        when (state.repetition) {
            Repetition.NONE -> Unit
            Repetition.WEEKS -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    colors = opaqueOutlinedButtonColors(),
                    onClick = { viewModel.onWeeksChange(state.weeks - 1) },
                    enabled = enabled && state.weeks > maxOf(1, state.minWeeks),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(44.dp).semantics { contentDescription = fewerWeeks },
                ) { Text("−", fontSize = 20.sp, color = palette.ink) }
                Text(
                    FormTexts.weeksLabel(state.weeks),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    colors = opaqueOutlinedButtonColors(),
                    onClick = { viewModel.onWeeksChange(state.weeks + 1) },
                    enabled = enabled && state.weeks < TaskRules.MAX_WEEKS,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(44.dp).semantics { contentDescription = moreWeeks },
                ) { Text("+", fontSize = 20.sp, color = palette.ink) }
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
            .background(palette.card)
            .border(if (selected) 2.dp else 1.dp, if (selected) palette.ink else Border, shape)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(label, fontSize = 14.sp, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold, color = palette.ink)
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
            Text(stringResource(R.string.form_firm), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
            Text(
                if (firm) {
                    stringResource(R.string.form_firm_on)
                } else {
                    stringResource(R.string.form_firm_off)
                },
                color = palette.muted,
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
            Text(stringResource(R.string.form_away), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
            Text(
                when {
                    forced -> FormTexts.AWAY_FORCED
                    awayOk -> stringResource(R.string.form_away_on)
                    else -> stringResource(R.string.form_away_off)
                },
                color = palette.muted,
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
    val newCategory = stringResource(R.string.category_new)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(stringResource(R.string.form_category), style = MaterialTheme.typography.labelLarge, color = palette.muted)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            OutlinedButton(
                colors = opaqueOutlinedButtonColors(),
                onClick = onNew,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.size(40.dp).semantics { contentDescription = newCategory },
            ) { Text("+", color = palette.ink, style = MaterialTheme.typography.titleLarge) }
            Column {
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { c ->
                            FilterChip(
                                colors = opaqueChipColors(),
                                selected = selected == c?.id,
                                onClick = { onSelect(c?.id) },
                                label = { Text(c?.name ?: stringResource(R.string.form_category_none)) },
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
        title = { Text(stringResource(R.string.form_pick_sticker)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    if (allTaken) {
                        stringResource(R.string.form_pick_all_taken)
                    } else {
                        stringResource(R.string.form_pick_faded)
                    },
                    color = palette.muted,
                    style = MaterialTheme.typography.bodySmall,
                )
                choices.chunked(StickerColor.entries.size).forEach { row ->
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        row.forEach { choice ->
                            val enabled = choice.free || allTaken
                            val isSelected = choice.sticker == selected
                            val stickerLabel = stringResource(R.string.form_sticker_named, choice.sticker.label())
                            val stickerState = when {
                                isSelected -> stringResource(R.string.form_sticker_chosen)
                                enabled -> stringResource(R.string.form_sticker_free)
                                else -> stringResource(R.string.form_sticker_taken)
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .then(if (isSelected) Modifier.border(2.dp, palette.ink, CircleShape) else Modifier)
                                    .clickable(enabled = enabled) { onPick(choice.sticker) }
                                    .semantics(mergeDescendants = true) {
                                        contentDescription = stickerLabel
                                        stateDescription = stickerState
                                    },
                            ) {
                                StickerView(choice.sticker, size = 20.dp, modifier = Modifier.alpha(if (enabled) 1f else 0.2f))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) } },
    )
}
