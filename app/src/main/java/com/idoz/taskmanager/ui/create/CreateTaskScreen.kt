package com.idoz.taskmanager.ui.create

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.RadioButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.SelectableDates
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.idoz.taskmanager.core.Category
import com.idoz.taskmanager.core.CategoryRules
import com.idoz.taskmanager.core.ChipRows
import androidx.compose.foundation.layout.PaddingValues
import com.idoz.taskmanager.core.Recurrence
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.FilterChip
import com.idoz.taskmanager.ui.components.CategoryDialog
import com.idoz.taskmanager.ui.components.CategoryShapeView
import com.idoz.taskmanager.core.Sticker
import com.idoz.taskmanager.core.StickerChoice
import com.idoz.taskmanager.core.StickerColor
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.stateDescription
import com.idoz.taskmanager.core.TaskRules
import com.idoz.taskmanager.ui.components.DateRangeDialog
import com.idoz.taskmanager.ui.components.StickerView
import com.idoz.taskmanager.ui.components.rangeLabel
import com.idoz.taskmanager.ui.label
import com.idoz.taskmanager.ui.longLabel
import com.idoz.taskmanager.ui.shortLabel
import com.idoz.taskmanager.ui.theme.Ink
import com.idoz.taskmanager.ui.theme.Muted
import com.idoz.taskmanager.ui.theme.label
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun CreateTaskScreen(
    viewModel: CreateTaskViewModel,
    onBack: () -> Unit,
    onSaved: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val nextSticker by viewModel.nextSticker.collectAsStateWithLifecycle()
    // Sélecteur de date ouvert : "start" (date ou début du créneau) ou "end" (fin du créneau).
    var datePicker by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var stickerPicker by rememberSaveable { mutableStateOf(false) }
    val stickerChoices by viewModel.stickerChoices.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    var newCategory by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.finished) { if (state.finished) onSaved() }

    Column(
        Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹ Retour") }
        }
        Text(if (state.isEditing) "Modifier la tâche" else "Nouvelle tâche", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)

        OutlinedTextField(
            value = state.name,
            onValueChange = viewModel::onNameChange,
            label = { Text("Nom de la tâche") },
            placeholder = { Text("Ex. Payer le loyer") },
            singleLine = true,
            isError = state.nameError != null,
            supportingText = {
                when (state.nameError) {
                    TaskRules.NameError.EMPTY -> Text("Donnez un nom à la tâche.")
                    TaskRules.NameError.TOO_LONG -> Text("${TaskRules.MAX_NAME_LENGTH} caractères maximum.")
                    null -> Unit
                }
            },
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done,
            ),
            modifier = Modifier.fillMaxWidth(),
        )

        CategoryField(
            categories = categories,
            selected = state.categoryId,
            onSelect = viewModel::onCategoryChange,
            onNew = { newCategory = true },
        )

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Quand", style = MaterialTheme.typography.labelLarge, color = Muted)
            ChoiceRow("Date fixe", state.kind == ScheduleKind.FIXED) { viewModel.onKindChange(ScheduleKind.FIXED) }
            ChoiceRow("Créneau (période libre)", state.kind == ScheduleKind.SLOT) {
                viewModel.onKindChange(ScheduleKind.SLOT)
            }
        }

        if (state.kind == ScheduleKind.FIXED) {
            DateField("Date", state.date.longLabel()) { datePicker = "start" }
            FirmDateRow(firm = state.firm, onChange = viewModel::onFirmChange)
        } else {
            // Sélecteur de plage : 1er jour puis dernier jour ; la récurrence répète la période.
            DateField("Période", rangeLabel(state.date, state.endDate)) { datePicker = "range" }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Récurrence", style = MaterialTheme.typography.labelLarge, color = Muted)
            RecurrenceChoice.entries.forEach { choice ->
                val label = when (choice) {
                    RecurrenceChoice.NONE -> Recurrence.None.label(state.date)
                    RecurrenceChoice.WEEKLY -> Recurrence.EveryWeeks(1).label(state.date)
                    RecurrenceChoice.EVERY_N_WEEKS -> "Toutes les N semaines"
                    RecurrenceChoice.MONTHLY_DATE -> Recurrence.MonthlySameDate.label(state.date)
                    RecurrenceChoice.MONTHLY_WEEKDAY -> Recurrence.MonthlySameWeekday.label(state.date)
                }
                ChoiceRow(label, state.recurrence == choice) { viewModel.onRecurrenceChange(choice) }
            }
            if (state.recurrence == RecurrenceChoice.EVERY_N_WEEKS) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 48.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.onWeeksChange(state.weeks - 1) },
                        enabled = state.weeks > 2,
                        modifier = Modifier.semantics { contentDescription = "Moins de semaines" },
                    ) { Text("−") }
                    Text(
                        "Toutes les ${state.weeks} semaines",
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                    OutlinedButton(
                        onClick = { viewModel.onWeeksChange(state.weeks + 1) },
                        enabled = state.weeks < TaskRules.MAX_WEEKS,
                        modifier = Modifier.semantics { contentDescription = "Plus de semaines" },
                    ) { Text("+") }
                }
            }
        }

        AwayOkRow(awayOk = state.awayOk, onChange = viewModel::onAwayOkChange)

        state.scheduleError?.let { error ->
            Text(
                when (error) {
                    TaskRules.ScheduleError.END_BEFORE_START -> "La fin du créneau doit être après son début."
                    TaskRules.ScheduleError.SLOT_TOO_LONG ->
                        "Le créneau est plus long que l'écart entre deux occurrences : raccourcissez-le."
                    TaskRules.ScheduleError.INVALID_INTERVAL -> "Choisissez entre 2 et ${TaskRules.MAX_WEEKS} semaines."
                    TaskRules.ScheduleError.IN_THE_PAST ->
                        if (state.kind == ScheduleKind.SLOT) {
                            "Ce créneau est déjà terminé : choisissez une période qui n'est pas passée."
                        } else {
                            "Cette date est passée : choisissez aujourd'hui ou une date à venir."
                        }
                },
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        if (state.isEditing) {
            Text(
                "Les changements de date s'appliquent aux occurrences à venir ; l'historique est conservé.",
                color = Muted,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        // Gommette (US-02, US-07) : attribuée automatiquement, modifiable parmi les couples libres.
        val shown = state.sticker ?: nextSticker?.sticker
        if (shown != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StickerView(shown, size = 28.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (state.sticker == null) "Gommette attribuée" else "Gommette",
                        style = MaterialTheme.typography.labelLarge,
                        color = Muted,
                    )
                    Text(
                        if (state.sticker == null && nextSticker?.isDuplicate == true) {
                            "Toutes les gommettes sont prises : celle-ci sera partagée avec une autre tâche."
                        } else {
                            shown.label()
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                TextButton(onClick = { stickerPicker = true }) { Text("Changer") }
            }
        }

        Spacer(Modifier.height(8.dp))
        Button(
            onClick = viewModel::save,
            enabled = !state.saving && state.scheduleError == null,
            colors = ButtonDefaults.buttonColors(containerColor = Ink),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text("Enregistrer") }

        if (state.isEditing) {
            TextButton(
                onClick = { confirmDelete = true },
                enabled = !state.saving,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Supprimer la tâche", color = MaterialTheme.colorScheme.error) }
        }
    }

    if (datePicker == "range") {
        DateRangeDialog(
            title = "Période du créneau",
            initialStart = state.date,
            initialEnd = state.endDate,
            minDate = state.today,
            onDismiss = { datePicker = null },
            onConfirm = { start, end ->
                viewModel.onRangeChange(start, end)
                datePicker = null
            },
        )
    }
    datePicker?.takeIf { it != "range" }?.let { which ->
        DateDialog(
            initial = if (which == "end") state.endDate else state.date,
            minDate = state.today,
            alsoAllowed = state.allowedPastDate,
            onDismiss = { datePicker = null },
            onConfirm = {
                if (which == "end") viewModel.onEndDateChange(it) else viewModel.onDateChange(it)
                datePicker = null
            },
        )
    }

    if (stickerPicker) {
        StickerPickerDialog(
            choices = stickerChoices,
            selected = state.sticker ?: nextSticker?.sticker,
            onDismiss = { stickerPicker = false },
            onPick = {
                viewModel.onStickerChange(it)
                stickerPicker = false
            },
        )
    }

    if (newCategory) {
        CategoryDialog(
            existing = categories,
            editing = null,
            defaultShape = CategoryRules.defaultShape(categories.map { it.shape }),
            onDismiss = { newCategory = false },
            onConfirm = { name, shape ->
                viewModel.createCategory(name, shape)
                newCategory = false
            },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Supprimer « ${state.name.trim()} » ?") },
            text = { Text("Les occurrences à venir disparaissent ; les occurrences passées restent dans l'historique.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.delete()
                }) { Text("Supprimer") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Annuler") } },
        )
    }
}

/**
 * Catégorie facultative (US-48) : bouton « + » au début pour en créer une sans quitter le
 * formulaire, puis « Aucune » et les catégories, sur 2 lignes au plus qui défilent vers la
 * droite (0.8.1).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryField(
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

/** Date ferme / flexible (US-05), seulement pour une date fixe. */
@Composable
private fun FirmDateRow(firm: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = firm, onValueChange = onChange, role = Role.Switch),
    ) {
        Column(Modifier.weight(1f)) {
            Text("Date ferme", style = MaterialTheme.typography.bodyLarge)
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

/** Faisable hors domicile (US-06) : la tâche n'est pas touchée par les absences. */
@Composable
private fun AwayOkRow(awayOk: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = awayOk, onValueChange = onChange, role = Role.Switch),
    ) {
        Column(Modifier.weight(1f)) {
            Text("Faisable hors domicile", style = MaterialTheme.typography.bodyLarge)
            Text(
                if (awayOk) {
                    "Restera prévue pendant vos absences."
                } else {
                    "Domicile uniquement : mise en pause pendant vos absences."
                },
                color = Muted,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Switch(checked = awayOk, onCheckedChange = null)
    }
}

@Composable
private fun ChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(vertical = 2.dp),
    ) {
        RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(12.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun DateField(label: String, text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = Muted)
        OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
            Text(text, maxLines = 1)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DateDialog(
    initial: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit,
    minDate: LocalDate? = null,
    alsoAllowed: LocalDate? = null,
) {
    // Le DatePicker manipule des millisecondes UTC à minuit.
    // Jours avant [minDate] grisés (pas de tâche dans le passé), sauf [alsoAllowed] (date d'origine).
    val selectable = remember(minDate, alsoAllowed) { NotBefore(minDate, alsoAllowed) }
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        selectableDates = selectable,
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                val millis = pickerState.selectedDateMillis
                if (millis != null) {
                    onConfirm(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                } else {
                    onDismiss()
                }
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    ) {
        DatePicker(state = pickerState)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
private class NotBefore(private val minDate: LocalDate?, private val alsoAllowed: LocalDate?) : SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long): Boolean {
        val day = Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate()
        return minDate == null || !day.isBefore(minDate) || day == alsoAllowed
    }

    override fun isSelectableYear(year: Int): Boolean =
        minDate == null || year >= minDate.year || year == alsoAllowed?.year
}

/**
 * Choix de gommette (US-07) : les 64 couples forme × couleur ; seuls les couples libres sont
 * proposés (les autres sont estompés et inactifs). Si les 64 sont pris, tous sont permis (doublon).
 */
@Composable
private fun StickerPickerDialog(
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
