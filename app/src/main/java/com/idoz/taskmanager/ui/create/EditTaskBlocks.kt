package com.idoz.taskmanager.ui.create

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.idoz.taskmanager.R
import com.idoz.taskmanager.ui.theme.LocalEclat
import com.idoz.taskmanager.ui.theme.palette
import com.idoz.taskmanager.core.Activity
import com.idoz.taskmanager.core.Category
import com.idoz.taskmanager.core.MonthMode
import com.idoz.taskmanager.core.Repetition
import com.idoz.taskmanager.core.Sticker
import com.idoz.taskmanager.core.TaskRules
import com.idoz.taskmanager.ui.ActivityFormat
import com.idoz.taskmanager.ui.components.StickerView
import com.idoz.taskmanager.ui.theme.Ink
import com.idoz.taskmanager.ui.theme.Muted
import com.idoz.taskmanager.ui.theme.label

/** Blocs de « Modifier la tâche », dans l'ordre de l'écran (le même qu'à la création). */
internal enum class EditBlock { NAME, CATEGORY, DATE, REPETITION, MISSED, ACTIVITY }

/**
 * « Modifier la tâche » en blocs repliés (maquette validée le 22 déc.) : chaque réglage montre
 * sa valeur actuelle ; un toucher l'ouvre, et un seul bloc est ouvert à la fois. « Hors
 * domicile » reste un interrupteur, « Gommette » ouvre directement le choix. La création garde
 * le formulaire guidé.
 */
@Composable
internal fun EditTaskBlocks(
    state: CreateTaskUiState,
    viewModel: CreateTaskViewModel,
    categories: List<Category>,
    shownSticker: Sticker?,
    nameField: @Composable () -> Unit,
    dateSection: @Composable () -> Unit,
    onNewCategory: () -> Unit,
    onPickSticker: () -> Unit,
) {
    var open by rememberSaveable { mutableStateOf<EditBlock?>(null) }
    fun toggle(block: EditBlock) {
        // Le bloc « Nom » qui se referme enregistre le nom (comme la fermeture du clavier).
        if (open == EditBlock.NAME) viewModel.commitName()
        open = if (open == block) null else block
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Nom : un nom vide ou trop long garde le bloc en erreur, même replié.
        BlockCard(
            title = stringResource(R.string.edit_block_name),
            value = state.name.trim().ifEmpty { stringResource(R.string.form_name_empty) },
            open = open == EditBlock.NAME || state.nameError != null,
            error = state.nameError != null,
            onToggle = { toggle(EditBlock.NAME) },
        ) { nameField() }

        // Catégorie juste après le nom, comme à la création (retour du 22 déc.).
        val category = categories.firstOrNull { it.id == state.categoryId }
        BlockCard(
            title = stringResource(R.string.edit_block_category),
            value = category?.name ?: stringResource(R.string.form_category_none),
            open = open == EditBlock.CATEGORY,
            onToggle = { toggle(EditBlock.CATEGORY) },
        ) {
            CategoryField(
                categories = categories,
                selected = state.categoryId,
                onSelect = viewModel::onCategoryChange,
                onNew = onNewCategory,
            )
        }

        BlockCard(
            title = stringResource(R.string.edit_block_date),
            value = FormTexts.summaryTitle(state.pick, state.today),
            open = open == EditBlock.DATE || (open == null && state.scheduleError != null),
            error = state.scheduleError != null,
            onToggle = { toggle(EditBlock.DATE) },
        ) {
            dateSection()
            Text(stringResource(R.string.form_edit_note), color = palette.muted, style = MaterialTheme.typography.bodySmall)
        }

        BlockCard(
            title = stringResource(R.string.form_repetition),
            value = repetitionSummary(state),
            open = open == EditBlock.REPETITION,
            enabled = state.hasDate,
            onToggle = { toggle(EditBlock.REPETITION) },
        ) {
            RepetitionField(state, viewModel, enabled = state.hasDate, showLabel = false)
            if (state.scheduleError == TaskRules.ScheduleError.INVALID_INTERVAL) {
                Text(
                    stringResource(R.string.form_weeks_range, TaskRules.MAX_WEEKS),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        // Date ferme ou flexible : une date fixe seulement (un créneau n'est jamais décalé).
        if (state.isFixed) {
            BlockCard(
                title = stringResource(R.string.edit_block_missed),
                value = stringResource(if (state.firm) R.string.edit_missed_firm else R.string.edit_missed_flexible),
                open = open == EditBlock.MISSED,
                onToggle = { toggle(EditBlock.MISSED) },
            ) { FirmDateRow(firm = state.firm, onChange = viewModel::onFirmChange) }
        }

        // Hors domicile : un interrupteur, sans bloc à ouvrir.
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.blockFrame(error = false).padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            AwayOkRow(
                awayOk = state.awayOkEffective,
                forced = state.awayForced,
                enabled = state.hasDate,
                onChange = viewModel::onAwayOkChange,
            )
            if (state.awayForced && state.awayLockMessage) {
                Text(
                    FormTexts.AWAY_LOCKED,
                    color = palette.onButton,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.button)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }

        // Gommette : le toucher ouvre directement le choix (boîte de dialogue existante).
        if (shownSticker != null) {
            val value = if (category != null) {
                stringResource(R.string.edit_sticker_of_category, shownSticker.label(), category.name)
            } else {
                shownSticker.label()
            }
            BlockCard(
                title = stringResource(R.string.form_sticker),
                value = value,
                open = false,
                leading = { StickerView(shownSticker, size = 24.dp) },
                onToggle = onPickSticker,
            ) {}
        }

        // Activité (F5) : seulement pour une tâche récurrente.
        if (state.canHaveActivity) {
            BlockCard(
                title = stringResource(R.string.edit_block_activity),
                value = ActivityFormat.block(state.activity ?: Activity.ALWAYS, state.today).let { v ->
                    if (state.activity == null) stringResource(R.string.edit_activity_incomplete) else v
                },
                open = open == EditBlock.ACTIVITY,
                error = state.activity == null,
                onToggle = { toggle(EditBlock.ACTIVITY) },
            ) { ActivityField(state, viewModel) }
        }
    }
}

/** Valeur du bloc « Répétition » : « Aucune », « Chaque semaine », « Le 24 du mois »… */
@Composable
private fun repetitionSummary(state: CreateTaskUiState): String {
    val start = state.pick.start
    return when (state.repetition) {
        Repetition.NONE -> stringResource(R.string.form_rep_none)
        Repetition.WEEKS -> FormTexts.weeksLabel(state.weeks)
        Repetition.MONTH -> when {
            start == null -> stringResource(R.string.form_rep_month)
            state.monthMode == MonthMode.SAME_WEEKDAY -> FormTexts.monthWeekdayLabel(start)
            else -> FormTexts.monthDateLabel(start)
        }
    }
}

/** Création : au palier 15, le réglage est posé sur un bloc plein, le décor reste derrière. */
@Composable
internal fun Modifier.overDecor(): Modifier =
    if (LocalEclat.current.look.everywhere) blockFrame(error = false).padding(horizontal = 16.dp, vertical = 12.dp) else this

@Composable
private fun Modifier.blockFrame(error: Boolean): Modifier {
    val shape = RoundedCornerShape(14.dp)
    return fillMaxWidth()
        .clip(shape)
        .background(palette.card)
        .border(1.dp, if (error) WarnText else Border, shape)
}

/** Un bloc : titre, valeur actuelle et chevron ; le contenu s'affiche quand il est ouvert. */
@Composable
private fun BlockCard(
    title: String,
    value: String,
    open: Boolean,
    onToggle: () -> Unit,
    error: Boolean = false,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val openLabel = stringResource(R.string.edit_block_open)
    val closedLabel = stringResource(R.string.edit_block_closed)
    Column(Modifier.blockFrame(error)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(enabled = enabled, role = Role.Button, onClick = onToggle)
                .semantics(mergeDescendants = true) { stateDescription = if (open) openLabel else closedLabel }
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = if (error) WarnText else palette.muted, fontWeight = FontWeight.Bold)
                Text(
                    value,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (enabled) palette.ink else palette.muted,
                )
            }
            Text(if (open) "⌃" else "›", fontSize = 20.sp, color = palette.muted)
        }
        if (open) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
            ) { content() }
        }
    }
}
