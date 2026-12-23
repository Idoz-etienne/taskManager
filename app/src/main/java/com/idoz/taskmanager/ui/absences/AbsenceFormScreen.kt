package com.idoz.taskmanager.ui.absences

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.idoz.taskmanager.R
import com.idoz.taskmanager.core.AbsenceRules
import com.idoz.taskmanager.ui.components.QuitDialog
import com.idoz.taskmanager.ui.components.RangeCalendar
import com.idoz.taskmanager.ui.components.ScreenPage
import com.idoz.taskmanager.ui.components.UNDO_MS
import com.idoz.taskmanager.ui.components.UndoBar
import com.idoz.taskmanager.ui.components.mainButtonColors
import com.idoz.taskmanager.ui.components.opaqueFieldColors
import com.idoz.taskmanager.ui.components.rangeLabel
import com.idoz.taskmanager.ui.create.clearFocusOnTapOutside
import com.idoz.taskmanager.ui.theme.palette
import kotlinx.coroutines.delay

/**
 * « Nouvelle absence » et « Modifier l'absence » (1.16.0, maquette validée le 23 déc.) : une page,
 * comme la tâche. En modification, chaque changement est enregistré tout de suite. [onDone] : la page
 * se ferme, et ouvre les conflits s'il s'en est créé.
 */
@Composable
fun AbsenceFormScreen(viewModel: AbsencesViewModel, onBack: () -> Unit, onDone: (openConflicts: Boolean) -> Unit) {
    val form by viewModel.form.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val saving by viewModel.saving.collectAsStateWithLifecycle()
    val editing = form.editingId != null
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var confirmQuit by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(form.finished) { if (form.finished) onDone(form.openConflicts) }
    form.undo?.let { notice -> LaunchedEffect(notice.id) { delay(UNDO_MS); viewModel.dismissUndo(notice.id) } }

    val leave = {
        when {
            editing -> viewModel.leave()
            form.dirty -> confirmQuit = true
            else -> onBack()
        }
    }
    BackHandler(onBack = leave)

    val focusManager = LocalFocusManager.current
    var nameBounds by remember { mutableStateOf<Rect?>(null) }
    Box(Modifier.fillMaxSize()) {
        ScreenPage(
            stringResource(if (editing) R.string.absences_edit else R.string.absences_new),
            onBack = leave,
            spacing = 14.dp,
            modifier = Modifier.clearFocusOnTapOutside(focusManager) { nameBounds },
        ) {
            if (editing) {
                Text(stringResource(R.string.edit_autosave_note), color = palette.muted, style = MaterialTheme.typography.bodySmall)
            }
            OutlinedTextField(
                colors = opaqueFieldColors(),
                value = form.name,
                onValueChange = viewModel::onNameChange,
                label = { Text(stringResource(R.string.absences_name_label)) },
                placeholder = { Text(stringResource(R.string.absences_name_hint)) },
                singleLine = true,
                isError = form.error == AbsenceRules.Error.NAME_TOO_LONG,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { nameBounds = it.boundsInWindow() }
                    .onFocusChanged { if (!it.isFocused) viewModel.commitName() },
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(rangeLabel(form.start, form.end), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                Text(
                    stringResource(if (form.pickingEnd) R.string.absences_pick_last else R.string.absences_pick_first),
                    color = palette.muted,
                    style = MaterialTheme.typography.bodySmall,
                )
                RangeCalendar(
                    selection = form.selection,
                    onTap = viewModel::onDayTap,
                    today = state.today,
                    minDate = state.today,
                    // Absences déjà prévues, hachurées (inc.14 C2) ; pas celle qu'on modifie.
                    absences = (state.shown + state.later).map { it.absence }.filter { it.id != form.editingId },
                )
            }
            form.error?.let { error ->
                Text(
                    when (error) {
                        AbsenceRules.Error.END_BEFORE_START -> stringResource(R.string.absences_error_end_before_start)
                        AbsenceRules.Error.IN_THE_PAST -> stringResource(R.string.absences_error_past)
                        AbsenceRules.Error.NAME_TOO_LONG -> stringResource(R.string.common_max_chars, AbsenceRules.MAX_NAME_LENGTH)
                    },
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (!editing) {
                Button(
                    onClick = viewModel::save,
                    enabled = !saving,
                    colors = mainButtonColors(),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) { Text(stringResource(R.string.common_save)) }
            } else {
                TextButton(onClick = { confirmDelete = true }, enabled = !saving, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.absences_delete), color = MaterialTheme.colorScheme.error)
                }
                // Place pour la barre « Annuler », qui ne doit pas cacher « Supprimer l'absence ».
                Spacer(Modifier.height(64.dp))
            }
        }

        form.undo?.let { notice ->
            UndoBar(
                text = stringResource(if (notice.what == AbsenceSaved.NAME) R.string.edit_saved_name else R.string.absences_saved_dates),
                onUndo = viewModel::undo,
                modifier = Modifier.align(Alignment.BottomCenter).systemBarsPadding().imePadding().padding(16.dp),
            )
        }
    }

    if (confirmQuit) {
        QuitDialog(onStay = { confirmQuit = false }) {
            confirmQuit = false
            onBack()
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.absences_delete_title, AbsenceRules.normalizeName(form.name))) },
            text = { Text(stringResource(R.string.absences_delete_text)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.delete()
                }) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
}
