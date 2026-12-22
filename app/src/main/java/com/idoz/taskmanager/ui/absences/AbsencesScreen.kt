package com.idoz.taskmanager.ui.absences

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.idoz.taskmanager.ui.home.rememberDecorScroll
import com.idoz.taskmanager.ui.components.mainButtonColors
import com.idoz.taskmanager.ui.components.opaqueOutlinedButtonColors
import com.idoz.taskmanager.ui.components.opaqueFieldColors
import com.idoz.taskmanager.R
import com.idoz.taskmanager.core.Absence
import com.idoz.taskmanager.core.AbsenceRules
import com.idoz.taskmanager.ui.components.DateRangeDialog
import com.idoz.taskmanager.ui.components.HatchSwatch
import com.idoz.taskmanager.ui.components.rangeLabel
import com.idoz.taskmanager.ui.shortLabel
import com.idoz.taskmanager.ui.theme.Ink
import com.idoz.taskmanager.ui.theme.Muted
import kotlinx.coroutines.delay
import com.idoz.taskmanager.ui.theme.palette

/** Libellé d'une absence : « lun. 21 déc. – dim. 27 déc. · 7 jours ». */
@Composable
fun Absence.periodLabel(): String {
    val n = days
    val range = if (start == end) start.shortLabel() else stringResource(R.string.range_from_to, start.shortLabel(), end.shortLabel())
    return stringResource(if (n > 1) R.string.absence_period_days else R.string.absence_period_day, range, n)
}

/** Liste des absences repliée pendant la saisie (incrément 7). */
const val TAG_FOLDED = "absences_folded"

/** Écran Absences (US-26, US-27) : liste, ajout, modification, suppression. */
@Composable
fun AbsencesScreen(
    viewModel: AbsencesViewModel,
    onBack: () -> Unit,
    onOpenConflicts: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val form by viewModel.form.collectAsStateWithLifecycle()
    val saving by viewModel.saving.collectAsStateWithLifecycle()
    val conflictsCreated by viewModel.conflictsCreated.collectAsStateWithLifecycle()
    val entering by viewModel.entering.collectAsStateWithLifecycle()
    var showLater by rememberSaveable { mutableStateOf(false) }
    var datePicker by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmDelete by rememberSaveable { mutableStateOf<Long?>(null) }

    // Une absence qui crée des conflits ouvre directement « Conflits à arbitrer » (US-31).
    var seenConflicts by rememberSaveable { mutableStateOf(conflictsCreated) }
    LaunchedEffect(conflictsCreated) {
        if (conflictsCreated > seenConflicts) {
            seenConflicts = conflictsCreated
            onOpenConflicts()
        }
    }

    // Bouton + › Nouvelle absence (US-18) : on arrive directement sur le formulaire pré-rempli.
    val scroll = rememberDecorScroll()
    val focusForm by viewModel.focusForm.collectAsStateWithLifecycle()
    // 0.8.1 : depuis le bouton +, le curseur va dans le nom (réessayé tant que le champ n'est pas prêt).
    val nameFocus = remember { FocusRequester() }
    val view = LocalView.current
    var nameFocused by remember { mutableStateOf(false) }
    LaunchedEffect(focusForm) {
        if (focusForm) {
            // Pas de défilement ici : celui de « entering » ci-dessous l'aurait préempté
            // (MutatorMutex), annulant cet effet avant la demande de focus.
            // Pendant 2 s, on (re)demande le focus s'il n'est pas là : le menu « Ajouter » qui se
            // ferme peut le prendre ou le reprendre juste après l'arrivée sur l'écran.
            delay(300) // fin de la fermeture du menu « Ajouter »
            repeat(60) {
                if (!nameFocused) {
                    view.requestFocus() // la vue Compose doit avoir le focus Android pour le donner au champ
                    runCatching { nameFocus.requestFocus() }
                }
                delay(50)
            }
            viewModel.formFocused()
        }
    }
    // « Annuler » ferme aussi le clavier (0.8.1).
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val cancel = {
        focusManager.clearFocus()
        keyboard?.hide()
        viewModel.cancelEdit()
    }
    // 0.7.1 : le formulaire est en haut ; une modification lancée depuis la liste y remonte.
    LaunchedEffect(entering) {
        if (entering) scroll.animateScrollTo(0)
    }

    Column(
        Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(scroll)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TextButton(onClick = onBack) { Text(stringResource(R.string.common_back)) }
        Text(stringResource(R.string.absences_title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        // 0.7.1 : formulaire tout en haut, visible au-dessus du clavier.
        // 0.8.1 : hors saisie (arrivée par le menu, après Ajouter ou Annuler), un bouton à sa place.
        if (entering || form.editingId != null) {
            AbsenceFormCard(
                form = form,
                saving = saving,
                onNameChange = viewModel::onNameChange,
                onPickRange = {
                    viewModel.startEntry()
                    datePicker = "range"
                },
                onSave = viewModel::save,
                onCancel = cancel,
                entering = entering,
                onFocus = viewModel::startEntry,
                nameModifier = Modifier.focusRequester(nameFocus).onFocusChanged { nameFocused = it.isFocused },
            )
        } else {
            Button(
                onClick = viewModel::startEntry,
                colors = mainButtonColors(),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) { Text(stringResource(R.string.absences_new)) }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.absences_intro),
            color = palette.muted,
            style = MaterialTheme.typography.bodyMedium,
        )

        Text(stringResource(R.string.absences_upcoming), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (entering) {
            // Saisie en cours (incrément 7) : liste repliée, tout le formulaire reste visible.
            val n = state.shown.size + state.later.size
            Text(
                when {
                    n == 0 -> stringResource(R.string.absences_none)
                    n > 1 -> stringResource(R.string.absences_folded_many, n)
                    else -> stringResource(R.string.absences_folded_one, n)
                },
                color = palette.muted,
                modifier = Modifier.testTag(TAG_FOLDED),
            )
        }
        if (!entering && state.loaded && state.shown.isEmpty()) Text(stringResource(R.string.absences_none), color = palette.muted)
        if (!entering) state.shown.forEach { row ->
            AbsenceCard(row, onEdit = { viewModel.startEdit(row.absence) }, onDelete = { confirmDelete = row.absence.id }, onOpenConflicts)
        }
        if (!entering && state.later.isNotEmpty()) {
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
                    AbsenceCard(row, onEdit = { viewModel.startEdit(row.absence) }, onDelete = { confirmDelete = row.absence.id }, onOpenConflicts)
                }
            }
        }

    }

    if (datePicker != null) {
        DateRangeDialog(
            title = stringResource(R.string.absences_dates_title),
            initialStart = form.start,
            initialEnd = form.end,
            today = state.today,
            minDate = state.today,
            // Absences déjà prévues, hachurées (inc.14 C2) ; pas celle qu'on modifie.
            absences = (state.shown + state.later).map { it.absence }.filter { it.id != form.editingId },
            onDismiss = { datePicker = null },
            onConfirm = { start, end ->
                viewModel.onRangeChange(start, end)
                datePicker = null
            },
        )
    }

    confirmDelete?.let { id ->
        val absence = (state.shown + state.later).firstOrNull { it.absence.id == id }?.absence
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(stringResource(R.string.absences_delete_title, absence?.name ?: "")) },
            text = { Text(stringResource(R.string.absences_delete_text)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = null
                    viewModel.delete(id)
                }) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
}

@Composable
private fun AbsenceCard(row: AbsenceRow, onEdit: () -> Unit, onDelete: () -> Unit, onOpenConflicts: () -> Unit) {
    val a = row.absence
    Surface(shape = RoundedCornerShape(14.dp), color = palette.card, shadowElevation = 1.dp) {
        Column(
            Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = stringResource(R.string.absences_edit), onClick = onEdit)
                .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HatchSwatch(a.hatch)
                Spacer(Modifier.width(8.dp))
                Text(a.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                val deleteLabel = stringResource(R.string.absences_delete_named, a.name)
                TextButton(
                    onClick = onDelete,
                    modifier = Modifier.semantics { contentDescription = deleteLabel },
                ) { Text("✕", color = palette.muted) }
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

@Composable
private fun AbsenceFormCard(
    form: AbsenceForm,
    saving: Boolean,
    onNameChange: (String) -> Unit,
    onPickRange: () -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    entering: Boolean = false,
    onFocus: () -> Unit = {},
    nameModifier: Modifier = Modifier,
) {
    Surface(shape = RoundedCornerShape(16.dp), color = palette.card, shadowElevation = 2.dp) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                stringResource(if (form.editingId == null) R.string.absences_new else R.string.absences_edit),
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
            )
            OutlinedTextField(
                colors = opaqueFieldColors(),
                value = form.name,
                onValueChange = onNameChange,
                label = { Text(stringResource(R.string.absences_name_label)) },
                placeholder = { Text(stringResource(R.string.absences_name_hint)) },
                singleLine = true,
                isError = form.error == AbsenceRules.Error.NAME_TOO_LONG,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth().then(nameModifier).onFocusChanged { if (it.isFocused) onFocus() },
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.absences_dates), style = MaterialTheme.typography.labelLarge, color = palette.muted)
                OutlinedButton(colors = opaqueOutlinedButtonColors(), onClick = onPickRange, modifier = Modifier.fillMaxWidth()) {
                    Text(rangeLabel(form.start, form.end), maxLines = 1)
                }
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
            Button(
                onClick = onSave,
                enabled = !saving,
                colors = mainButtonColors(),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) { Text(stringResource(if (form.editingId == null) R.string.absences_add else R.string.absences_save)) }
            if (form.editingId != null) {
                TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.common_cancel_edit)) }
            } else if (entering) {
                TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.common_cancel_entry)) }
            }
        }
    }
}
